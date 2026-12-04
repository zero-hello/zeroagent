package me.rerere.zeroagent.ui.components.message

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.ViewGroup
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity

/** Viewer for an installed skill document and its relative assets. */
class SkillDocumentActivity : ComponentActivity() {
    private var webView: WebView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val page = intent.dataString?.let { SkillLocalPage.resolve(this, it) }
        if (page == null) {
            finish()
            return
        }
        val origin = Uri.parse(page.url).host
        webView = WebView(this).also { view ->
            view.settings.apply {
                javaScriptEnabled = true
                allowFileAccess = false
                allowContentAccess = false
                domStorageEnabled = true
            }
            view.webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
                    request.isForMainFrame && (request.url.scheme != "https" || request.url.host != origin)

                override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? =
                    page.assetLoader.shouldInterceptRequest(request.url)
            }
            setContentView(view)
            view.loadUrl(page.url)
        }
    }

    override fun onDestroy() {
        webView?.let { view ->
            (view.parent as? ViewGroup)?.removeView(view)
            view.destroy()
        }
        webView = null
        super.onDestroy()
    }

    companion object {
        fun intent(context: Context, url: String): Intent =
            Intent(context, SkillDocumentActivity::class.java).setData(Uri.parse(url))
    }
}
