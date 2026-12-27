"""Reads the APK signing block and prints which certificate signs which scheme.
Exits with an error unless v2 (Android 7-8) uses the old key and v3 (Android 9+) the new key.
Usage: python3 check-signers.py app.apk OLD_SHA256 NEW_SHA256"""
import hashlib, struct, sys

apk, old, new = sys.argv[1], sys.argv[2].lower(), sys.argv[3].lower()
d = open(apk, "rb").read()
eocd = d.rfind(b"PK\x05\x06")
cd = struct.unpack("<I", d[eocd + 16:eocd + 20])[0]
assert d[cd - 16:cd] == b"APK Sig Block 42", "kein APK-Signaturblock"
size = struct.unpack("<Q", d[cd - 24:cd - 16])[0]
p, end = cd - size - 8 + 8, cd - 24

def lp(b, o):
    n, = struct.unpack("<I", b[o:o + 4])
    return b[o + 4:o + 4 + n], o + 4 + n

names = {0x7109871A: "v2", 0xF05368C0: "v3", 0x1B93AD61: "v3.1"}
found = {}
while p < end:
    ln, = struct.unpack("<Q", d[p:p + 8])
    bid, = struct.unpack("<I", d[p + 8:p + 12])
    if bid in names:
        val = d[p + 12:p + 8 + ln]
        signers, _ = lp(val, 0)
        signer, _ = lp(signers, 0)
        sd, _ = lp(signer, 0)
        _, o = lp(sd, 0)
        certs, _ = lp(sd, o)
        cert, _ = lp(certs, 0)
        found[names[bid]] = hashlib.sha256(cert).hexdigest()
    p += 8 + ln

for k, v in found.items():
    print(f"{k}: {v}")
ok = found.get("v2") == old and found.get("v3") == new
print("Signatur OK: Android 8 alter Schlüssel, Android 9+ neuer Schlüssel" if ok else "FEHLER: falsche Schlüssel")
sys.exit(0 if ok else 1)
