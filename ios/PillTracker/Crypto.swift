import CommonCrypto
import CryptoKit
import Foundation

/// Password based encryption for backups and the app lock. Same format as the Android app and the web UI:
/// key = PBKDF2-HMAC-SHA256(password, salt, iterations, 32 bytes), cipher = AES-256-GCM (12-byte IV, 16-byte tag appended).
/// The web UI passes the password as lowercase hex of its UTF-8 bytes, so every platform hashes the same ASCII text.
enum Crypto {
    enum Failure: Error { case badInput, badPassword }

    static func key(_ password: String, saltB64: String, iterations: Int) throws -> Data {
        guard (1000...5_000_000).contains(iterations), let salt = Data(base64Encoded: saltB64) else { throw Failure.badInput }
        let pw = Array(password.utf8)
        var out = [UInt8](repeating: 0, count: 32)
        let rc = salt.withUnsafeBytes { (s: UnsafeRawBufferPointer) -> Int32 in
            pw.withUnsafeBufferPointer { p in
                p.baseAddress!.withMemoryRebound(to: Int8.self, capacity: pw.count) { pp in
                    CCKeyDerivationPBKDF(CCPBKDFAlgorithm(kCCPBKDF2), pp, pw.count,
                                         s.bindMemory(to: UInt8.self).baseAddress, salt.count,
                                         CCPseudoRandomAlgorithm(kCCPRFHmacAlgSHA256), UInt32(iterations), &out, out.count)
                }
            }
        }
        guard rc == kCCSuccess else { throw Failure.badInput }
        return Data(out)
    }

    static func kdf(_ password: String, saltB64: String, iterations: Int) throws -> String {
        try key(password, saltB64: saltB64, iterations: iterations).base64EncodedString()
    }

    static func seal(_ password: String, saltB64: String, ivB64: String, iterations: Int, text: String) throws -> String {
        guard let iv = Data(base64Encoded: ivB64) else { throw Failure.badInput }
        let k = SymmetricKey(data: try key(password, saltB64: saltB64, iterations: iterations))
        let box = try AES.GCM.seal(Data(text.utf8), using: k, nonce: AES.GCM.Nonce(data: iv))
        return (box.ciphertext + box.tag).base64EncodedString()
    }

    static func open(_ password: String, saltB64: String, ivB64: String, iterations: Int, dataB64: String) throws -> String {
        guard let iv = Data(base64Encoded: ivB64), let d = Data(base64Encoded: dataB64), d.count >= 16 else { throw Failure.badInput }
        let k = SymmetricKey(data: try key(password, saltB64: saltB64, iterations: iterations))
        let box = try AES.GCM.SealedBox(nonce: AES.GCM.Nonce(data: iv), ciphertext: d.prefix(d.count - 16), tag: d.suffix(16))
        guard let plain = try? AES.GCM.open(box, using: k), let s = String(data: plain, encoding: .utf8) else {
            throw Failure.badPassword
        }
        return s
    }
}
