package me.rerere.zeroagent.voice

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import me.rerere.zeroagent.R
import me.rerere.zeroagent.ui.components.ui.Switch
import me.rerere.zeroagent.ui.pages.setting.SettingsDetail
import me.rerere.zeroagent.ui.pages.setting.SettingsGroup
import kotlin.math.roundToInt

@Composable
internal fun VoiceAssistantSettingsPage() {
    val c = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember(c) { VoiceSettings.get(c) }
    val o by prefs.options.collectAsStateWithLifecycle()
    val model by WakeModelStore.status.collectAsStateWithLifecycle()
    val monitor by VoiceGate.monitor.collectAsStateWithLifecycle()
    var role by remember { mutableStateOf(AssistantRole.selected(c)) }
    var permission by remember { mutableStateOf(c.canRecord()) }
    var notice by remember { mutableStateOf("") }
    var preview by remember { mutableStateOf(false) }
    val speech = remember(c) { SystemSpeech(c, c.resources.configuration.locales[0]) { playing, message ->
        preview = playing
        VoiceGate.preview.value = playing
        notice = message.orEmpty()
    } }
    DisposableEffect(speech) { onDispose { speech.close(); VoiceGate.preview.value = false } }
    LifecycleResumeEffect(c) {
        role = AssistantRole.selected(c)
        permission = c.canRecord()
        VoiceGate.owner?.refreshPermission()
        onPauseOrDispose { speech.stop() }
    }
    LaunchedEffect(c) { WakeModelStore.reload(c) }
    var enableAfterGrant by remember { mutableStateOf(false) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
        permission = allowed
        VoiceGate.owner?.refreshPermission()
        if (enableAfterGrant && allowed) prefs.change { copy(standby = true) }
        enableAfterGrant = false
        if (!allowed) notice = "請在應用程式權限中允許麥克風"
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch { WakeModelStore.install(c, uri) }
    }
    SettingsDetail(stringResource(R.string.hey_zero_title)) {
        Section("系統預設數位助理") {
            Text(if (role) "已選用 ZeroAgent" else "尚未選用 ZeroAgent。可使用裝置支援的電源鍵或角落手勢。")
            TextButton(onClick = { AssistantRole.open(c) }) { Text("選擇預設助理") }
            if (!permission) Row {
                TextButton(onClick = { ask.launch(Manifest.permission.RECORD_AUDIO) }) { Text("允許麥克風") }
                TextButton(onClick = { c.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + c.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }) { Text("權限設定") }
            }
        }
        Section("Hey Zero 語音待機") {
            Toggle("離線偵測喚醒詞", o.standby) { enabled ->
                if (enabled && !permission) { enableAfterGrant = true; ask.launch(Manifest.permission.RECORD_AUDIO) }
                else {
                    prefs.change { copy(standby = enabled) }
                    if (!enabled) VoiceGate.owner?.interruptMic()
                }
            }
            Text(when { !o.standby -> "已關閉。系統手勢仍可喚出助理。"
                !role -> "請先設定預設助理"
                !permission -> "尚未允許麥克風"
                !model.ready -> "請先安裝下方離線模型"
                else -> monitor }, style = MaterialTheme.typography.bodySmall)
            Text("待機只在本機比對聲音。喚醒後交由系統語音辨識，文字會送往預設模型。", style = MaterialTheme.typography.bodySmall)
            var threshold by remember(o.threshold) { mutableFloatStateOf(o.threshold.toFloat()) }
            Text("喚醒門檻  ${threshold.roundToInt()}%（聲學分數 ${wakeAcousticThreshold(threshold.roundToInt())}）")
            Slider(threshold, { threshold = it }, valueRange = 65f..75f, steps = 9,
                onValueChangeFinished = { prefs.change { copy(threshold = threshold.roundToInt()) } })
            Toggle("喚醒時強震動", o.vibrate) { value -> prefs.change { copy(vibrate = value) } }
        }
        Section("說完停頓後自動送出") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                VoiceOptions.pauses.forEach { ms -> FilterChip(o.silenceMs == ms, { prefs.change { copy(silenceMs = ms) } }, { Text((ms / 1000f).toString() + " 秒") }) }
            }
        }
        Section("系統朗讀") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(false, true).forEach { male -> FilterChip(o.male == male, { prefs.change { copy(male = male) } }, { Text(if (male) "自然男聲" else "自然女聲") }) }
            }
            Text("語速  " + (o.rate * 100).roundToInt() + "%")
            Slider(o.rate, { rate -> prefs.change { copy(rate = rate) } }, valueRange = .75f..1.35f, steps = 11)
            TextButton(onClick = {
                if (preview) speech.stop() else scope.launch {
                    VoiceGate.preview.value = true
                    VoiceGate.released.first { it }
                    speech.speak(if (c.resources.configuration.locales[0].language == "zh") "你好，我是 Zero。今天需要我做什麼？" else "Hey Zero", o)
                }
            }) { Text(if (preview) "停止試聽" else "試聽") }
            if (notice.isNotEmpty()) Text(notice)
        }
        Section("Sherpa-onnx 離線模型") {
            Text(model.message)
            Text(remember(c) { WakeModelStore.directory(c).absolutePath }, style = MaterialTheme.typography.bodySmall)
            if (model.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            FlowRow {
                TextButton(enabled = !model.busy, onClick = { scope.launch { WakeModelStore.install(c, null) } }) { Text("下載 17 MB") }
                TextButton(enabled = !model.busy, onClick = { importer.launch(arrayOf("*/*")) }) { Text("匯入 .tar.bz2") }
                TextButton(enabled = !model.busy, onClick = { scope.launch { WakeModelStore.reload(c, true) } }) { Text("重新載入") }
            }
        }
    }
}

@Composable private fun Section(title: String, body: @Composable ColumnScope.() -> Unit) {
    Column(SettingsGroup().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        body()
    }
}
@Composable private fun Toggle(label: String, checked: Boolean, change: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = change)
    }
}
