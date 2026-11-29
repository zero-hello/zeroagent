package me.rerere.zeroagent.data.ai.tools.local

private val linkPattern = Regex("https?://[^\\s<>]+", RegexOption.IGNORE_CASE)
private val webReadingRequests = listOf(
    "看看網頁", "看看网页", "看一下網頁", "看一下网页", "幫我看看", "帮我看看",
    "網站查", "网站查", "官網", "官网", "比價", "比价", "找商品",
    "visit the", "open this link", "check this site", "read this page", "compare prices",
)

internal fun browserReadingGuidance(userMessage: String): String {
    if (linkPattern.containsMatchIn(userMessage) || webReadingRequests.any { userMessage.contains(it, ignoreCase = true) }) {
        return "For the user's request to look up or read a public web page, prefer browser_open with its known URL before answering. If the user only quoted a link for another purpose, leave it unopened. Use the available page-reading tools after load."
    }
    return "If the user asks to read a public web page, use browser_open when its URL is known."
}
