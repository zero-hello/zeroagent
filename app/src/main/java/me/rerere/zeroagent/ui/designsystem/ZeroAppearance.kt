package me.rerere.zeroagent.ui.designsystem

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

@Stable
internal class ZeroAppearance private constructor(context: Context) {
    private val prefs = context.getSharedPreferences("zero_ui_appearance", Context.MODE_PRIVATE)
    var soundEnabled by mutableStateOf(prefs.getBoolean("sound", true))
        private set

    fun updateSoundPreference(enabled: Boolean) {
        soundEnabled = enabled
        prefs.edit().putBoolean("sound", enabled).apply()
    }

    companion object {
        private var instance: ZeroAppearance? = null

        @Synchronized
        fun get(context: Context): ZeroAppearance = instance ?: ZeroAppearance(context.applicationContext).also {
            instance = it
        }
    }
}

@Composable
internal fun rememberZeroAppearance(): ZeroAppearance {
    val context = LocalContext.current.applicationContext
    return remember(context) { ZeroAppearance.get(context) }
}
