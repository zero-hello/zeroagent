package me.rerere.zeroagent.data.preferences

import android.content.Context
import android.util.Log
import androidx.webkit.ProfileStore
import androidx.webkit.WebViewFeature
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Discards retired browser preferences and isolates cleanup from other WebView profiles. */
internal object RetiredBrowserData {
    suspend fun clean(context: Context) = withContext(Dispatchers.IO) {
        val state = context.getSharedPreferences("retired_browser_cleanup", Context.MODE_PRIVATE)
        if (state.getBoolean("complete", false)) return@withContext

        val cleaned = runCatching {
            val data = context.dataDir
            val prefs = data.resolve("shared_prefs")
            val stores = listOf("browser_profile_deletions", "agent_browser_scroll")
            val files = listOf(
                context.filesDir.resolve("datastore/browser_prefs.preferences_pb"),
                context.filesDir.resolve("browser-profile"),
            )
            val hasOldBrowserData = files.any(File::exists) || stores.any { prefs.resolve("$it.xml").exists() }
            if (hasOldBrowserData && !deleteProfiles()) return@runCatching false

            val filesRemoved = files.map { file -> !file.exists() || file.deleteRecursively() }.all { it }
            val storesRemoved = stores.map { name ->
                !prefs.resolve("$name.xml").exists() || context.deleteSharedPreferences(name)
            }.all { it }
            filesRemoved && storesRemoved
        }.onFailure { error ->
            if (error is CancellationException) throw error
            Log.w("RetiredBrowserData", "Browser cleanup will be retried", error)
        }.getOrDefault(false)
        if (cleaned) state.edit().putBoolean("complete", true).apply()
    }

    private suspend fun deleteProfiles(): Boolean = withContext(Dispatchers.Main.immediate) {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) return@withContext true
        val store = ProfileStore.getInstance()
        store.allProfileNames.filter { it == "ZeroAgentChromium" || it.startsWith("ZeroAgentChromium_") }
            .map(store::deleteProfile)
            .all { it }
    }
}
