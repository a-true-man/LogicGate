package iam699030.gmail.logicgate

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import iam699030.gmail.logicgate.bridge.BlocklyBridge
import iam699030.gmail.logicgate.bridge.JsEditorPayload
import iam699030.gmail.logicgate.settings.AppSettings
import org.json.JSONException
import org.json.JSONObject
import org.json.JSONTokener

class EditorActivity : LocalizedAppCompatActivity() {

    private val viewModel: EditorViewModel by viewModels()
    private var blocklyWebView: WebView? = null
    private var loadedBlockLanguageTag: String? = null
    private var pageReadyForInject = false
    private var didInjectInitialXml = false

    private val processId: Long
        get() = intent.getLongExtra(EXTRA_PROCESS_ID, -1L)

    private val backPressedCallback = object : OnBackPressedCallback(true) {
        override fun handleOnBackPressed() {
            showLeaveEditorDialog()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (processId <= 0L) {
            finish()
            return
        }
        enableEdgeToEdge()
        setContentView(R.layout.activity_editor)
        val root = findViewById<androidx.constraintlayout.widget.ConstraintLayout>(R.id.editorRoot)
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        onBackPressedDispatcher.addCallback(this, backPressedCallback)

        val toolbar = findViewById<MaterialToolbar>(R.id.editorToolbar)
        setSupportActionBar(toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        toolbar.setNavigationOnClickListener { backPressedCallback.handleOnBackPressed() }
        toolbar.inflateMenu(R.menu.menu_editor)
        toolbar.setOnMenuItemClickListener { item ->
            if (item.itemId == R.id.action_save) {
                persistFromWebView(finishAfterSuccess = false)
                true
            } else {
                false
            }
        }

        findViewById<com.google.android.material.button.MaterialButton>(R.id.buttonSaveBlocks).setOnClickListener {
            persistFromWebView(finishAfterSuccess = false)
        }

        viewModel.loadProcess(processId) { entity ->
            if (entity == null) {
                Toast.makeText(this, R.string.editor_process_missing, Toast.LENGTH_LONG).show()
                finish()
                return@loadProcess
            }
            toolbar.title = entity.name
            pageReadyForInject = false
            didInjectInitialXml = false
            setupWebView()
            loadBlocklyPageIfNeeded()
        }
    }

    override fun onResume() {
        super.onResume()
        reloadBlocklyIfBlockLanguageChanged()
    }

    private fun reloadBlocklyIfBlockLanguageChanged() {
        val webView = blocklyWebView ?: return
        val tag = AppSettings.getBlockLanguageTag()
        if (loadedBlockLanguageTag == tag) return
        didInjectInitialXml = false
        pageReadyForInject = false
        loadedBlockLanguageTag = tag
        webView.loadUrl(viewModel.blocklyAssetUrl())
    }

    private fun loadBlocklyPageIfNeeded() {
        val webView = blocklyWebView ?: return
        loadedBlockLanguageTag = AppSettings.getBlockLanguageTag()
        pageReadyForInject = false
        webView.loadUrl(viewModel.blocklyAssetUrl())
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun setupWebView() {
        if (blocklyWebView != null) return
        val webView = findViewById<WebView>(R.id.blocklyWebView)
        blocklyWebView = webView
        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
        }
        webView.webChromeClient = WebChromeClient()
        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val url = request.url.toString()
                if (url.startsWith("file:///android_asset/")) return false
                return true
            }

            override fun onPageFinished(view: WebView, url: String) {
                super.onPageFinished(view, url)
                val dir = if (AppSettings.isBlockEditorHebrew()) "rtl" else "ltr"
                val lang = AppSettings.getBlockLanguageTag()
                view.evaluateJavascript(
                    "document.documentElement.setAttribute('dir', '$dir');" +
                        "document.documentElement.setAttribute('lang', '$lang');",
                    null
                )
                pageReadyForInject = true
                injectSeedXmlIfNeeded(view)
            }
        }
        webView.addJavascriptInterface(
            BlocklyBridge(this, BlocklyBridge.NOTIFICATION_CHANNEL_ACTIONS),
            "LogicGate"
        )
    }

    private fun injectSeedXmlIfNeeded(view: WebView) {
        if (didInjectInitialXml) return
        val xml = viewModel.workspaceSeedXml
        if (xml.isNullOrBlank()) {
            didInjectInitialXml = true
            return
        }
        val quoted = JSONObject.quote(xml)
        view.evaluateJavascript("LogicGateEditor.loadXml($quoted)", null)
        didInjectInitialXml = true
    }

    private fun showLeaveEditorDialog() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.editor_leave_title)
            .setMessage(R.string.editor_leave_message)
            .setPositiveButton(R.string.editor_leave_save) { _, _ ->
                persistFromWebView(finishAfterSuccess = true)
            }
            .setNegativeButton(R.string.editor_leave_cancel, null)
            .setNeutralButton(R.string.editor_leave_discard) { _, _ ->
                finish()
            }
            .show()
    }

    private fun persistFromWebView(finishAfterSuccess: Boolean) {
        val webView = blocklyWebView
        if (webView == null || !pageReadyForInject) {
            Snackbar.make(findViewById(R.id.editorRoot), R.string.editor_not_ready, Snackbar.LENGTH_SHORT).show()
            return
        }
        webView.evaluateJavascript("(function(){ return LogicGateEditor.getSavePayload(); })()") { raw ->
            runOnUiThread {
                val payload = parseJsPayload(raw)
                if (payload?.ok != true) {
                    showSaveError(payload?.error)
                    return@runOnUiThread
                }
                val xml = payload.xml.orEmpty()
                val js = payload.js.orEmpty()
                viewModel.saveProcess(processId, xml, js, payload.timeTrigger) { ok ->
                    if (!ok) {
                        Toast.makeText(this, R.string.editor_save_failed, Toast.LENGTH_LONG).show()
                    } else {
                        Toast.makeText(this, R.string.editor_saved_toast, Toast.LENGTH_SHORT).show()
                        if (finishAfterSuccess) {
                            finish()
                        }
                    }
                }
            }
        }
    }

    private fun showSaveError(detail: String?) {
        val base = getString(R.string.editor_save_parse_error)
        val msg = if (detail.isNullOrBlank()) base else "$base ($detail)"
        Snackbar.make(findViewById(R.id.editorRoot), msg, Snackbar.LENGTH_LONG).show()
    }

    private fun parseJsPayload(encoded: String?): JsEditorPayload? {
        if (encoded.isNullOrBlank() || encoded == "null") return null
        val inner: String = try {
            when (val v = JSONTokener(encoded).nextValue()) {
                is String -> v
                else -> encoded.trim().removeSurrounding("\"")
            }
        } catch (_: Exception) {
            encoded.trim().removeSurrounding("\"")
        }
        return try {
            JsEditorPayload.fromJsonObject(JSONObject(inner))
        } catch (_: JSONException) {
            try {
                JsEditorPayload.fromJsonObject(JSONObject(encoded))
            } catch (_: JSONException) {
                null
            }
        }
    }

    override fun onDestroy() {
        blocklyWebView?.apply {
            removeJavascriptInterface("LogicGate")
            destroy()
        }
        blocklyWebView = null
        super.onDestroy()
    }

    companion object {
        private const val EXTRA_PROCESS_ID = "iam699030.gmail.logicgate.extra.PROCESS_ID"

        fun createIntent(context: Context, processId: Long): Intent =
            Intent(context, EditorActivity::class.java).putExtra(EXTRA_PROCESS_ID, processId)
    }
}
