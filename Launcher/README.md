# DC Launcher

Eigener Android-Startbildschirm für Galaxy S26 Ultra und Galaxy Tab S10 FE+ – im Stil von Smart Launcher,
mit Glas-Optik im Apple-Stil, Gestensteuerung (Finger und S Pen) und frei positionierbarem Raster.

## Funktionen (Version 1.0)

- **Startbildschirm**: Uhr mit Datum, Wetter (Open-Meteo) und nächstem Termin. Auf dem Tablet im Querformat als
  Kalender-Karte mit mittiger Uhr. Icons im Raster, frei und fein positionierbar (Raster 2–32 dp, Einrasten an/aus,
  Pfeile für Feinschritte bis 1 dp). Dock und Such-Knopf.
- **Gesten** (Finger und S Pen): Wischen in alle Richtungen, Doppeltippen, lange drücken, zwei Finger hoch/runter,
  zusammen-/auseinanderziehen – alle frei belegbar. Dazu Wisch-Aktion pro Icon (nach oben wischen öffnet z. B. eine
  andere App) und **selbst gezeichnete Gesten** (z. B. „W“ → App).
- **Suche** (nach unten wischen): erscheint mittig. Mit dem S Pen wird das Feld zur dicken Schreibfläche
  (Handschrift-Erkennung, offline nach einmaligem Download). Schreiben geht nur im Feld. Fingertipp öffnet die Tastatur.
- **App-Raster** (nach oben wischen): leicht weichgezeichneter Hintergrund, automatische Kategorien mit einer Leiste
  nur aus Symbolen (Handy unten, Tablet links), Schnellsuche, Kategorie pro App änderbar.
- **Versteckte Apps** mit Fingerabdruck-/PIN-Schutz.
- **Design**: Glas · Einfarbig (minimalistische weiße Icons), Glas · Farbig oder Original. Icon-Packs werden
  unterstützt (ADW/Nova-Format, z. B. Icon Pack Studio).
- **Hintergründe**: alle Bilder aus diesem Repository sind eingebaut, eigenes Foto wählbar.
- **Sicherung**: Einstellungen inkl. Layout und Gesten exportieren und auf dem anderen Gerät importieren.

## Installation

1. `DC-Launcher-1.0.apk` auf das Gerät laden und öffnen (einmalig „Unbekannte Apps installieren“ erlauben).
2. DC Launcher öffnen → Home-Taste → „DC Launcher“ als Startbildschirm wählen
   (oder: Einstellungen → Apps → Standard-Apps auswählen → Startbildschirm).
3. Für „Bildschirm sperren“ per Doppeltippen und „Letzte Apps“: Einstellungen → Bedienungshilfen →
   Installierte Apps → „DC Launcher – Gesten“ aktivieren.

## Bauen

```bash
cd Launcher
./gradlew :app:assembleRelease          # APK: app/build/outputs/apk/release/app-release.apk
./gradlew :app:testDebugUnitTest        # rendert Screenshots nach Launcher/screenshots/
```

Benötigt JDK 17+ und das Android SDK (Plattform 36). Die APK ist mit einem festen Sideload-Schlüssel
(`app/dclauncher.keystore`) signiert, damit neue Versionen als Update installiert werden können.
