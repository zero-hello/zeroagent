package me.rerere.zeroagent.ui.zeroflow

import androidx.compose.ui.test.assertIsDisplayed
import android.app.Application
import android.os.Environment
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import com.dokar.sonner.rememberToasterState
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import io.pebbletemplates.pebble.PebbleEngine
import java.io.File
import java.lang.reflect.Proxy
import me.rerere.ai.provider.ProviderManager
import me.rerere.tts.model.PlaybackState
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.serialization.json.JsonObject
import me.rerere.zeroagent.AppScope
import me.rerere.zeroagent.R
import me.rerere.zeroagent.Screen
import me.rerere.zeroagent.data.ai.AILoggingManager
import me.rerere.zeroagent.data.ai.mcp.McpManager
import me.rerere.zeroagent.data.agentrun.AgentRun
import me.rerere.zeroagent.data.agentrun.AgentRunDao
import me.rerere.zeroagent.data.agentrun.AgentRunRepository
import me.rerere.zeroagent.data.datastore.Settings
import me.rerere.zeroagent.data.datastore.RECOMMENDED_PROVIDERS
import me.rerere.zeroagent.data.datastore.SettingsStore
import me.rerere.zeroagent.data.db.dao.ManagedFileDAO
import me.rerere.zeroagent.data.db.dao.ScheduledJobDao
import me.rerere.zeroagent.data.db.dao.ScheduledJobRunDao
import me.rerere.zeroagent.data.db.dao.SshHostDao
import me.rerere.zeroagent.data.db.entity.ManagedFileEntity
import me.rerere.zeroagent.data.db.entity.ScheduledJobEntity
import me.rerere.zeroagent.data.db.entity.ScheduledJobRunEntity
import me.rerere.zeroagent.data.db.entity.SshHostEntity
import me.rerere.zeroagent.data.files.FilesManager
import me.rerere.zeroagent.data.files.SkillManager
import me.rerere.zeroagent.data.preferences.TermuxPreferences
import me.rerere.zeroagent.data.repository.FilesRepository
import me.rerere.zeroagent.data.repository.ScheduledJobRepository
import me.rerere.zeroagent.data.repository.ScheduledJobRunRepository
import me.rerere.zeroagent.data.repository.SshHostRepository
import me.rerere.zeroagent.ui.context.LocalNavController
import me.rerere.zeroagent.service.CronJobScheduler
import me.rerere.zeroagent.skills.SkillUrlImporter
import me.rerere.zeroagent.ui.context.LocalSettings
import me.rerere.zeroagent.ui.context.LocalSharedTransitionScope
import me.rerere.zeroagent.ui.context.LocalToaster
import me.rerere.zeroagent.ui.context.LocalTTSState
import me.rerere.zeroagent.ui.context.Navigator
import me.rerere.zeroagent.ui.designsystem.ZeroTheme
import me.rerere.zeroagent.ui.hooks.CustomTtsState
import me.rerere.zeroagent.ui.hooks.writeStringPreference
import me.rerere.zeroagent.ui.pages.chat.ZeroAgentTaskCenterPage
import me.rerere.zeroagent.ui.pages.developer.DeveloperPage
import me.rerere.zeroagent.ui.pages.developer.ZeroUiTestScreen
import me.rerere.zeroagent.ui.pages.extensions.ExtensionsPage
import me.rerere.zeroagent.ui.pages.extensions.PromptPage
import me.rerere.zeroagent.ui.pages.extensions.PromptVM
import me.rerere.zeroagent.ui.pages.extensions.QuickMessagesPage
import me.rerere.zeroagent.ui.pages.extensions.QuickMessagesVM
import me.rerere.zeroagent.ui.pages.extensions.skills.SkillDetailPage
import me.rerere.zeroagent.ui.pages.extensions.skills.SkillDetailVM
import me.rerere.zeroagent.ui.pages.extensions.skills.SkillsPage
import me.rerere.zeroagent.ui.pages.extensions.skills.SkillsVM
import me.rerere.zeroagent.ui.pages.lab.ZeroAgentLabPage
import me.rerere.zeroagent.ui.pages.log.LogPage
import me.rerere.zeroagent.ui.pages.productivity.ModelComparePage
import me.rerere.zeroagent.ui.pages.productivity.DocumentWorkbenchPage
import me.rerere.zeroagent.ui.pages.productivity.VisualAssistPage
import me.rerere.zeroagent.ui.pages.setting.SettingAboutPage
import me.rerere.zeroagent.ui.pages.setting.SettingAccessibilityPage
import me.rerere.zeroagent.ui.pages.setting.SettingFloatingBallPage
import me.rerere.zeroagent.ui.pages.setting.SettingFilesPage
import me.rerere.zeroagent.ui.pages.setting.SettingFunPage
import me.rerere.zeroagent.ui.pages.setting.SettingMcpPage
import me.rerere.zeroagent.ui.pages.setting.SettingModelPage
import me.rerere.zeroagent.ui.pages.setting.SettingNotificationsPage
import me.rerere.zeroagent.ui.pages.setting.SettingPage
import me.rerere.zeroagent.ui.pages.setting.SettingPermissionsPage
import me.rerere.zeroagent.ui.pages.setting.SettingPreferencesGeneralPage
import me.rerere.zeroagent.ui.pages.setting.SettingPreferencesNetworkPage
import me.rerere.zeroagent.ui.pages.setting.SettingPreferencesNotificationPage
import me.rerere.zeroagent.ui.pages.setting.SettingPreferencesThemePage
import me.rerere.zeroagent.ui.pages.setting.SettingPreferencesUIPage
import me.rerere.zeroagent.ui.pages.setting.SettingSearchPage
import me.rerere.zeroagent.ui.pages.setting.SettingProviderDetailPage
import me.rerere.zeroagent.ui.pages.setting.SettingProviderPage
import me.rerere.zeroagent.ui.pages.setting.SettingRootPage
import me.rerere.zeroagent.ui.pages.setting.SettingSearchDetailPage
import me.rerere.zeroagent.ui.pages.setting.SettingSpeechPage
import me.rerere.zeroagent.ui.pages.setting.SettingSshPage
import me.rerere.zeroagent.ui.pages.setting.SettingSshViewModel
import me.rerere.zeroagent.ui.pages.setting.SettingTTSPage
import me.rerere.zeroagent.ui.pages.setting.SettingVM
import me.rerere.zeroagent.ui.pages.setting.SettingsSearchPage
import me.rerere.zeroagent.ui.pages.setting.scheduledjobs.ScheduledJobDetailScreen
import me.rerere.zeroagent.ui.pages.setting.scheduledjobs.ScheduledJobsScreen
import me.rerere.zeroagent.ui.pages.setting.scheduledjobs.ScheduledJobsViewModel
import me.rerere.zeroagent.ui.pages.setting.shizuku.SettingShizukuPage
import me.rerere.zeroagent.ui.pages.setting.termux.SettingTermuxPage
import me.rerere.zeroagent.ui.pages.setting.termux.SettingTermuxViewModel
import me.rerere.zeroagent.ui.theme.ColorMode
import me.rerere.zeroagent.ui.theme.LocalDarkMode
import me.rerere.zeroagent.utils.UpdateChecker
import me.rerere.zeroagent.workflow.condition.ContextProvider
import me.rerere.zeroagent.workflow.db.WorkflowDao
import me.rerere.zeroagent.workflow.db.WorkflowEntity
import me.rerere.zeroagent.workflow.db.WorkflowRunDao
import me.rerere.zeroagent.workflow.db.WorkflowRunEntity
import me.rerere.zeroagent.workflow.execution.WorkflowActionRunner
import me.rerere.zeroagent.workflow.execution.WorkflowEngine
import me.rerere.zeroagent.workflow.model.TriggerSpec
import me.rerere.zeroagent.workflow.model.WorkflowAction
import me.rerere.zeroagent.workflow.model.WorkflowDefinition
import me.rerere.zeroagent.workflow.model.WorkflowJson
import me.rerere.zeroagent.workflow.repository.WorkflowRepository
import me.rerere.zeroagent.workflow.secrets.WorkflowSecretsStore
import me.rerere.zeroagent.workflow.ui.WorkflowDetailScreen
import me.rerere.zeroagent.workflow.ui.WorkflowsScreen
import me.rerere.zeroagent.workflow.ui.WorkflowsViewModel
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import me.rerere.zeroagent.data.google.GoogleAccountRepository
import me.rerere.zeroagent.data.google.ConnectorRegistry
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadows.ShadowEnvironment

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "zh-rTW-w393dp-h800dp-mdpi")
class ZeroFlowSettingsScreenshotTest {
    private val compose = createZeroFlowComposeRule()
    @get:Rule val rules = withZeroFlowTestActivity(compose)

    private lateinit var appScope: AppScope
    private lateinit var store: SettingsStore
    private lateinit var settings: SettingVM
    private lateinit var termux: SettingTermuxViewModel
    private lateinit var quickMessagesViewModel: QuickMessagesVM
    private lateinit var promptViewModel: PromptVM
    private lateinit var ssh: SettingSshViewModel
    private lateinit var workflowsViewModel: WorkflowsViewModel
    private lateinit var scheduledJobsViewModel: ScheduledJobsViewModel
    private val scheduledJob = ScheduledJobEntity(
        id = "screenshot-job", name = "整理每週筆記", assistantId = "screenshot-assistant",
        prompt = "將本週待辦事項整理成清單", scheduleType = "cron", enabled = false,
        createdAtMs = 1_750_000_000_000L, cronExpression = "0 9 * * 1", timezone = "Asia/Taipei",
    )

    private val sampleWorkflow = WorkflowDefinition(
        id = "screenshot-workflow",
        name = "整理讀書筆記",
        description = "讀完一章後顯示整理筆記的提醒。",
        enabled = false,
        trigger = TriggerSpec.Manual,
        actions = listOf(WorkflowAction(tool = "show_toast", args = JsonObject(emptyMap()), timeoutSeconds = 10)),
        createdAtMs = 1_750_000_000_000L,
        updatedAtMs = 1_750_000_000_000L,
    )
    private val sampleSkillName = "notes-review"

    @Before
    fun createFixtures() {
        val app = RuntimeEnvironment.getApplication()
        appScope = AppScope()
        val http = OkHttpClient.Builder().addInterceptor { error("Network is disabled in settings screenshots") }.build()
        val files = FilesManager(app, FilesRepository(EmptyManagedFiles), appScope)
        val koin = startKoin {
            modules(module {
                single { appScope }
                single { GoogleAccountRepository(app, appScope) }
                single { ConnectorRegistry(app) }
                single { PebbleEngine.Builder().build() }
                single { SettingsStore(app, get()) }
                single { files }
                single { http }
                single { McpManager(get(), appScope, files) }
                single { AILoggingManager(get(), appScope) }
                single { ProviderManager(http, app) }
                single { AgentRunRepository(readOnlyDao<AgentRunDao>("observeRecent" to flowOf(emptyList<AgentRun>()))) }
                single { UpdateChecker(get(), appScope, apiUrl = "") }
                single { SkillManager(app, get()) }
                viewModel<SkillsVM> {
                    val manager: SkillManager = get()
                    SkillsVM(app, manager, SkillUrlImporter(manager))
                }
                viewModel<SkillDetailVM> { SkillDetailVM(app, get()) }
            })
        }.koin
        store = koin.get()
        val factory = viewModelFactory {
            initializer { SettingVM(store, koin.get(), appScope) }
            initializer { SettingTermuxViewModel(TermuxPreferences(app), appScope) }
            initializer { QuickMessagesVM(store) }
            initializer { PromptVM(store) }
            initializer { SettingSshViewModel(app, SshHostRepository(readOnlyDao<SshHostDao>("getAll" to emptyList<SshHostEntity>()))) }
            initializer {
                val repository = WorkflowRepository(
                    readOnlyDao<WorkflowDao>(
                        "observeAll" to flowOf(emptyList<WorkflowEntity>()),
                        "getById" to WorkflowEntity(
                            id = sampleWorkflow.id,
                            name = sampleWorkflow.name,
                            description = sampleWorkflow.description,
                            enabled = sampleWorkflow.enabled,
                            definitionJson = WorkflowJson.encode(sampleWorkflow),
                            createdAtMs = sampleWorkflow.createdAtMs,
                            updatedAtMs = sampleWorkflow.updatedAtMs,
                        ),
                    ),
                    readOnlyDao<WorkflowRunDao>("lastN" to emptyList<WorkflowRunEntity>()),
                )
                val engine = WorkflowEngine(repository, store, ContextProvider(app), WorkflowActionRunner())
                WorkflowsViewModel(repository, engine, WorkflowSecretsStore(app))
            }
            initializer {
                val repository = ScheduledJobRepository(readOnlyDao<ScheduledJobDao>(
                    "observeAll" to flowOf(listOf(scheduledJob)), "getById" to scheduledJob,
                ))
                val runs = ScheduledJobRunRepository(readOnlyDao<ScheduledJobRunDao>(
                    "getRecent" to emptyList<ScheduledJobRunEntity>(),
                ))
                ScheduledJobsViewModel(repository, runs, CronJobScheduler(app, repository))
            }
        }
        val viewModels = ViewModelProvider.create(compose.activity, factory)
        settings = viewModels[SettingVM::class]
        termux = viewModels[SettingTermuxViewModel::class]
        quickMessagesViewModel = viewModels[QuickMessagesVM::class]
        promptViewModel = viewModels[PromptVM::class]
        ssh = viewModels[SettingSshViewModel::class]
        workflowsViewModel = viewModels[WorkflowsViewModel::class]
        scheduledJobsViewModel = viewModels[ScheduledJobsViewModel::class]
    }

    @After
    fun releaseFixtures() {
        if (::appScope.isInitialized) appScope.cancel()
        stopKoin()
    }

    @Test
    fun settingsHome() {
        compose.activity.writeStringPreference("colorMode", ColorMode.DARK.name)
        capture("settings-home", R.string.settings) { SettingPage(settings, showBackButton = true) }
    }
    @Test fun settingsSearch() = capture("settings-search", R.string.settings_search_page_title) { SettingsSearchPage(settings) }
    @Test fun about() = capture("settings-about", R.string.about_page_title) { SettingAboutPage() }
    @Test fun appearance() = captureAppearance(dark = true)
    @Test fun appearanceLight() = captureAppearance(dark = false)

    private fun captureAppearance(dark: Boolean) = capture(
        name = if (dark) "settings-appearance" else "settings-appearance-light",
        expected = { compose.activity.getString(R.string.zero_appearance_glass) },
        dark = dark,
    ) { SettingPreferencesThemePage(settings) }
    @Test fun general() = capture("settings-general", R.string.setting_page_preferences_general) { SettingPreferencesGeneralPage(settings) }
    @Test fun notificationsPreference() = capture("settings-notifications-preference", R.string.setting_page_preferences_notification) { SettingPreferencesNotificationPage(settings) }
    @Test fun interfacePreference() = capture("settings-interface", R.string.setting_page_preferences_ui) { SettingPreferencesUIPage(settings) }
    @Test fun network() = capture("settings-network", R.string.setting_page_preferences_network) { SettingPreferencesNetworkPage(settings) }
    @Test
    fun accessibility() {
        // The service is absent in this preview. Seed its independent default settings
        // so its recurring status poll starts from a deterministic idle state.
        val current = store.settingsFlow.value
        if (current.init) store.settingsFlow.compareAndSet(current, Settings())
        capture("settings-accessibility", R.string.setting_page_accessibility) { SettingAccessibilityPage(settings) }
    }
    @Test
    @Config(shadows = [ScreenshotStorageEnvironment::class])
    fun permissions() = capture("settings-permissions", R.string.setting_page_permissions) { SettingPermissionsPage() }
    @Test fun notifications() = capture("settings-notifications", R.string.setting_page_notifications) { SettingNotificationsPage() }
    @Test fun searchProviders() = capture("settings-search-providers", R.string.setting_page_search_title) { SettingSearchPage(settings) }
    @Test fun models() = capture("settings-models", R.string.setting_model_page_title) { SettingModelPage(settings) }
    @Test fun floatingBall() = capture("settings-floating-ball", R.string.setting_floating_ball_page_title) { SettingFloatingBallPage(settings) }
    @Test fun funFeatures() = capture("settings-fun", R.string.fun_features) { SettingFunPage() }

    @Test fun providerList() = capture("settings-providers", R.string.setting_provider_page_title) { SettingProviderPage(settings) }
    @Test
    @Config(qualifiers = "zh-rTW-w320dp-h560dp-mdpi")
    fun recommendedProvidersScrollInCompactWindow() = recommendedProviders("settings-recommended-providers-compact")

    @Test
    @Config(qualifiers = "zh-rTW-w960dp-h480dp-land-mdpi")
    fun recommendedProvidersScrollInTabletLandscape() = recommendedProviders("settings-recommended-providers-tablet-landscape")

    private fun recommendedProviders(name: String) = capture(
        name,
        expected = { RECOMMENDED_PROVIDERS.last().name },
        open = {
            val title = compose.activity.getString(R.string.setting_provider_page_recommend)
            compose.onNodeWithContentDescription(title).performClick()
            compose.onNodeWithTag("recommended-providers").performScrollToNode(hasText(RECOMMENDED_PROVIDERS.last().name))
        },
    ) { SettingProviderPage(settings) }

    @Test fun providerDetail() = capture(
        "settings-provider-detail",
        expected = { compose.activity.getString(R.string.provider_reply_basics) },
        open = {
            compose.onNodeWithText(compose.activity.getString(R.string.provider_reply_basics)).assertIsDisplayed()
            compose.onNodeWithText(compose.activity.getString(R.string.setting_provider_page_models)).assertIsDisplayed()
            compose.onNodeWithText(compose.activity.getString(R.string.setting_provider_page_advanced_settings)).assertIsDisplayed()
        },
    ) {
        SettingProviderDetailPage(LocalSettings.current.providers.first().id, settings)
    }
    @Test fun searchProviderDetail() = capture("settings-search-provider-detail", expected = {
        store.settingsFlow.value.searchServices.first().displayName
    }) {
        SettingSearchDetailPage(LocalSettings.current.searchServices.first().id, settings)
    }
    @Test fun mcp() = capture("settings-mcp", R.string.setting_mcp_page_title) { SettingMcpPage(settings) }
    @Test fun rootAccess() = capture("settings-root-access", R.string.zeroagent6s_root_title) { SettingRootPage() }
    @Test fun shizuku() = capture("settings-shizuku", R.string.setting_shizuku_title) { SettingShizukuPage() }
    @Test fun terminal() = capture("settings-terminal", R.string.embedded_terminal_title) { SettingTermuxPage(termux) }
    @Test fun speech() = capture("settings-speech", R.string.zeroagent11_speech_services) { SettingSpeechPage(settings) }
    @Test fun lab() = capture("settings-lab", expected = { "ZeroAgent Lab" }) { ZeroAgentLabPage() }
    @Test
    fun developerOptions() {
        // This screen only reads settings. Stop the asynchronous collector before supplying its fixture.
        appScope.cancel()
        store.settingsFlow.value = Settings(developerMode = true)
        capture("settings-developer", R.string.developer_mode_enabled) { DeveloperPage() }
    }
    @Test fun designShowcase() = capture("settings-design-showcase", R.string.zero_v6_showcase) { ZeroUiTestScreen(onBack = {}) }
    @Test fun fileManagement() = capture("settings-files", R.string.setting_files_page_title) { SettingFilesPage() }
    @Test fun sshHosts() = capture("settings-ssh", R.string.setting_ssh_page_title) { SettingSshPage(ssh) }
    @Test fun ttsProviders() = capture("settings-tts", R.string.setting_tts_page_title) { SettingTTSPage(settings) }
    @Test fun logs() = capture("settings-logs", R.string.zeroagent6s_logs) { LogPage() }
    @Test fun extensions() = capture("settings-extensions", R.string.extensions_page_title) { ExtensionsPage() }
    @Test fun quickMessages() = capture("settings-quick-messages", R.string.assistant_page_quick_messages) { QuickMessagesPage(quickMessagesViewModel) }
    @Test fun prompts() = capture("settings-prompts", R.string.prompt_page_title) { PromptPage(promptViewModel) }
    @Test fun taskCenter() = capture("settings-task-center", R.string.zeroagent6_tasks) { ZeroAgentTaskCenterPage() }
    @Test fun modelComparison() = capture("settings-model-comparison", expected = { "多模型比較" }) { ModelComparePage() }
    @Test fun scheduledJobs() = capture("settings-scheduled-jobs", R.string.setting_page_scheduled_jobs) { ScheduledJobsScreen(scheduledJobsViewModel) }
    @Test fun scheduledJobDetail() = capture("settings-scheduled-job-detail", expected = { scheduledJob.name }) {
        ScheduledJobDetailScreen(scheduledJob.id, scheduledJobsViewModel)
    }
    @Test fun workflows() = capture("settings-workflows", R.string.setting_page_workflows) { WorkflowsScreen(workflowsViewModel) }
    @Test fun skills() = capture("settings-skills", R.string.skills_page_title) { SkillsPage() }
    @Test fun workflowDetail() = capture("settings-workflow-detail", expected = { sampleWorkflow.name }) {
        WorkflowDetailScreen(sampleWorkflow.id, workflowsViewModel)
    }

    @Test
    fun skillDetail() {
        val manager = SkillManager(RuntimeEnvironment.getApplication(), store)
        val folder = manager.getSkillsDir().resolve(sampleSkillName)
        check(folder.mkdir() || folder.isDirectory)
        folder.resolve("SKILL.md").writeText(
            "---\nname: $sampleSkillName\ndescription: 整理讀書筆記\n---\n歸納重點和待查問題。\n",
        )
        folder.resolve("review-notes.md").writeText("先確認來源，再列出本章重點。\n")
        capture("settings-skill-detail", expected = { "review-notes.md" }) { SkillDetailPage(sampleSkillName) }
    }

    @Test fun documentWorkbench() = capture("settings-document-workbench", expected = { "文件與表格工作台" }) { DocumentWorkbenchPage() }
    @Test fun visualAssist() = capture("settings-visual-assist", expected = { "相機與螢幕協助" }) { VisualAssistPage() }

    @Test
    fun modelPrompt() = capture(
        "settings-model-prompt",
        expected = { compose.activity.getString(R.string.setting_model_page_prompt_translation) },
        tab = R.string.setting_model_page_tab_prompt,
    ) { SettingModelPage(settings) }

    @Test
    fun modelPersona() = capture(
        "settings-model-persona",
        expected = { compose.activity.getString(R.string.model_persona_hint) },
        tab = R.string.model_persona_title,
    ) { SettingModelPage(settings) }

    @Test
    @Config(qualifiers = "zh-rTW-w320dp-h560dp-mdpi")
    fun interfacePreferenceWithLargerText() {
        RuntimeEnvironment.setFontScale(1.3f)
        capture("settings-interface-light-compact", R.string.setting_page_preferences_ui, dark = false) {
            SettingPreferencesUIPage(settings)
        }
    }

    private fun capture(name: String, title: Int, dark: Boolean = true, page: @Composable () -> Unit) =
        capture(name, expected = { compose.activity.getString(title) }, dark = dark, page = page)

    @OptIn(ExperimentalRoborazziApi::class, ExperimentalSharedTransitionApi::class)
    private fun capture(
        name: String,
        expected: () -> String,
        dark: Boolean = true,
        tab: Int? = null,
        open: (() -> Unit)? = null,
        page: @Composable () -> Unit,
    ) {
        compose.setContent {
            val currentSettings by store.settingsFlow.collectAsState()
            val nav = remember { Navigator(mutableListOf(Screen.Setting)) }
            val toast = rememberToasterState()
            ZeroTheme.Provide(isDark = dark) {
                CompositionLocalProvider(
                    LocalNavController provides nav,
                    LocalSettings provides currentSettings,
                    LocalToaster provides toast,
                    LocalTTSState provides IdleTts,
                    LocalDarkMode provides dark,
                ) {
                    SharedTransitionLayout(Modifier.fillMaxSize()) {
                        val sharedScope = this
                        AnimatedContent(targetState = !currentSettings.init, label = "Setting screen ready") { ready ->
                            CompositionLocalProvider(
                                LocalSharedTransitionScope provides sharedScope,
                                LocalNavAnimatedContentScope provides this,
                            ) {
                                Box(Modifier.fillMaxSize()) {
                                    if (ready) page()
                                }
                            }
                        }
                    }
                }
            }
        }
        compose.waitUntil(10_000) { !store.settingsFlow.value.init }
        if (tab != null) compose.onNodeWithText(compose.activity.getString(tab)).performClick()
        open?.invoke()
        val label = expected()
        val nodes = compose.onAllNodesWithText(label)
        compose.waitUntil(10_000) {
            nodes.fetchSemanticsNodes(atLeastOneRootRequired = false).indices.any { nodes[it].isDisplayed() }
        }
        val output = System.getProperty("zeroagent.screenshot.dir") ?: return
        val target = File(output, "$name.png")
        require(target.isAbsolute) { "Use an absolute screenshot output directory" }
        target.parentFile.mkdirs()
        if (open == null) compose.onRoot().captureRoboImage(target.absolutePath)
        else captureScreenRoboImage(target.absolutePath)
        check(target.isFile && target.length() > 0) { "No PNG produced at $target" }
    }

    private inline fun <reified T> readOnlyDao(vararg results: Pair<String, Any>): T {
        val methods = results.toMap()
        val type = T::class.java
        return type.cast(Proxy.newProxyInstance(type.classLoader, arrayOf(type)) { _, method, _ ->
            methods[method.name] ?: error("Unexpected ${type.simpleName}.${method.name} during screenshot")
        })
    }

    private object IdleTts : CustomTtsState {
        override val isAvailable = MutableStateFlow(false)
        override val isSpeaking = MutableStateFlow(false)
        override val error = MutableStateFlow<String?>(null)
        override val currentChunk = MutableStateFlow(0)
        override val totalChunks = MutableStateFlow(0)
        override val playbackState = MutableStateFlow(PlaybackState())
        override fun speak(text: String, flushCalled: Boolean) = Unit
        override fun stop() = Unit
        override fun pause() = Unit
        override fun resume() = Unit
        override fun skipNext() = Unit
        override fun fastForward(ms: Long) = Unit
        override fun setSpeed(speed: Float) = Unit
        override fun cleanup() = Unit
    }

    private object EmptyManagedFiles : ManagedFileDAO {
        override suspend fun insert(file: ManagedFileEntity): Long = error("Unexpected file insert")
        override suspend fun update(file: ManagedFileEntity): Unit = error("Unexpected file update")
        override suspend fun getById(id: Long): ManagedFileEntity? = null
        override suspend fun getByPath(relativePath: String): ManagedFileEntity? = null
        override fun listByFolder(folder: String) = flowOf(emptyList<ManagedFileEntity>())
        override suspend fun deleteById(id: Long): Int = error("Unexpected file delete")
        override suspend fun deleteByPath(relativePath: String): Int = error("Unexpected file delete")
        override suspend fun deleteByFolder(folder: String): Int = error("Unexpected file delete")
    }
}

/** Robolectric has no UID backed storage volumes. Render the ungranted permission state. */
@Implements(Environment::class)
class ScreenshotStorageEnvironment : ShadowEnvironment() {
    companion object {
        @JvmStatic
        @Implementation(minSdk = 30)
        fun isExternalStorageManager(): Boolean = false
    }
}
