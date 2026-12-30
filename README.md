<p align="center">
  <img src="docs/img/icon.png" width="112" alt="Pill Tracker">
</p>

<h1 align="center">Pill Tracker</h1>

<p align="center">
  <b>Nie mehr rätseln, ob du sie schon genommen hast.</b><br>
  Erinnerungen für Medikamente und Nahrungsergänzungen – mit „Genommen“ direkt in der Mitteilung.<br>
  Für Android und iPhone · kostenlos · ohne Konto · ohne Werbung · 25 Sprachen
</p>

<p align="center">
  <a href="https://github.com/FeierabendGespraeche/pilltracker/releases/latest"><b>⬇ Android-App laden</b></a> ·
  <a href="#iphone"><b>iPhone</b></a> ·
  <a href="https://feierabendgespraeche.github.io/pilltracker/"><b>Website</b></a>
</p>

<p align="center">
  <img src="docs/img/shot-1.jpg" width="19%" alt="Heute">
  <img src="docs/img/shot-2.jpg" width="19%" alt="Meine Mittel">
  <img src="docs/img/shot-3.jpg" width="19%" alt="Mittel bearbeiten">
  <img src="docs/img/shot-4.jpg" width="19%" alt="Verlauf">
  <img src="docs/img/shot-5.jpg" width="19%" alt="Statistik">
</p>

## Was die App kann

- **Erinnerungen zum Antworten:** „Genommen“, „Später“ oder „Überspringen“ direkt in der Mitteilung. Ohne Reaktion kommt die Erinnerung erneut; Abstand und Anzahl sind einstellbar.
- **Jeder Rhythmus:** täglich, bestimmte Wochentage, alle X Tage oder bei Bedarf. Mehrere Uhrzeiten pro Tag, optionales Enddatum.
- **Tagesansicht als Blister:** Jede genommene Tablette ist „herausgedrückt“. Verpasste Einnahmen sind markiert, vergessene Einträge lassen sich nachtragen.
- **Verlauf und Statistik:** jede Einnahme mit Uhrzeit und Abweichung vom Plan, Einnahmetreue, Kalender, Serie. Export als CSV.
- **Privat:** kein Konto, kein Server, kein Tracking. Alle Daten bleiben auf dem Gerät, Sicherungen exportierst du selbst, verschlüsselt mit deinem Passwort (AES-256). Auf Wunsch sperrt ein Passwort, Fingerabdruck oder Face ID die App.
- **25 Sprachen**, wählbar in den Einstellungen: Deutsch, English, Español, Français, Italiano, Português, Nederlands, Polski, Čeština, Magyar, Hrvatski, Română, Türkçe, Русский, Українська, Ελληνικά, Svenska, Dansk, Norsk, Suomi, 中文, 日本語, 한국어, العربية, हिन्दी.

**Hilfe und Kontakt:** [häufige Fragen](https://feierabendgespraeche.github.io/pilltracker/help.html) · [feierabendgespraeche@gmail.com](mailto:feierabendgespraeche@gmail.com) · [GitHub Issues](https://github.com/FeierabendGespraeche/pilltracker/issues)

> **Hinweis:** Pill Tracker ist eine Gedächtnisstütze und kein Medizinprodukt. Erinnerungen können ausbleiben oder verspätet kommen. Bei wichtigen Medikamenten nicht allein auf die App verlassen. [Nutzungsbedingungen](https://feierabendgespraeche.github.io/pilltracker/terms.html) · [Datenschutz](https://feierabendgespraeche.github.io/pilltracker/privacy.html) · [Impressum](https://feierabendgespraeche.github.io/pilltracker/imprint.html)

## Installieren

### Android
1. Unter **[Releases](https://github.com/FeierabendGespraeche/pilltracker/releases/latest)** die Datei `PillTracker-….apk` auf dem Handy herunterladen und öffnen.
2. „Installation aus dieser Quelle zulassen“ erlauben. Falls Play Protect warnt: „Weitere Details“ → „Trotzdem installieren“.
3. Hinweis bestätigen, Benachrichtigungen erlauben, unter ⚙ die Test-Erinnerung auslösen.

Updates einfach über die installierte App installieren. Die gespeicherten Einnahmen bleiben erhalten.

### iPhone
Der Weg in den App Store ist vorbereitet ([Anleitung](store/ANLEITUNG.md)). Bis dahin lässt sich die App mit **[Sideloadly](https://sideloadly.io)** (Windows oder Mac) und einer Apple-ID installieren:
1. iPhone per Kabel verbinden, `PillTracker-…-iOS-unsigned.ipa` aus den Releases in Sideloadly ziehen, Apple-ID eingeben, „Start“.
2. Am iPhone: Einstellungen → Allgemein → VPN & Geräteverwaltung → Entwickler vertrauen; ab iOS 16 zusätzlich Datenschutz & Sicherheit → Entwicklermodus.

Mit einer kostenlosen Apple-ID muss die App alle 7 Tage neu signiert werden (Sideloadly kann das automatisch).

## Für Entwickler

| Ordner | Inhalt |
|---|---|
| `web/` | Die gesamte Oberfläche (`index.html`) und alle Übersetzungen (`i18n.js`), gemeinsam für Android und iOS |
| `android/` | Android-App (Java): Speicherung, Erinnerungen über AlarmManager, Benachrichtigungen. Signatur: [`android/signing/`](android/signing/README.md) |
| `ios/` | iOS-App (Swift): Speicherung, lokale Benachrichtigungen; `project.yml` für XcodeGen |
| `docs/` | Website (GitHub Pages) mit Datenschutz und Nutzungsbedingungen |
| `store/` | Alles für den App Store: Anleitung, Texte, Screenshots |
| `.github/workflows/build.yml` | Baut und testet beide Apps bei jedem Push |

**Was der Build bei jedem Push prüft:**
- Android im Emulator: Update über die Vorversionen und App-Start; eine nur mit dem alten Schlüssel signierte APK muss abgelehnt werden.
- iOS im Simulator: App-Start, Daten nach Update, Erinnerungszeiten gegen die Oberfläche (Swift ↔ JavaScript).

**Neue Version veröffentlichen:**
1. `versionCode`/`versionName` in `android/app/build.gradle.kts` und `CURRENT_PROJECT_VERSION`/`MARKETING_VERSION` in `ios/project.yml` erhöhen.
2. Auf `main` pushen. GitHub legt das Release `v<versionName>` an, mit APK und iOS-Datei.
3. Mit `[screenshots]` in der Commit-Nachricht entstehen neue App-Store-Screenshots.

**Daten bei Updates:** Paketname `com.einnahme.tracker` (Android) und Bundle-ID `com.feierabendgespraeche.pilltracker` (iOS) nie ändern. Android-Releases werden mit dem Schlüssel aus den GitHub-Secrets signiert.

**Selbst bauen:** Android: Ordner `android/` in Android Studio öffnen. iOS (Mac): `brew install xcodegen`, in `ios/` den Befehl `xcodegen` ausführen und das Projekt in Xcode öffnen.

## Lizenz

Copyright 2026 Feierabend Gespräche. Der Quellcode steht unter der [PolyForm Noncommercial License 1.0.0](LICENSE.md): Ansehen, privat nutzen und für nicht-kommerzielle Zwecke verändern ist erlaubt, kommerzielle Nutzung nicht. Name und Symbol von „Pill Tracker“ sind von der Lizenz nicht erfasst.

Enthaltene Fremdbestandteile behalten ihre eigene Lizenz, etwa der Gradle-Wrapper (`android/gradlew*`, `android/gradle/wrapper/`, Apache License 2.0).
