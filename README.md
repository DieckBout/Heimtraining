# Heimtraining

Trainingsplaner für zu Hause: 88 Übungen mit einfachen Anleitungen und Symbolen für die nötige Ausrüstung,
eigene Pläne im Zirkel A-B-C, Pausen- und Haltetimer (in der Pause lässt sich schon die Anleitung der nächsten
Übung lesen), Bewertung der Belastung nach dem Training, Muskel-Heatmap mit 8 Stufen, ein Trainingstagebuch
(auch für Ausdauer und Training außerhalb der App) und ein Gewichtsverlauf ohne Kalorienzählen.

Heimtraining gibt es als **Android-App mit Widget** und als Web-App für den Browser. Beide laufen ganz ohne Internet.

## Android-App mit Widget

**Herunterladen:** https://github.com/DieckBout/Heimtraining/releases/latest/download/Heimtraining.apk

### Installieren

1. Den Link oben auf dem Handy öffnen. Chrome lädt die Datei `Heimtraining.apk` herunter.
2. Auf die fertige Datei tippen (oder in der App **Dateien** unter **Downloads**).
3. Fragt Android nach der Erlaubnis, Apps aus dieser Quelle zu installieren: **Einstellungen** antippen,
   den Schalter für diese Quelle (meist **Aus dieser Quelle zulassen**) einschalten, zurück, **Installieren**.
4. Falls Google Play Protect warnt, dass die App unbekannt ist: die Details aufklappen und **Trotzdem installieren** wählen.
   Heimtraining braucht keine Berechtigungen außer Vibration und dem Start nach dem Einschalten (fürs Widget).

### Widget hinzufügen

Startbildschirm lange gedrückt halten → **Widgets** → **Heimtraining** → **Training und Gewicht** auf den
Startbildschirm ziehen. Es lässt sich an den Ecken größer und kleiner ziehen.

Das Widget zeigt die Muskelbelastung, die Trainings der letzten zwei Wochen, dieser und nächster Woche und die
Gewichtskurve der letzten 30 Tage. Unten trägst du dein Gewicht ein: mit **−** und **+** in Schritten von 0,05 kg
vom letzten Wert aus, dann **✓**. Das erste Gewicht trägst du in der App ein.

Das Widget aktualisiert sich von selbst: nach jeder Änderung in der App, nach einem Eintrag im Widget, kurz nach
Mitternacht (spätestens, wenn du das Handy morgens einschaltest) und nach dem Neustart des Handys.

### Updates

Eine neue Version installierst du genauso wie die erste: Link öffnen, Datei öffnen, **Aktualisieren**. Deine
Daten bleiben dabei erhalten.

## Web-App im Browser

**App öffnen:** https://dieckbout.github.io/Heimtraining/

Im Chrome-Menü ⋮ auf **App installieren** tippen. Die Web-App hat kein Widget.

## Deine Daten

- Pläne, Verlauf und Gewicht liegen nur auf deinem Gerät. Es gibt keinen Server, keine Anmeldung und keine Anfragen an andere Dienste.
- Unter **Verlauf → Daten und App** speicherst du eine Sicherung als Datei oder lädst eine Sicherung wieder. Das ist auch der Weg zu einem neuen Handy – und von der Web-App (oder der Fassung in Claude) zur Android-App.
- Wer die App deinstalliert oder ihre Daten löscht, löscht damit auch Pläne, Verlauf und Gewicht. Vorher eine Sicherung speichern.

## Aufbau

| Ordner | Inhalt |
| --- | --- |
| `src/index.html` | Quelltext der App, lesbar. Änderungen hier machen. |
| `src/build.mjs` | Baut daraus `docs/` (GitHub Pages) und die Dateien der Android-App in `android/app/src/main/assets/`. |
| `docs/` | Die fertige Web-App, so wie GitHub Pages sie ausliefert (verkleinert). |
| `android/` | Android-App: lädt die Web-App aus ihren Assets und bringt das Widget mit (Java, ohne weitere Bibliotheken). |
| `.github/workflows/android.yml` | Baut die Android-App auf GitHub, testet sie im Emulator und stellt die APK als Download bereit. |
| `src/tools/` | Erzeugt die gekürzten Schriftdateien und die App-Symbole (nur nötig, wenn sich diese ändern). |

Bauen der Web-App (danach die Änderungen hochladen; GitHub baut die Android-App selbst):

```sh
cd src
npm install
npm run build
```

`npm run fonts` braucht zusätzlich Python mit `fonttools` und `brotli`, `npm run icons` Python mit `playwright` und Chrome.

### Signierschlüssel

Android installiert ein Update nur, wenn es mit demselben Schlüssel signiert ist wie die installierte App.
Damit GitHub jede Version gleich signieren kann, liegt der Schlüssel offen in `android/signing/`. Wer ihn
kennt, könnte eine App bauen, die sich als Update von Heimtraining ausgibt. Installiere Heimtraining deshalb
nur über den Link oben.

## Schrift

Barlow und Barlow Condensed von Jeremy Tribby, unter der SIL Open Font License 1.1 (`docs/fonts/OFL.txt`).
Für die App auf die benötigten Zeichen gekürzt.
