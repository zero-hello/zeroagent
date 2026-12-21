package me.rerere.zeroagent.utils

import java.util.Locale

object ZeroAgentLanguagePolicy {
    val supportedTags = listOf("", "en-US", "en-GB", "zh-TW", "zh-HK", "zh-CN", "ja", "ko", "fr", "de", "es", "pt-BR", "pt-PT", "it", "ru", "uk", "pl", "nl", "tr", "ar", "hi", "th", "vi", "id", "ms", "fil", "sv", "cs")

    /** Accept platform language lists and regional/script variants, retaining our resource tags. */
    fun normalize(tag: String): String {
        for (entry in tag.split(',')) {
            val candidate = entry.trim().replace('_', '-')
            supportedTags.firstOrNull { it.isNotEmpty() && it.equals(candidate, ignoreCase = true) }
                ?.let { return it }
            val locale = Locale.forLanguageTag(candidate)
            when (locale.language) {
                "zh" -> return when {
                    locale.country in setOf("HK", "MO") -> "zh-HK"
                    locale.script.equals("Hant", true) || locale.country == "TW" -> "zh-TW"
                    else -> "zh-CN"
                }
                "en" -> return if (locale.country == "GB") "en-GB" else "en-US"
                "pt" -> return if (locale.country == "PT") "pt-PT" else "pt-BR"
                "tl" -> return "fil"
                "in" -> return "id"
                in supportedTags -> if (locale.language.isNotEmpty()) return locale.language
            }
        }
        return ""
    }
}
