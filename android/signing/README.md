# Signatur der Android-App

| Datei | Inhalt | Geheim? |
|---|---|---|
| `legacy.keystore` | Ursprünglicher Schlüssel (Versionen 1.0–1.2). Er war im öffentlichen Repository und gilt deshalb als **bekannt**. | nein, absichtlich öffentlich |
| `lineage.bin` | Nachweis, dass der alte Schlüssel an den neuen übergeben hat („Key Rotation“) | nein |
| neuer Schlüssel | `pilltracker-release.p12`, liegt **nur** als GitHub-Secret `ANDROID_KEYSTORE_B64` (Passwort in `ANDROID_KEYSTORE_PASSWORD`) | **ja** |

Ab Version 1.3 signiert der Build mit beiden Schlüsseln:
- Android 9 und neuer prüft den **neuen** Schlüssel. Der Rotations-Nachweis sagt dem Handy, dass er den alten ablöst. Darum wird 1.3 als Update über 1.0–1.2 installiert, und die gespeicherten Daten bleiben erhalten.
- Im Nachweis ist für den alten Schlüssel „rollback“ abgeschaltet. Sobald ein Handy 1.3 installiert hat, lehnt es Updates ab, die nur mit dem alten Schlüssel signiert sind. Damit ist der veröffentlichte alte Schlüssel wertlos.
- Android 8 (API 26/27) kennt keine Rotation und prüft weiter den alten Schlüssel.

Der Build prüft bei jedem Lauf beide Zertifikate. Im Emulator testet er:
- dass 1.3 als Update über 1.1 und 1.2 installiert wird
- dass eine nur mit dem alten Schlüssel signierte APK danach abgelehnt wird

Zertifikate (SHA-256):
- alt: `9c9d8e6773a34d195931574994384b1a09242e60a84b689a60ebcf267e576322`
- neu: `df8ef954094d822263424274d93a0ee24bd0367a445b3456a4c80643d99c59f8`

**Den neuen Schlüssel und sein Passwort sicher aufbewahren** (z. B. im Passwort-Manager). Geht er verloren, kann es keine Updates mehr geben, die über die installierte App gehen.
