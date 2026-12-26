package me.rerere.zeroagent.voice
import ui.feice.mochi.basic.MochiProgressBar
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiButtonDefaults

import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import ui.feice.mochi.basic.MochiSlider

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
    val appScope = org.koin.compose.koinInject<me.rerere.zeroagent.AppScope>()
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
        if (!allowed) notice = c.getString(R.string.chrome_allow)
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) WakeModelStore.request(appScope, c, uri)
    }
    SettingsDetail(stringResource(R.string.hey_zero_title)) {
        Section(stringResource(R.string.chrome_role)) {
            Text(if (role) stringResource(R.string.chrome_chosen) else stringResource(R.string.chrome_unchosen))
            MochiButton(
                onClick = { AssistantRole.open(c) },
                style = MochiButtonStyle.Tonal,
                minHeight = MochiButtonDefaults.IconSizeSmall,
                contentPadding = MochiButtonDefaults.BarContentPadding,
            ) { Text(stringResource(R.string.ui_choose_default_assistant)) }
            if (!permission) Row {
                MochiButton(
                    onClick = { ask.launch(Manifest.permission.RECORD_AUDIO) },
                    style = MochiButtonStyle.Tonal,
                    minHeight = MochiButtonDefaults.IconSizeSmall,
                    contentPadding = MochiButtonDefaults.BarContentPadding,
                ) { Text(stringResource(R.string.ui_allow_microphone_access)) }
                MochiButton(
                    onClick = { c.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + c.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) },
                    style = MochiButtonStyle.Tonal,
                    minHeight = MochiButtonDefaults.IconSizeSmall,
                    contentPadding = MochiButtonDefaults.BarContentPadding,
                ) { Text(stringResource(R.string.ui_permission_settings)) }
            }
        }
        Section(stringResource(R.string.chrome_standby)) {
            Toggle(stringResource(R.string.chrome_detect), o.standby) { enabled ->
                if (enabled && !permission) { enableAfterGrant = true; ask.launch(Manifest.permission.RECORD_AUDIO) }
                else {
                    prefs.change { copy(standby = enabled) }
                    if (!enabled) VoiceGate.owner?.interruptMic()
                }
            }
            Text(when { !o.standby -> stringResource(R.string.chrome_standby_off)
                !role -> stringResource(R.string.chrome_set_first)
                !permission -> stringResource(R.string.chrome_mic_needed)
                !model.ready -> stringResource(R.string.chrome_model_needed)
                else -> monitor }, style = MaterialTheme.typography.bodySmall)
            Text(stringResource(R.string.ui_the_wake_word_is_detected_on_your), style = MaterialTheme.typography.bodySmall)
            var threshold by remember(o.threshold) { mutableFloatStateOf(o.threshold.toFloat()) }
            Text(stringResource(R.string.ui_wake_threshold_acoustic_score, threshold.roundToInt(), wakeAcousticThreshold(threshold.roundToInt())))
            MochiSlider(threshold, { threshold = it }, valueRange = 65f..75f, steps = 9,
                onValueChangeFinished = { prefs.change { copy(threshold = threshold.roundToInt()) } })
            Toggle(stringResource(R.string.chrome_vibrate), o.vibrate) { value -> prefs.change { copy(vibrate = value) } }
        }
        Section(stringResource(R.string.chrome_pause)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                VoiceOptions.pauses.forEach { ms -> MochiButton(
                    onClick = { prefs.change { copy(silenceMs = ms) } },
                    modifier = Modifier.semantics { this.selected = o.silenceMs == ms },
                    style = if (o.silenceMs == ms) MochiButtonStyle.Filled else MochiButtonStyle.Tonal,
                    minHeight = MochiButtonDefaults.IconSizeSmall,
                    contentPadding = MochiButtonDefaults.BarContentPadding,
                ) { Text((ms / 1000f).toString() + " " + stringResource(R.string.chrome_seconds)) } }
            }
        }
        Section(stringResource(R.string.chrome_read_aloud)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(false, true).forEach { male -> MochiButton(
                    onClick = { prefs.change { copy(male = male) } },
                    modifier = Modifier.semantics { this.selected = o.male == male },
                    style = if (o.male == male) MochiButtonStyle.Filled else MochiButtonStyle.Tonal,
                    minHeight = MochiButtonDefaults.IconSizeSmall,
                    contentPadding = MochiButtonDefaults.BarContentPadding,
                ) { Text(if (male) stringResource(R.string.chrome_male) else stringResource(R.string.chrome_female)) } }
            }
            Text(stringResource(R.string.chrome_speed) + "  " + (o.rate * 100).roundToInt() + "%")
            MochiSlider(o.rate, { rate -> prefs.change { copy(rate = rate) } }, valueRange = .75f..1.35f, steps = 11)
            MochiButton(
                onClick = {
                if (preview) speech.stop() else scope.launch {
                    VoiceGate.preview.value = true
                    VoiceGate.released.first { it }
                    speech.speak(if (c.resources.configuration.locales[0].language == "zh") "你好，我是 Zero。今天需要我做什麼？" else "Hey Zero", o)
                }
            },
                style = MochiButtonStyle.Tonal,
                minHeight = MochiButtonDefaults.IconSizeSmall,
                contentPadding = MochiButtonDefaults.BarContentPadding,
            ) { Text(if (preview) stringResource(R.string.chrome_stop_sample) else stringResource(R.string.chrome_sample)) }
            if (notice.isNotEmpty()) Text(notice)
        }
        Section(stringResource(R.string.chrome_offline)) {
            Text(model.message)
            Text(remember(c) { WakeModelStore.directory(c).absolutePath }, style = MaterialTheme.typography.bodySmall)
            if (model.phase == WakeModelStore.Phase.Downloading || model.phase == WakeModelStore.Phase.Importing) {
                MochiProgressBar(progress = model.progress, modifier = Modifier.fillMaxWidth())
            } else if (model.busy) MochiProgressBar(Modifier.fillMaxWidth())
            FlowRow {
                if (model.busy) {
                    if (model.phase in listOf(WakeModelStore.Phase.Downloading, WakeModelStore.Phase.Importing, WakeModelStore.Phase.Installing)) MochiButton(
                        onClick = WakeModelStore::cancel,
                        style = MochiButtonStyle.Tonal,
                        minHeight = MochiButtonDefaults.IconSizeSmall,
                        contentPadding = MochiButtonDefaults.BarContentPadding,
                    ) { Text(stringResource(R.string.cancel)) }
                } else MochiButton(
                    onClick = { WakeModelStore.request(appScope, c, null) },
                    style = MochiButtonStyle.Tonal,
                    minHeight = MochiButtonDefaults.IconSizeSmall,
                    contentPadding = MochiButtonDefaults.BarContentPadding,
                ) {
                    Text(if (model.ready) "重新下載（17 MB）" else stringResource(R.string.ui_download_17_mb))
                }
                MochiButton(
                    enabled = !model.busy,
                    onClick = { importer.launch(arrayOf("*/*")) },
                    style = MochiButtonStyle.Tonal,
                    minHeight = MochiButtonDefaults.IconSizeSmall,
                    contentPadding = MochiButtonDefaults.BarContentPadding,
                ) { Text(stringResource(R.string.ui_import_tar_bz2)) }
                MochiButton(
                    enabled = !model.busy,
                    onClick = { appScope.launch { WakeModelStore.reload(c.applicationContext, true) } },
                    style = MochiButtonStyle.Tonal,
                    minHeight = MochiButtonDefaults.IconSizeSmall,
                    contentPadding = MochiButtonDefaults.BarContentPadding,
                ) { Text(stringResource(R.string.ui_reload)) }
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
