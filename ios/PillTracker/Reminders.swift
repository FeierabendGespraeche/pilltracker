import Foundation
import UIKit
import UserNotifications

/// Plans local notifications. iOS keeps at most 64 pending ones per app, so the nearest
/// reminders are planned and the plan is refreshed whenever the app runs.
enum Reminders {
    static let category = "DOSE"
    static let actionTaken = "TAKEN"
    static let actionSnooze = "SNOOZE"
    static let actionSkip = "SKIP"
    private static let maxPending = 60
    private static let daysAhead = 30
    private static let repeatWindow: TimeInterval = 36 * 3600

    private(set) static var notificationsAllowed = false
    private(set) static var notificationsUndetermined = true
    private(set) static var nextAlarm: Date?
    private(set) static var plannedUntil: Date?
    private(set) static var lastError = ""

    private static var center: UNUserNotificationCenter { .current() }

    // MARK: - Snoozes ("Später"), kept outside data.json

    private static let snoozeKey = "snoozes"

    static func snooze(medId: String, slot: String, until: Date) {
        var s = UserDefaults.standard.dictionary(forKey: snoozeKey) as? [String: Double] ?? [:]
        s[medId + "|" + slot] = until.timeIntervalSince1970
        UserDefaults.standard.set(s, forKey: snoozeKey)
    }

    static func clearSnooze(medId: String, slot: String) {
        var s = UserDefaults.standard.dictionary(forKey: snoozeKey) as? [String: Double] ?? [:]
        s.removeValue(forKey: medId + "|" + slot)
        UserDefaults.standard.set(s, forKey: snoozeKey)
    }

    // MARK: - Permission

    static func requestAuthorizationIfNeeded(_ done: (() -> Void)? = nil) {
        center.getNotificationSettings { st in
            if st.authorizationStatus == .notDetermined {
                center.requestAuthorization(options: [.alert, .sound, .badge]) { _, _ in
                    reschedule { done?() }
                }
            } else {
                DispatchQueue.main.async { done?() }
            }
        }
    }

    /// Asks for permission, or opens the app's iOS settings if it was declined before.
    static func requestOrOpenSettings(_ done: (() -> Void)? = nil) {
        center.getNotificationSettings { st in
            if st.authorizationStatus == .notDetermined {
                requestAuthorizationIfNeeded(done)
            } else {
                DispatchQueue.main.async {
                    if let url = URL(string: UIApplication.openSettingsURLString) { UIApplication.shared.open(url) }
                    done?()
                }
            }
        }
    }

    static func statusJSON() -> String {
        var o: JSON = [
            "platform": "ios",
            "notifications": notificationsAllowed,
            "notificationsUndetermined": notificationsUndetermined,
            "lastError": lastError,
        ]
        if let n = nextAlarm { o["nextAlarm"] = NSNumber(value: Int64(n.timeIntervalSince1970 * 1000)) }
        if let p = plannedUntil { o["plannedUntil"] = NSNumber(value: Int64(p.timeIntervalSince1970 * 1000)) }
        guard let d = try? JSONSerialization.data(withJSONObject: o), let s = String(data: d, encoding: .utf8) else { return "{}" }
        return s
    }

    // MARK: - Planning

    private struct Planned {
        let at: Date
        let med: JSON
        let medId: String
        let slot: String
        let attempt: Int
        let snoozed: Bool
    }

    static func registerCategories(_ settings: JSON, snoozeMinutes: Int) {
        let taken = UNNotificationAction(identifier: actionTaken, title: I18n.t(settings, "n_taken"), options: [])
        let later = UNNotificationAction(identifier: actionSnooze, title: I18n.t(settings, "n_later", ["n": String(snoozeMinutes)]), options: [])
        let skip = UNNotificationAction(identifier: actionSkip, title: I18n.t(settings, "n_skip"), options: [])
        let cat = UNNotificationCategory(identifier: category, actions: [taken, later, skip], intentIdentifiers: [], options: [])
        center.setNotificationCategories([cat])
    }

    /// Replaces all pending reminders with a fresh plan from data.json. `done` runs on the main thread.
    static func reschedule(_ done: (() -> Void)? = nil) {
        center.getNotificationSettings { st in
            notificationsAllowed = st.authorizationStatus == .authorized || st.authorizationStatus == .provisional
                || st.authorizationStatus == .ephemeral
            notificationsUndetermined = st.authorizationStatus == .notDetermined

            let d = Store.read()
            let settings = Store.settings(d)
            let snoozeMin = max(5, jsonInt(settings["snoozeMinutes"]) ?? 15)
            registerCategories(settings, snoozeMinutes: snoozeMin)
            let plan = buildPlan(d, now: Date())

            center.removeAllPendingNotificationRequests()
            let group = DispatchGroup()
            var errors: [String] = []
            let errLock = NSLock()
            for p in plan {
                group.enter()
                center.add(request(for: p, settings)) { err in
                    if let err = err { errLock.lock(); errors.append(err.localizedDescription); errLock.unlock() }
                    group.leave()
                }
            }
            group.enter()
            cleanupDelivered(d) { group.leave() }
            group.notify(queue: .main) {
                nextAlarm = plan.first?.at
                plannedUntil = plan.last?.at
                lastError = notificationsAllowed ? (errors.first ?? "") : ""
                done?()
            }
        }
    }

    private static func buildPlan(_ d: JSON, now: Date) -> [Planned] {
        let settings = Store.settings(d)
        let repeatOn = jsonBool(settings["repeatEnabled"], true)
        let repeatMin = Double(max(1, jsonInt(settings["repeatMinutes"]) ?? 15))
        let maxRepeats = repeatOn ? max(0, jsonInt(settings["maxRepeats"]) ?? 3) : 0

        // still-valid snoozes
        var snoozes = UserDefaults.standard.dictionary(forKey: snoozeKey) as? [String: Double] ?? [:]
        let staleBefore = now.addingTimeInterval(-(Double(maxRepeats + 1) * repeatMin * 60 + 3600))
        for (key, until) in snoozes {
            let parts = key.components(separatedBy: "|")
            let gone = parts.count != 2 || !Schedule.wantsReminder(Store.findMed(d, parts[0]))
                || Store.isHandled(d, parts[0], parts[1]) || Date(timeIntervalSince1970: until) < staleBefore
            if gone { snoozes.removeValue(forKey: key) }
        }
        UserDefaults.standard.set(snoozes, forKey: snoozeKey)

        var out: [Planned] = []
        func addChain(_ med: JSON, _ medId: String, _ slot: String, base: Date, snoozed: Bool) {
            for k in 0...maxRepeats {
                let at = base.addingTimeInterval(Double(k) * repeatMin * 60)
                if k > 0 && base > now.addingTimeInterval(repeatWindow) { break }
                if at > now { out.append(Planned(at: at, med: med, medId: medId, slot: slot, attempt: k, snoozed: snoozed)) }
            }
        }

        let today = LDay.today()
        for med in Store.meds(d) where Schedule.wantsReminder(med) {
            guard let medId = med["id"] as? String else { continue }
            for i in -1...daysAhead {
                let day = today.plus(i)
                guard Schedule.isDueOn(med, day) else { continue }
                for t in Schedule.times(med) {
                    let slot = Schedule.slot(day, t)
                    guard let base = Schedule.date(day, t), !Store.isHandled(d, medId, slot) else { continue }
                    if let until = snoozes[medId + "|" + slot] {
                        addChain(med, medId, slot, base: Date(timeIntervalSince1970: until), snoozed: true)
                    } else if base > now.addingTimeInterval(-6 * 3600) {
                        addChain(med, medId, slot, base: base, snoozed: false)
                    }
                }
            }
        }
        out.sort { $0.at < $1.at }
        return Array(out.prefix(maxPending))
    }

    private static func request(for p: Planned, _ settings: JSON) -> UNNotificationRequest {
        let c = UNMutableNotificationContent()
        c.title = p.med["name"] as? String ?? "Pill Tracker"
        let time = String(p.slot.dropFirst(11).prefix(5))
        c.subtitle = I18n.t(settings, p.attempt > 0 || p.snoozed ? "n_reminder" : "n_planned", ["time": time])
        let parts = [p.med["dose"] as? String ?? "", p.med["note"] as? String ?? ""]
            .map { $0.trimmingCharacters(in: .whitespaces) }.filter { !$0.isEmpty }
        c.body = parts.isEmpty ? I18n.t(settings, "n_default") : parts.joined(separator: ", ")
        c.sound = .default
        c.categoryIdentifier = category
        c.threadIdentifier = p.medId + "|" + p.slot
        c.userInfo = ["med": p.medId, "slot": p.slot]
        let comps = Calendar.current.dateComponents([.year, .month, .day, .hour, .minute, .second], from: p.at)
        let trigger = UNCalendarNotificationTrigger(dateMatching: comps, repeats: false)
        let id = "pt|\(p.medId)|\(p.slot)|\(p.snoozed ? "s" : "")\(p.attempt)"
        return UNNotificationRequest(identifier: id, content: c, trigger: trigger)
    }

    /// Removes delivered notifications for doses that were handled or no longer exist.
    private static func cleanupDelivered(_ d: JSON, _ done: @escaping () -> Void) {
        center.getDeliveredNotifications { list in
            let ids = list.compactMap { n -> String? in
                let info = n.request.content.userInfo
                guard let med = info["med"] as? String, let slot = info["slot"] as? String else { return nil }
                let keep = Schedule.wantsReminder(Store.findMed(d, med)) && !Store.isHandled(d, med, slot)
                return keep ? nil : n.request.identifier
            }
            if !ids.isEmpty { center.removeDeliveredNotifications(withIdentifiers: ids) }
            done()
        }
    }

    /// Removes every delivered notification of one dose.
    static func removeDelivered(medId: String, slot: String, _ done: @escaping () -> Void) {
        center.getDeliveredNotifications { list in
            let ids = list.filter {
                ($0.request.content.userInfo["med"] as? String) == medId && ($0.request.content.userInfo["slot"] as? String) == slot
            }.map { $0.request.identifier }
            center.removeDeliveredNotifications(withIdentifiers: ids)
            done()
        }
    }

    static func scheduleTest() {
        let settings = Store.settings(Store.read())
        let c = UNMutableNotificationContent()
        c.title = I18n.t(settings, "n_test_title")
        c.body = I18n.t(settings, "n_test_body")
        c.sound = .default
        let req = UNNotificationRequest(identifier: "pt-test", content: c,
                                        trigger: UNTimeIntervalNotificationTrigger(timeInterval: 10, repeats: false))
        center.add(req)
    }
}
