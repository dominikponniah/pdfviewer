package de.example.pdfviewer

import android.content.Context
import androidx.pdf.ExperimentalPdfApi
import androidx.pdf.ocr.OcrProvider

/** OCR-Ausgabe: Texterkennung mit gebündeltem ML-Kit-Modell, per Menü ein- und ausschaltbar. */
object OcrSupport {
    const val AVAILABLE = true

    private const val PREFS = "settings"
    private const val KEY_OCR = "ocr_enabled"

    // Standardmäßig aus: Die Erkennung wird nur auf ausdrücklichen Wunsch aktiviert.
    fun isEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_OCR, false)

    fun setEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_OCR, enabled).apply()
    }

    @OptIn(ExperimentalPdfApi::class)
    fun createProvider(context: Context): OcrProvider? =
        if (isEnabled(context)) BundledMlKitOcrProvider() else null
}
