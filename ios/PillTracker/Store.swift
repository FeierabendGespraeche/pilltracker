import Foundation

/// The single data file (data.json) shared by the web UI and the reminder code.
/// It lives in the app's Application Support folder, which iOS keeps across app updates.
enum Store {
    private static let lock = NSLock()

    static var url: URL {
        let dir = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask)[0]
        return dir.appendingPathComponent("data.json")
    }

    static func readRaw() -> String? {
        lock.lock(); defer { lock.unlock() }
        guard let data = try? Data(contentsOf: url) else { return nil }
        return String(data: data, encoding: .utf8)
    }

    /// Lenient read: an empty object if the file is missing or broken. Only for reading.
    static func read() -> JSON {
        guard let raw = readRaw(), let data = raw.data(using: .utf8),
              let obj = try? JSONSerialization.jsonObject(with: data) as? JSON else { return [:] }
        return obj
    }

    static func writeRaw(_ json: String) throws {
        // never store anything that is not a JSON object
        guard let data = json.data(using: .utf8), (try? JSONSerialization.jsonObject(with: data)) is JSON else {
            throw NSError(domain: "PillTracker", code: 1, userInfo: [NSLocalizedDescriptionKey: "invalid JSON"])
        }
        lock.lock(); defer { lock.unlock() }
        try FileManager.default.createDirectory(at: url.deletingLastPathComponent(), withIntermediateDirectories: true)
        try data.write(to: url, options: [.atomic])
    }

    static func settings(_ d: JSON) -> JSON { d["settings"] as? JSON ?? [:] }

    static func meds(_ d: JSON) -> [JSON] { d["meds"] as? [JSON] ?? [] }

    static func findMed(_ d: JSON, _ id: String) -> JSON? {
        meds(d).first { ($0["id"] as? String) == id }
    }

    static func isHandled(_ d: JSON, _ medId: String, _ slot: String) -> Bool {
        (d["log"] as? [JSON] ?? []).contains { ($0["medId"] as? String) == medId && ($0["slot"] as? String) == slot }
    }

    /// Adds a log entry for a scheduled dose (replacing an earlier one for the same slot).
    /// Does nothing if the file cannot be parsed, so a damaged file is never overwritten.
    @discardableResult
    static func addLog(medId: String, slot: String, status: String, source: String) -> Bool {
        guard let raw = readRaw(), let data = raw.data(using: .utf8),
              var d = (try? JSONSerialization.jsonObject(with: data)) as? JSON,
              let med = findMed(d, medId) else { return false }
        var log = (d["log"] as? [JSON] ?? []).filter { !(($0["medId"] as? String) == medId && ($0["slot"] as? String) == slot) }
        let now = Int64(Date().timeIntervalSince1970 * 1000)
        let id = String(now, radix: 36) + String(Int.random(in: 0..<(1 << 30)), radix: 36)
        log.append([
            "id": id,
            "medId": medId,
            "medName": med["name"] as? String ?? "",
            "dose": med["dose"] as? String ?? "",
            "type": med["type"] as? String ?? "medication",
            "slot": slot,
            "takenAt": NSNumber(value: now),
            "status": status,
            "source": source,
        ])
        d["log"] = log
        guard let out = try? JSONSerialization.data(withJSONObject: d, options: [.withoutEscapingSlashes]),
              let text = String(data: out, encoding: .utf8) else { return false }
        return (try? writeRaw(text)) != nil
    }
}
