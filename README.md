# Heimtraining

Trainingsplaner für zu Hause: 88 Übungen mit einfachen Anleitungen, eigene Pläne im Zirkel A-B-C,
Pausen- und Haltetimer, Bewertung der Belastung nach dem Training, Muskel-Heatmap mit 8 Stufen und ein
Trainingstagebuch, auch für Ausdauer und Training außerhalb der App.

**App öffnen:** https://dieckbout.github.io/Heimtraining/

## Auf dem Android-Handy installieren

1. Den Link oben in Chrome öffnen.
2. Im Menü ⋮ auf **App installieren** tippen (bei manchen Geräten: **Zum Startbildschirm hinzufügen**).
3. Heimtraining startet danach wie eine normale App, mit eigenem Symbol und ohne Browserleiste, und läuft auch ohne Internet.

Langes Drücken auf das App-Symbol zeigt die Abkürzung **Training erfassen**.

## Deine Daten

- Pläne und Verlauf liegen nur auf deinem Gerät, im Speicher der installierten App. Es gibt keinen Server, keine Anmeldung und keine Anfragen an andere Dienste.
- Unter **Verlauf → Daten und App** speicherst du eine Sicherung als Datei, teilst sie (z. B. nach Google Drive) oder lädst eine Sicherung wieder. Das ist auch der Weg zu einem neuen Handy.
- Wer die App deinstalliert oder die Website-Daten von Chrome löscht, löscht damit auch Pläne und Verlauf. Vorher eine Sicherung speichern.

## Updates

Neue Versionen lädt die App beim Start im Hintergrund. Sie gelten ab dem nächsten Start.

## Aufbau

| Ordner | Inhalt |
| --- | --- |
| `docs/` | Die fertige App, so wie GitHub Pages sie ausliefert (verkleinert). |
| `src/index.html` | Quelltext der App, lesbar. Änderungen hier machen. |
| `src/build.mjs` | Baut `docs/` aus `src/`: verkleinert HTML, CSS und JavaScript, erzeugt den Service Worker. |
| `src/tools/` | Erzeugt die gekürzten Schriftdateien und die App-Symbole (nur nötig, wenn sich diese ändern). |

Bauen:

```sh
cd src
npm install
npm run build
```

`npm run fonts` braucht zusätzlich Python mit `fonttools` und `brotli`, `npm run icons` Python mit `playwright` und Chrome.

## Schrift

Barlow und Barlow Condensed von Jeremy Tribby, unter der SIL Open Font License 1.1 (`docs/fonts/OFL.txt`).
Für die App auf die benötigten Zeichen gekürzt.
