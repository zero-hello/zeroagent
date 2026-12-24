package me.rerere.zeroagent.ui.pages.developer

import androidx.compose.ui.semantics.selected
import io.github.neoruaa.glasmio.glass.GlassEmphasis
import io.github.neoruaa.glasmio.ui.GlasmioButton
import io.github.neoruaa.glasmio.ui.GlasmioButtonSize
import me.rerere.zeroagent.ui.designsystem.ZeroSlider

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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlin.math.roundToInt
import me.rerere.zeroagent.diagnostics.DeviceResources
import me.rerere.zeroagent.ui.designsystem.glass.glassIntensityPercent
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.rerere.zeroagent.ui.designsystem.glass.GlassInspection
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
            GlassInspection.intensityOverride.value = null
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
    val strength = GlassInspection.intensityOverride.value ?: glass.amount
    val tier = when {
        !glass.enabled -> "Legacy"
        Build.VERSION.SDK_INT < 33 -> "RenderEffect"
        Build.VERSION.SDK_INT >= 36 && GlassInspection.mode == GlassInspection.Mode.Liquid -> "AGSL · Xfermode"
        else -> modeNames[GlassInspection.mode.ordinal]
    }
    val hdr = window.colorMode == android.content.pm.ActivityInfo.COLOR_MODE_HDR && view.display?.isHdr == true
    BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(8.dp)) {
        val area = constraints
        var card by remember { mutableStateOf(IntSize.Zero) }
        var position by remember(area) { mutableStateOf<Offset?>(null) }
        val right = (area.maxWidth - card.width).coerceAtLeast(0).toFloat()
        val bottom = (area.maxHeight - card.height).coerceAtLeast(0).toFloat()
        val initial by rememberUpdatedState(Offset(right, (bottom - with(androidx.compose.ui.platform.LocalDensity.current) { 104.dp.toPx() }).coerceAtLeast(0f)))
        Text("$sample\nAPI ${Build.VERSION.SDK_INT} · $tier\n液態玻璃強度 ${glassIntensityPercent(strength)}% · HDR ${if (hdr) "開" else "關"}",
            Modifier.onSizeChanged { card = it }.absoluteOffset {
                val p = position ?: initial
                IntOffset(p.x.coerceIn(0f, right).roundToInt(), p.y.coerceIn(0f, bottom).roundToInt())
            }.pointerInput(area) {
                detectDragGestures { change, delta ->
                    change.consume()
                    val p = (position ?: initial) + delta
                    position = Offset(
                        p.x.coerceIn(0f, (area.maxWidth - card.width).coerceAtLeast(0).toFloat()),
                        p.y.coerceIn(0f, (area.maxHeight - card.height).coerceAtLeast(0).toFloat()),
                    )
                }
            }.background(Color(0xDE142033), MaterialTheme.shapes.medium).padding(8.dp),
            color = Color(0xFFE8F7FF), fontSize = 11.sp, lineHeight = 15.sp)
    }
}

private val sensitive = Regex("""(?i)(?:https?://\S+|(?:bearer|authorization|(?:access_)?token|api[_-]?key|password|secret|cookie)["'\s]*[:= ]+[^\n]+|(?:sk-|AIza|gh[pousr]_)[\w-]+|[A-Za-z0-9_-]{32,})""")
internal fun redact(text: String) = text.take(16000).replace(sensitive, "[已遮罩]")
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
internal fun DeveloperToggle(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        me.rerere.zeroagent.ui.components.ui.Switch(checked = checked, onCheckedChange = onChange,
            modifier = Modifier.semantics { contentDescription = title })
    }
}

@Composable
private fun resourceSample(): DeviceResources? {
    val context = LocalContext.current.applicationContext
    val owner = LocalLifecycleOwner.current
    var snapshot by remember { mutableStateOf<DeviceResources?>(null) }
    LaunchedEffect(owner, context) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (isActive) {
                snapshot = withContext(Dispatchers.IO) { DeviceResources.read(context) }
                delay(2000)
            }
        }
    }
    return snapshot
}

private fun DeviceResources.describe(): String {
    val thermal = listOf("正常", "輕度", "中度", "嚴重", "臨界", "緊急", "關機").getOrNull(thermalStatus) ?: "未知"
    val battery = batteryCelsius?.let { "${it} °C" } ?: "無讀值"
    return "可用 RAM ${availableBytes / 1048576} MiB · Heap ${heapBytes / 1048576} MiB\n電池 $battery · 熱節流 $thermal"
}

@Composable
internal fun OpticsPanel() {
    val glass = LocalZeroGlassSettings.current
    val strength = GlassInspection.intensityOverride.value ?: glass.amount
    var override by GlassInspection.intensityOverride
    DeveloperToggle("效能與光學 HUD", showHud) { showHud = it }
    DeveloperToggle("Backdrop 取樣邊界", GlassInspection.bounds.value) { GlassInspection.bounds.value = it }
    Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_rendering_tier), style = MaterialTheme.typography.labelLarge)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        GlassInspection.Mode.entries.forEach { mode ->
            val available = mode != GlassInspection.Mode.Liquid || Build.VERSION.SDK_INT >= 33
            val selected = if (Build.VERSION.SDK_INT < 33 && GlassInspection.mode == GlassInspection.Mode.Liquid)
                GlassInspection.Mode.Standard else GlassInspection.mode
            GlasmioButton(
                onClick = { GlassInspection.mode = mode },
                modifier = Modifier.semantics { this.selected = selected == mode },
                emphasis = if (selected == mode) GlassEmphasis.Prominent else GlassEmphasis.Regular,
                size = GlasmioButtonSize.Small,
                enabled = available,
            ) { Text(modeNames[mode.ordinal], fontSize = 12.sp) }
        }
    }
    DeveloperToggle("覆寫液態玻璃強度 · ${glassIntensityPercent(strength)}%", override != null) { on ->
        override = if (on) glass.amount else null
    }
    if (override != null) {
        ZeroSlider(value = strength, onValueChange = { override = glassIntensityPercent(it) / 100f }, modifier = Modifier.fillMaxWidth())
        Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_only_this_execution_is_valid_restore_the), style = MaterialTheme.typography.bodySmall)
    }
    if (!glass.enabled) Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_glass_is_currently_off), style = MaterialTheme.typography.bodySmall)
    Text(resourceSample()?.describe() ?: "正在讀取裝置資源", style = MaterialTheme.typography.bodySmall)
}

@Composable
internal fun ApiPanel() {
    val rows by ApiTraces.rows.collectAsStateWithLifecycle()
    val text = rows.joinToString("\n\n") {
        "${it.endpoint}\nHTTP ${it.status} · ${it.ms} ms · Token ${it.tokens}\n推理 ${it.reasoning}"
    }.ifEmpty { if (ApiTraces.enabled) "等待下一筆 AI 請求" else "開啟請求記錄後，新的請求會顯示在這裡。" }
    ReportView(text, "api", clear = ApiTraces::clear)
}

@Composable
internal fun ReportView(text: String, name: String, clear: (() -> Unit)? = null) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pending by remember { mutableStateOf("") }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) scope.launch {
            try {
                withContext(Dispatchers.IO) { requireNotNull(context.contentResolver.openOutputStream(uri)).bufferedWriter().use { it.write(pending) } }
                TopNotice.post("已匯出診斷資料")
            } catch (e: CancellationException) { throw e } catch (_: Exception) { TopNotice.post("無法寫入所選位置") }
            finally { pending = "" }
        }
    }
    Text(text, Modifier.fillMaxWidth().heightIn(max = 270.dp).verticalScroll(rememberScrollState()), style = MaterialTheme.typography.bodySmall)
    FlowRow {
        GlasmioButton(size = GlasmioButtonSize.Small, onClick = { context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("ZeroAgent", text)) }) { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_copy)) }
        GlasmioButton(size = GlasmioButtonSize.Small, onClick = { pending = text; export.launch("ZeroAgent-$name.txt") }) { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_export_text_file)) }
        if (clear != null) GlasmioButton(size = GlasmioButtonSize.Small, onClick = clear) { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_clear_history)) }
    }
}


/** Only our process, no READ_LOGS permission or device-wide log capture. */
private fun processLogs(): List<String> {
    val process = try {
        ProcessBuilder("/system/bin/logcat", "--pid=${android.os.Process.myPid()}", "-d", "-t", "180", "-v", "brief", "*:V").start()
    } catch (_: java.io.IOException) { return emptyList() } catch (_: SecurityException) { return emptyList() }
    return try {
        process.inputStream.bufferedReader().useLines { lines ->
            lines.filter { it.length > 2 && it[1] == '/' && it[0] in "VDIWEF" }
                .map { redact(it) }.toList().asReversed()
        }
    } catch (_: java.io.IOException) { emptyList() } finally { process.destroy() }
}

private fun recentLogs(): List<String> = Logging.getRecentLogs().map { entry ->
    when (entry) {
        is LogEntry.TextLog -> "I/${redact(entry.tag)} · ${redact(entry.message)}"
        is LogEntry.RequestLog -> {
            val severity = when {
                entry.error != null || (entry.responseCode ?: 0) >= 500 -> "E"
                (entry.responseCode ?: 0) >= 400 -> "W"
                else -> "I"
            }
            "$severity/HTTP ${entry.method} ${entry.responseCode ?: "失敗"} · ${entry.durationMs ?: 0} ms"
        }
    }
}

internal fun filterDiagnosticLogs(logs: List<String>, level: String, query: String, history: String): String {
    val needle = query.trim()
    val crash = if (history.isBlank()) emptyList() else listOf("E/Crash & ANR\n$history")
    return (crash.asSequence() + logs.asSequence()).filter { line ->
        (level == "全部" || line.startsWith("$level/") || level == "E" && line.startsWith("F/")) && line.contains(needle, ignoreCase = true)
    }.joinToString("\n").take(48000).ifBlank { "目前沒有符合的紀錄" }
}

@Composable
internal fun LogsPanel() {
    val context = LocalContext.current.applicationContext
    val owner = LocalLifecycleOwner.current
    var level by remember { mutableStateOf("全部") }
    var query by remember { mutableStateOf("") }
    var logs by remember { mutableStateOf(emptyList<String>()) }
    var history by remember { mutableStateOf("") }
    val view = LocalView.current
    val window = LocalActivity.current?.window
    val metrics = androidx.compose.ui.platform.LocalConfiguration.current
    val glass = LocalZeroGlassSettings.current
    val strength = GlassInspection.intensityOverride.value ?: glass.amount
    val resources = resourceSample()
    val report = """ZeroAgent ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})
${Build.MANUFACTURER} ${Build.MODEL} · Android ${Build.VERSION.RELEASE} / API ${Build.VERSION.SDK_INT}
${Build.SUPPORTED_ABIS.joinToString()} · ${view.width} × ${view.height} · ${metrics.densityDpi} dpi
${view.display?.refreshRate} Hz · HDR display ${view.display?.isHdr} · window mode ${window?.colorMode}
Glasmio ${GlassInspection.mode} · ${glass.enabled} · 液態玻璃強度 ${glassIntensityPercent(strength)}% · GPU ${view.isHardwareAccelerated}
${resources?.describe().orEmpty()}
Heap 上限 ${Runtime.getRuntime().maxMemory() / 1048576} MiB · 可用儲存 ${context.filesDir.usableSpace / 1048576} MiB"""
    LaunchedEffect(owner, context) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            history = withContext(Dispatchers.IO) {
                try { exits(context) } catch (_: SecurityException) { "系統未授權存取結束紀錄" }
            }
            while (isActive) {
                logs = withContext(Dispatchers.IO) { recentLogs() + processLogs() }
                delay(2000)
            }
        }
    }
    val text = remember(logs, level, query, history) {
        filterDiagnosticLogs(logs, level, query, history)
    }
    OutlinedTextField(query, { query = it }, label = { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_search_logs_or_stack_traces)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        listOf("全部", "V", "D", "I", "W", "E").forEach { key -> GlasmioButton(
            onClick = { level = key },
            modifier = Modifier.semantics { this.selected = level == key },
            emphasis = if (level == key) GlassEmphasis.Prominent else GlassEmphasis.Regular,
            size = GlasmioButtonSize.Small,
        ) { Text(key) } }
    }
    ReportView(text, "logs")
    Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_device_and_environment), style = MaterialTheme.typography.titleMedium)
    ReportView(report, "device")
}

@Composable
internal fun ResetPanel(reset: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    GlasmioButton(size = GlasmioButtonSize.Small, onClick = {
        context.writeBooleanPreference(ONBOARDING_COMPLETED_KEY, false)
        context.writeBooleanPreference(GETTING_STARTED_SEEN_KEY, false)
        context.writeStringPreference(ONBOARDING_STEP_KEY, OnboardingStep.Welcome.name)
        reset()
    }) { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_reset_and_open_the_boot)) }
    GlasmioButton(size = GlasmioButtonSize.Small, onClick = {
        me.rerere.zeroagent.data.local.LocalModelGuard.resetGlassReminder(context)
        TopNotice.post("已恢復本機模型玻璃提醒")
    }) { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_reset_the_machine_model_glass_reminder)) }
    GlasmioButton(size = GlasmioButtonSize.Small, onClick = { scope.launch {
        val count = withContext(Dispatchers.IO) {
            context.cacheDir.listFiles().orEmpty().count { file ->
                file.name !in setOf("photos", "recordings", "verified_updates") &&
                    !java.nio.file.Files.isSymbolicLink(file.toPath()) &&
                    file.canonicalFile.parentFile == context.cacheDir.canonicalFile &&
                    file.lastModified() < System.currentTimeMillis() - 60_000L && file.deleteRecursively()
            }
        }
        TopNotice.post("已清除 $count 項快取")
    } }) { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_clear_cache)) }
}
