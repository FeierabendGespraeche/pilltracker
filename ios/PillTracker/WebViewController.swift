import LocalAuthentication
import UIKit
import UniformTypeIdentifiers
import WebKit

/// Hosts the shared user interface (index.html) and connects it to storage and reminders.
final class WebViewController: UIViewController, WKScriptMessageHandler, WKNavigationDelegate, UIDocumentPickerDelegate {
    private(set) static weak var current: WebViewController?
    private var web: WKWebView!

    private static let paper = UIColor { t in
        t.userInterfaceStyle == .dark ? UIColor(red: 0x11 / 255, green: 0x15 / 255, blue: 0x1A / 255, alpha: 1)
                                      : UIColor(red: 0xEE / 255, green: 0xF1 / 255, blue: 0xF4 / 255, alpha: 1)
    }

    override func loadView() {
        let ucc = WKUserContentController()
        ucc.add(WeakHandler(self), name: "pt")
        let cfg = WKWebViewConfiguration()
        cfg.userContentController = ucc
        web = WKWebView(frame: .zero, configuration: cfg)
        web.isOpaque = false
        web.backgroundColor = Self.paper
        web.scrollView.backgroundColor = Self.paper
        web.scrollView.contentInsetAdjustmentBehavior = .never
        web.scrollView.bounces = false
        web.navigationDelegate = self
        view = web
    }

    override func viewDidLoad() {
        super.viewDidLoad()
        Self.current = self
        loadPage()
    }

    override func viewDidAppear(_ animated: Bool) {
        super.viewDidAppear(animated)
        if Self.launchArgument("-ptNoPrompt") != nil { return } // App Store screenshots
        Reminders.requestAuthorizationIfNeeded { [weak self] in self?.pushData() }
    }

    /// Value after a launch argument, e.g. `-ptStart stats`. Only used to take App Store screenshots.
    static func launchArgument(_ name: String) -> String? {
        let a = ProcessInfo.processInfo.arguments
        guard let i = a.firstIndex(of: name) else { return nil }
        return i + 1 < a.count ? a[i + 1] : ""
    }

    /// The page reads its data synchronously, so it is handed over before the page script runs.
    private func loadPage() {
        let ucc = web.configuration.userContentController
        ucc.removeAllUserScripts()
        ucc.addUserScript(WKUserScript(source: bootstrapScript(), injectionTime: .atDocumentStart, forMainFrameOnly: true))
        guard let url = Bundle.main.url(forResource: "index", withExtension: "html") else { return }
        web.loadFileURL(url, allowingReadAccessTo: url.deletingLastPathComponent())
    }

    private func bootstrapScript() -> String {
        let data = Store.readRaw().map(Self.js) ?? "null"
        let start = Self.launchArgument("-ptStart").map(Self.js) ?? "null"
        return """
        window.__ptStart = \(start);
        window.__ptDeviceLang = \(Self.js(Locale.preferredLanguages.first ?? "en"));
        window.__ptData = \(data);
        window.__ptStatus = \(Self.js(Reminders.statusJSON()));
        (function(){
          function post(m){ window.webkit.messageHandlers.pt.postMessage(m); }
          window.PillNative = {
            load: function(){ return window.__ptData; },
            save: function(s){ window.__ptData = s; post({cmd:'save', data:s}); },
            status: function(){ return window.__ptStatus || '{}'; },
            requestNotifications: function(){ post({cmd:'perm'}); },
            openExactAlarmSettings: function(){},
            openBatterySettings: function(){},
            testReminder: function(){ post({cmd:'test'}); },
            exportFile: function(name, mime, content){ post({cmd:'export', name:name, mime:mime, content:content}); },
            importFile: function(){ post({cmd:'import'}); },
            openUrl: function(url){ post({cmd:'open', url:url}); },
            call: function(id, op, args){ post({cmd:'call', id:id, op:op, args:args}); }
          };
        })();
        """
    }

    /// A Swift string as a JavaScript string literal.
    static func js(_ s: String) -> String {
        guard let d = try? JSONSerialization.data(withJSONObject: s, options: [.fragmentsAllowed]),
              let lit = String(data: d, encoding: .utf8) else { return "\"\"" }
        return lit.replacingOccurrences(of: "\u{2028}", with: "\\u2028").replacingOccurrences(of: "\u{2029}", with: "\\u2029")
    }

    /// Sends the current file content and status to the page and redraws it.
    func pushData() {
        guard isViewLoaded else { return }
        let data = Store.readRaw().map(Self.js) ?? "null"
        let code = "window.__ptData = \(data); window.__ptStatus = \(Self.js(Reminders.statusJSON())); window.appRefresh && appRefresh();"
        web.evaluateJavaScript(code, completionHandler: nil)
    }

    private func pushStatus() {
        web.evaluateJavaScript("window.__ptStatus = \(Self.js(Reminders.statusJSON()));", completionHandler: nil)
    }

    // MARK: - Messages from the page

    func userContentController(_ ucc: WKUserContentController, didReceive message: WKScriptMessage) {
        guard let m = message.body as? [String: Any], let cmd = m["cmd"] as? String else { return }
        switch cmd {
        case "save":
            guard let s = m["data"] as? String else { return }
            do {
                try Store.writeRaw(s)
            } catch {
                return
            }
            Reminders.reschedule { [weak self] in self?.pushStatus() }
        case "perm":
            Reminders.requestOrOpenSettings { [weak self] in self?.pushStatus() }
        case "test":
            Reminders.scheduleTest()
        case "export":
            exportFile(name: m["name"] as? String ?? "export.txt", content: m["content"] as? String ?? "")
        case "open":
            if let s = m["url"] as? String, s.hasPrefix("https://"), let url = URL(string: s) {
                UIApplication.shared.open(url)
            }
        case "call":
            handleCall(id: m["id"] as? String ?? "", op: m["op"] as? String ?? "", args: m["args"] as? String ?? "{}")
        case "import":
            let picker = UIDocumentPickerViewController(forOpeningContentTypes: [.json, .plainText, .data], asCopy: true)
            picker.delegate = self
            present(picker, animated: true)
        default:
            break
        }
    }

    /// Lets the page blur itself for the app switcher and start the app-lock timer.
    func lifecycle(_ event: String) {
        guard isViewLoaded else { return }
        web.evaluateJavaScript("window.ptLife && ptLife('\(event)')", completionHandler: nil)
    }

    private func reply(_ id: String, _ ok: Bool, _ result: String) {
        web.evaluateJavaScript("window.__ptCb && __ptCb(\(Self.js(id)), \(ok), \(Self.js(result)))", completionHandler: nil)
    }

    /// Asynchronous calls from the page: encryption (slow on purpose) and unlocking with Face ID, Touch ID or the passcode.
    private func handleCall(id: String, op: String, args: String) {
        let a = (try? JSONSerialization.jsonObject(with: Data(args.utf8))) as? [String: Any] ?? [:]
        let str = { (k: String) in a[k] as? String ?? "" }
        let iter = (a["iter"] as? NSNumber)?.intValue ?? 0
        switch op {
        case "auth":
            let ctx = LAContext()
            var err: NSError?
            guard ctx.canEvaluatePolicy(.deviceOwnerAuthentication, error: &err) else {
                reply(id, false, "unavailable")
                return
            }
            ctx.evaluatePolicy(.deviceOwnerAuthentication, localizedReason: str("reason").isEmpty ? "Pill Tracker" : str("reason")) { ok, _ in
                DispatchQueue.main.async { self.reply(id, ok, ok ? "ok" : "cancel") }
            }
        case "bioinfo":
            let ctx = LAContext()
            let device = ctx.canEvaluatePolicy(.deviceOwnerAuthentication, error: nil)
            let bio = ctx.canEvaluatePolicy(.deviceOwnerAuthenticationWithBiometrics, error: nil)
            var name = ""
            switch ctx.biometryType {
            case .faceID: name = "Face ID"
            case .touchID: name = "Touch ID"
            default: name = bio ? "Face ID" : ""
            }
            if #available(iOS 17.0, *), ctx.biometryType == .opticID { name = "Optic ID" }
            let o: [String: Any] = ["bio": bio, "device": device, "name": name]
            let d = (try? JSONSerialization.data(withJSONObject: o)) ?? Data("{}".utf8)
            reply(id, true, String(data: d, encoding: .utf8) ?? "{}")
        case "kdf", "seal", "open":
            DispatchQueue.global(qos: .userInitiated).async {
                var ok = true
                var r: String
                do {
                    switch op {
                    case "kdf": r = try Crypto.kdf(str("pw"), saltB64: str("salt"), iterations: iter)
                    case "seal": r = try Crypto.seal(str("pw"), saltB64: str("salt"), ivB64: str("iv"), iterations: iter, text: str("text"))
                    default: r = try Crypto.open(str("pw"), saltB64: str("salt"), ivB64: str("iv"), iterations: iter, dataB64: str("data"))
                    }
                } catch Crypto.Failure.badPassword {
                    ok = false; r = "badpass"
                } catch {
                    ok = false; r = "error"
                }
                DispatchQueue.main.async { self.reply(id, ok, r) }
            }
        default:
            reply(id, false, "error")
        }
    }

    private func exportFile(name: String, content: String) {
        let safe = name.replacingOccurrences(of: "/", with: "-")
        let url = FileManager.default.temporaryDirectory.appendingPathComponent(safe)
        do {
            try content.data(using: .utf8)?.write(to: url, options: .atomic)
        } catch {
            web.evaluateJavaScript("window.onExportDone && onExportDone(false)", completionHandler: nil)
            return
        }
        let vc = UIActivityViewController(activityItems: [url], applicationActivities: nil)
        vc.popoverPresentationController?.sourceView = view
        vc.popoverPresentationController?.sourceRect = CGRect(x: view.bounds.midX, y: view.bounds.maxY - 80, width: 1, height: 1)
        vc.completionWithItemsHandler = { [weak self] _, completed, _, _ in
            self?.web.evaluateJavaScript("window.onExportDone && onExportDone(\(completed))", completionHandler: nil)
        }
        present(vc, animated: true)
    }

    func documentPicker(_ controller: UIDocumentPickerViewController, didPickDocumentsAt urls: [URL]) {
        guard let url = urls.first else { return }
        let text = (try? String(contentsOf: url, encoding: .utf8)) ?? ""
        web.evaluateJavaScript("window.onImportFile && onImportFile(\(Self.js(text)))", completionHandler: nil)
    }

    // MARK: - Navigation

    func webView(_ webView: WKWebView, decidePolicyFor navigationAction: WKNavigationAction,
                 decisionHandler: @escaping (WKNavigationActionPolicy) -> Void) {
        // the app never navigates away from its own page
        decisionHandler(navigationAction.request.url?.isFileURL == true ? .allow : .cancel)
    }

    func webViewWebContentProcessDidTerminate(_ webView: WKWebView) {
        loadPage() // rebuild with the current data
    }
}

/// Avoids the retain cycle between WKUserContentController and the view controller.
private final class WeakHandler: NSObject, WKScriptMessageHandler {
    weak var target: WKScriptMessageHandler?
    init(_ target: WKScriptMessageHandler) { self.target = target }
    func userContentController(_ ucc: WKUserContentController, didReceive message: WKScriptMessage) {
        target?.userContentController(ucc, didReceive: message)
    }
}
