// Prints every reminder slot that Schedule.swift computes. Usage: check data.json FROM TO
import Foundation

let args = CommandLine.arguments
let raw = try! Data(contentsOf: URL(fileURLWithPath: args[1]))
let d = try! JSONSerialization.jsonObject(with: raw) as! JSON
var day = LDay(args[2])!
let to = LDay(args[3])!
var out: [String] = []
while day <= to {
    for m in Store.meds(d) where Schedule.wantsReminder(m) && Schedule.isDueOn(m, day) {
        for t in Schedule.times(m) {
            let ms = Int64((Schedule.date(day, t)!.timeIntervalSince1970 * 1000).rounded())
            out.append("\(m["id"] as! String) \(Schedule.slot(day, t)) \(ms)")
        }
    }
    day = day.plus(1)
}
print(out.sorted().joined(separator: "\n"))
