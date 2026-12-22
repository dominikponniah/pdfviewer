package de.example.pdfviewer

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.print.PrintManager
import android.provider.OpenableColumns
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.doOnLayout
import androidx.fragment.app.commitNow
import androidx.lifecycle.lifecycleScope
import androidx.pdf.ExperimentalPdfApi
import androidx.pdf.PdfDocument
import androidx.pdf.content.ExternalLink
import androidx.pdf.ocr.OcrProvider
import androidx.pdf.view.PdfView
import androidx.pdf.viewer.fragment.PdfViewerFragment
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import kotlin.math.max
import kotlinx.coroutines.launch

/** Einzige Activity: zeigt eine per Intent oder Dateiauswahl übergebene PDF an. */
class MainActivity : AppCompatActivity() {

    private var documentUri: Uri? = null
    private var documentName: String? = null
    private var documentLoaded = false
    private lateinit var toolbar: MaterialToolbar
    private lateinit var emptyState: View

    private val openDocument =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) showDocument(uri)
        }

    private val backCallback = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() {
            pdfFragment()?.isTextSearchActive = false
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        toolbar = findViewById(R.id.toolbar)
        toolbar.inflateMenu(R.menu.main_menu)
        toolbar.setNavigationOnClickListener { finish() }
        toolbar.setOnMenuItemClickListener(::onMenuItem)
        onBackPressedDispatcher.addCallback(this, backCallback)

        emptyState = findViewById(R.id.empty_state)
        findViewById<MaterialButton>(R.id.button_open).setOnClickListener { launchPicker() }
        findViewById<TextView>(R.id.version_label).text =
            getString(R.string.version_label, packageManager.getPackageInfo(packageName, 0).versionName)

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

    private fun pdfFragment() =
        supportFragmentManager.findFragmentByTag(TAG_PDF) as? PdfViewerFragment

    private fun showDocument(uri: Uri) {
        documentUri = uri
        documentLoaded = false
        documentName = queryName(uri)
        emptyState.visibility = View.GONE
        toolbar.title = documentName
        setBarsVisible(true)
        updateMenu()

        // Wichtig: documentUri darf erst gesetzt werden, wenn das Fragment an die Activity
        // angehängt ist (der ViewModel-Zugriff schlägt sonst fehl). Deshalb commitNow().
        var fragment = pdfFragment()
        if (fragment == null) {
            fragment = AppPdfViewerFragment()
            supportFragmentManager.commitNow {
                replace(R.id.pdf_container, fragment, TAG_PDF)
            }
        }
        if (fragment.documentUri != uri) fragment.documentUri = uri
    }

    private fun queryName(uri: Uri): String {
        if (uri.scheme == "content") {
            try {
                contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                    ?.use { c ->
                        if (c.moveToFirst()) c.getString(0)?.let { return it }
                    }
            } catch (_: Exception) {
                // Fällt auf den Pfadnamen zurück.
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/') ?: getString(R.string.app_name)
    }

    /** Wird vom Fragment aufgerufen, sobald das Dokument geladen ist. */
    internal fun onDocumentLoaded() {
        documentLoaded = true
        updateMenu()
    }

    /** Wird vom Fragment aufgerufen: Tippen auf das Dokument blendet die Leiste aus/ein. */
    internal fun setBarsVisible(visible: Boolean) {
        toolbar.visibility = if (visible) View.VISIBLE else View.GONE
        backCallback.isEnabled = pdfFragment()?.isTextSearchActive == true
    }

    private fun updateMenu() {
        val menu: Menu = toolbar.menu
        val isContent = documentUri?.scheme == "content"
        menu.findItem(R.id.action_search).isVisible = documentLoaded
        menu.findItem(R.id.action_print).isVisible = documentLoaded && isContent
        // Teilen und „Öffnen mit" nur für content://-URIs: file:// dürfte nicht weitergegeben werden.
        menu.findItem(R.id.action_share).isVisible = documentLoaded && isContent
        menu.findItem(R.id.action_open_with).isVisible = documentLoaded && isContent
        menu.findItem(R.id.action_ocr).apply {
            isVisible = OcrSupport.AVAILABLE
            isChecked = OcrSupport.isEnabled(this@MainActivity)
        }
    }

    private fun onMenuItem(item: MenuItem): Boolean = when (item.itemId) {
        R.id.action_search -> {
            pdfFragment()?.let { it.isTextSearchActive = !it.isTextSearchActive }
            backCallback.isEnabled = pdfFragment()?.isTextSearchActive == true
            true
        }
        R.id.action_open -> { launchPicker(); true }
        R.id.action_share -> { sharePdf(); true }
        R.id.action_open_with -> { openWith(); true }
        R.id.action_print -> { printPdf(); true }
        R.id.action_ocr -> { toggleOcr(item); true }
        else -> false
    }

    private fun toggleOcr(item: MenuItem) {
        val enabled = !item.isChecked
        OcrSupport.setEnabled(this, enabled)
        item.isChecked = enabled
        // Der Provider wird beim Erstellen des Fragments gewählt: Dokument neu laden.
        val uri = documentUri ?: return
        pdfFragment()?.let { supportFragmentManager.commitNow { remove(it) } }
        showDocument(uri)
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
        startChooser(send, R.string.share_pdf)
    }

    private fun openWith() {
        val uri = documentUri ?: return
        val view = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/pdf")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startChooser(view, R.string.open_with, exclude = ComponentName(this, MainActivity::class.java))
    }

    private fun startChooser(intent: Intent, titleRes: Int, exclude: ComponentName? = null) {
        val chooser = Intent.createChooser(intent, getString(titleRes)).apply {
            if (exclude != null) putExtra(Intent.EXTRA_EXCLUDE_COMPONENTS, arrayOf(exclude))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            startActivity(chooser)
        } catch (_: ActivityNotFoundException) {
            // Keine passende App vorhanden: nichts zu tun.
        }
    }

    private fun printPdf() {
        val uri = documentUri ?: return
        val name = documentName ?: getString(R.string.app_name)
        val printManager = getSystemService(PRINT_SERVICE) as PrintManager
        printManager.print(name, PdfPrintAdapter(applicationContext, uri, name), null)
    }

    /** Eigene Klasse mit öffentlichem Standardkonstruktor, damit Android sie wiederherstellen kann. */
    class AppPdfViewerFragment : PdfViewerFragment() {

        private var pdfViewRef: PdfView? = null

        @OptIn(ExperimentalPdfApi::class)
        override fun onPdfViewCreated(pdfView: PdfView) {
            pdfViewRef = pdfView
            // Links im Dokument: Seitensprünge handhabt die Bibliothek selbst. Externe Links
            // werden nur für Web, E-Mail und Telefon geöffnet, alles andere wird blockiert,
            // damit ein präpariertes PDF keine beliebigen App-Schemata auslösen kann.
            pdfView.setLinkClickListener(object : PdfView.LinkClickListener {
                override fun onLinkClicked(externalLink: ExternalLink): Boolean {
                    openExternalLink(pdfView.context, externalLink.uri)
                    return true
                }
            })
        }

        private fun openExternalLink(context: Context, uri: Uri) {
            val scheme = uri.scheme?.lowercase()
            if (scheme !in ALLOWED_LINK_SCHEMES) {
                Toast.makeText(context, R.string.link_blocked, Toast.LENGTH_SHORT).show()
                return
            }
            val intent = Intent(Intent.ACTION_VIEW, uri).addCategory(Intent.CATEGORY_BROWSABLE)
            try {
                context.startActivity(intent)
            } catch (_: ActivityNotFoundException) {
                Toast.makeText(context, R.string.link_no_app, Toast.LENGTH_SHORT).show()
            }
        }

        override fun onDestroyView() {
            pdfViewRef = null
            super.onDestroyView()
        }

        override fun onLoadDocumentSuccess(document: PdfDocument) {
            (activity as? MainActivity)?.onDocumentLoaded()
            fitToWidth(document)
        }

        @OptIn(ExperimentalPdfApi::class)
        override fun onInitOcrProvider(): OcrProvider? = OcrSupport.createProvider(requireContext())

        override fun onLoadDocumentError(error: Throwable) {
            context?.let { Toast.makeText(it, R.string.load_error, Toast.LENGTH_LONG).show() }
        }

        override fun onRequestImmersiveMode(enterImmersive: Boolean) {
            super.onRequestImmersiveMode(enterImmersive)
            (activity as? MainActivity)?.setBarsVisible(!enterImmersive)
        }

        /** Öffnet das Dokument in voller Breite: Seitenbreite = Breite der Ansicht. */
        private fun fitToWidth(document: PdfDocument) {
            viewLifecycleOwner.lifecycleScope.launch {
                val pageWidth = try {
                    document.getPageInfo(0).width
                } catch (_: Exception) {
                    return@launch
                }
                if (pageWidth <= 0) return@launch
                val view = pdfViewRef ?: return@launch
                view.doOnLayout {
                    val available = max(1, it.width - it.paddingLeft - it.paddingRight)
                    val target = available.toFloat() / pageWidth
                    view.zoom = target.coerceIn(view.minZoom, view.maxZoom)
                }
            }
        }
    }

    private companion object {
        val ALLOWED_LINK_SCHEMES = setOf("http", "https", "mailto", "tel")
        const val KEY_URI = "document_uri"
        const val TAG_PDF = "pdf_viewer"
    }
}
