import Foundation

// Checks that the iOS encryption gives byte-identical results to the web UI and Android (ci/crypto-vector.json).
let url = URL(fileURLWithPath: CommandLine.arguments[1])
let v = try JSONSerialization.jsonObject(with: Data(contentsOf: url)) as! [String: Any]
let pw = v["pw"] as! String, salt = v["salt"] as! String, iv = v["iv"] as! String
let iter = (v["iter"] as! NSNumber).intValue, text = v["text"] as! String
var failed = false
func check(_ name: String, _ ok: Bool) { print(name, ok ? "gleich" : "VERSCHIEDEN"); if !ok { failed = true } }
check("kdf ", try Crypto.kdf(pw, saltB64: salt, iterations: iter) == v["kdf"] as! String)
check("seal", try Crypto.seal(pw, saltB64: salt, ivB64: iv, iterations: iter, text: text) == v["ct"] as! String)
check("open", try Crypto.open(pw, saltB64: salt, ivB64: iv, iterations: iter, dataB64: v["ct"] as! String) == text)
do {
    _ = try Crypto.open(pw + "0", saltB64: salt, ivB64: iv, iterations: iter, dataB64: v["ct"] as! String)
    check("falsches Passwort", false)
} catch Crypto.Failure.badPassword {
    print("falsches Passwort erkannt")
}
exit(failed ? 1 : 0)
