import Foundation

/// Notification texts from the shared translation file web/i18n.js (bundled as a resource).
enum I18n {
    private static let all: [String: [String: String]] = {
        guard let url = Bundle.main.url(forResource: "i18n", withExtension: "js"),
              let text = try? String(contentsOf: url, encoding: .utf8),
              let start = text.firstIndex(of: "{"), let end = text.lastIndex(of: "}"),
              let data = String(text[start...end]).data(using: .utf8),
              let obj = try? JSONSerialization.jsonObject(with: data) as? [String: [String: Any]] else { return [:] }
        return obj.mapValues { $0.compactMapValues { $0 as? String } }
    }()

    /// Language chosen in the app, or the device language, or English.
    static func lang(_ settings: JSON) -> String {
        let chosen = settings["language"] as? String ?? "auto"
        var code = (chosen == "auto" || chosen.isEmpty) ? (Locale.preferredLanguages.first ?? "en") : chosen
        code = String(code.lowercased().split(whereSeparator: { $0 == "-" || $0 == "_" }).first ?? "en")
        if code == "no" || code == "nn" { code = "nb" }
        return all[code] != nil ? code : "en"
    }

    /// t(settings, "n_later", ["n": "15"]) replaces {n} with 15.
    static func t(_ settings: JSON, _ key: String, _ vars: [String: String] = [:]) -> String {
        var s = all[lang(settings)]?[key] ?? all["en"]?[key] ?? key
        for (k, v) in vars { s = s.replacingOccurrences(of: "{\(k)}", with: v) }
        return s
    }
}
