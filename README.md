# Pill Tracker

Medikamenten- und Nahrungsergänzungs-Tracker für **Android** und **iPhone**. Erinnert zu festen Uhrzeiten und speichert, wann was eingenommen wurde. Alle Daten bleiben auf dem jeweiligen Gerät, es gibt keinen Server und kein Konto.

## Funktionen

- Beliebig viele Mittel, jeweils mit Farbe, Dosis und Hinweis (z. B. „zum Essen“)
- Rhythmen: täglich, bestimmte Wochentage, alle X Tage oder bei Bedarf; mehrere Uhrzeiten pro Tag, optionales Enddatum
- Erinnerungen mit den Buttons **Genommen**, **Später** und **Überspringen**; ohne Reaktion kommt die Erinnerung erneut (Abstand und Anzahl einstellbar)
- Verlauf aller Einnahmen mit Uhrzeit und Abweichung von der geplanten Zeit, als CSV exportierbar
- Statistik: Einnahmetreue, Kalender der letzten 6 Wochen, Auswertung pro Mittel
- Sicherung exportieren und wieder laden (z. B. beim Handywechsel)

## Installieren

Die fertigen Dateien liegen unter **[Releases](../../releases)**.

### Android
1. `PillTracker-….apk` auf dem Handy herunterladen und öffnen.
2. „Installation aus dieser Quelle zulassen“ erlauben. Falls Play Protect warnt: „Weitere Details“ → „Trotzdem installieren“.
3. Beim ersten Start Benachrichtigungen erlauben, dann unter ⚙ die Test-Erinnerung auslösen.

### iPhone
Apple erlaubt Apps außerhalb des App Store nur mit einer Signatur. Ohne Mac geht das am einfachsten mit **[Sideloadly](https://sideloadly.io)** (Windows oder Mac) und einer normalen Apple-ID:
1. Sideloadly installieren, iPhone per Kabel verbinden.
2. `PillTracker-…-iOS-unsigned.ipa` hineinziehen, Apple-ID eingeben, „Start“.
3. Am iPhone: Einstellungen → Allgemein → VPN & Geräteverwaltung → der Apple-ID vertrauen. Bei iOS 16 und neuer außerdem Einstellungen → Datenschutz & Sicherheit → Entwicklermodus einschalten.
4. App öffnen und Benachrichtigungen erlauben.

Mit einer kostenlosen Apple-ID läuft die Signatur nach **7 Tagen** ab. Sideloadly kann sie automatisch erneuern; sonst die IPA einfach erneut über die bestehende App installieren. Mit einem bezahlten Apple-Developer-Konto gilt sie ein Jahr.

**App Store (unlisted):** Alles ist vorbereitet, damit andere die App ohne Umweg aus dem App Store laden können, nur über einen direkten Link. Dafür braucht es das Apple Developer Program. Anleitung: [`store/ANLEITUNG.md`](store/ANLEITUNG.md).

## Updates: gespeicherte Einnahmen bleiben erhalten

Ein Update wird **über** die installierte App installiert, nicht vorher deinstallieren. Damit das klappt:
- **Android:** Paketname `com.einnahme.tracker` nie ändern, `versionCode` in `android/app/build.gradle.kts` bei jeder Version erhöhen. Signiert wird mit dem neuen Schlüssel aus den GitHub-Secrets plus Rotations-Nachweis, siehe [`android/signing/README.md`](android/signing/README.md). Der Build prüft die Zertifikate und testet das Update im Emulator.
- **iOS:** Bundle-ID `com.feierabendgespraeche.pilltracker` nie ändern, `CURRENT_PROJECT_VERSION` in `ios/project.yml` erhöhen, mit derselben Apple-ID installieren.

Die Daten liegen auf Android im privaten App-Speicher, auf iOS im Ordner „Application Support“ der App. Beide bleiben bei Updates unberührt. Vor einem Handywechsel trotzdem unter ⚙ eine Sicherung exportieren.

## Aufbau

| Ordner | Inhalt |
|---|---|
| `web/index.html` | Die gesamte Oberfläche, gemeinsam für Android und iOS |
| `android/` | Android-App (Java): Speicherung, Erinnerungen über AlarmManager, Benachrichtigungen |
| `ios/` | iOS-App (Swift): Speicherung, lokale Benachrichtigungen; `project.yml` für XcodeGen |
| `store/` | Alles für den App Store: Anleitung, Texte, Screenshots, Datenschutzerklärung |
| `.github/workflows/build.yml` | Baut und testet beide Apps bei jedem Push, legt bei neuer Versionsnummer ein Release an und lädt die iOS-App zu App Store Connect hoch (sobald die Zugangsdaten hinterlegt sind) |

Die Regeln für die Einnahmezeiten gibt es dreimal (JavaScript, Java, Swift). Der iOS-Build vergleicht die Swift-Version automatisch mit der Oberfläche.

## Neue Version veröffentlichen

1. Versionsnummern erhöhen: `versionCode`/`versionName` in `android/app/build.gradle.kts`, `CURRENT_PROJECT_VERSION`/`MARKETING_VERSION` in `ios/project.yml`.
2. Auf `main` pushen.
3. GitHub baut beide Apps, testet sie (Android-Update im Emulator, iOS-Start im Simulator) und legt das Release `v<versionName>` an. Die iOS-Datei wird angehängt, sobald der Mac-Build fertig ist.

## Selbst bauen

- **Android:** Ordner `android/` in Android Studio öffnen und „Run“ drücken.
- **iOS (Mac):** `brew install xcodegen`, dann in `ios/` den Befehl `xcodegen` ausführen und `PillTracker.xcodeproj` in Xcode öffnen. Unter „Signing & Capabilities“ das eigene Team wählen.
