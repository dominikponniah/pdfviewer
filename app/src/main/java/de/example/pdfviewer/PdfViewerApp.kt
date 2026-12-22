package de.example.pdfviewer

import android.app.Application
import com.google.android.material.color.DynamicColors

/** Übernimmt auf Android 12+ die Systemfarben (Material You), sonst bleibt das Standardthema. */
class PdfViewerApp : Application() {
    override fun onCreate() {
        super.onCreate()
        DynamicColors.applyToActivitiesIfAvailable(this)
    }
}
