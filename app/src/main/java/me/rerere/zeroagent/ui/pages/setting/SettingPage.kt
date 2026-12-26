package me.rerere.zeroagent.ui.pages.setting
import ui.feice.mochi.basic.MochiActivityIndicator
import ui.feice.mochi.navigation.MochiTitleBar
import ui.feice.mochi.effect.glass.LocalMochiBackdrop

import me.rerere.zeroagent.ui.mochi.BadgeTone

import ui.feice.mochi.basic.MochiIconButton as IconButton
import me.rerere.zeroagent.ui.components.nav.BackButton
import me.rerere.zeroagent.ui.motion.*
import android.content.ActivityNotFoundException
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import me.rerere.zeroagent.BuildConfig
import me.rerere.zeroagent.R
import me.rerere.zeroagent.Screen
import me.rerere.zeroagent.data.files.FilesManager
import me.rerere.zeroagent.ui.components.ui.CardGroup
import me.rerere.zeroagent.ui.context.LocalNavController
import me.rerere.zeroagent.ui.mochi.ZeroAgentMark
import me.rerere.zeroagent.ui.mochi.ZeroIcons
import androidx.compose.runtime.saveable.rememberSaveable
import me.rerere.zeroagent.ui.hooks.rememberIsPlayStoreVersion
import me.rerere.zeroagent.ui.theme.CustomColors
import me.rerere.zeroagent.utils.SignedUpdateInstaller
import me.rerere.zeroagent.utils.UiState
import me.rerere.zeroagent.utils.UpdateChecker
import me.rerere.zeroagent.utils.Version
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject
import me.rerere.zeroagent.ui.mochi.RouteScaffold as Scaffold

@Composable
fun SettingPage(vm: SettingVM = koinViewModel(), showBackButton: Boolean = false) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val nav = LocalNavController.current
    val context = LocalContext.current
    val list = androidx.compose.foundation.lazy.rememberLazyListState()
    val threshold = with(androidx.compose.ui.platform.LocalDensity.current) { 6.dp.roundToPx() }
    val atTop by remember(list, threshold) { derivedStateOf {
        list.firstVisibleItemIndex == 0 && list.firstVisibleItemScrollOffset <= threshold
    } }
    val filesManager: FilesManager = koinInject()
    val isPlayStore = rememberIsPlayStoreVersion()
    val cache = rememberCachePreference()
    var cacheOpen by rememberSaveable { mutableStateOf(false) }
    var cacheSubmitted by remember { mutableStateOf(false) }
    LaunchedEffect(cache.clearing, cache.error, cacheSubmitted) {
        if (cacheSubmitted && !cache.clearing) {
            if (!cache.error) cacheOpen = false
            cacheSubmitted = false
        }
    }
    if (cacheOpen) ClearCacheDialog(cache.clearing, cache.error, { cacheOpen = false }) {
        cacheSubmitted = true
        cache.clear()
    }
    val storage by produceState(-1 to 0L) { value = filesManager.countChatFiles() }
    val entries = remember(settings.developerMode, settings.chatModelId) {
        settingsSearchIndex(settings.developerMode, settings.chatModelId.toString())
    }
    val groups = listOf(
        R.string.setting_page_group_appearance,
        R.string.setting_page_group_models,
        R.string.setting_page_group_assistant,
        R.string.zeroagent_settings_workspace,
        R.string.setting_page_group_device,
        R.string.setting_page_group_data,
    )
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            MochiTitleBar(
                title = if (atTop) "" else stringResource(R.string.settings),
                navigationIcon = {
                    if (showBackButton) {
                        BackButton()
                    }
                },
                actions = {
                    IconButton(onClick = { nav.navigate(Screen.SettingsSearch) { launchSingleTop = true } }) {
                        Icon(ZeroIcons.Search, stringResource(R.string.accessibility_search))
                    }
                },
                backdrop = LocalMochiBackdrop.current,
            )
        },
    ) { insets ->
        LazyColumn(
            state = list,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp, end = 16.dp,
                top = insets.calculateTopPadding() + 8.dp,
                bottom = insets.calculateBottomPadding() + 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            // The large title scrolls as part of the list. It cannot expand over restored rows.
            item("settings-title") {
                Text(stringResource(R.string.settings), style = MaterialTheme.typography.headlineLarge,
                    modifier = Modifier.fillMaxWidth().padding(start = 4.dp).then(if (atTop) Modifier else Modifier
                        .then(Modifier.clearAndSetSemantics { }).graphicsLayer { alpha = 0f }))
            }
            groups.forEach { group ->
                item(group) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        val groupEntries = entries.filter { it.groupRes == group && it.route != Screen.Developer }
                        CardGroup(title = { Text(stringResource(group)) }) {
                            groupEntries.forEach { entry ->
                                item(
                                    onClick = { nav.navigate(entry.route) { launchSingleTop = true } },
                                    stackTrailing = false,
                                    leadingContent = {
                                        if (entry.route == Screen.SettingAbout) ZeroAgentMark(Modifier.size(36.dp))
                                        else SettingsGlyph(settingsEntryIcon(entry.route), settingsTone(entry.route))
                                    },
                                    headlineContent = { Text(stringResource(entry.titleRes)) },
                                    supportingContent = entry.descriptionRes?.let { desc -> {
                                        if (entry.route == Screen.SettingFiles) {
                                            Text(if (storage.first < 0) stringResource(R.string.calculating)
                                                else stringResource(desc, storage.first, storage.second / 1024 / 1024.0))
                                        } else Text(stringResource(desc))
                                    } },
                                    trailingContent = { Icon(ZeroIcons.Next, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.outline) },
                                )
                            }
                        }
                    }
                }
            }
            item("cache") {
                CardGroup {
                    item(
                        onClick = { cacheOpen = true },
                        leadingContent = { SettingsGlyph(ZeroIcons.Broom, BadgeTone.Scarlet) },
                        headlineContent = { Text(stringResource(R.string.doctor_fix_clear_cache)) },
                        trailingContent = { CacheSize(cache.size) },
                    )
                }
            }
            item("share") {
                val shareText = stringResource(R.string.setting_page_share_text)
                val shareTitle = stringResource(R.string.setting_page_share)
                val noShareApp = stringResource(R.string.setting_page_no_share_app)
                CardGroup {
                    item(onClick = {
                    try {
                        context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, shareText)
                        }, shareTitle))
                    } catch (_: ActivityNotFoundException) {
                        me.rerere.zeroagent.ui.components.ui.TopNotice.post(context, noShareApp, Toast.LENGTH_SHORT)
                    }
                    }, leadingContent = { SettingsGlyph(ZeroIcons.Share, BadgeTone.Sky) },
                        headlineContent = { Text(shareTitle) },
                        trailingContent = { Icon(ZeroIcons.Next, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.outline) })
                }
            }
            if (settings.developerMode) item("developer-options") {
                CardGroup {
                    item(
                        onClick = { nav.navigate(Screen.Developer) { launchSingleTop = true } },
                        leadingContent = { SettingsGlyph(ZeroIcons.Code) },
                        headlineContent = { Text(stringResource(R.string.accessibility_developer_options)) },
                        trailingContent = { Icon(ZeroIcons.Next, null) },
                    )
                }
            }
            if (!isPlayStore) item("check-update") { ManualUpdateSetting() }
        }
    }
}

@Composable
private fun ManualUpdateSetting(checker: UpdateChecker = koinInject()) {
    val scope = rememberCoroutineScope()
    var checking by remember { mutableStateOf(false) }
    var status by remember { mutableIntStateOf(R.string.update_manual_description) }
    val check: () -> Unit = {
        if (!checking) {
            checking = true
            status = R.string.update_manual_checking
            scope.launch {
                try {
                    status = when (val result = checker.checkNow(SignedUpdateInstaller::isCompatible)) {
                        is UiState.Success -> when {
                            Version(result.data.version) <= Version(BuildConfig.VERSION_NAME) -> R.string.update_manual_current
                            result.data.newerDownload(BuildConfig.VERSION_NAME, SignedUpdateInstaller::isCompatible) != null -> R.string.update_manual_available
                            else -> R.string.update_manual_no_compatible_apk
                        }
                        else -> R.string.update_manual_failed
                    }
                } finally {
                    checking = false
                }
            }
        }
    }
    CardGroup {
        item(
            onClick = check.takeUnless { checking },
            leadingContent = { SettingsGlyph(ZeroIcons.Refresh, BadgeTone.Lagoon) },
            headlineContent = { Text(stringResource(R.string.update_manual_check)) },
            supportingContent = {
                Text(stringResource(status), Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            },
            trailingContent = if (checking) {{ MochiActivityIndicator(Modifier.size(20.dp)) }} else null,
        )
    }
}

@Composable
internal fun SettingsGlyph(icon: ImageVector, tone: BadgeTone = me.rerere.zeroagent.ui.mochi.badgeTone(icon)) =
    me.rerere.zeroagent.ui.mochi.GlossyBadge(icon, tone = tone)

internal fun settingsTone(route: Screen) = when (route) {
    Screen.SettingHome -> BadgeTone.Cobalt
    Screen.SettingLanguage -> BadgeTone.Lagoon
    Screen.SettingPreferencesTheme -> BadgeTone.Indigo
    Screen.SettingPreferencesUI -> BadgeTone.Lake
    Screen.SettingPreferencesGeneral -> BadgeTone.Amber
    Screen.SettingPreferencesNotification -> BadgeTone.Coral
    Screen.SettingModels -> BadgeTone.Violet
    Screen.SettingProvider -> BadgeTone.Jade
    Screen.SettingSearch -> BadgeTone.Sky
    Screen.VoiceAssistant -> BadgeTone.Aurora
    Screen.SettingSpeech -> BadgeTone.Rose
    Screen.SettingPreferencesNetwork -> BadgeTone.Marine
    Screen.SettingAccessibility -> BadgeTone.Lake
    Screen.SettingFloatingBall -> BadgeTone.Indigo
    Screen.SettingPermissions -> BadgeTone.Pine
    Screen.SettingNotifications -> BadgeTone.Coral
    Screen.SettingTermux -> BadgeTone.Slate
    Screen.SettingRoot -> BadgeTone.Scarlet
    Screen.SettingSsh -> BadgeTone.Jade
    Screen.SettingShizuku -> BadgeTone.Sky
    Screen.Backup -> BadgeTone.Amber
    Screen.SettingFiles -> BadgeTone.Marine
    Screen.SettingDoctor -> BadgeTone.Teal
    Screen.SettingFun -> BadgeTone.Rose
    Screen.SettingMcp -> BadgeTone.Violet
    Screen.SettingWorkflows -> BadgeTone.Jade
    Screen.SettingScheduledJobs -> BadgeTone.Cobalt
    Screen.QuickMessages -> BadgeTone.Lake
    Screen.TaskCenter -> BadgeTone.Indigo
    Screen.Favorite -> BadgeTone.Rose
    Screen.Stats -> BadgeTone.Sky
    Screen.Log -> BadgeTone.Graphite
    else -> me.rerere.zeroagent.ui.mochi.badgeTone(settingsEntryIcon(route))
}

internal fun settingsEntryIcon(route: Screen) = when (route) {
    Screen.SettingHome -> ZeroIcons.Home
    Screen.SettingLanguage -> ZeroIcons.Globe
    Screen.SettingPreferencesTheme -> ZeroIcons.Wave
    Screen.SettingPreferencesUI -> ZeroIcons.Eye
    Screen.SettingPreferencesGeneral -> ZeroIcons.Pointer
    Screen.SettingPreferencesNotification, Screen.SettingNotifications -> ZeroIcons.Bell
    Screen.SettingModels -> ZeroIcons.Sparkle
    Screen.SettingProvider -> ZeroIcons.Brain
    Screen.SettingSearch -> ZeroIcons.Search
    Screen.VoiceAssistant -> ZeroIcons.Mic
    Screen.SettingSpeech -> ZeroIcons.Volume
    Screen.SettingPreferencesNetwork -> ZeroIcons.Globe
    Screen.Assistant -> ZeroIcons.Eye
    is Screen.ModelMemory, is Screen.AssistantMemory -> ZeroIcons.Database
    Screen.Extensions -> ZeroIcons.Box
    Screen.SettingMcp -> ZeroIcons.Puzzle
    Screen.SettingWorkflows -> ZeroIcons.Link
    Screen.SettingScheduledJobs, Screen.TaskCenter -> ZeroIcons.Clock
    Screen.Workspaces -> ZeroIcons.Folder
    Screen.ImageGen -> ZeroIcons.Image
    Screen.Favorite -> ZeroIcons.Heart
    Screen.Stats -> ZeroIcons.Chart
    Screen.SettingAccessibility -> ZeroIcons.Phone
    Screen.SettingFloatingBall -> ZeroIcons.Pointer
    Screen.SettingPermissions, Screen.SettingRoot -> ZeroIcons.Shield
    Screen.SettingShizuku, Screen.SettingTermux -> ZeroIcons.Terminal
    Screen.SettingSsh -> ZeroIcons.Terminal
    Screen.Backup -> ZeroIcons.Database
    Screen.SettingFiles -> ZeroIcons.Folder
    Screen.SettingDoctor -> ZeroIcons.CheckCircle
    Screen.Log -> ZeroIcons.Book
    Screen.Developer -> ZeroIcons.Code
    else -> ZeroIcons.Book
}
