<p align="center">
  <img src="docs/icon.png" width="128" alt="App-Symbol: ein rennendes Huhn, das gerade ein Ei verliert">
</p>

# Eieruhr

Eine Android-App, die die Kochzeit für Eier berechnet statt sie zu schätzen: aus Garstufe, Größe, Starttemperatur und dem tatsächlichen Siedepunkt am Standort.

Die Oberfläche gibt es auf Deutsch und Englisch. Sie folgt der Sprache des Geräts; unter „App-Sprachen“ in den Systemeinstellungen lässt sich die Sprache auch nur für die Eieruhr festlegen.

| Einstellen | Mehrere Garstufen | Laufender Timer |
|:---:|:---:|:---:|
| <img src="docs/screenshots/einstellen.png" width="250" alt="Einstellbildschirm mit berechneter Kochzeit von 6:20 für ein wachsweiches Ei"> | <img src="docs/screenshots/mehrere-garstufen.png" width="250" alt="Gestaffelter Ablauf für harte, wachsweiche und weiche Eier in einem Topf"> | <img src="docs/screenshots/timer.png" width="250" alt="Laufender Countdown als rote Sonnenuhr mit gezeichnetem Ei im Manga-Stil und Hinweis auf die nächste Zugabe"> |

## Funktionen

- **Berechnete Kochzeit** für weich, wachsweich und hart, abhängig von der Gewichtsklasse (S bis XL) oder dem selbst gewogenen Gewicht und davon, ob das Ei aus dem Kühlschrank oder aus dem Zimmer kommt.
- **Siedepunkt per Barometer:** Hat das Gerät einen Drucksensor, rechnet die App mit dem Siedepunkt beim aktuellen Luftdruck. In der Höhe kocht Wasser kühler, und die Eier brauchen länger. Ohne Sensor lässt sich die Höhe des Orts eingeben; ohne Angabe gelten 100 °C.
- **Mehrere Garstufen in einem Topf:** Die App staffelt die Eier so, dass alle gleichzeitig fertig sind, und meldet sich, wenn die nächsten ins Wasser müssen.
- **Lernt dazu:** Beim nächsten Öffnen nach dem Kochen fragt die App, ob das Ei zu weich, perfekt oder zu hart war, und verschiebt die Zeit für diese Garstufe um 15 Sekunden.
- **Profile** für wiederkehrende Kombinationen aus Garstufe, Größe und Starttemperatur.
- **Abschreck-Timer** direkt vom Alarm aus: 30 s, 1 min oder 2 min antippen statt „Stopp“.
- **Schnellstart** ohne die App zu öffnen: Kachel in den Schnelleinstellungen, Startbildschirm-Widget und App-Shortcuts für jede Garstufe.
- **Countdown in der Statusleiste** über die Live Updates von Android 16.
- **Anleitung in der App** über das Menü oben rechts, mit Tipps zum Schälen.
- **Info** im selben Menü: Version, Lizenz, Link zum Quellcode auf GitHub und die eigene Eier-Bilanz als Strichliste, also wie oft die Eieruhr bis zum Ende lief und welche Garstufe am häufigsten. Wer mag, spendiert dort über PayPal ein Ei; freigeschaltet wird dafür nichts.
- **Siede-Erkennung (experimentell):** Die App hört über das Mikrofon, wann das Wasser kocht. Siehe [Einschränkungen](#einschränkungen).

## Installieren

Die fertige APK gibt es beim [aktuellen Release](https://github.com/dsadm/eieruhr/releases/latest). Auf ein Gerät mit Android 13 oder neuer laden, öffnen und die Installation aus dieser Quelle erlauben.

## So wird gerechnet

Die Kochzeit folgt der Formel von Charles Williams für Eier, die in bereits kochendes Wasser gegeben werden:

```
t = 0,451 · m^(2/3) · ln(0,76 · (T_Ei − T_Wasser) / (T_Dotter − T_Wasser))
```

`t` ist die Zeit in Minuten, `m` das Gewicht in Gramm, `T_Ei` die Starttemperatur des Eis, `T_Wasser` der Siedepunkt und `T_Dotter` die Zieltemperatur an der Grenze zwischen Eiweiß und Dotter. Das Ergebnis wird auf 5 Sekunden gerundet, danach kommt die gelernte persönliche Korrektur dazu.

| Garstufe   | Zieltemperatur |
|------------|----------------|
| Weich      | 65 °C          |
| Wachsweich | 72 °C          |
| Hart       | 85 °C          |

| Größe | Angenommenes Gewicht |
|-------|----------------------|
| S     | 50 g                 |
| M     | 58 g                 |
| L     | 68 g                 |
| XL    | 78 g                 |

Wer das Ei wiegt, gibt statt der Größe das Gewicht ein (10 bis 120 g, also auch Wachteleier). Dann rechnet die App mit diesem Wert.

Als Starttemperatur gelten 6 °C (Kühlschrank) oder 20 °C (Zimmer). Den Siedepunkt berechnet die App mit der Antoine-Gleichung aus dem gemessenen Luftdruck. Ohne Barometer schätzt sie den Luftdruck aus der eingegebenen Höhe (barometrische Höhenformel der Standardatmosphäre, 0 bis 5000 m).

Die Rechnung steht in [EggCalculator.kt](app/src/main/java/com/dsadm/eieruhr/domain/EggCalculator.kt).

## Bauen

Voraussetzungen:

- Android SDK mit Plattform 36.1
- JDK 21 für Gradle (wird bei Bedarf automatisch heruntergeladen)
- Ein Gerät oder Emulator mit Android 13 (API 33) oder neuer

Im Projektordner eine `local.properties` mit dem Pfad zum Android SDK anlegen (Android Studio erledigt das beim Öffnen selbst):

```
sdk.dir=C\:\\Users\\<Name>\\AppData\\Local\\Android\\Sdk
```

Dann:

```
./gradlew installDebug   # baut die App und installiert sie auf dem angeschlossenen Gerät
./gradlew test           # führt die Unit-Tests aus
```

Unter Windows `gradlew.bat` statt `./gradlew` verwenden.

### Release für den Play Store

`keystore.properties.example` nach `keystore.properties` kopieren und Pfad und Passwörter des Upload-Keystores eintragen. Beide Dateien, Keystore und `keystore.properties`, gehören nicht ins Repository. Dann:

```
./gradlew bundleRelease   # signiertes Bundle unter app/build/outputs/bundle/release/
```

Hochladen geht direkt aus Gradle mit dem Plugin [Gradle Play Publisher](https://github.com/Triple-T/gradle-play-publisher). Dafür braucht es einmalig ein Dienstkonto mit Zugriff auf die Google Play Developer API: in der Google Cloud Console anlegen, den JSON-Schlüssel als `play-service-account.json` in den Projektordner legen (gehört nicht ins Repository) und dem Konto in der Play Console unter „Nutzer und Berechtigungen“ Release-Rechte geben. Dann:

```
./gradlew publishReleaseBundle   # lädt das Bundle als Entwurf in den internen Test
```

Veröffentlicht wird danach in der Play Console. Ein anderer Track geht mit `--track production`, sofort veröffentlichen mit `--release-status completed`. Die Versionshinweise stehen in `app/src/main/play/release-notes/<Sprache>/default.txt` (höchstens 500 Zeichen) und gehören zu jeder neuen Version angepasst. Das allererste Bundle einer App muss von Hand in der Play Console hochgeladen werden.

Die Texte und Grafiken für den Store-Eintrag liegen in [docs/store](docs/store). Hochladen geht mit

```
./gradlew publishReleaseListing   # Titel, Beschreibungen, Screenshots, Feature-Grafik und Symbol
```

Vorher kopiert Gradle die Dateien in den Aufbau, den das Plugin erwartet (`app/src/main/play/listings/`, wird erzeugt und liegt nicht im Repository). Der Upload ersetzt die Bilder im Store-Eintrag vollständig und ist sofort sichtbar, es gibt keinen Entwurf.

## Berechtigungen

| Berechtigung                  | Wofür                                                              |
|-------------------------------|--------------------------------------------------------------------|
| `POST_NOTIFICATIONS`          | Alarm und laufender Countdown. Ohne sie klingelt die Eieruhr nicht. |
| `USE_EXACT_ALARM`             | Der Alarm kommt sekundengenau, auch wenn das Gerät schläft.        |
| `POST_PROMOTED_NOTIFICATIONS` | Countdown als Chip in der Statusleiste (Android 16).               |
| `VIBRATE`                     | Vibration beim Alarm.                                              |
| `RECORD_AUDIO`                | Nur für die Siede-Erkennung. Es wird nichts aufgezeichnet, nur die Lautstärke gemessen. |

Die App braucht keinen Internetzugriff. Was sie speichert und was nicht, steht in der [Datenschutzerklärung](docs/privacy.md).

## Aufbau

Der Code liegt unter [app/src/main/java/com/dsadm/eieruhr](app/src/main/java/com/dsadm/eieruhr):

| Paket    | Inhalt                                                        |
|----------|---------------------------------------------------------------|
| `domain` | Kochzeit, Siedepunkt und Staffelung mehrerer Garstufen        |
| `timer`  | Timer-Zustand, Alarme und Benachrichtigungen                  |
| `boil`   | Siede-Erkennung über das Mikrofon                             |
| `data`   | Lieblingsei, Profile, gespeicherte Einstellungen und gelernte Korrekturen |
| `ui`     | Wartebildschirm der Siede-Erkennung, Anleitung, Info-Seite, das gezeichnete Ei im Manga-Stil und der Siedepunkt aus Barometer oder Höhe |
| `tile`   | Kachel für die Schnelleinstellungen                           |
| `widget` | Startbildschirm-Widget                                        |

Die Hauptbildschirme stehen in [MainActivity.kt](app/src/main/java/com/dsadm/eieruhr/MainActivity.kt). Die Oberfläche ist mit Jetpack Compose und Material 3 gebaut.

## Einschränkungen

- Die Siede-Erkennung ist experimentell. Ihre Schwellenwerte sind geschätzt und nicht an echten Töpfen kalibriert. Wenn das Wasser kocht und die App nichts meldet, den Timer von Hand starten.
- Die Formel gilt für Eier, die in bereits kochendes Wasser kommen, nicht für den Start in kaltem Wasser.
- Die Gewichte je Größe sind typische Werte. Ein Ei am Rand seiner Gewichtsklasse weicht etwas ab; die Rückfrage nach dem Kochen gleicht das mit der Zeit aus, genauer ist das gewogene Gewicht.

## Lizenz

[MIT](LICENSE)
