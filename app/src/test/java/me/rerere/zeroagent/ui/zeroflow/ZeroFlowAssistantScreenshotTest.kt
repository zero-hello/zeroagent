package me.rerere.zeroagent.ui.zeroflow

import android.app.Application
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.work.Configuration
import androidx.work.WorkManager
import com.dokar.sonner.rememberToasterState
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import io.pebbletemplates.pebble.PebbleEngine
import java.io.File
import java.lang.reflect.Proxy
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.flowOf
import me.rerere.ai.core.Tool
import me.rerere.workspace.RootfsInstaller
import me.rerere.workspace.WorkspaceManager
import me.rerere.zeroagent.AppScope
import me.rerere.zeroagent.data.ai.mcp.McpCommonOptions
import me.rerere.zeroagent.data.ai.mcp.McpManager
import me.rerere.zeroagent.data.ai.mcp.McpServerConfig
import me.rerere.zeroagent.data.ai.tools.LocalToolOption
import me.rerere.zeroagent.data.ai.tools.LocalTools
import me.rerere.zeroagent.data.ai.tools.ToolInvocationContext
import me.rerere.zeroagent.data.datastore.DEFAULT_ASSISTANT_ID
import me.rerere.zeroagent.data.datastore.Settings
import me.rerere.zeroagent.data.datastore.SettingsStore
import me.rerere.zeroagent.data.db.dao.ConversationDAO
import me.rerere.zeroagent.data.db.dao.FolderDAO
import me.rerere.zeroagent.data.db.dao.ManagedFileDAO
import me.rerere.zeroagent.data.db.dao.MemoryDAO
import me.rerere.zeroagent.data.db.dao.WorkspaceDAO
import me.rerere.zeroagent.data.db.entity.FolderEntity
import me.rerere.zeroagent.data.db.entity.MemoryEntity
import me.rerere.zeroagent.data.db.entity.WorkspaceEntity
import me.rerere.zeroagent.data.files.FilesManager
import me.rerere.zeroagent.data.files.SkillManager
import me.rerere.zeroagent.data.preferences.ToolApprovalPreferences
import me.rerere.zeroagent.data.repository.FilesRepository
import me.rerere.zeroagent.data.repository.FolderRepository
import me.rerere.zeroagent.data.repository.MemoryRepository
import me.rerere.zeroagent.data.repository.WorkspaceRepository
import me.rerere.zeroagent.R
import me.rerere.zeroagent.Screen
import me.rerere.zeroagent.ui.context.LocalNavController
import me.rerere.zeroagent.ui.context.LocalSettings
import me.rerere.zeroagent.ui.context.LocalToaster
import me.rerere.zeroagent.ui.context.Navigator
import me.rerere.zeroagent.ui.designsystem.ZeroTheme
import me.rerere.zeroagent.ui.pages.assistant.detail.AssistantDetailVM
import me.rerere.zeroagent.ui.pages.assistant.detail.AssistantExtensionsPage
import me.rerere.zeroagent.ui.pages.assistant.detail.AssistantLocalToolPage
import me.rerere.zeroagent.ui.pages.assistant.detail.AssistantMcpPage
import me.rerere.zeroagent.ui.pages.assistant.detail.AssistantMemoryPage
import me.rerere.zeroagent.ui.pages.assistant.detail.AssistantRequestPage
import me.rerere.zeroagent.ui.pages.setting.SettingToolApprovalsPage
import me.rerere.zeroagent.ui.theme.LocalDarkMode
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.runner.RunWith
import org.junit.Test
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.shadow.api.Shadow

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "zh-rTW-w393dp-h800dp-mdpi")
class ZeroFlowAssistantScreenshotTest {
    private val compose = createZeroFlowComposeRule()
    @get:Rule val rules = withZeroFlowTestActivity(compose)

    private lateinit var scope: AppScope
    private lateinit var settingsScope: AppScope
    private lateinit var settingsStore: SettingsStore
    private val assistantId = DEFAULT_ASSISTANT_ID.toString()
    private val memory = "希望用繁體中文回答，摘要放在最前面。"

    @Before
    fun setUp() {
        scope = AppScope()
        val app = RuntimeEnvironment.getApplication()
        settingsScope = AppScope()
        settingsStore = SettingsStore(app, settingsScope)
        val workspace = WorkspaceManager(File(app.filesDir, "assistant-fixture-workspaces"))
        startKoin {
            modules(module {
                single { PebbleEngine.Builder().build() }
                single { settingsStore }
                single { ToolApprovalPreferences(app) }
                single<LocalTools> { Shadow.newInstanceOf(LocalTools::class.java) }
                single { FilesManager(app, FilesRepository(daoFixture<ManagedFileDAO>()), scope) }
                single { SkillManager(app, get()) }
                single {
                    // Render the configured server without starting the network session collector.
                    McpManager(get(), AppScope().also { it.cancel() }, get())
                }
                single {
                    val memoryRows = listOf(MemoryEntity(id = 1, assistantId = assistantId, content = memory))
                    MemoryRepository(daoFixture<MemoryDAO>("getMemoriesOfAssistantFlow" to flowOf(memoryRows)))
                }
                single {
                    WorkspaceRepository(
                        daoFixture<WorkspaceDAO>("listFlow" to flowOf(emptyList<WorkspaceEntity>())),
                        workspace,
                        RootfsInstaller(workspace),
                        get(),
                    )
                }
                single {
                    FolderRepository(
                        daoFixture<FolderDAO>("getFoldersOfAssistant" to flowOf(emptyList<FolderEntity>())),
                        daoFixture<ConversationDAO>(),
                    )
                }
                viewModel<AssistantDetailVM> { params ->
                    AssistantDetailVM(params.get(), get(), get(), get(), get(), get(), get())
                }
            })
        }
    }

    @After
    fun cleanUp() {
        settingsScope.cancel()
        scope.cancel()
        stopKoin()
    }

    @Test
    fun requestEditorShowsHeaderAndBodyControls() {
        compose.setContent { AssistantSurface(Screen.AssistantRequest(assistantId)) { AssistantRequestPage(assistantId) } }
        assertString(R.string.assistant_page_tab_request)
        assertString(R.string.assistant_page_custom_headers)
        assertString(R.string.assistant_page_custom_bodies)
        capture("assistant-request-dark")
    }

    @Test
    fun memoryPageShowsControlsAndExistingMemory() {
        WorkManager.initialize(compose.activity.applicationContext, Configuration.Builder().build())
        compose.setContent { AssistantSurface(Screen.AssistantMemory(assistantId)) { AssistantMemoryPage(assistantId) } }
        compose.onNodeWithText(compose.activity.getString(R.string.assistant_page_global_memory))
            .performScrollTo().assertIsDisplayed()
        capture("assistant-memory-dark")
        compose.waitUntil(timeoutMillis = 5_000) { compose.onAllNodesWithText(memory).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText(memory).performScrollTo().assertIsDisplayed()
        capture("assistant-memory-list-dark")
    }

    @Test
    fun mcpPageShowsEmptyAndConfiguredServerStates() {
        val serverName = "團隊參考資料"
        settingsScope.cancel()
        scope.cancel()
        settingsStore.settingsFlow.value = Settings()
        compose.setContent { AssistantSurface(Screen.AssistantMcp(assistantId)) { AssistantMcpPage(assistantId) } }
        assertString(R.string.assistant_page_tab_mcp)
        capture("assistant-mcp-no-servers-dark")

        val server = McpServerConfig.StreamableHTTPServer(commonOptions = McpCommonOptions(name = serverName, enable = true))
        settingsStore.settingsFlow.value = settingsStore.settingsFlow.value.copy(mcpServers = listOf(server))
        compose.waitUntil(timeoutMillis = 5_000) { compose.onAllNodesWithText(serverName).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText(serverName).assertIsDisplayed()
        assertString(R.string.zeroagent_language_mcp_idle)
        capture("assistant-mcp-configured-dark")
    }

    @Test
    fun extensionsCanSwitchFromQuickMessagesToLorebooks() {
        compose.setContent {
            AssistantSurface(Screen.AssistantInjections(assistantId)) { AssistantExtensionsPage(assistantId) }
        }
        assertString(R.string.assistant_extensions_page_title)
        assertString(R.string.assistant_extensions_page_tab_quick_messages)
        capture("assistant-extensions-dark")
        val lorebooks = compose.activity.getString(R.string.assistant_extensions_page_tab_lorebooks)
        compose.onNodeWithText(lorebooks).assertIsDisplayed().performClick()
        assertString(R.string.assistant_extensions_page_empty_lorebooks)
        capture("assistant-extensions-lorebooks-dark")
    }

    @Test
    @Config(
        qualifiers = "zh-rTW-w393dp-h960dp-mdpi",
        instrumentedPackages = ["me.rerere.zeroagent.data.ai.tools"],
        shadows = [LocalToolInventoryScreenshotShadow::class],
    )
    fun globalApprovalsShowsRulesAndToolInventory() {
        compose.setContent { AssistantSurface(Screen.SettingToolApprovals) { SettingToolApprovalsPage() } }
        assertString(R.string.setting_page_tool_approvals)
        val tool = compose.onNodeWithText(SCREENSHOT_CLOCK_TOOL)
        if (!tool.isDisplayed()) {
            compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText(SCREENSHOT_CLOCK_TOOL))
        }
        tool.assertIsDisplayed()
        capture("settings-tool-approvals-dark")
    }

    @Test
    @Config(
        instrumentedPackages = ["me.rerere.zeroagent.data.ai.tools"],
        shadows = [LocalToolInventoryScreenshotShadow::class, ScreenshotStorageEnvironment::class],
    )
    fun assistantLocalToolsSearchShowsTheSelectedGroup() = verifyLocalTools()

    @Test
    @Config(
        qualifiers = "zh-rTW-w960dp-h480dp-land-mdpi",
        instrumentedPackages = ["me.rerere.zeroagent.data.ai.tools"],
        shadows = [LocalToolInventoryScreenshotShadow::class, ScreenshotStorageEnvironment::class],
    )
    fun localToolsControlsFitTabletLandscape() = verifyLocalTools("-tablet-landscape")

    private fun verifyLocalTools(suffix: String = "") {
        // Seed this UI scenario directly rather than waiting for the DataStore collector.
        settingsScope.cancel()
        val settings = Settings()
        settingsStore.settingsFlow.value = settings.copy(
            assistants = settings.assistants.map { assistant ->
                if (assistant.id == DEFAULT_ASSISTANT_ID) assistant.copy(localTools = listOf(LocalToolOption.TimeInfo))
                else assistant
            },
        )
        compose.setContent { AssistantSurface(Screen.AssistantLocalTool(assistantId)) { AssistantLocalToolPage(assistantId) } }
        assertString(R.string.assistant_page_tab_local_tools)
        assertString(R.string.zeroagent6_select_all_tools)
        assertString(R.string.zeroagent6_clear_all_tools)
        capture("assistant-local-tools$suffix-dark")
        compose.onNode(hasSetTextAction()).performTextInput("fixture")
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodesWithText(SCREENSHOT_CLOCK_TOOL).fetchSemanticsNodes().isNotEmpty()
        }
        val tool = compose.onNodeWithText(SCREENSHOT_CLOCK_TOOL)
        tool.performScrollTo().assertIsDisplayed()
        capture("assistant-local-tools-filtered$suffix-dark")
        val context = compose.activity
        compose.onNodeWithContentDescription(context.getString(R.string.assistant_page_local_tools_collapse)).performClick()
        tool.assertDoesNotExist()
        capture("assistant-local-tools-filtered-collapsed$suffix-dark")
        compose.onNodeWithContentDescription(context.getString(R.string.assistant_page_local_tools_expand)).performClick()
        tool.assertIsDisplayed()
        capture("assistant-local-tools-filtered-reexpanded$suffix-dark")
    }

    @Composable
    private fun AssistantSurface(screen: Screen, content: @Composable () -> Unit) {
        ZeroTheme.Provide(isDark = true) {
            CompositionLocalProvider(
                LocalNavController provides Navigator(mutableListOf(screen)),
                LocalDarkMode provides true,
                LocalSettings provides Settings(),
                LocalToaster provides rememberToasterState(),
                content = content,
            )
        }
    }

    private fun assertString(id: Int) {
        compose.onNodeWithText(compose.activity.getString(id), substring = false).assertIsDisplayed()
    }

    @OptIn(ExperimentalRoborazziApi::class)
    private fun capture(name: String) {
        val output = System.getProperty("zeroagent.screenshot.dir") ?: return
        val target = File(output, "$name.png")
        require(target.isAbsolute) { "Use an absolute screenshot output directory" }
        check(target.parentFile?.let { it.isDirectory || it.mkdirs() } == true)
        captureScreenRoboImage(target.absolutePath)
        check(target.isFile && target.length() > 0) { "No PNG produced at $target" }
    }
}

private inline fun <reified Dao : Any> daoFixture(vararg readResponses: Pair<String, Any>): Dao {
    val responses = readResponses.toMap()
    return Proxy.newProxyInstance(Dao::class.java.classLoader, arrayOf(Dao::class.java)) { _, method, _ ->
        responses[method.name] ?: error("Unexpected ${Dao::class.simpleName}.${method.name} in a screenshot fixture")
    } as Dao
}

private const val SCREENSHOT_CLOCK_TOOL = "fixture_read_clock"

@Implements(value = LocalTools::class, isInAndroidSdk = false)
class LocalToolInventoryScreenshotShadow {
    @Implementation
    fun getTools(
        options: List<LocalToolOption>,
        @Suppress("UNUSED_PARAMETER") invocationContext: ToolInvocationContext,
        disabledToolNames: Set<String>,
    ): List<Tool> = if (LocalToolOption.TimeInfo in options && SCREENSHOT_CLOCK_TOOL !in disabledToolNames) {
        listOf(Tool(name = SCREENSHOT_CLOCK_TOOL, description = "Read the current time") {
            error("Screenshot fixtures only display tools")
        })
    } else {
        emptyList()
    }
}
