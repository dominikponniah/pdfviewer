package de.example.pdfviewer

import android.content.Context
import androidx.pdf.ExperimentalPdfApi
import androidx.pdf.ocr.OcrProvider

/** Schlanke Ausgabe: keine Texterkennung. */
object OcrSupport {
    const val AVAILABLE = false

    fun isEnabled(context: Context): Boolean = false

    fun setEnabled(context: Context, enabled: Boolean) = Unit

    @OptIn(ExperimentalPdfApi::class)
    fun createProvider(context: Context): OcrProvider? = null
}
