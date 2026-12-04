package me.rerere.zeroagent.ui.pages.setting

import me.rerere.zeroagent.ui.components.nav.BackButton
import me.rerere.zeroagent.ui.motion.*
import android.content.ActivityNotFoundException
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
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
import me.rerere.zeroagent.ui.pages.chat.LocalAppDrawer
import me.rerere.zeroagent.ui.components.ui.CardGroup
import me.rerere.zeroagent.ui.context.LocalNavController
import me.rerere.zeroagent.ui.designsystem.ZeroIcons
import me.rerere.zeroagent.ui.hooks.rememberColorMode
import androidx.compose.runtime.saveable.rememberSaveable
import me.rerere.zeroagent.ui.hooks.rememberIsPlayStoreVersion
import me.rerere.zeroagent.ui.theme.CustomColors
import me.rerere.zeroagent.utils.SignedUpdateInstaller
import me.rerere.zeroagent.utils.UiState
import me.rerere.zeroagent.utils.UpdateChecker
import me.rerere.zeroagent.utils.Version
import me.rerere.zeroagent.ui.pages.gettingstarted.hasConfiguredModel
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject
import me.rerere.zeroagent.ui.components.ui.ZeroAgentScaffold as Scaffold

@Composable
fun SettingPage(vm: SettingVM = koinViewModel(), showBackButton: Boolean = false) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val nav = LocalNavController.current
    val appDrawer = LocalAppDrawer.current
    val context = LocalContext.current
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val filesManager: FilesManager = koinInject()
    val isPlayStore = rememberIsPlayStoreVersion()
    val appearance by rememberColorMode()
    val cache = rememberCachePreference()
    var appearanceOpen by rememberSaveable { mutableStateOf(false) }
    var cacheOpen by rememberSaveable { mutableStateOf(false) }
    var cacheSubmitted by remember { mutableStateOf(false) }
    LaunchedEffect(cache.clearing, cache.error, cacheSubmitted) {
        if (cacheSubmitted && !cache.clearing) {
            if (!cache.error) cacheOpen = false
            cacheSubmitted = false
        }
    }
    if (appearanceOpen) AppearanceSheet { appearanceOpen = false }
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
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text(stringResource(R.string.settings)) },
                navigationIcon = {
                    if (showBackButton) {
                        BackButton()
                    } else if (!appDrawer.isPermanent) {
                        IconButton(onClick = appDrawer::open) {
                            Icon(ZeroIcons.Menu, stringResource(R.string.menu))
                        }
                    }
                },
                actions = {
                    IconButton(onClick = { nav.navigate(Screen.SettingsSearch) { launchSingleTop = true } }) {
                        Icon(ZeroIcons.Search, stringResource(R.string.accessibility_search))
                    }
                },
                scrollBehavior = scrollBehavior,
                colors = CustomColors.topBarColors,
            )
        },
    ) { insets ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp, end = 16.dp,
                top = insets.calculateTopPadding() + 8.dp,
                bottom = insets.calculateBottomPadding() + 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            if (!settings.hasConfiguredModel()) item("setup") {
                CardGroup {
                    item(
                        onClick = { nav.navigate(Screen.SettingProvider) { launchSingleTop = true } },
                        leadingContent = { Icon(ZeroIcons.Brain, null) },
                        headlineContent = { Text(stringResource(R.string.setting_page_providers)) },
                        supportingContent = { Text(stringResource(R.string.setting_page_providers_desc)) },
                        trailingContent = { Icon(ZeroIcons.Next, null) },
                    )
                }
            }
            groups.forEach { group ->
                item(group) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        val groupEntries = entries.filter { it.groupRes == group && it.route != Screen.Developer }
                        val motionModifiers = groupEntries.associateWith { Modifier.motionBounds(it.route.toString()) }
                        CardGroup(title = { Text(stringResource(group)) }) {
                            if (group == R.string.setting_page_group_appearance) {
                                item(
                                    onClick = { appearanceOpen = true },
                                    leadingContent = { Icon(ZeroIcons.Sun, null, Modifier.size(22.dp)) },
                                    headlineContent = { Text(stringResource(R.string.zero_settings_appearance)) },
                                    trailingContent = { Text(stringResource(appearanceLabel(appearance))) },
                                )
                            }
                            groupEntries.forEach { entry ->
                                item(
                                    onClick = { nav.navigate(entry.route) { launchSingleTop = true } },
                                    modifier = motionModifiers.getValue(entry),
                                    stackTrailing = false,
                                    leadingContent = { Icon(settingsEntryIcon(entry.route), null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                                    headlineContent = { Text(stringResource(entry.titleRes), Modifier.motionElement("title:${entry.route}")) },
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
                        leadingContent = { Icon(ZeroIcons.Broom, null, Modifier.size(22.dp)) },
                        headlineContent = { Text(stringResource(R.string.doctor_fix_clear_cache)) },
                        trailingContent = { CacheSize(cache.size) },
                    )
                }
            }
            item("share") {
                val shareText = stringResource(R.string.setting_page_share_text)
                val shareTitle = stringResource(R.string.setting_page_share)
                val noShareApp = stringResource(R.string.setting_page_no_share_app)
                TextButton(shapes = ButtonDefaults.shapes(), onClick = {
                    try {
                        context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, shareText)
                        }, shareTitle))
                    } catch (_: ActivityNotFoundException) {
                        Toast.makeText(context, noShareApp, Toast.LENGTH_SHORT).show()
                    }
                }) {
                    Icon(ZeroIcons.Share, null, Modifier.padding(end = 8.dp).size(18.dp))
                    Text(shareTitle)
                }
            }
            if (settings.developerMode) item("developer-options") {
                CardGroup {
                    item(
                        onClick = { nav.navigate(Screen.Developer) { launchSingleTop = true } },
                        leadingContent = { Icon(ZeroIcons.Code, null) },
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
            leadingContent = { Icon(ZeroIcons.Refresh, null) },
            headlineContent = { Text(stringResource(R.string.update_manual_check)) },
            supportingContent = {
                Text(stringResource(status), Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            },
            trailingContent = if (checking) {{ CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp) }} else null,
        )
    }
}

internal fun settingsEntryIcon(route: Screen) = when (route) {
    Screen.SettingHome -> ZeroIcons.Home
    Screen.SettingLauncherIcon -> ZeroIcons.App
    Screen.SettingLanguage -> ZeroIcons.Globe
    Screen.SettingPreferencesTheme -> ZeroIcons.Wave
    Screen.SettingPreferencesUI -> ZeroIcons.Eye
    Screen.SettingPreferencesGeneral -> ZeroIcons.Pointer
    Screen.SettingPreferencesNotification, Screen.SettingNotifications -> ZeroIcons.Bell
    Screen.SettingModels -> ZeroIcons.Sparkle
    Screen.SettingProvider -> ZeroIcons.Brain
    Screen.SettingSearch -> ZeroIcons.Search
    Screen.SettingSpeech -> ZeroIcons.Volume
    Screen.SettingPreferencesNetwork -> ZeroIcons.Globe
    Screen.Assistant -> ZeroIcons.Eye
    is Screen.ModelMemory, is Screen.AssistantMemory -> ZeroIcons.Brain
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
    Screen.SettingFiles -> ZeroIcons.Image
    Screen.SettingDoctor -> ZeroIcons.Tools
    Screen.Log -> ZeroIcons.Book
    Screen.SettingAbout -> ZeroIcons.Heart
    Screen.Developer -> ZeroIcons.Code
    else -> ZeroIcons.Book
}
