package com.dvaosem.bowl28.ui

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.webkit.*
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.dvaosem.bowl28.R

class MainActivity : AppCompatActivity() {

    companion object {
        private const val START_URL = "https://dvaosem.com/bowl28.html"
    }

    private lateinit var webView: WebView
    private var filePathCallback: ValueCallback<Array<Uri>>? = null
    @Volatile private var pendingUpdateUrl: String? = null

    private val fileChooser = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        val uris = WebChromeClient.FileChooserParams.parseResult(res.resultCode, res.data)
        filePathCallback?.onReceiveValue(uris)
        filePathCallback = null
    }

    private fun jsCall(fn: String, arg: String) {
        runOnUiThread {
            if (::webView.isInitialized) webView.evaluateJavascript("window.$fn&&window.$fn($arg)", null)
        }
    }

    inner class AndroidBridge {
        @JavascriptInterface
        fun getAppBuild(): Int = UpdateManager.currentBuild(this@MainActivity)

        /** Checks GitHub Releases; answers via window.b28OnUpdate({current, latest, notes, manual, error}). */
        @JavascriptInterface
        fun checkUpdate(manual: Boolean) {
            Thread {
                val cur = UpdateManager.currentBuild(this@MainActivity)
                val rel = UpdateManager.latest()
                pendingUpdateUrl = rel?.apkUrl
                val json = org.json.JSONObject().apply {
                    put("current", cur); put("latest", rel?.build ?: 0)
                    put("notes", rel?.notes ?: ""); put("manual", manual); put("error", rel == null)
                }
                jsCall("b28OnUpdate", json.toString())
            }.start()
        }

        /** Progress via window.b28OnUpdateProgress(p): 0..100 download, 101 installer opened, -1 failed, -2 needs "install unknown apps". */
        @JavascriptInterface
        fun installUpdate() {
            val url = pendingUpdateUrl ?: return jsCall("b28OnUpdateProgress", "-1")
            if (!UpdateManager.canInstall(this@MainActivity)) {
                runOnUiThread { UpdateManager.openInstallPermissionSettings(this@MainActivity) }
                return jsCall("b28OnUpdateProgress", "-2")
            }
            Thread {
                val apk = UpdateManager.download(this@MainActivity, url) { p -> jsCall("b28OnUpdateProgress", p.toString()) }
                if (apk == null) { jsCall("b28OnUpdateProgress", "-1"); return@Thread }
                runOnUiThread { UpdateManager.installSession(this@MainActivity, apk) }
                jsCall("b28OnUpdateProgress", "101")
            }.start()
        }

        /** Share plain text (e.g. the shopping list) via the system share sheet. */
        @JavascriptInterface
        fun shareText(text: String) {
            runOnUiThread {
                val send = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, text) }
                startActivity(Intent.createChooser(send, "Bowl28"))
            }
        }

        @JavascriptInterface
        fun openUpdatePage() {
            runOnUiThread {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/dvaosem/bowl28/releases/latest")))
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        webView = findViewById(R.id.webview)
        ViewCompat.setOnApplyWindowInsetsListener(webView) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        setupWebView()
        if (savedInstanceState != null) webView.restoreState(savedInstanceState) else webView.loadUrl(START_URL)
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                // close top-most modal in the page first, then browser history, then exit
                webView.evaluateJavascript("(window.b28Back&&window.b28Back())?'1':'0'") { r ->
                    if (r != null && r.contains("1")) return@evaluateJavascript
                    if (webView.canGoBack()) webView.goBack() else finish()
                }
            }
        })
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun setupWebView() {
        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = false
            allowContentAccess = true
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            cacheMode = WebSettings.LOAD_DEFAULT
            setSupportZoom(false)
            displayZoomControls = false
            builtInZoomControls = false
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onShowFileChooser(
                view: WebView, callback: ValueCallback<Array<Uri>>, params: FileChooserParams
            ): Boolean {
                filePathCallback?.onReceiveValue(null)
                filePathCallback = callback
                return try {
                    fileChooser.launch(params.createIntent()); true
                } catch (e: Exception) {
                    filePathCallback = null; false
                }
            }
        }

        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val host = request.url.host ?: return true
                if (host == "dvaosem.com" || host == "www.dvaosem.com") return false
                try { startActivity(Intent(Intent.ACTION_VIEW, request.url)) } catch (e: Exception) {}
                return true
            }

            override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                if (!request.isForMainFrame) return
                val html = """<html><head><meta name="viewport" content="width=device-width,initial-scale=1">
                    <style>body{font-family:sans-serif;background:#f2efea;color:#2b2926;display:flex;min-height:90vh;align-items:center;justify-content:center;text-align:center;padding:24px}
                    a{display:inline-block;margin-top:16px;padding:12px 20px;border-radius:10px;background:#4a463f;color:#faf8f5;text-decoration:none;font-weight:600}</style></head>
                    <body><div><h2>Bez pripojenia</h2><p>Bowl28 sa načíta z internetu. Skontroluj sieť a skús znova.</p>
                    <a href="$START_URL">Skúsiť znova</a></div></body></html>"""
                view.loadDataWithBaseURL(START_URL, html, "text/html", "utf-8", null)
            }
        }

        webView.addJavascriptInterface(AndroidBridge(), "AndroidBridge")
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        webView.saveState(outState)
    }

    override fun onResume() { super.onResume(); webView.onResume() }
    override fun onPause() { super.onPause(); webView.onPause() }
}
