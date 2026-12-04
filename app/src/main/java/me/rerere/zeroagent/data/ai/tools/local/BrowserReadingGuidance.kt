package me.rerere.zeroagent.data.ai.tools.local

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull


private val linkPattern = Regex("https?://[^\\s<>`]+", RegexOption.IGNORE_CASE)
private val currentRequests = listOf("最新版", "最新版本", "當前版本", "当前版本", "最新消息", "即時新聞", "latest version", "latest release", "current version")
private val lookupRequests = listOf("比價", "比价", "找商品", "網路上找", "网上找", "找手機", "找手机", "幫我找", "帮我找", "compare prices", "find a product", "買", "买", "購買", "购买", "purchase")
private val rankingRequests = listOf("最多人", "人數最多", "人数最多", "most viewers", "most watched")
private val shopPlatforms = listOf("pchome", "momo", "蝦皮", "虾皮", "shopee", "coupang", "酷澎", "露天", "淘寶", "淘宝", "amazon")
private val productPatterns = Regex("(?i)\\b(?:[a-z]{1,5}[- ]?\\d{1,4}\\s+(?:ultra|pro|max|plus)|poco|galaxy|iphone|pixel)\\b|手機|手机|筆電|笔电|價格|价格|商品|比價|比价")
private val productHelp = listOf("怎麼", "怎么", "如何", "維修", "维修", "教學", "教程", "how to", "troubleshoot")
private val explicitShopping = listOf("比價", "比价", "購買", "购买", "哪裡買", "哪里买", "找商品", "compare prices", "purchase", "find a product")
private val pageVerbs = listOf("打開", "打开", "開啟", "开启", "瀏覽", "浏览", "讀取", "读取", "看一下", "看看", "詳細描述", "详细描述", "open", "visit", "read", "browse", "summarize")
private val pageInteraction = listOf("登入", "登录", "填表", "表單", "表单", "login", "log in", "sign in", "fill in", "fill out", "submit", "外部瀏覽器", "外部浏览器", "system browser")
private val editorialPrefix = Regex("(?i)^(?:(?:please|請|请)\\s*)?(?:translate|rewrite|write|explain this example|翻譯|翻译|改寫|改写|撰寫|撰写|解釋這個網址|解释这个网址)")

internal enum class PublicWebIntent {
    GENERAL, READ_LINK, CURRENT_INFORMATION, SHOPPING_UNSPECIFIED, SHOPPING_SPECIFIED, LIVE_RANKING;

    val searchFirst: Boolean get() = this in setOf(CURRENT_INFORMATION, SHOPPING_UNSPECIFIED, SHOPPING_SPECIFIED, LIVE_RANKING)
}

private fun String.hasAny(phrases: List<String>): Boolean = phrases.any { contains(it, ignoreCase = true) }

internal fun classifyPublicWebIntent(userMessage: String): PublicWebIntent {
    val text = userMessage.trim()
    if (editorialPrefix.containsMatchIn(text)) return PublicWebIntent.GENERAL
    val link = linkPattern.find(text)
    if (link != null && text.hasAny(pageInteraction)) return PublicWebIntent.GENERAL
    if (link != null && (text.trim('`').trimEnd('.', '。') == link.value.trimEnd('.', '。') || text.hasAny(pageVerbs))) {
        return PublicWebIntent.READ_LINK
    }
    if (link != null) return PublicWebIntent.GENERAL
    if (text.hasAny(rankingRequests) && text.hasAny(listOf("直播", "livestream", "live stream"))) return PublicWebIntent.LIVE_RANKING
    val namedShop = text.hasAny(shopPlatforms)
    val lookup = text.hasAny(lookupRequests) || (namedShop && text.hasAny(listOf("找", "搜尋", "搜索", "search")))
    val productSupport = text.hasAny(productHelp) && !text.hasAny(explicitShopping)
    if (lookup && !productSupport && productPatterns.containsMatchIn(text)) {
        return if (namedShop) PublicWebIntent.SHOPPING_SPECIFIED else PublicWebIntent.SHOPPING_UNSPECIFIED
    }
    if (text.hasAny(currentRequests)) return PublicWebIntent.CURRENT_INFORMATION
    return PublicWebIntent.GENERAL
}

private val privateSearchText = Regex("(?i)密碼|密码|パスワード|password|passcode|api[ _-]?key|access[ _-]?token|驗證碼|验证码")

internal data class PublicWebPreflight(val toolName: String, val arguments: JsonObject)

internal fun nextPublicWebPreflight(
    text: String,
    available: Set<String>,
    attempted: Set<String>,
): PublicWebPreflight? {
    val intent = classifyPublicWebIntent(text)
    fun needs(name: String) = name in available && name !in attempted
    return when {
        intent.searchFirst && needs(PUBLIC_WEB_SEARCH_TOOL) && !privateSearchText.containsMatchIn(text) -> {
            val query = if (intent == PublicWebIntent.LIVE_RANKING) "YouTube live concurrent viewers leaderboard" else text.trim().take(256)
            PublicWebPreflight(PUBLIC_WEB_SEARCH_TOOL, buildJsonObject { put("query", query) })
        }
        intent == PublicWebIntent.SHOPPING_UNSPECIFIED && needs(SHOPPING_DISCOVERY_TOOL) &&
            (PUBLIC_WEB_SEARCH_TOOL !in available || PUBLIC_WEB_SEARCH_TOOL in attempted) ->
            PublicWebPreflight(SHOPPING_DISCOVERY_TOOL, buildJsonObject { put("category", "shopping") })
        intent == PublicWebIntent.READ_LINK && needs("web_fetch") -> {
            val url = linkPattern.find(text)?.value?.trimEnd('.', ',', '。', '，', '、', ')', '）', ']', '」', '！', '？') ?: return null
            val parsed = url.toHttpUrlOrNull() ?: return null
            if (parsed.username.isNotEmpty() || parsed.password.isNotEmpty() ||
                privateSearchText.containsMatchIn(parsed.query.orEmpty()) ||
                privateSearchText.containsMatchIn(parsed.fragment.orEmpty()) ||
                SensitiveContentDetector.scanUrlQuery(url).isNotEmpty()
            ) return null
            PublicWebPreflight("web_fetch", buildJsonObject {
                put("url", parsed.newBuilder().fragment(null).build().toString())
                put("extract_mode", "article")
            })
        }
        else -> null
    }
}

internal const val PUBLIC_WEB_SEARCH_TOOL = "search_web"
internal const val SHOPPING_DISCOVERY_TOOL = "list_installed_apps"
private val externalAppTools = setOf("open_url", "launch_app", "launch_activity")
internal val publicPageReadTools = setOf("web_fetch", "web_extract")
private val deviceTargets = externalAppTools + setOf(
    "list_installed_apps", "get_app_info", "get_screen", "find_node", "click_node", "set_text", "tap", "swipe", "scroll",
)

internal fun publicSearchReturnedNoResults(text: String): Boolean {
    val result = runCatching { Json.parseToJsonElement(text) as? JsonObject }.getOrNull() ?: return false
    val items = result["items"] as? JsonArray
    val answer = (result["answer"] as? JsonPrimitive)?.contentOrNull
    return (items?.isEmpty() == true && answer.isNullOrBlank()) || (items == null && "error" in result)
}

/** Current-information queries keep device apps untouched, even when web search fails. */
internal fun routePublicWebTool(
    intent: PublicWebIntent,
    toolName: String,
    availableTools: Set<String>,
    searchAttempted: Boolean,
    shoppingDiscoveryAttempted: Boolean = false,
    searchReturnedNoResults: Boolean = false,
    fetchMethod: String = "GET",
): String? = when {
    intent == PublicWebIntent.CURRENT_INFORMATION && toolName in deviceTargets ->
        "Use web evidence for the current information request. No device app operation is needed."
    intent != PublicWebIntent.GENERAL && toolName == "web_fetch" &&
        fetchMethod.trim().uppercase() !in setOf("GET", "HEAD") ->
        "Use only GET or HEAD for public information requests."
    intent == PublicWebIntent.CURRENT_INFORMATION && toolName in publicPageReadTools &&
        PUBLIC_WEB_SEARCH_TOOL in availableTools && !searchReturnedNoResults ->
        "Use background search first. Read a public page if search returns no useful results."
    intent == PublicWebIntent.READ_LINK && toolName in externalAppTools && "web_fetch" in availableTools ->
        "Use web_fetch to read the supplied link. Open an external link only when the user asks to interact with the site."
    intent.searchFirst && PUBLIC_WEB_SEARCH_TOOL in availableTools && !searchAttempted &&
        (toolName in publicPageReadTools || toolName == "scrape_web" || toolName in deviceTargets) ->
        "Call $PUBLIC_WEB_SEARCH_TOOL first to establish current public information before using this tool."
    intent == PublicWebIntent.SHOPPING_UNSPECIFIED && toolName in externalAppTools &&
        SHOPPING_DISCOVERY_TOOL in availableTools && !shoppingDiscoveryAttempted ->
        "Call $SHOPPING_DISCOVERY_TOOL to check for installed shopping apps before opening a platform."
    else -> null
}

internal fun browserReadingGuidance(userMessage: String, searchAvailable: Boolean = true): String {
    val first = if (searchAvailable) "Use $PUBLIC_WEB_SEARCH_TOOL first." else "Public search is unavailable. Explain the gap and use any permitted relevant public sources."
    return when (classifyPublicWebIntent(userMessage)) {
        PublicWebIntent.READ_LINK -> "For the requested linked page, use web_fetch with extract_mode=article. Skip search and app discovery. Continue from next_start_index when needed."
        PublicWebIntent.CURRENT_INFORMATION -> "$first If the public sources answer the question, reply in text without opening another app. If search is unavailable or returns no usable results, read a known public source such as the official release page. Do not scan or launch device apps."
        PublicWebIntent.SHOPPING_UNSPECIFIED -> "$first If list_installed_apps is available, check launcher apps for shopping platforms before opening a platform. When installed candidates exist, use ask_user with one option per installed candidate and a final system browser option. Ask even under Full Access because this is a platform choice. Do not open a platform until the user chooses it. If no candidates are available, read a known public product page, or open the system browser if interaction is requested."
        PublicWebIntent.SHOPPING_SPECIFIED -> "$first Use the named shopping platform and verify the product/model. If the platform does not support seller chat, stop after checking visible discounts and explain the limitation."
        PublicWebIntent.LIVE_RANKING -> "$first Find a current ranking by concurrent viewers. Search-result order and historical view counts are not evidence of live viewer rank. Use a known public ranking page if more detail is necessary. After verifying the leader, call launch_app with package_name=com.google.android.youtube and url set to that exact HTTPS video link. Only fall back to comparing viewer counts in the app if public sources fail."
        PublicWebIntent.GENERAL -> if (linkPattern.containsMatchIn(userMessage) && userMessage.hasAny(pageInteraction)) {
            "For explicit interaction with a website, offer the system link handler with open_url. Never include credentials in a URL."
        } else if (linkPattern.containsMatchIn(userMessage)) {
            "If the user only quoted a link for another purpose, leave it unopened."
        } else if (userMessage.hasAny(listOf("看看網頁", "看看网页", "看一下網頁", "看一下网页", "網站查", "网站查", "check this site", "read this page"))) {
            "For a request to read a public page, use web_fetch when its URL is known."
        } else ""
    }
}
