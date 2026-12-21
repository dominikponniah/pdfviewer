package de.example.pdfviewer

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.commitNow
import androidx.pdf.viewer.fragment.PdfViewerFragment
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton

/** Einzige Activity: zeigt eine per Intent oder Dateiauswahl übergebene PDF an. */
class MainActivity : AppCompatActivity() {

    private var documentUri: Uri? = null
    private var menu: Menu? = null
    private lateinit var emptyState: View

    private val openDocument =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) showDocument(uri)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val toolbar = findViewById<MaterialToolbar>(R.id.toolbar)
        toolbar.inflateMenu(R.menu.main_menu)
        menu = toolbar.menu
        toolbar.setOnMenuItemClickListener(::onMenuItem)

        emptyState = findViewById(R.id.empty_state)
        findViewById<MaterialButton>(R.id.button_open).setOnClickListener { launchPicker() }

        val restored = savedInstanceState?.let {
            @Suppress("DEPRECATION")
            if (Build.VERSION.SDK_INT >= 33) it.getParcelable(KEY_URI, Uri::class.java)
            else it.getParcelable(KEY_URI)
        }
        val uri = restored ?: uriFromIntent(intent)
        if (uri != null) showDocument(uri)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putParcelable(KEY_URI, documentUri)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        uriFromIntent(intent)?.let(::showDocument)
    }

    private fun uriFromIntent(intent: Intent?): Uri? = when (intent?.action) {
        Intent.ACTION_VIEW -> intent.data
        Intent.ACTION_SEND -> if (Build.VERSION.SDK_INT >= 33) {
            intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            @Suppress("DEPRECATION") intent.getParcelableExtra(Intent.EXTRA_STREAM)
        }
        else -> null
    }

    private fun showDocument(uri: Uri) {
        documentUri = uri
        emptyState.visibility = View.GONE
        // Teilen nur für content://-URIs: file:// dürfte ohnehin nicht weitergegeben werden.
        menu?.findItem(R.id.action_share)?.isVisible = uri.scheme == "content"

        // Wichtig: documentUri darf erst gesetzt werden, wenn das Fragment an die Activity
        // angehängt ist (der ViewModel-Zugriff schlägt sonst fehl). Deshalb commitNow().
        var fragment = supportFragmentManager.findFragmentByTag(TAG_PDF) as? PdfViewerFragment
        if (fragment == null) {
            fragment = AppPdfViewerFragment()
            supportFragmentManager.commitNow {
                replace(R.id.pdf_container, fragment, TAG_PDF)
            }
        }
        if (fragment.documentUri != uri) fragment.documentUri = uri
    }

    private fun onMenuItem(item: MenuItem): Boolean = when (item.itemId) {
        R.id.action_open -> { launchPicker(); true }
        R.id.action_share -> { sharePdf(); true }
        else -> false
    }

    private fun launchPicker() {
        openDocument.launch(arrayOf("application/pdf"))
    }

    private fun sharePdf() {
        val uri = documentUri ?: return
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            startActivity(Intent.createChooser(send, getString(R.string.share_pdf)))
        } catch (_: ActivityNotFoundException) {
            // Keine App zum Teilen vorhanden: nichts zu tun.
        }
    }

    /** Eigene Klasse mit öffentlichem Standardkonstruktor, damit Android sie wiederherstellen kann. */
    class AppPdfViewerFragment : PdfViewerFragment() {
        override fun onLoadDocumentError(error: Throwable) {
            context?.let { Toast.makeText(it, R.string.load_error, Toast.LENGTH_LONG).show() }
        }
    }

    private companion object {
        const val KEY_URI = "document_uri"
        const val TAG_PDF = "pdf_viewer"
    }
}
