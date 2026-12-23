---
name: android
description: Gradle und adb für die Eieruhr. Verwenden zum Bauen und Installieren, für Unit-Tests, um eine Änderung in der echten App auf dem Handy zu prüfen, um README- oder Store-Screenshots aufzunehmen und um in Google Play oder auf GitHub zu veröffentlichen.
---

# Eieruhr auf dem Gerät

Alles läuft über ein Hilfsskript, das nur die Python-Standardbibliothek braucht.
Aufruf aus dem Projektordner:

```
python .claude/skills/android/scripts/dev.py <befehl>
```

| Befehl | Wirkung |
|---|---|
| `env` | zeigt gefundenes SDK, adb, JDK und die angeschlossenen Geräte |
| `gradle <args>` | Gradle-Wrapper, z. B. `gradle installDebug` oder `gradle testDebugUnitTest` |
| `adb <args>` | adb durchgereicht |
| `launch` | App öffnen |
| `launch soft\|medium\|hard` | App öffnen und diesen Timer sofort starten (wie der App-Shortcut) |
| `texts` | listet, was auf dem Bildschirm steht: Position, Auswahl `[x]`/`[ ]`, Text |
| `tap "<Text>"` | tippt das Element mit diesem Text oder dieser Beschreibung an |
| `shot <datei.png>` | Screenshot ohne Statusleiste |
| `shot <datei.png> --full` | Screenshot des ganzen Bildschirms |

**Warum das Skript und nicht `gradlew`/`adb` direkt:** Auf diesem Rechner liegen
weder `adb` noch Java im PATH. `gradlew.bat` bricht ohne `JAVA_HOME` sofort ab,
und der `jbr`-Ordner von Android Studio ist hier nur ein unvollständiger Stumpf.
Das Skript nimmt adb aus `sdk.dir` in `local.properties` und sucht ein
vollständiges JDK (zuerst die von Gradle selbst geladenen unter `~/.gradle/jdks`).
Wenn etwas nicht gefunden wird, zeigt `env`, was fehlt.

## Üblicher Ablauf

1. `env` – hängt ein Gerät dran? Steht dort `unauthorized`, muss am Handy das
   USB-Debugging bestätigt werden; ohne Gerät gibt es nichts zu installieren.
   Bei mehreren Geräten die Umgebungsvariable `ANDROID_SERIAL` setzen.
2. `gradle installDebug` – baut und installiert. Die App-Daten bleiben erhalten.
3. `launch`
4. `texts` und bei Bedarf `shot` in den Scratchpad-Ordner, dann das Bild mit Read
   ansehen. `texts` ist billiger und reicht, um zu wissen, auf welchem Bildschirm
   die App steht und was ausgewählt ist; für Aussehen, Farben und Abstände
   braucht es das Bild.

Nur Rechenlogik geändert (`domain`, `boil/BoilDetector`, `timer/TimerMachine`)? Dann genügt
`gradle testDebugUnitTest`, das Gerät wird nicht gebraucht.

Absturz nach dem Start: `adb logcat -d -t 300 AndroidRuntime:E *:S` zeigt den
Stacktrace.

## Die App bedienen

`tap` sucht erst den exakten Text, dann einen Teiltreffer, und nennt bei einem
Fehlgriff alles, was gerade sichtbar ist. Die Beschriftungen folgen der
Gerätesprache: auf einem deutschen Gerät gelten die Texte aus
`res/values-de/strings.xml`, sonst die englischen aus `res/values/strings.xml`.
Also nicht raten, sondern vorher `texts` aufrufen.

Bildschirme und wie man hinkommt (deutsche Beschriftung):

- **Einstellen** – Startbildschirm. Garstufe (mehrere möglich), Größe,
  Starttemperatur; unten `Start`. Anleitung, Profil speichern und Siede-Erkennung
  stecken im Menü oben rechts (`tap "Menü"`).
- **Anleitung** – `tap "Menü"`, dann `tap "Anleitung"`; zurück mit `tap "Schließen"`.
- **Laufender Timer** – `tap "Start"`. Beenden: `tap "Abbrechen"`, dann im
  Dialog `tap "Timer abbrechen"`.
- **Schnellstart** – `launch soft|medium|hard` startet den Timer dieser
  Garstufe sofort, mit der gespeicherten Größe und Starttemperatur. Die Auswahl
  auf dem Einstellbildschirm bleibt dabei unverändert. Läuft schon ein Timer,
  wird der zweite Start ignoriert.
- **Fertig / Rückfrage** – erscheint erst, wenn der Timer abläuft; mit einem
  echten Ei dauert das Minuten. Nicht ohne Grund abwarten.

Der laufende Timer animiert ständig. Schlägt `texts` oder `tap` dort fehl,
`shot` aufnehmen und mit `adb shell input tap X Y` nach Position tippen.

Nicht per Skript erreichbar sind die Schnelleinstellungs-Kachel, das Widget und
die Siede-Erkennung (braucht echtes Kochgeräusch). Wenn eine Änderung nur dort
sichtbar ist, das offen sagen und den Nutzer bitten, es am Gerät zu prüfen.

### Rücksicht auf das Gerät

Das Testgerät ist das private Handy des Nutzers, die App darauf wird wirklich
zum Eierkochen benutzt.

- Vor dem ersten Tippen mit `texts` nachsehen, was gerade los ist. Läuft ein
  Timer oder ändert sich der Bildschirm zwischen zwei Aufrufen von selbst, wird
  das Handy gerade benutzt: dann nichts antippen und nachfragen.
- Die Auswahl auf dem Einstellbildschirm wird gespeichert. Vorher mit `texts`
  merken (`[x]`), nachher wiederherstellen.
- Keinen Timer laufen lassen: Er klingelt sonst Minuten später laut. Nach dem
  Screenshot abbrechen und mit `texts` prüfen, dass der Einstellbildschirm
  wieder da ist.
- Nicht deinstallieren und kein `pm clear` ohne ausdrückliche Bitte: Das löscht
  Profile und die gelernten Korrekturen.
- Der Bildschirm muss an und entsperrt sein; entsperren kann nur der Nutzer.

## Screenshots

### README

Drei Bilder in `docs/screenshots/`, alle auf einem deutsch eingestellten Gerät,
im hellen Design und ohne Statusleiste (`shot` schneidet sie ab; die
Gestenleiste unten bleibt). Vorher mit `gradle installDebug` den aktuellen
Stand installieren.

| Datei | Zustand |
|---|---|
| `einstellen.png` | Einstellbildschirm: nur Wachsweich, M, Kühlschrank |
| `mehrere-garstufen.png` | wie oben, aber Weich, Wachsweich und Hart gewählt |
| `timer.png` | aus diesem Zustand `Start` tippen und etwa 75 Sekunden später aufnehmen: Der rote Sektor der Sonnenuhr ist dann deutlich zu sehen (nach wenigen Sekunden nur ein Strich) und der Hinweis „… herausnehmen in …“ steht noch da; danach abbrechen |

Die Garstufen sind Umschalter: Ein Tipp auf eine gewählte Stufe wählt sie
wieder ab. Deshalb nach jedem Tipp mit `texts` kontrollieren statt blind zu
tippen.

Jedes Bild nach der Aufnahme mit Read ansehen: kein Dialog, keine Systemleiste,
kein halb fertiger Übergang. Die README zeigt die drei Bilder nebeneinander,
sie müssen also gleich groß sein. Die Höhe der Statusleiste hängt von Gerät und
Android-Version ab; weicht die Größe eines neuen Bildes von den vorhandenen ab,
alle drei neu aufnehmen. Ändert sich ein Motiv, auch den Alt-Text in der README
anpassen (dort steht z. B. die angezeigte Kochzeit).

### Play Store

`docs/store/<locale>/screenshot-1..4.png` entstehen aus rohen `shot`-Bildern
mit `python docs/store/screenshots.py <ordner>`; Benennung und Reihenfolge der
vier Motive stehen oben im Skript. Die Motive 1 bis 3 sind die README-Motive,
dazu kommt die Anleitung. Für die englischen Bilder muss die App Englisch
sprechen: die Sprache nur nach Rückfrage umstellen und danach zurücksetzen.

## Veröffentlichen

| Console | API/Gradle | Wer | Prüfung durch Google |
|---|---|---|---|
| Interner Test | `internal` | bis 100 eigene Tester | keine, nach Minuten da |
| Geschlossener Test („Alpha“) | `alpha` | eingeladene Tester | ja, Stunden bis Tage |
| Offener Test | `beta` | jeder per „Tester werden“ | ja |
| Produktion | `production` | alle | ja |

Ablauf: neue Version in `internal`, dort auf dem Handy prüfen, dann dieselbe
versionCode nach `alpha` übertragen (nicht neu hochladen), später `production`.
versionCode steigt bei jedem Upload; versionName ist frei (0.x bis zum Start in
die Produktion).

Bei privaten Entwicklerkonten ab November 2023 schaltet Google die Produktion
erst frei, wenn mindestens 12 Tester 14 Tage am Stück im geschlossenen Test
angemeldet waren (Opt-in-Link angenommen); dann im Dashboard den Zugang
beantragen. Neue Versionen setzen die Frist nicht zurück. Was das Dashboard
anzeigt, gilt vor dieser Beschreibung.

Die Hürde gilt für jede App einzeln. Tester-Listen (E-Mail-Listen oder eine
Google-Gruppe) gehören zum Konto und lassen sich in jeder App auswählen; den
Opt-in-Link muss aber jeder Tester für jede App annehmen, erst ab dann laufen
dort seine 14 Tage. Bei mehreren Apps die Links gleichzeitig verschicken. Google
fragt im Antrag nach echtem Testen und Feedback; Tester, die die App nie
öffnen, reichen womöglich nicht.

Zugang zu Google Play: `play-service-account.json` im Projektordner (von Git
ignoriert) oder die Umgebungsvariable `ANDROID_PUBLISHER_CREDENTIALS` mit dem
JSON selbst. Die Datei nur weiterreichen, nie lesen oder ausgeben.

- `gradle publishReleaseBundle` lädt das Bundle als Entwurf in den internen Test
  und nimmt die Release-Notes aus `app/src/main/play/release-notes`.
- `gradle promoteReleaseArtifact --from-track internal --promote-track alpha`
  schiebt es als Entwurf in den geschlossenen Test.
- `gradle publishReleaseListing` lädt Texte und Bilder aus `docs/store` hoch;
  das geht nach Googles Prüfung live, ist also kein Entwurf.

Freigeben (ausrollen) tut der Mensch in der Play Console. Nur wenn er es
ausdrücklich verlangt, geht es per API mit `--release-status completed`.

**Ein Release kommt nur auf einem Weg in einen Track.** Vor dem Hochladen oder
Weiterschieben nachsehen, was im Ziel-Track liegt. Steht dieselbe versionCode
dort schon (ausgerollt, oder schon als Entwurf), nichts tun. Sonst landet neben
dem ausgerollten Release ein Entwurf derselben Version. Den kann die Console
nicht einführen und meldet beim Track einen Fehler. Das ist bei 0.3 passiert:
`promoteReleaseArtifact` hatte einen Entwurf in alpha angelegt, und der Mensch
hatte 0.3 zusätzlich in der Console dorthin übertragen. Einen solchen Entwurf
entfernt nur ein API-Aufruf: in einer Bearbeitung (`edits`) den Track mit allen
Releases außer dem Entwurf neu setzen (`tracks.update`), dann `commit`.

Wenn Updates nur langsam ankommen: Der geschlossene Test geht durch Googles
Prüfung (Stunden bis Tage), der interne nicht. Aus der GitHub-APK installierte
Apps aktualisiert der Play Store oft nicht automatisch, weil er nicht als
Installationsquelle eingetragen ist. Tester bekommen nur Tracks, für die sie
sich angemeldet haben (Opt-in-Link).

**GitHub-Release:** Die APK dafür ist die von Play signierte Universal-APK,
nicht der eigene Release-Build; nur sie lässt sich über die Play-Version
installieren und umgekehrt.

```
python .claude/skills/android/scripts/play_apk.py
```

lädt sie für die versionCode aus `app/build.gradle.kts` nach
`app/build/outputs/play-apk/Eieruhr-<versionName>.apk` (Optionen: `--version-code`,
`--key`, `--out`). Google baut sie erst einige Minuten nach dem Bundle-Upload.
Das Skript braucht das Python-Paket `cryptography`. Dann
`git tag -a v<versionName> <commit>`, Tag pushen und
`gh release create v<versionName> <apk> --verify-tag`; Text auf Deutsch wie bei
den bisherigen Releases (Installieren, Neu bzw. Behoben).

## Git Bash

Git Bash schreibt Argumente um, die wie Unix-Pfade aussehen. Gerätepfade für
adb deshalb mit doppeltem Schrägstrich angeben (`//sdcard/...`) oder den Befehl
in PowerShell ausführen.
