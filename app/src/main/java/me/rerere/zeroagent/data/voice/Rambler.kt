package me.rerere.zeroagent.data.voice

import android.content.Context
import android.content.Intent
import android.os.Build
import android.speech.RecognizerIntent

/** Keep lexical uses such as "I like music", "那個人" and "you know the answer" intact. */
object Rambler {
    private const val PREF = "rambler"
    private const val KEY = "remove_fillers"
    fun enabled(context: Context) = context.getSharedPreferences(PREF, Context.MODE_PRIVATE).getBoolean(KEY, true)
    fun setEnabled(context: Context, enabled: Boolean) = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        .edit().putBoolean(KEY, enabled).apply()

    fun configure(intent: Intent, partial: Boolean = true): Intent = intent.apply {
        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, partial)
        if (Build.VERSION.SDK_INT >= 34) {
            putExtra(RecognizerIntent.EXTRA_ENABLE_LANGUAGE_DETECTION, true)
            putExtra(RecognizerIntent.EXTRA_ENABLE_LANGUAGE_SWITCH, RecognizerIntent.LANGUAGE_SWITCH_BALANCED)
        }
    }

    fun clean(context: Context, text: String) = if (enabled(context)) clean(text) else text

    private val unambiguous = Regex("""(?i)(?<![a-z0-9_])(?:u+h+|u+m+|er+m+|h+m+)(?![a-z0-9_])|呃+|嗯+(?!哼)""")
    private val ambiguous = Regex("""(?i)(^|[\s,，、。.!！?？;；:：])(?:那個|那个|就是說|就是说|然後呢|然后呢|阿就|like|you\s+know)(?=[,，、…;；:：]|\s{2,})""")
    private val repeated = Regex("""([,，、;；:：])[ \t]*[,，、;；:： ]+""")
    private val finalPause = Regex("""[,，、;；:：][ \t]*(?=[。！？.!?])""")
    private val noSpace = Regex("""[ \t]+([，。！？、,.;:?!])""")
    private val gap = Regex("""[ \t]{2,}""")
    private val afterCjk = Regex("""([\p{IsHan}，。！？])[ \t]+(?=[\p{IsHan}])""")

    fun clean(text: String): String {
        if (text.isBlank()) return text
        val raw = text.replace(unambiguous, "").replace(ambiguous, "$1")
        if (raw == text) return text
        val stripped = raw.trim().trimStart('，', ',', '、', '…', ' ', '\t')
            .replace(repeated, "$1").replace(finalPause, "").replace(gap, " ").replace(noSpace, "$1").replace(afterCjk, "$1")
        return stripped.takeIf { it.any(Char::isLetterOrDigit) } ?: ""
    }
}
