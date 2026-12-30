# App-Store-Texte zum Einfügen

Alles hier kommt in App Store Connect unter **Apps → Pill Tracker**. Primäre Sprache: **Deutsch**.

## App-Informationen

| Feld | Inhalt |
|---|---|
| Name (max. 30 Zeichen) | `Pill Tracker – Einnahmen` |
| Ausweichnamen, falls vergeben | `Pill Tracker: Tabletten-Log`, `Pill Tracker Erinnerung` |
| Untertitel (max. 30) | `Medikamente & Erinnerungen` |
| Bundle-ID | `com.feierabendgespraeche.pilltracker` |
| SKU (frei wählbar) | `pilltracker-ios` |
| Primäre Kategorie | Medizin |
| Sekundäre Kategorie | Gesundheit und Fitness |
| Preis | Kostenlos |
| Inhaltsrechte | Enthält keine Inhalte Dritter |
| Copyright | `2026 Feierabend Gespräche` |

Der Name im App Store muss eindeutig sein. Auf dem Home-Bildschirm steht unabhängig davon immer „Pill Tracker“.

## Werbetext (max. 170 Zeichen, optional)

```
Behalte im Blick, was du wann genommen hast. Erinnerungen mit „Genommen“ direkt in der Mitteilung. Ohne Konto, ohne Werbung, alle Daten bleiben auf deinem iPhone.
```

## Beschreibung (max. 4000 Zeichen)

```
Pill Tracker erinnert dich an deine Medikamente und Nahrungsergänzungsmittel und hält fest, wann du was eingenommen hast.

ERINNERUNGEN, DIE MITDENKEN
• Beliebig viele Mittel mit eigenen Uhrzeiten
• Täglich, an bestimmten Wochentagen, alle paar Tage oder bei Bedarf
• Direkt in der Mitteilung: „Genommen“, „Später“ oder „Überspringen“
• Reagierst du nicht, erinnert dich die App erneut – Abstand und Anzahl stellst du selbst ein

ALLES AUF EINEN BLICK
• Die Tagesansicht zeigt, was schon erledigt ist und was als Nächstes kommt
• Vergessene Einträge lassen sich mit Uhrzeit nachtragen
• Dosis und Hinweise wie „zum Essen“ oder „nüchtern“ für jedes Mittel
• Symbol und Farbe passend zur Tablette, Kapsel, Spritze oder zum Spray

VERLAUF UND STATISTIK
• Jede Einnahme mit Uhrzeit und Abweichung von der geplanten Zeit
• Einnahmetreue in Prozent und Auswertung pro Mittel
• Monatskalender über die gesamte Geschichte: Tag antippen und sehen, was genommen wurde und was nicht
• Export als CSV-Datei, z. B. für den Arzttermin

IN DEINER SPRACHE
• 25 Sprachen, frei wählbar in den Einstellungen

DEINE DATEN BLEIBEN BEI DIR
• Kein Konto, keine Werbung, keine Analyse
• Alle Daten liegen nur auf deinem iPhone
• Sicherung verschlüsselt (AES-256, mit eigenem Passwort) exportieren und auf einem neuen Gerät wieder laden
• App-Sperre mit Passwort, Face ID oder Touch ID

Hinweis: Pill Tracker ist eine Gedächtnisstütze und ersetzt keine ärztliche oder pharmazeutische Beratung.
```

## Schlüsselwörter (max. 100 Zeichen, mit Komma, ohne Leerzeichen)

```
Medikamente,Tabletten,Erinnerung,Einnahme,Vitamine,Nahrungsergänzung,Pillen,Tagebuch,Dosis,Wecker
```

## URLs

| Feld | Inhalt |
|---|---|
| Support-URL | `https://feierabendgespraeche.github.io/pilltracker/help.html` |
| Datenschutzrichtlinie-URL | `https://feierabendgespraeche.github.io/pilltracker/privacy.html` |
| Marketing-URL | `https://feierabendgespraeche.github.io/pilltracker/` |
| Lizenzvertrag (EULA) | Standard-EULA von Apple lassen; die Nutzungsbedingungen ergänzen ihn: `https://feierabendgespraeche.github.io/pilltracker/terms.html` |

## App-Datenschutz („Datenschutzetiketten“)

Frage „Erfassen Sie oder Ihre Drittanbieter Daten von dieser App?“ → **Nein, wir erfassen keine Daten von dieser App.**
Ergebnis im Store: „Keine Daten erfasst“.

## Altersfreigabe

Alle Fragen mit **Nein** bzw. **Keine** beantworten. Bei der Frage nach medizinischen oder Behandlungsinformationen ebenfalls **Keine**: Die App gibt keine medizinischen Informationen oder Empfehlungen, sie protokolliert nur, was der Nutzer selbst einträgt.

## Exportkonformität

Ist bereits in der App hinterlegt (`ITSAppUsesNonExemptEncryption = NO`). App Store Connect fragt deshalb nicht nach.

## Hinweise für die Prüfer (App Review Information → Notes)

Auf Englisch, weil die Prüfer international arbeiten. Kein Demo-Konto nötig: Häkchen bei „Sign-in required“ entfernen.

Für eine öffentliche Veröffentlichung statt „unlisted“ den ersten Absatz ersetzen durch: `Pill Tracker is a free personal medication and supplement reminder.`

```
Pill Tracker is a personal medication and supplement reminder. It is intended for UNLISTED distribution: we will share it via direct link with a small group of family and friends, and have submitted the unlisted app distribution request.

No account or sign-in is needed. The app works fully offline; all data is stored locally in the app's Application Support folder. Nothing is sent to any server.

Native iOS features used:
- Local notifications (UNUserNotificationCenter) with the actions "Genommen" (taken), "Später" (snooze) and "Überspringen" (skip), handled in the background, plus repeat reminders if the user does not respond
- Background app refresh (BGTaskScheduler) to keep planning reminders ahead within the 64-notification limit
- Share sheet for exporting the history as CSV and a password-encrypted backup (AES-256-GCM via CryptoKit), document picker for restoring a backup
- Optional app lock with an app password and Face ID / Touch ID (LocalAuthentication)

The app is available in 25 languages (Settings > Sprache/Language). On first launch it shows a short notice that it is a memory aid, not a medical device, which must be accepted.

How to test:
1. Accept the notice and allow notifications on first launch.
2. Tab "Mittel" > "Hinzufügen": enter a name, choose "Täglich" and set a time 2 minutes ahead, tap "Speichern".
3. Lock the device. When the reminder arrives, long-press it and tap "Genommen".
4. Open the app: the dose is marked as taken on "Heute" and listed under "Verlauf".
Settings (gear icon) has "Test-Erinnerung in 10 Sekunden" for a quick check.

The app does not give medical advice; it only records what the user enters.
```

## Antrag „Unlisted App Distribution“

Erst stellen, **nachdem** die Version zur Prüfung eingereicht wurde: <https://developer.apple.com/support/unlisted-app-distribution/> → Link zum Anfrageformular („submit a request“).

| Feld | Inhalt |
|---|---|
| App name | Pill Tracker – Einnahmen |
| Apple ID der App | aus App Store Connect → App-Informationen → „Apple-ID“ |
| Description / Why unlisted | `A personal medication and supplement reminder that I share with family and friends. It is not intended for the general public, so it should only be available via a direct link.` |
| Intended audience | `Family and friends of the developer (private use).` |
