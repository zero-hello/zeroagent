package me.rerere.zeroagent.browser

import android.webkit.WebView
import androidx.webkit.WebViewCompat

internal const val AGENT_DESKTOP_VIEWPORT_WIDTH = 1280

internal const val AGENT_DESKTOP_VIEWPORT_HEIGHT = 800

internal val agentDesktopViewportScript = """
    (function() {
        var head = document.head;
        if (!head) return;
        var viewport = head.querySelector('meta[name="viewport" i]');
        if (!viewport) {
            viewport = document.createElement('meta');
            viewport.name = 'viewport';
            head.appendChild(viewport);
        }
        var settings = 'width=$AGENT_DESKTOP_VIEWPORT_WIDTH';
        if (viewport.content !== settings) viewport.content = settings;
    })();
""".trimIndent()

internal fun desktopBrowserUserAgent(agent: String): String = agent
    .replace(Regex("\\([^)]*Android[^)]*\\)"), "(Windows NT 10.0; Win64; x64)")
    .replace(" Mobile Safari/", " Safari/")

internal fun WebView.flushAgentCookies() {
    WebViewCompat.getProfile(this).cookieManager.flush()
}
