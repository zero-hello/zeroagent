package me.rerere.zeroagent.browser

import android.graphics.Bitmap
import android.os.SystemClock
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

internal enum class BrowserLoadResult { LOADED, FAILED, TIMED_OUT }

/** Tracks the main-frame load without relying on JavaScript or the previous document. */
internal open class BrowserNavigationClient : WebViewClient() {
    private var current = CompletableDeferred<BrowserLoadResult>()
    private var startedUrl: String? = null

    fun load(view: WebView, url: String): CompletableDeferred<BrowserLoadResult> {
        current.complete(BrowserLoadResult.FAILED)
        current = CompletableDeferred()
        startedUrl = null
        view.loadUrl(url)
        return current
    }

    fun currentLoad(): CompletableDeferred<BrowserLoadResult> = current

    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
        super.onPageStarted(view, url, favicon)
        if (current.isCompleted) current = CompletableDeferred()
        startedUrl = url
    }

    override fun onPageFinished(view: WebView?, url: String?) {
        super.onPageFinished(view, url)
        if (url != null && url == startedUrl && url == view?.url) {
            current.complete(BrowserLoadResult.LOADED)
        }
    }

    override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
        super.onReceivedError(view, request, error)
        if (request?.isForMainFrame == true && (startedUrl == null || request.url.toString() == startedUrl)) {
            current.complete(BrowserLoadResult.FAILED)
        }
    }
}

internal suspend fun WebView.awaitBrowserNavigation(
    url: String?,
    timeoutMs: Long,
): BrowserLoadResult {
    val load = withContext(Dispatchers.Main.immediate) {
        val tracker = webViewClient as? BrowserNavigationClient ?: return@withContext null
        if (url != null) tracker.load(this@awaitBrowserNavigation, url) else tracker.currentLoad()
    } ?: return BrowserLoadResult.FAILED
    val deadline = SystemClock.elapsedRealtime() + timeoutMs
    return withTimeoutOrNull(timeoutMs) {
        var navigation = load
        while (true) {
            val outcome = navigation.await()
            if (outcome != BrowserLoadResult.LOADED) return@withTimeoutOrNull outcome
            delay(180)
            val next = withContext(Dispatchers.Main.immediate) {
                (webViewClient as? BrowserNavigationClient)?.currentLoad()
            } ?: return@withTimeoutOrNull BrowserLoadResult.FAILED
            if (next !== navigation) {
                navigation = next
                continue
            }
            val hasJavaScript = withContext(Dispatchers.Main.immediate) { settings.javaScriptEnabled }
            if (hasJavaScript) {
                val ready = evaluateJavascriptAsync(
                    RENDERABLE_DOM_JS,
                    (deadline - SystemClock.elapsedRealtime()).coerceIn(1, 1_500),
                )
                if (ready != "true") continue
            }
            if (!awaitVisualReady((deadline - SystemClock.elapsedRealtime()).coerceIn(1, 800))) continue
            val completed = withContext(Dispatchers.Main.immediate) {
                val latest = (webViewClient as? BrowserNavigationClient)?.currentLoad()
                if (latest !== navigation) false else {
                    runCatching { flushAgentCookies() }
                    true
                }
            }
            if (completed) break
        }
        BrowserLoadResult.LOADED
    } ?: BrowserLoadResult.TIMED_OUT
}

private suspend fun WebView.awaitVisualReady(timeoutMs: Long): Boolean {
    val ready = withContext(Dispatchers.Main.immediate) {
        // Workers without a foreground window can check DOM readiness only.
        if (!isAttachedToWindow || !isShown) return@withContext null
        val result = CompletableDeferred<Unit>()
        postVisualStateCallback(SystemClock.elapsedRealtime(), object : WebView.VisualStateCallback() {
            override fun onComplete(requestId: Long) { result.complete(Unit) }
        })
        result
    } ?: return true
    return withTimeoutOrNull(timeoutMs) { ready.await(); true } ?: false
}

private const val RENDERABLE_DOM_JS = """
    (function () {
        const body = document.body;
        if (document.readyState !== 'complete' || !body || !body.getClientRects().length) return false;
        if (body.innerText.trim()) return true;
        return Array.from(body.querySelectorAll('img, svg, canvas, video, iframe, [role="img"]')).some(node => {
            const rect = node.getBoundingClientRect();
            return rect.width > 0 && rect.height > 0 && getComputedStyle(node).visibility === 'visible';
        });
    })()
"""
