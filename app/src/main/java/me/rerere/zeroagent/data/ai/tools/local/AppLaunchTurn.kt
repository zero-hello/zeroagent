package me.rerere.zeroagent.data.ai.tools.local

import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext

/** Original user text for this tool execution only. Tool input cannot set the launch mode. */
internal class AppLaunchTurn(private val request: String, private val chosenShoppingApp: Boolean = false) : AbstractCoroutineContextElement(Key) {
    companion object Key : CoroutineContext.Key<AppLaunchTurn>

    fun modeFor(packageName: String, label: String): AppLaunchMode {
        val text = request.trim().trimEnd('.', '。', '!', '！').trimEnd()
        if (chosenShoppingApp && isShoppingAppPackage(packageName)) return AppLaunchMode.FOLLOW_UP
        val launch = launchPrefix.find(text)
        val targetText = launch?.let { text.substring(it.range.last + 1).trim() } ?: text
        val aliases = appAliases[packageName].orEmpty() + listOf(label.trim(), packageName)
        for (target in aliases.distinct().filter(String::isNotBlank).sortedByDescending(String::length)) {
            if (!targetText.startsWith(target, ignoreCase = true)) continue
            val tail = targetText.drop(target.length).trim()
            if (launch != null && (tail.isBlank() || onlySuffix.matches(tail))) return AppLaunchMode.OPEN_ONLY
            if (automationSuffix.containsMatchIn(tail) || actionPrefix.containsMatchIn(tail)) return AppLaunchMode.FOLLOW_UP
        }
        return AppLaunchMode.UNSPECIFIED
    }
}

internal enum class AppLaunchMode { OPEN_ONLY, FOLLOW_UP, UNSPECIFIED }

private val appAliases = mapOf(
    "com.mojang.minecraftpe" to listOf("Minecraft", "當個創世神", "我的世界"),
    "com.pchome.androidonlineshopping" to listOf("PChome 24h", "PChome"),
    "com.shopee.tw" to listOf("蝦皮購物", "蝦皮", "Shopee"),
    "com.momo.mobile.shopping" to listOf("momo 購物", "momo"),
    "jp.naver.line.android" to listOf("LINE"),
    "com.google.android.youtube" to listOf("YouTube"),
)

private val actionPrefix = Regex(
    "^(?:幫我|帮我|隨便|随便|直接|please\\s+)*(?:找|查|搜|看|播|點|点|讀|读|滑|傳|传|發|发|操作|search\\b|find\\b|play\\b|watch\\b|send\\b)",
    RegexOption.IGNORE_CASE,
)

private val launchPrefix = Regex(
    "^(?:(?:please|just|only)\\s+)*(?:open|launch|start)\\s+(?:the\\s+)?|" +
        "^(?:(?:請幫我|请帮我|幫我|帮我|請|请|只要|只|直接)\\s*)*(?:打開|打开|開啟|开启|啟動|启动)\\s*",
    RegexOption.IGNORE_CASE,
)
private val onlySuffix = Regex("^(?:app|please|for me|即可|就好|就可以|應用程式|应用程序)$", RegexOption.IGNORE_CASE)
private val automationSuffix = Regex(
    "^(?:[，,]?\\s*(?:and|then)\\s+(?:then\\s+)?(?:tap|click|scroll|select|type|navigate|read|search|show|find|go)\\b|" +
        "\\s*[，,、]?\\s*(?:然[後后]|並且|并且|並|并|接[著着]|再)\\s*(?:幫我|帮我)?\\s*" +
        "(?:點|点|滑|選|选|查|找|看|讀|读|輸入|输入|填|操作|前往|截圖|截图))",
    RegexOption.IGNORE_CASE,
)
