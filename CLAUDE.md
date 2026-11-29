# Eieruhr

Android-App (Kotlin, Jetpack Compose, Material 3), ein Modul `app`.
Überblick, Formel und Paketaufbau: @README.md

## Befehle (Windows)

Weder `adb` noch Java liegen im PATH, `gradlew.bat` allein bricht deshalb ab.
Das Hilfsskript des Skills `android` findet beides selbst:

- Bauen und installieren: `python .claude/skills/android/scripts/dev.py gradle installDebug`
- Unit-Tests: `python .claude/skills/android/scripts/dev.py gradle testDebugUnitTest`
- Starten: `python .claude/skills/android/scripts/dev.py launch`
- Bedienen und Screenshots: siehe Skill `android`.
- Es gibt nur JVM-Tests (JUnit 4) unter `app/src/test`, keine instrumentierten Tests.

## Rahmen

- minSdk 33, targetSdk 36, compileSdk 36.1; Gradle läuft mit JDK 21.
- Abhängigkeiten nur über `gradle/libs.versions.toml`.
- Kein Internetzugriff: keine INTERNET-Berechtigung, keine Netzwerk-Bibliotheken.
- Die App ist auf Hochformat festgelegt.

## Konventionen

- README ist deutsch; Code, Bezeichner und Commit-Messages englisch
  (Imperativ, eine Zeile).
- Die Oberfläche ist zweisprachig: Englisch in `res/values` (Rückfall für alle
  anderen Sprachen), Deutsch in `res/values-de`. Jeder Text gehört in beide.
- Keine Texte im Kotlin-Code: UI-Texte stehen in `strings.xml`, die Anleitung
  in `help.xml`. Zahlen mit `Locale.getDefault()` formatieren.
- Neue Sprache: Ordner `res/values-xx` anlegen und in
  `res/xml/locales_config.xml` eintragen.
- Feste warme Farbpalette in `ui/Theme.kt`, kein Dynamic Color. Widget und
  Icons nehmen ihre Farben aus `res/values/colors.xml` und `values-night`.
- Rechenlogik (`domain/EggCalculator`, `boil/BoilDetector`) bleibt frei von
  Android-Klassen und bekommt Unit-Tests.

## Mitziehen bei Änderungen

- Neue Funktion: Funktionsliste in der README und Anleitung in `help.xml`
  (beide Sprachen).
- Neue Berechtigung: Tabelle „Berechtigungen" in der README.
- Sichtbare UI-Änderung: Screenshots in `docs/screenshots/` neu aufnehmen
  (Statusleiste abgeschnitten; Motive: `einstellen`, `mehrere-garstufen`, `timer`).
- Neues App-Icon: `docs/icon.png` aktualisieren und Store-Icon und
  Feature-Grafik für den Play Store neu erzeugen: `python docs/store/icon.py`
  und `python docs/store/feature_graphic.py`.
