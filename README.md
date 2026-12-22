# PDF-Viewer

Minimaler Android-PDF-Viewer, der sich als Standard-App für PDFs einrichten lässt.
Er nutzt die quelloffene Jetpack-Bibliothek `androidx.pdf` (`PdfViewerFragment`).

- Keine Berechtigungen: kein Internet, kein Speicherzugriff
- Kein Konto, keine Cloud-/Drive-Anbindung, keine Google Play Services
- Funktionen: Scrollen, Zoomen, Textsuche und -auswahl (durch die Bibliothek), Teilen
- `minSdk` 28, Material 3, Hell-/Dunkelmodus nach Systemvorgabe

## Varianten

- **lean** (`de.example.pdfviewer`): ohne Texterkennung, keine Google-Komponenten.
- **ocr** (`de.example.pdfviewer.ocr`): zusätzlich ML Kit Text Recognition mit gebündeltem
  Modell (offline, ohne Play Services). Die Erkennung ist im Menü „Texterkennung (OCR)"
  standardmäßig aus und lässt sich dort einschalten. INTERNET und der Telemetrie-Versand von
  ML Kit sind per Manifest entfernt (`app/src/ocr/AndroidManifest.xml`).

## Bauen

Voraussetzungen: JDK 17+ und Android SDK (Plattform 36, inkl. Erweiterung Level 19).

```bash
./gradlew assembleLeanDebug assembleOcrDebug
```

Die APKs liegen danach unter `app/build/outputs/apk/<variante>/debug/`.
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
(siehe `app/build.gradle.kts`). In der Variante `lean` ist OCR für gescannte PDFs deshalb
nicht verfügbar, die Variante `ocr` nutzt stattdessen den gebündelten ML-Kit-Anschluss.
