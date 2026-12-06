package me.rerere.zeroagent.data.ai.tools.local

import java.util.Locale

internal enum class ShoppingRelevance(val wireValue: String) {
    RELEVANT("relevant"),
    POSSIBLE("possible"),
    UNRELATED("unrelated"),
}

/** Match launchable applications by product scope, including retailers not known at build time. */
internal fun classifyShoppingApp(packageName: String, label: String): ShoppingRelevance {
    val packageWords = packageName.lowercase(Locale.ROOT).replace('.', ' ').replace('_', ' ')
    val text = "$packageWords ${label.lowercase(Locale.ROOT)}"
    if (nonRetailPattern.containsMatchIn(text)) return ShoppingRelevance.UNRELATED
    if (knownRetailPackagePattern.containsMatchIn(packageWords) ||
        knownRetailBrandPattern.containsMatchIn(packageWords) && knownRetailLabelPattern.containsMatchIn(label)
    ) {
        return ShoppingRelevance.RELEVANT
    }
    // Labels are chosen by app developers. For a recognizable brand without
    // matching package metadata, let the catalog resolve the ambiguity.
    if (knownRetailLabelPattern.containsMatchIn(label)) return ShoppingRelevance.POSSIBLE
    if (explicitRetailPattern.containsMatchIn(text)) return ShoppingRelevance.RELEVANT
    if (retailHintPattern.containsMatchIn(text)) return ShoppingRelevance.POSSIBLE
    return ShoppingRelevance.UNRELATED
}

private val nonRetailPattern = Regex(
    "\\b(?:foodpanda|ubereats|uber eats|restaurant|grocery|loyalty|coupon|wallet|meal)\\b|" +
        "美食卡|美食券|餐飲|餐饮|外送|外卖|點餐|点餐|優惠券|优惠券|電子錢包|电子钱包|會員卡|会员卡|飲食配達",
)
private val knownRetailPackagePattern = Regex(
    "\\b(?:shopee|pchome|coupang|taobao|ruten|mshop|ebay|aliexpress)\\b",
)
private val knownRetailBrandPattern = Regex("\\b(?:samsung|momo)\\b")
private val knownRetailLabelPattern = Regex(
    "shopee|pchome|coupang|taobao|ruten|ebay|aliexpress|" +
        "蝦皮|虾皮|酷澎|淘寶|淘宝|露天市集|momo\\s*購物|momo\\s*购物|三星商城|samsung\\s+shop",
    RegexOption.IGNORE_CASE,
)
private val explicitRetailPattern = Regex(
    "\\b(?:shopping|onlineshopping|marketplace|ecommerce)\\b|網路購物|網上購物|线上购物|購物商城|购物商城|通販",
)
private val retailHintPattern = Regex(
    "\\b(?:shop|store|retail|mall|outlet)\\b|購物|购物|商城|賣場|卖场|旗艦店|旗舰店|ストア",
)
