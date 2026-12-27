# iOS-App in den App Store bringen (unlisted)

Ziel: Andere installieren Pill Tracker ganz normal aus dem App Store, aber nur über einen direkten Link. Die App taucht nicht in der Suche auf. Einen Mac brauchst du nicht; signiert und hochgeladen wird über GitHub.

Was schon fertig ist:

- Die iOS-App ist für den Store vorbereitet (Privacy Manifest, Exportkonformität, Icon, Versionsnummern).
- Der GitHub-Workflow signiert und lädt hoch, sobald die Zugangsdaten hinterlegt sind (Job „iOS-App zu App Store Connect hochladen“).
- Texte, Prüfer-Hinweise und Antrag: [`texte.md`](texte.md)
- Screenshots in den geforderten Größen: [`screenshots/`](screenshots)
- Datenschutzerklärung und Support-Seite: [`datenschutz.html`](datenschutz.html)

---

## 1. Apple Developer Program

1. <https://developer.apple.com/programs/enroll/> öffnen und mit deiner Apple-ID anmelden. Die Zwei-Faktor-Authentifizierung muss aktiv sein.
2. Als **Einzelperson** registrieren. Im Store steht dann dein Name als Anbieter. Eine Organisation bräuchte eine D-U-N-S-Nummer und dauert länger.
3. Die Jahresgebühr bezahlen. Die Freischaltung dauert meist einige Stunden bis zwei Tage.

## 2. Bundle-ID registrieren

<https://developer.apple.com/account> → **Certificates, IDs & Profiles** → **Identifiers** → **+**

- **App IDs** → **App** → Continue
- Description: `Pill Tracker`
- Bundle ID: **Explicit**, `com.feierabendgespraeche.pilltracker`
- Unter Capabilities nichts zusätzlich anhaken → **Register**

## 3. App in App Store Connect anlegen

<https://appstoreconnect.apple.com> → **Apps** → **+** → **New App**

- Platform: iOS
- Name: siehe [`texte.md`](texte.md); bei „Name bereits vergeben“ einen der Ausweichnamen nehmen
- Primary Language: German
- Bundle ID: `com.feierabendgespraeche.pilltracker`
- SKU: `pilltracker-ios`
- User Access: Full Access

## 4. API-Schlüssel für GitHub erstellen

App Store Connect → **Users and Access** → **Integrations** → **App Store Connect API** → **Team Keys**

1. Beim ersten Mal **Request Access** bestätigen.
2. **Generate API Key** (bzw. **+**): Name `GitHub`, Access **Admin**. Admin ist nötig, damit GitHub die Signatur-Zertifikate selbst anlegen darf.
3. **Download** der `.p8`-Datei. Das geht **nur einmal**, also gut aufheben.
4. Notieren: **Key ID** (Spalte neben dem Schlüssel) und **Issuer ID** (oben über der Tabelle).

Team-ID: <https://developer.apple.com/account> → **Membership details** → **Team ID**.

## 5. Zugangsdaten bei GitHub hinterlegen

Repository → **Settings** → **Secrets and variables** → **Actions** → **New repository secret**, vier Stück:

| Name | Inhalt |
|---|---|
| `ASC_KEY_ID` | Key ID aus Schritt 4 |
| `ASC_ISSUER_ID` | Issuer ID aus Schritt 4 |
| `ASC_KEY_P8` | Den kompletten Inhalt der `.p8`-Datei (mit einem Texteditor öffnen, alles kopieren, inklusive `-----BEGIN PRIVATE KEY-----` und `-----END PRIVATE KEY-----`) |
| `APPLE_TEAM_ID` | Team ID |

## 6. Ersten Build hochladen

GitHub → **Actions** → **Build** → **Run workflow** → Branch `main` → **Run workflow**.

Nach etwa 15–20 Minuten ist der Job „iOS-App zu App Store Connect hochladen“ grün. Ein paar Minuten später erscheint der Build in App Store Connect unter **TestFlight**.

Ab jetzt passiert das automatisch bei jeder neuen Version (siehe „Updates“ unten).

> Optional, schon jetzt: Unter **TestFlight** → **External Testing** kannst du eine Gruppe anlegen und einen öffentlichen Link erzeugen. Nach Apples kurzer Beta-Prüfung können andere die App über die TestFlight-App installieren, während die Store-Prüfung noch läuft.

## 7. Store-Seite ausfüllen

In App Store Connect bei der App, alles aus [`texte.md`](texte.md):

1. **App Information**: Untertitel, Kategorien, Inhaltsrechte, Altersfreigabe.
2. **App Privacy**: Datenschutz-URL, dann „Get Started“ → **Nein, wir erfassen keine Daten**.
3. **Pricing and Availability**: Preis **Kostenlos**, Länder nach Wunsch.
4. **Version 1.2** (bzw. „iOS App“):
   - Screenshots: Bei **6.9"** die fünf Dateien `iphone-6.9-*.jpg` hineinziehen, bei **6.3"** (falls angezeigt) die `iphone-6.3-*.jpg`.
   - Werbetext, Beschreibung, Schlüsselwörter, Support-URL, Copyright.
   - **Build**: den hochgeladenen Build auswählen.
   - **App Review Information**: Kontakt, „Sign-in required“ aus, Notes aus `texte.md`.
   - **Version Release**: **„Manually release this version“** wählen. Wichtig: So geht die App nach der Prüfung nicht öffentlich online, bevor „unlisted“ genehmigt ist.

### Datenschutz-Seite veröffentlichen

Die Support- und Datenschutz-URL muss öffentlich erreichbar sein. In `datenschutz.html` zuerst die Platzhalter in eckigen Klammern ersetzen (Name, E-Mail, ggf. Anschrift). Dann eine der Möglichkeiten:

- **Claude bitten**, die Seite als Artifact zu veröffentlichen. Den Link kannst du dann für „alle mit Link“ freigeben.
- Ein **öffentliches** GitHub-Repository nur für diese Seite anlegen und GitHub Pages einschalten. Bei privaten Repositorys gibt es Pages nur mit einem kostenpflichtigen GitHub-Plan.

## 8. EU-Händlerstatus (Digital Services Act)

App Store Connect → **Business** → **Compliance** → **Digital Services Act**.

Apple veröffentlicht die Kontaktdaten von „Händlern“ (Trader) auf der Store-Seite. Wer mit seinen Apps kein Geld verdient (kostenlos, keine In-App-Käufe, keine Werbung), wählt üblicherweise **„This is not a trader account“**. Dann wird keine Adresse angezeigt. Ohne diese Angabe ist die App in der EU nicht verfügbar. Im Zweifel ist das eine rechtliche Frage, die du selbst beantworten musst.

## 9. Einreichen und „unlisted“ beantragen

1. **Add for Review** → **Submit**.
2. Direkt danach den Antrag stellen: <https://developer.apple.com/support/unlisted-app-distribution/> (Texte in `texte.md`).
3. Nach der Freigabe stellt Apple die App auf „Unlisted“ um und schickt dir den Link. Erst dann in App Store Connect **Release this version** klicken.
4. Den Link teilen. Andere öffnen ihn am iPhone und tippen auf **Laden**.

Wird die App abgelehnt: Den Ablehnungstext an Claude schicken. Für Apps, die eine Weboberfläche anzeigen, fragt Apple manchmal nach, ob genug „echte“ App-Funktionen dabei sind. Die Prüfer-Hinweise erklären das bereits.

## Updates

1. Versionsnummern erhöhen:
   - `ios/project.yml`: `MARKETING_VERSION` (z. B. `1.3`) und `CURRENT_PROJECT_VERSION`
   - `android/app/build.gradle.kts`: `versionName` (z. B. `1.3`) und `versionCode`
2. Auf `main` pushen. GitHub erstellt das Release und lädt die iOS-Version automatisch zu App Store Connect hoch.
3. In App Store Connect eine neue Version `1.3` anlegen, den Build auswählen, „Neuerungen“ eintragen, einreichen.

Wer die App installiert hat, bekommt das Update wie jedes andere über den App Store. Die gespeicherten Einnahmen bleiben erhalten, solange die Bundle-ID gleich bleibt.

## Wechsel von der Sideloadly-Version

Wenn du die App bisher über Sideloadly installiert hast:

1. In der alten App unter ⚙ → **Sicherung exportieren**.
2. Die App aus dem App Store installieren.
3. Dort unter ⚙ → **Sicherung laden**.
4. Danach die alte Version löschen, falls beide nebeneinander installiert sind.

## Screenshots neu erzeugen

Ändert sich die Oberfläche, eine Commit-Nachricht mit `[screenshots]` pushen. Der iOS-Job erzeugt dann neue Screenshots in beiden Größen.
