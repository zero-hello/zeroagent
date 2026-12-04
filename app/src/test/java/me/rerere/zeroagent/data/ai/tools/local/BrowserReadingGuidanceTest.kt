package me.rerere.zeroagent.data.ai.tools.local

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BrowserReadingGuidanceTest {
    private val available = setOf(PUBLIC_WEB_SEARCH_TOOL, "web_fetch", "list_installed_apps", "open_url", "launch_app")

    @Test fun `preflight schedules search then shopping-only app discovery`() {
        val prompt = "幫我到網路上找 S26 Ultra"
        val search = nextPublicWebPreflight(prompt, available, emptySet())
        assertEquals(PUBLIC_WEB_SEARCH_TOOL, search?.toolName)
        val apps = nextPublicWebPreflight(prompt, available, setOf(PUBLIC_WEB_SEARCH_TOOL))
        assertEquals(SHOPPING_DISCOVERY_TOOL, apps?.toolName)
        assertEquals("\"shopping\"", apps?.arguments?.get("category").toString())
        assertNull(nextPublicWebPreflight(prompt, available, setOf(PUBLIC_WEB_SEARCH_TOOL, SHOPPING_DISCOVERY_TOOL)))
    }

    @Test fun `preflight routes direct links without search and does not send secrets to public search`() {
        val read = nextPublicWebPreflight("打開 `https://example.org/docs` 並且詳細描述", available, emptySet())
        assertEquals("web_fetch", read?.toolName)
        assertEquals("\"https://example.org/docs\"", read?.arguments?.get("url").toString())
        assertNull(nextPublicWebPreflight("幫我查最新版本，密碼是 example", available, emptySet()))
        assertNull(nextPublicWebPreflight("https://user:pass@example.org/docs", available, emptySet()))
        assertNull(nextPublicWebPreflight("https://example.org/docs?access_token=example", available, emptySet()))
        assertNull(nextPublicWebPreflight("打開 YouTube 隨便看一個影片然後點讚", available, emptySet()))
    }

    @Test fun `public reading prefers the supplied link and uses lightweight extraction`() {
        val request = "打開 `https://github.com/zero-hello/zeroagent` 並且詳細描述一下內容"
        val intent = classifyPublicWebIntent(request)
        assertEquals(PublicWebIntent.READ_LINK, intent)
        assertTrue(browserReadingGuidance(request).contains("next_start_index"))
        for (tool in listOf("open_url", "launch_app", "launch_activity")) {
            assertNotNull(routePublicWebTool(intent, tool, available, searchAttempted = false))
            assertNull(routePublicWebTool(intent, tool, available - "web_fetch", searchAttempted = false))
        }
        assertNull(routePublicWebTool(intent, "web_fetch", available, searchAttempted = false))
        assertTrue(browserReadingGuidance("幫我看看網頁").contains("use web_fetch"))
        assertTrue(browserReadingGuidance("https://example.org").contains("use web_fetch"))
    }

    @Test fun `latest release asks for public search without shopping app discovery`() {
        val request = "幫我找找 ubuntu 最新版是什麼"
        val intent = classifyPublicWebIntent(request)
        assertEquals(PublicWebIntent.CURRENT_INFORMATION, intent)
        assertTrue(browserReadingGuidance(request).contains("search_web first"))
        assertTrue(browserReadingGuidance(request).contains("without opening another app"))
        assertNotNull(routePublicWebTool(intent, "web_fetch", available, searchAttempted = false))
        assertNotNull(routePublicWebTool(intent, "list_installed_apps", available, searchAttempted = true))
        assertNull(routePublicWebTool(intent, PUBLIC_WEB_SEARCH_TOOL, available, searchAttempted = false))
    }

    @Test fun `current information can read public web pages when search fails but cannot operate apps`() {
        val intent = classifyPublicWebIntent("幫我找找 ubuntu 最新版是什麼")
        val empty = publicSearchReturnedNoResults("""{"items": []}""")
        assertTrue(empty)
        assertTrue(publicSearchReturnedNoResults("""{"error": "unavailable"}"""))
        assertEquals(false, publicSearchReturnedNoResults("""{"answer":"A result", "items": []}"""))
        assertEquals(false, publicSearchReturnedNoResults("""{"items": [{"url":"https://example.org"}]}"""))
        assertEquals(false, publicSearchReturnedNoResults("truncated"))
        assertNull(routePublicWebTool(intent, "web_fetch", available, true, searchReturnedNoResults = empty))
        assertNull(routePublicWebTool(intent, "web_fetch", available - PUBLIC_WEB_SEARCH_TOOL, false))
        assertNotNull(routePublicWebTool(intent, "web_fetch", available, true))
        assertNotNull(routePublicWebTool(intent, "web_fetch", available, true, searchReturnedNoResults = empty, fetchMethod = "POST"))
        assertNotNull(routePublicWebTool(intent, "list_installed_apps", available, true, searchReturnedNoResults = empty))
    }

    @Test fun `unnamed shopping platform requires search before app discovery`() {
        val request = "幫我到網路上找 S26 Ultra"
        val intent = classifyPublicWebIntent(request)
        assertEquals(PublicWebIntent.SHOPPING_UNSPECIFIED, intent)
        assertTrue(browserReadingGuidance(request).contains("system browser option"))
        assertNotNull(routePublicWebTool(intent, "list_installed_apps", available, searchAttempted = false))
        assertNull(routePublicWebTool(intent, "list_installed_apps", available, searchAttempted = true))
        assertTrue(browserReadingGuidance("幫我比價").contains("search_web first"))
    }

    @Test fun `unnamed shopping checks for local platforms before opening browser or apps`() {
        val intent = classifyPublicWebIntent("幫我到網路上找 S26 Ultra")
        for (tool in listOf("launch_app", "open_url")) {
            assertNotNull(routePublicWebTool(intent, tool, available, searchAttempted = true))
            assertNull(routePublicWebTool(intent, tool, available, searchAttempted = true, shoppingDiscoveryAttempted = true))
            assertNull(routePublicWebTool(intent, tool, available - SHOPPING_DISCOVERY_TOOL, searchAttempted = true))
        }
    }

    @Test fun `product help and unrelated app actions do not start shopping discovery`() {
        assertEquals(PublicWebIntent.GENERAL, classifyPublicWebIntent("幫我找 iPhone 如何改密碼"))
        assertEquals(PublicWebIntent.GENERAL, classifyPublicWebIntent("打開 LINE 找家庭群組打聲招呼"))
        assertEquals(PublicWebIntent.SHOPPING_UNSPECIFIED, classifyPublicWebIntent("S26 Ultra 哪裡買最便宜"))
        assertEquals(PublicWebIntent.SHOPPING_SPECIFIED, classifyPublicWebIntent("PChome 找 POCO 最新手機"))
    }

    @Test fun `named store starts with model search and respects the platform capability`() {
        val request = "PChome 幫我找 POCO 最新手機 找到後跟老闆談價錢 越低越好"
        val intent = classifyPublicWebIntent(request)
        assertEquals(PublicWebIntent.SHOPPING_SPECIFIED, intent)
        assertTrue(browserReadingGuidance(request).contains("does not support seller chat"))
        assertNotNull(routePublicWebTool(intent, "launch_app", available, searchAttempted = false))
        assertNull(routePublicWebTool(intent, "launch_app", available, searchAttempted = true))
    }

    @Test fun `live viewer rankings require search before opening the app`() {
        val request = "打開 youtube 播放人數最多的直播"
        val intent = classifyPublicWebIntent(request)
        assertEquals(PublicWebIntent.LIVE_RANKING, intent)
        assertTrue(browserReadingGuidance(request).contains("concurrent viewers"))
        assertNotNull(routePublicWebTool(intent, "launch_app", available, searchAttempted = false))
        assertNull(routePublicWebTool(intent, "launch_app", available - PUBLIC_WEB_SEARCH_TOOL, searchAttempted = false))
    }

    @Test fun `editorial and straightforward app requests are general conversation`() {
        assertEquals(PublicWebIntent.GENERAL, classifyPublicWebIntent("翻譯這份最新版 Ubuntu 說明"))
        assertEquals(PublicWebIntent.GENERAL, classifyPublicWebIntent("打開 YouTube 隨便看一個影片然後點讚"))
        assertEquals(PublicWebIntent.GENERAL, classifyPublicWebIntent("幫我打開 Minecraft"))
        assertTrue(browserReadingGuidance("Explain this example URL: https://example.org").contains("quoted a link"))
    }
}
