import BackgroundTasks
import UIKit
import UserNotifications

@main
final class AppDelegate: UIResponder, UIApplicationDelegate, UNUserNotificationCenterDelegate {
    static let refreshTask = "com.feierabendgespraeche.pilltracker.refresh"

    func application(_ application: UIApplication,
                     didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]?) -> Bool {
        // Must be set before launch finishes so notification buttons work while the app is closed.
        UNUserNotificationCenter.current().delegate = self
        BGTaskScheduler.shared.register(forTaskWithIdentifier: Self.refreshTask, using: nil) { task in
            Self.scheduleRefresh()
            task.expirationHandler = { task.setTaskCompleted(success: false) }
            Reminders.reschedule { task.setTaskCompleted(success: true) }
        }
        Reminders.reschedule()
        return true
    }

    func application(_ application: UIApplication, configurationForConnecting connectingSceneSession: UISceneSession,
                     options: UIScene.ConnectionOptions) -> UISceneConfiguration {
        let cfg = UISceneConfiguration(name: "Default Configuration", sessionRole: connectingSceneSession.role)
        cfg.delegateClass = SceneDelegate.self
        return cfg
    }

    func applicationSignificantTimeChange(_ application: UIApplication) {
        Reminders.reschedule { WebViewController.current?.pushData() }
    }

    /// Asks iOS to wake the app now and then so reminders keep being planned ahead.
    static func scheduleRefresh() {
        let r = BGAppRefreshTaskRequest(identifier: refreshTask)
        r.earliestBeginDate = Date(timeIntervalSinceNow: 6 * 3600)
        try? BGTaskScheduler.shared.submit(r)
    }

    // MARK: - Notifications

    func userNotificationCenter(_ center: UNUserNotificationCenter, willPresent notification: UNNotification,
                                withCompletionHandler completionHandler: @escaping (UNNotificationPresentationOptions) -> Void) {
        completionHandler([.banner, .list, .sound])
    }

    func userNotificationCenter(_ center: UNUserNotificationCenter, didReceive response: UNNotificationResponse,
                                withCompletionHandler completionHandler: @escaping () -> Void) {
        let info = response.notification.request.content.userInfo
        guard let medId = info["med"] as? String, let slot = info["slot"] as? String else {
            completionHandler()
            return
        }
        let finish = {
            Reminders.reschedule {
                WebViewController.current?.pushData()
                completionHandler()
            }
        }
        switch response.actionIdentifier {
        case Reminders.actionTaken, Reminders.actionSkip:
            let status = response.actionIdentifier == Reminders.actionTaken ? "taken" : "skipped"
            Store.addLog(medId: medId, slot: slot, status: status, source: "notification")
            Reminders.clearSnooze(medId: medId, slot: slot)
            Reminders.removeDelivered(medId: medId, slot: slot, finish)
        case Reminders.actionSnooze:
            let minutes = max(5, jsonInt(Store.settings(Store.read())["snoozeMinutes"]) ?? 15)
            Reminders.snooze(medId: medId, slot: slot, until: Date().addingTimeInterval(Double(minutes) * 60))
            Reminders.removeDelivered(medId: medId, slot: slot, finish)
        default:
            finish() // notification tapped: the app opens on "Heute"
        }
    }
}

final class SceneDelegate: UIResponder, UIWindowSceneDelegate {
    var window: UIWindow?

    func scene(_ scene: UIScene, willConnectTo session: UISceneSession, options connectionOptions: UIScene.ConnectionOptions) {
        guard let ws = scene as? UIWindowScene else { return }
        let w = UIWindow(windowScene: ws)
        w.rootViewController = WebViewController()
        w.makeKeyAndVisible()
        window = w
    }

    func sceneWillEnterForeground(_ scene: UIScene) {
        Reminders.reschedule { WebViewController.current?.pushData() }
    }

    func sceneWillResignActive(_ scene: UIScene) {
        WebViewController.current?.lifecycle("pause")
    }

    func sceneDidBecomeActive(_ scene: UIScene) {
        WebViewController.current?.lifecycle("resume")
    }

    func sceneDidEnterBackground(_ scene: UIScene) {
        AppDelegate.scheduleRefresh()
    }
}
