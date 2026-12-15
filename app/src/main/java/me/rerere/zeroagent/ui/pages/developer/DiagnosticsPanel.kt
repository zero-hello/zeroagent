package me.rerere.zeroagent.ui.pages.developer

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.FrameMetrics
import android.view.Window
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.neoruaa.glasmio.core.GlassInspection
import kotlinx.coroutines.*
import me.rerere.common.android.LogEntry
import me.rerere.common.android.Logging
import me.rerere.zeroagent.BuildConfig
import me.rerere.zeroagent.data.ai.ApiTraces
import me.rerere.zeroagent.data.datastore.AiLogLevel
import me.rerere.zeroagent.data.datastore.Settings
import me.rerere.zeroagent.ui.components.ui.TopNotice
import me.rerere.zeroagent.ui.designsystem.glass.LocalZeroGlassSettings
import me.rerere.zeroagent.ui.hooks.writeBooleanPreference
import me.rerere.zeroagent.ui.hooks.writeStringPreference
import me.rerere.zeroagent.ui.pages.gettingstarted.*
import me.rerere.zeroagent.utils.CrashHandler

private var showHud by mutableStateOf(false)
private val modeNames = listOf("AGSL Liquid", "RenderEffect", "Legacy")

@Composable
internal fun DiagnosticsHost(settings: Settings) {
    val enabled = settings.developerMode
    val recording = enabled && settings.aiLogLevel != AiLogLevel.OFF
    LaunchedEffect(enabled, recording) {
        ApiTraces.enabled = recording
        if (!recording) ApiTraces.clear()
        if (!enabled) {
            showHud = false
            GlassInspection.bounds.value = false
            GlassInspection.mode = GlassInspection.Mode.Liquid
        }
    }
    if (!enabled || !showHud) return
    val window = LocalActivity.current?.window ?: return
    val view = LocalView.current
    val glass = LocalZeroGlassSettings.current
    var sample by remember { mutableStateOf("等待畫面更新") }
    DisposableEffect(window) {
        var start = System.nanoTime()
        var count = 0
        var duration = 0L
        val listener = Window.OnFrameMetricsAvailableListener { _, frame, _ ->
            val ns = frame.getMetric(FrameMetrics.TOTAL_DURATION)
            if (ns >= 0) { count++; duration += ns }
            val now = System.nanoTime()
            if (now - start >= 500_000_000L && count > 0) {
                sample = "%.1f FPS   %.1f ms   %.1f Hz".format(count * 1e9 / (now - start), duration / count / 1e6, view.display?.refreshRate ?: 0f)
                start = now; count = 0; duration = 0
            }
        }
        window.addOnFrameMetricsAvailableListener(listener, Handler(Looper.getMainLooper()))
        onDispose { window.removeOnFrameMetricsAvailableListener(listener) }
    }
    val tier = when {
        !glass.enabled -> "Legacy"
        Build.VERSION.SDK_INT < 33 -> "RenderEffect"
        else -> modeNames[GlassInspection.mode.ordinal]
    }
    val hdr = window.colorMode == android.content.pm.ActivityInfo.COLOR_MODE_HDR && view.display?.isHdr == true
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopEnd) {
        Text("$sample\nAPI ${Build.VERSION.SDK_INT} · $tier · ${(glass.amount * 100).toInt()}% · HDR ${if (hdr) "開" else "關"}",
            Modifier.statusBarsPadding().padding(6.dp).background(Color(0xDE142033), MaterialTheme.shapes.medium).padding(8.dp),
            color = Color(0xFFE8F7FF), fontSize = 11.sp, lineHeight = 15.sp)
    }
}

private val sensitive = Regex("""(?i)(?:https?://\S+|(?:bearer|authorization|token|api[_-]?key|password|secret|cookie)\s*[:= ]+[^\n]+|(?:sk-|AIza|ghp_)[\w-]+|[A-Za-z0-9_-]{32,})""")
private fun redact(text: String) = text.take(16000).replace(sensitive, "[已遮罩]")
private fun exits(context: Context) = buildString {
    CrashHandler.getStackTrace(context)?.let { appendLine(redact(it)) }
    val am = context.getSystemService(ActivityManager::class.java) ?: return@buildString
    am.getHistoricalProcessExitReasons(context.packageName, 0, 12).filter {
        it.reason in listOf(ApplicationExitInfo.REASON_CRASH, ApplicationExitInfo.REASON_CRASH_NATIVE, ApplicationExitInfo.REASON_ANR)
    }.take(4).forEach { event ->
        appendLine("${java.util.Date(event.timestamp)} · ${if (event.reason == ApplicationExitInfo.REASON_ANR) "ANR" else "Crash"}")
        appendLine(redact(event.description.orEmpty()))
        if (event.reason == ApplicationExitInfo.REASON_ANR) try {
            event.traceInputStream?.bufferedReader()?.use { reader ->
                reader.lineSequence().take(160).filter { it.trimStart().startsWith("at ") }.take(40).forEach { appendLine(redact(it)) }
            }
        } catch (_: java.io.IOException) { appendLine("無法讀取系統堆疊") }
    }
}

@Composable
internal fun DiagnosticsPanel(reset: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var tab by remember { mutableIntStateOf(0) }
    var level by remember { mutableIntStateOf(0) }
    var logs by remember { mutableStateOf("") }
    var history by remember { mutableStateOf("") }
    val rows by ApiTraces.rows.collectAsStateWithLifecycle()
    val view = LocalView.current
    val glass = LocalZeroGlassSettings.current
    val window = LocalActivity.current?.window
    val metrics = androidx.compose.ui.platform.LocalConfiguration.current
    val report = """ZeroAgent ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})
${Build.MANUFACTURER} ${Build.MODEL} · Android ${Build.VERSION.RELEASE} / API ${Build.VERSION.SDK_INT}
${Build.SUPPORTED_ABIS.joinToString()} · ${view.width} × ${view.height} · ${metrics.densityDpi} dpi
${view.display?.refreshRate} Hz · HDR display ${view.display?.isHdr} · window mode ${window?.colorMode}
Glasmio ${GlassInspection.mode} · ${glass.enabled} · ${glass.amount} · GPU ${view.isHardwareAccelerated}
Heap ${Runtime.getRuntime().maxMemory() / 1048576} MiB · Free ${context.filesDir.usableSpace / 1048576} MiB"""
    LaunchedEffect(tab, level) {
        if (tab != 1) return@LaunchedEffect
        history = withContext(Dispatchers.IO) {
            try { exits(context.applicationContext) } catch (_: SecurityException) { "系統未授權存取結束紀錄" }
        }
        while (isActive) {
            logs = withContext(Dispatchers.Default) {
                Logging.getRecentLogs().mapNotNull { entry ->
                    val error = entry is LogEntry.RequestLog && (entry.error != null || (entry.responseCode ?: 0) >= 400)
                    val info = when (entry) {
                        is LogEntry.TextLog -> redact("${entry.tag} ${entry.message}")
                        is LogEntry.RequestLog -> "${entry.method} ${entry.responseCode ?: entry.error} ${entry.durationMs} ms"
                    }
                    val severity = if (error || info.contains("exception", true) || info.contains("error", true)) 2 else 1
                    if (level != 0 && level != severity) null else "${java.util.Date(entry.timestamp)} ${if (severity == 2) "ERROR" else "INFO"} $info"
                }.joinToString("\n").take(48000)
            }
            delay(1000)
        }
    }
    val text = when (tab) {
        1 -> (logs + "\n" + if (level == 1) "" else history).trim().ifBlank { "目前沒有符合的紀錄" }
        2 -> rows.joinToString("\n\n") { "${it.endpoint}\nHTTP ${it.status} · ${it.ms} ms · Token ${it.tokens}" }.ifEmpty { if (ApiTraces.enabled) "等待下一筆 AI 請求" else "請開啟下方請求記錄，再傳送 AI 訊息。" }
        else -> report
    }
    var pending by remember { mutableStateOf("") }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) scope.launch {
            try {
                withContext(Dispatchers.IO) { requireNotNull(context.contentResolver.openOutputStream(uri)).bufferedWriter().use { it.write(pending) } }
                TopNotice.post("已匯出診斷資料")
            } catch (e: CancellationException) { throw e } catch (_: Exception) { TopNotice.post("無法寫入所選位置") }
        }
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("即時監測", style = MaterialTheme.typography.titleLarge)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("效能 HUD", Modifier.weight(1f))
            Switch(showHud, { showHud = it })
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Backdrop 取樣邊界", Modifier.weight(1f))
            Switch(GlassInspection.bounds.value, { GlassInspection.bounds.value = it })
        }
        Text("玻璃渲染預覽", style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            GlassInspection.Mode.entries.forEach { mode ->
                FilterChip(GlassInspection.mode == mode, { GlassInspection.mode = mode },
                    { Text(modeNames[mode.ordinal], fontSize = 11.sp) }, enabled = mode != GlassInspection.Mode.Liquid || Build.VERSION.SDK_INT >= 33)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("裝置", "日誌", "AI 請求").forEachIndexed { i, title -> FilterChip(tab == i, { tab = i }, { Text(title) }) }
        }
        if (tab == 1) Row {
            listOf("全部", "INFO", "ERROR").forEachIndexed { i, title -> TextButton({ level = i }, enabled = i != level) { Text(title) } }
        }
        Text(text, Modifier.fillMaxWidth().heightIn(max = 290.dp).verticalScroll(rememberScrollState()), style = MaterialTheme.typography.bodySmall)
        Row {
            TextButton({ context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("ZeroAgent", text)) }) { Text("複製") }
            TextButton({ pending = text; export.launch("ZeroAgent-${listOf("device", "logs", "api")[tab]}.txt") }) { Text("匯出文字檔") }
            if (tab == 2) TextButton({ ApiTraces.clear() }) { Text("清除記錄") }
        }
        Row {
            TextButton({
                context.writeBooleanPreference(ONBOARDING_COMPLETED_KEY, false)
                context.writeBooleanPreference(GETTING_STARTED_SEEN_KEY, false)
                context.writeStringPreference(ONBOARDING_STEP_KEY, OnboardingStep.Welcome.name)
                reset()
            }) { Text("重置並開啟引導") }
            TextButton({ scope.launch {
                val count = withContext(Dispatchers.IO) {
                    context.cacheDir.listFiles().orEmpty().count { file ->
                        file.name !in setOf("photos", "recordings", "verified_updates") &&
                            !java.nio.file.Files.isSymbolicLink(file.toPath()) &&
                            file.canonicalFile.parentFile == context.cacheDir.canonicalFile &&
                            file.lastModified() < System.currentTimeMillis() - 60_000L && file.deleteRecursively()
                    }
                }
                TopNotice.post("已清除 $count 項快取")
            } }) { Text("清除快取") }
        }
    }
}
