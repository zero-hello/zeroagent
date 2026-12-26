package me.rerere.zeroagent.ui.pages.developer
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiButtonDefaults
import ui.feice.mochi.navigation.MochiTitleBar
import ui.feice.mochi.effect.glass.LocalMochiBackdrop


import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.provider.Settings as AndroidSettings
import android.text.format.DateFormat
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.io.IOException
import java.util.Date
import kotlinx.coroutines.launch
import me.rerere.zeroagent.AppScope
import me.rerere.zeroagent.R
import me.rerere.zeroagent.Screen
import me.rerere.zeroagent.data.ai.AILogging
import me.rerere.zeroagent.data.ai.AILoggingManager
import me.rerere.zeroagent.data.datastore.AiLogLevel
import me.rerere.zeroagent.data.datastore.Settings
import me.rerere.zeroagent.data.datastore.SettingsStore
import me.rerere.zeroagent.ui.components.nav.BackButton
import me.rerere.zeroagent.ui.components.ui.TopNotice
import me.rerere.zeroagent.ui.mochi.RouteScaffold
import me.rerere.zeroagent.ui.context.LocalNavController
import me.rerere.zeroagent.ui.mochi.ContentCard
import me.rerere.zeroagent.ui.motion.routeTransition
import me.rerere.zeroagent.utils.plus
import org.koin.compose.koinInject

private enum class Section(val title: String, val hint: String) {
    Optics("光學與效能", "玻璃調校、即時 HUD 與裝置資源"),
    Network("網路與模型", "API 延遲、推理參數與 Token"),
    Tools("工具與自動化", "工具目錄、執行測試與調用紀錄"),
    Logs("日誌與診斷", "即時日誌、Crash、ANR 與診斷匯出"),
    Reset("狀態與重置", "首次引導、模型提醒與快取"),
}

@Composable
fun DeveloperPage() {
    var showcase by rememberSaveable { mutableStateOf(false) }
    AnimatedContent(showcase, transitionSpec = { routeTransition(targetState, enabled = true) }, label = "Developer tools") { show ->
        if (show) ZeroUiTestScreen { showcase = false } else DeveloperSections { showcase = true }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DeveloperSections(openShowcase: () -> Unit) {
    val store: SettingsStore = koinInject()
    val diagnostics: AILoggingManager = koinInject()
    val appScope: AppScope = koinInject()
    val settings by store.settingsFlow.collectAsStateWithLifecycle()
    val nav = LocalNavController.current
    val context = LocalContext.current
    val app = context.applicationContext
    var expanded by rememberSaveable { mutableIntStateOf(Section.Optics.ordinal) }
    fun save(after: () -> Unit = {}, update: (Settings) -> Settings) {
        appScope.launch {
            try {
                store.update(update)
                after()
            } catch (_: IOException) { TopNotice.post(app.getString(R.string.developer_save_failed)) }
        }
    }
    RouteScaffold(topBar = {
        MochiTitleBar(
            title = stringResource(R.string.accessibility_developer_options),
            navigationIcon = { BackButton() },
            backdrop = LocalMochiBackdrop.current,
        )
    }) { insets ->
        if (settings.developerMode) LazyColumn(
            modifier = Modifier.fillMaxSize().imePadding(),
            contentPadding = insets + PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Section.entries.forEach { section ->
                item(key = section.name) {
                    val open = section.ordinal == expanded
                    ContentCard(modifier = Modifier.fillMaxWidth().animateItem()) {
                        Column {
                            Row(Modifier.fillMaxWidth().clickable { expanded = if (open) -1 else section.ordinal }
                                .semantics { stateDescription = if (open) "已展開" else "已收合" }.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(section.title, style = MaterialTheme.typography.titleMedium)
                                    Text(section.hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(if (open) "−" else "+", style = MaterialTheme.typography.titleLarge)
                            }
                            AnimatedVisibility(open) {
                                Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    when (section) {
                                        Section.Optics -> {
                                            OpticsPanel()
                                            MochiButton(
                                                onClick = openShowcase,
                                                style = MochiButtonStyle.Tonal,
                                                minHeight = MochiButtonDefaults.IconSizeSmall,
                                                contentPadding = MochiButtonDefaults.BarContentPadding,
                                            ) { Text(stringResource(R.string.zero_v6_showcase)) }
                                        }
                                        Section.Network -> {
                                            DeveloperToggle(stringResource(R.string.developer_record_requests), settings.aiLogLevel != AiLogLevel.OFF) { on ->
                                                save(after = { if (!on) diagnostics.clearLogs() }) {
                                                    it.copy(aiLogLevel = if (on) AiLogLevel.INFO else AiLogLevel.OFF)
                                                }
                                            }
                                            ApiPanel()
                                            GenerationPanel(settings, diagnostics) { update -> save(update = update) }
                                            MochiButton(
                                                onClick = { nav.navigate(Screen.Log) },
                                                style = MochiButtonStyle.Tonal,
                                                minHeight = MochiButtonDefaults.IconSizeSmall,
                                                contentPadding = MochiButtonDefaults.BarContentPadding,
                                            ) { Text(stringResource(R.string.setting_page_request_logs)) }
                                        }
                                        Section.Tools -> ToolInspector()
                                        Section.Logs -> {
                                            LogsPanel()
                                            MochiButton(
                                                onClick = { nav.navigate(Screen.SettingDoctor) },
                                                style = MochiButtonStyle.Tonal,
                                                minHeight = MochiButtonDefaults.IconSizeSmall,
                                                contentPadding = MochiButtonDefaults.BarContentPadding,
                                            ) { Text(stringResource(R.string.setting_page_doctor)) }
                                        }
                                        Section.Reset -> {
                                            ResetPanel { nav.navigate(Screen.GettingStarted) }
                                            MochiButton(
                                                onClick = {
                                                try { context.startActivity(Intent(AndroidSettings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                                    Uri.fromParts("package", context.packageName, null))) }
                                                catch (_: ActivityNotFoundException) { TopNotice.post(app.getString(R.string.developer_settings_unavailable)) }
                                            },
                                                style = MochiButtonStyle.Tonal,
                                                minHeight = MochiButtonDefaults.IconSizeSmall,
                                                contentPadding = MochiButtonDefaults.BarContentPadding,
                                            ) { Text(stringResource(R.string.developer_android_app_settings)) }
                                            DeveloperToggle(stringResource(R.string.developer_mode_enabled), true) { on ->
                                                if (!on) {
                                                    save(after = diagnostics::clearLogs) { it.copy(developerMode = false) }
                                                    nav.popBackStack()
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GenerationPanel(settings: Settings, diagnostics: AILoggingManager, save: ((Settings) -> Settings) -> Unit) {
    val options = settings.developerDisplayOptions
    val logs by diagnostics.getLogs().collectAsStateWithLifecycle()
    val requests = remember(logs) { logs.filterIsInstance<AILogging.Generation>() }
    val context = LocalContext.current
    val timeFormat = remember(context) { DateFormat.getTimeFormat(context) }
    DeveloperToggle(stringResource(R.string.developer_show_requests), options.showRequests) { on ->
        save { it.copy(developerDisplayOptions = it.developerDisplayOptions.copy(showRequests = on)) }
    }
    if (!options.showRequests) return
    DeveloperToggle(stringResource(R.string.developer_only_streaming), options.onlyStreaming) { on ->
        save { it.copy(developerDisplayOptions = it.developerDisplayOptions.copy(onlyStreaming = on)) }
    }
    DeveloperToggle(stringResource(R.string.developer_show_request_time), options.showRequestTime) { on ->
        save { it.copy(developerDisplayOptions = it.developerDisplayOptions.copy(showRequestTime = on)) }
    }
    Text(stringResource(R.string.developer_request_counts, requests.size, requests.count { it.stream }))
    requests.asReversed().filter { !options.onlyStreaming || it.stream }.take(20).forEach { request ->
        val details = stringResource(R.string.developer_request_details, request.inputMessageCount, request.availableToolCount)
        Text(if (options.showRequestTime) "$details · ${timeFormat.format(Date(request.timestampMillis))}" else details,
            style = MaterialTheme.typography.bodySmall)
    }
    if (requests.isNotEmpty()) MochiButton(
        onClick = diagnostics::clearLogs,
        style = MochiButtonStyle.Tonal,
        minHeight = MochiButtonDefaults.IconSizeSmall,
        contentPadding = MochiButtonDefaults.BarContentPadding,
    ) { Text(stringResource(R.string.developer_clear_requests)) }
}
