import Foundation

typealias JSON = [String: Any]

/// A calendar day without time zone, counted as days since 1970-01-01.
struct LDay: Comparable, Hashable {
    let n: Int

    init(n: Int) { self.n = n }

    init(y: Int, m: Int, d: Int) {
        let yy = m <= 2 ? y - 1 : y
        let era = (yy >= 0 ? yy : yy - 399) / 400
        let yoe = yy - era * 400
        let mp = (m + 9) % 12
        let doy = (153 * mp + 2) / 5 + d - 1
        let doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
        n = era * 146097 + doe - 719468
    }

    /// Parses "yyyy-MM-dd".
    init?(_ s: String?) {
        guard let s = s, s.count == 10 else { return nil }
        let p = s.split(separator: "-").compactMap { Int($0) }
        guard p.count == 3, (1...12).contains(p[1]), (1...31).contains(p[2]) else { return nil }
        self.init(y: p[0], m: p[1], d: p[2])
    }

    static func today() -> LDay { of(Date()) }

    static func of(_ date: Date) -> LDay {
        let c = Calendar.current.dateComponents([.year, .month, .day], from: date)
        return LDay(y: c.year!, m: c.month!, d: c.day!)
    }

    var ymd: (Int, Int, Int) {
        let z = n + 719468
        let era = (z >= 0 ? z : z - 146096) / 146097
        let doe = z - era * 146097
        let yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365
        let y = yoe + era * 400
        let doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
        let mp = (5 * doy + 2) / 153
        let d = doy - (153 * mp + 2) / 5 + 1
        let m = mp < 10 ? mp + 3 : mp - 9
        return (m <= 2 ? y + 1 : y, m, d)
    }

    var string: String {
        let (y, m, d) = ymd
        return String(format: "%04d-%02d-%02d", y, m, d)
    }

    /// Monday = 1 … Sunday = 7 (1970-01-01 was a Thursday).
    var isoWeekday: Int { (((n % 7) + 7 + 3) % 7) + 1 }

    func plus(_ k: Int) -> LDay { LDay(n: n + k) }

    static func < (a: LDay, b: LDay) -> Bool { a.n < b.n }
}

func jsonInt(_ v: Any?) -> Int? {
    if let n = v as? NSNumber { return n.intValue }
    if let s = v as? String { return Int(s) }
    return nil
}

func jsonBool(_ v: Any?, _ def: Bool) -> Bool {
    if let n = v as? NSNumber { return n.boolValue }
    return def
}

/// Same rules as isDueOn()/dosesOn() in index.html and Schedule.java.
enum Schedule {
    static func isDueOn(_ med: JSON, _ day: LDay) -> Bool {
        guard let sc = med["schedule"] as? JSON else { return false }
        let kind = sc["kind"] as? String ?? "daily"
        if kind == "asneeded" { return false }
        let start = LDay(med["startDate"] as? String)
        let end = LDay(med["endDate"] as? String)
        if let s = start, day < s { return false }
        if let e = end, day > e { return false }
        switch kind {
        case "weekdays":
            let wd = (sc["weekdays"] as? [Any] ?? []).compactMap { jsonInt($0) }
            return wd.contains(day.isoWeekday)
        case "interval":
            let n = max(1, jsonInt(sc["intervalDays"]) ?? 1)
            let diff = day.n - (start ?? day).n
            return diff >= 0 && diff % n == 0
        default:
            return true
        }
    }

    static func wantsReminder(_ med: JSON?) -> Bool {
        guard let med = med else { return false }
        if !jsonBool(med["active"], true) || !jsonBool(med["remind"], true) { return false }
        guard let sc = med["schedule"] as? JSON else { return false }
        return (sc["kind"] as? String) != "asneeded"
    }

    static func times(_ med: JSON) -> [String] {
        let sc = med["schedule"] as? JSON ?? [:]
        let raw = (sc["times"] as? [Any] ?? []).compactMap { $0 as? String }
        let valid = raw.filter { t in
            t.count == 5 && t.enumerated().allSatisfy { i, c in i == 2 ? c == ":" : c.isASCII && c.isNumber }
        }
        return Array(Set(valid)).sorted()
    }

    static func slot(_ day: LDay, _ time: String) -> String { day.string + "T" + time }

    /// Local wall-clock time of a slot. Like JavaScript's `new Date(y, m, d, h, min)`: a time that
    /// occurs twice (autumn) is the earlier one, a time that does not exist (spring) is moved forward.
    static func date(_ day: LDay, _ time: String) -> Date? {
        let p = time.split(separator: ":").compactMap { Int($0) }
        guard p.count == 2 else { return nil }
        let tz = TimeZone.current
        // the wall time read as if it were UTC
        let naive = Date(timeIntervalSince1970: Double(day.n * 86400 + p[0] * 3600 + p[1] * 60))
        let before = tz.secondsFromGMT(for: naive.addingTimeInterval(-86400))
        let after = tz.secondsFromGMT(for: naive.addingTimeInterval(86400))
        let candidates = Set([before, after]).compactMap { off -> Date? in
            let t = naive.addingTimeInterval(-Double(off))
            return tz.secondsFromGMT(for: t) == off ? t : nil
        }
        return candidates.min() ?? naive.addingTimeInterval(-Double(before))
    }

    static func date(slot: String) -> Date? {
        guard slot.count >= 16, let day = LDay(String(slot.prefix(10))) else { return nil }
        return date(day, String(slot.dropFirst(11).prefix(5)))
    }
}
