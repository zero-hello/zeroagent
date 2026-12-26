package me.rerere.zeroagent.data.local
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiButtonDefaults


import android.content.Context
import me.rerere.zeroagent.ui.mochi.ActionDialog as AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import me.rerere.ai.provider.Model
import me.rerere.llamacpp.LlamaCppProvider
import me.rerere.llamacpp.ModelTooLargeException
import me.rerere.zeroagent.data.datastore.SettingsStore
import me.rerere.zeroagent.diagnostics.DeviceResources
import me.rerere.zeroagent.service.ModelLoadingProgress
import me.rerere.zeroagent.ui.hooks.readBooleanPreference
import me.rerere.zeroagent.ui.hooks.writeBooleanPreference
import java.io.File
import java.util.Locale

/** A suspended load has at most one question. Cancellation never grants an override. */
internal object LocalModelGuard {
    private const val IGNORED = "local_model_glass_ignored"
    private class Prompt(val message: String, val glass: Boolean) {
        val choice = CompletableDeferred<Boolean>()
    }
    private val pending = MutableStateFlow<Prompt?>(null)
    private val queue = Mutex()
    private val foreground = MutableStateFlow<Any?>(null)

    fun resetGlassReminder(context: Context) = context.writeBooleanPreference(IGNORED, false)

    private suspend fun ask(prompt: Prompt): Boolean? {
        if (foreground.value == null) return null
        pending.value = prompt
        return try {
            withTimeoutOrNull(120_000) { prompt.choice.await() }
        } finally {
            pending.compareAndSet(prompt, null)
        }
    }

    suspend fun offerGlass(context: Context, store: SettingsStore) = queue.withLock {
        if (foreground.value == null || context.readBooleanPreference(IGNORED)) return@withLock
        val settings = store.settingsFlow.first { !it.init }
        if (!settings.displaySetting.glassEnabled) return@withLock
        when (ask(Prompt("執行本機模型時，關閉液態玻璃可減少圖形負載。選擇忽略後不再提醒，可在開發者選項重置。", true))) {
            true -> store.update { it.copy(displaySetting = it.displaySetting.copy(glassEnabled = false)) }
            false -> context.writeBooleanPreference(IGNORED, true)
            null -> Unit
        }
    }

    class Policy(context: Context, private val store: SettingsStore) : LlamaCppProvider.LoadPolicy {
        private val app = context.applicationContext
        override suspend fun approve(model: Model, file: File): Boolean {
            offerGlass(app, store)
            return queue.withLock {
                val sample = DeviceResources.read(app)
                val check = GgufAdmission.assess(file.length(), model.contextLength, sample.availableBytes,
                    sample.batteryCelsius, sample.thermalStatus)
                if (!check.warning) return@withLock false
                fun gib(bytes: Long) = String.format(Locale.ROOT, "%.2f GiB", bytes / 1073741824.0)
                val warning = buildString {
                    appendLine(model.displayName.ifBlank { model.modelId })
                    appendLine("預估需求　" + gib(check.requiredBytes))
                    appendLine("剩餘 RAM　" + gib(sample.availableBytes))
                    appendLine("電池溫度　" + (sample.batteryCelsius?.let { it.toString() + " °C" } ?: "無法取得"))
                    if (check.tooHot) appendLine("裝置過熱或受熱節流，建議先待裝置降溫。")
                    if (check.memoryLow) appendLine("請改用 Q4_K_M、Q3_K_M 或縮短上下文長度。")
                    append("強制載入可能導致應用程式被系統關閉，僅這一次有效。")
                }
                if (ask(Prompt(warning, false)) != true) throw ModelTooLargeException(warning)
                true
            }
        }
        override fun loading(active: Boolean) {
            if (active) ModelLoadingProgress.start(app) else ModelLoadingProgress.stop(app)
        }
    }

    @Composable
    fun Host() {
        val lifecycle = LocalLifecycleOwner.current.lifecycle
        val owner = remember(lifecycle) { Any() }
        DisposableEffect(lifecycle, owner) {
            // A resumed activity owns the prompt. Disposing a previous window must not
            // dismiss another window's request, even during rotation or an overlay handoff.
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_RESUME -> foreground.value = owner
                    Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_DESTROY -> foreground.compareAndSet(owner, null)
                    else -> Unit
                }
            }
            lifecycle.addObserver(observer)
            onDispose {
                lifecycle.removeObserver(observer)
                foreground.compareAndSet(owner, null)
            }
        }
        val active by foreground.collectAsStateWithLifecycle()
        val prompt by pending.collectAsStateWithLifecycle()
        val current = prompt?.takeIf { active === owner } ?: return
        fun answer(choice: Boolean) {
            if (foreground.value === owner && pending.value === current) current.choice.complete(choice)
        }
        AlertDialog(onDismissRequest = { if (!current.glass) answer(false) },
            title = { Text(if (current.glass) "關閉液態玻璃以提升效能？" else "本機模型載入警告") },
            text = { Text(current.message) },
            confirmButton = { MochiButton(
                onClick = { answer(true) },
                style = MochiButtonStyle.Tonal,
                minHeight = MochiButtonDefaults.IconSizeSmall,
                contentPadding = MochiButtonDefaults.BarContentPadding,
            ) {
                Text(if (current.glass) "關閉液態玻璃" else "強制載入")
            } },
            dismissButton = { MochiButton(
                onClick = { answer(false) },
                style = MochiButtonStyle.Tonal,
                minHeight = MochiButtonDefaults.IconSizeSmall,
                contentPadding = MochiButtonDefaults.BarContentPadding,
            ) {
                Text(if (current.glass) "忽略" else "取消")
            } })
    }
}
