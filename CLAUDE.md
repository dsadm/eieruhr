# Eieruhr

Android-App (Kotlin, Jetpack Compose, Material 3), ein Modul `app`.
`README.md` beschreibt Funktionen, Formel, Berechtigungen und Paketaufbau:
lesen, bevor du eine Funktion, die Rechnung oder eine Berechtigung änderst.

## Bauen, Testen, Gerät

Gradle und adb laufen über den Skill `android`: auf diesem Rechner fehlen
`adb` und Java im PATH, `gradlew.bat` direkt bricht ab.
Tests sind reine JVM-Tests (JUnit 4) unter `app/src/test`.

## Rahmen

- Abhängigkeiten kommen über `gradle/libs.versions.toml`.
- Die App läuft offline: keine INTERNET-Berechtigung, keine Netzwerk-Bibliotheken.
- Die App ist auf Hochformat festgelegt.

## Konventionen

- README ist deutsch; Code, Bezeichner und Commit-Messages englisch
  (Imperativ, eine Zeile).
- Die Oberfläche ist zweisprachig: Englisch in `res/values` (Rückfall für alle
  anderen Sprachen), Deutsch in `res/values-de`. Jeder Text gehört in beide.
- UI-Texte stehen in `strings.xml`, die Anleitung in `help.xml`; der
  Kotlin-Code holt sie über Ressourcen. Zahlen mit `Locale.getDefault()` formatieren.
- Neue Sprache: Ordner `res/values-xx` anlegen und in
  `res/xml/locales_config.xml` eintragen.
- Feste warme Farbpalette in `ui/Theme.kt`, kein Dynamic Color. Widget und
  Icons nehmen ihre Farben aus `res/values/colors.xml` und `values-night`.
- Rechenlogik (`domain/EggCalculator`, `boil/BoilDetector`,
  `timer/TimerMachine`) bleibt frei von Android-Klassen und bekommt Unit-Tests.

## Mitziehen bei Änderungen

- Neue Funktion: Funktionsliste in der README, Anleitung in `help.xml` und
  Store-Beschreibung `docs/store/*/full_description.txt` (beide Sprachen).
- Neue Berechtigung: Tabelle „Berechtigungen" in der README.
- Sichtbare UI-Änderung: README- und Store-Screenshots neu aufnehmen (Skill
  `android`, Abschnitt „Screenshots").
- Neues App-Icon: `docs/icon.png` aktualisieren und Store-Icon und
  Feature-Grafik neu erzeugen: `python docs/store/icon.py` und
  `python docs/store/feature_graphic.py`.
