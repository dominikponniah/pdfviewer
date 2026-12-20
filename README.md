# PDF-Viewer

Minimaler Android-PDF-Viewer, der sich als Standard-App für PDFs einrichten lässt.
Er nutzt die quelloffene Jetpack-Bibliothek `androidx.pdf` (`PdfViewerFragment`).

- Keine Berechtigungen: kein Internet, kein Speicherzugriff
- Kein Konto, keine Cloud-/Drive-Anbindung, keine Google Play Services
- Funktionen: Scrollen, Zoomen, Textsuche und -auswahl (durch die Bibliothek), Teilen
- `minSdk` 28, Material 3, Hell-/Dunkelmodus nach Systemvorgabe

## Bauen

Voraussetzungen: JDK 17+ und Android SDK (Plattform 36, inkl. Erweiterung Level 19).

```bash
./gradlew assembleDebug
```

Die APK liegt danach unter `app/build/outputs/apk/debug/app-debug.apk`.
Die Paket-ID (`appId`) steht zentral in `gradle.properties`.

Hinweis: `assembleRelease` erzeugt nur eine **unsignierte** APK. Zum Installieren
muss sie mit einem eigenen Schlüssel signiert werden.

## Als Standard-PDF-App festlegen

1. APK installieren (Installation aus unbekannter Quelle erlauben).
2. In einem Dateimanager eine PDF öffnen und „PDF-Viewer" wählen, dann „Immer".
3. Alternativ: Einstellungen → Apps → Standard-Apps → die App für PDF-Dateien auswählen
   (je nach Hersteller etwas anders benannt).

## Datenschutz-Entscheidung

`androidx.pdf:pdf-ocr-play-services` (ML Kit über Play Services) ist ausgeschlossen
(siehe `app/build.gradle.kts`). OCR für gescannte PDFs ist dadurch nicht verfügbar.
