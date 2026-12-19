package me.rerere.zeroagent.ui.zeroflow

import android.app.Application
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation3.runtime.NavKey
import androidx.room.Room
import me.rerere.zeroagent.ui.components.ui.rememberToasterState
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.pebbletemplates.pebble.PebbleEngine
import java.io.File
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.serialization.encodeToString
import me.rerere.zeroagent.AppScope
import me.rerere.zeroagent.R
import me.rerere.zeroagent.Screen
import me.rerere.zeroagent.data.datastore.Settings
import me.rerere.zeroagent.data.datastore.SettingsStore
import me.rerere.zeroagent.data.agentrun.AgentRunRepository
import me.rerere.zeroagent.data.db.AppDatabase
import me.rerere.zeroagent.data.db.dao.FavoriteDAO
import me.rerere.zeroagent.data.db.entity.FavoriteEntity
import me.rerere.zeroagent.data.db.fts.MessageFtsManager
import me.rerere.zeroagent.data.favorite.NodeFavoriteAdapter
import me.rerere.zeroagent.data.model.FavoriteMeta
import me.rerere.zeroagent.data.model.FavoriteType
import me.rerere.zeroagent.data.model.NodeFavoriteRef
import me.rerere.zeroagent.data.files.FilesManager
import me.rerere.zeroagent.data.repository.ConversationRepository
import me.rerere.zeroagent.data.repository.FavoriteRepository
import me.rerere.zeroagent.data.repository.FilesRepository
import me.rerere.zeroagent.data.usage.UsageLedger
import me.rerere.zeroagent.data.usage.UsageLedgerDatabase
import me.rerere.zeroagent.ui.components.webview.WebViewContentCache
import me.rerere.zeroagent.ui.context.LocalNavController
import me.rerere.zeroagent.ui.context.LocalSettings
import me.rerere.zeroagent.ui.context.LocalToaster
import me.rerere.zeroagent.ui.context.Navigator
import me.rerere.zeroagent.ui.designsystem.ZeroTheme
import me.rerere.zeroagent.ui.pages.debug.DebugPage
import me.rerere.zeroagent.ui.pages.debug.DebugVM
import me.rerere.zeroagent.ui.pages.extensions.PromptPage
import me.rerere.zeroagent.ui.pages.extensions.PromptVM
import me.rerere.zeroagent.ui.pages.extensions.workspace.WorkspaceTerminalPage
import me.rerere.zeroagent.ui.pages.extensions.workspace.WorkspaceTerminalSessionManager
import me.rerere.zeroagent.ui.pages.favorite.FavoritePage
import me.rerere.zeroagent.ui.pages.favorite.FavoriteVM
import me.rerere.zeroagent.ui.pages.productivity.AutoModelPage
import me.rerere.zeroagent.ui.pages.productivity.ConversationLinksPage
import me.rerere.zeroagent.ui.pages.productivity.ProductivityPage
import me.rerere.zeroagent.ui.pages.productivity.ProjectsPage
import me.rerere.zeroagent.ui.pages.share.handler.ShareHandlerPage
import me.rerere.zeroagent.ui.pages.share.handler.ShareHandlerVM
import me.rerere.zeroagent.ui.pages.stats.AppStats
import me.rerere.zeroagent.ui.pages.stats.StatsPage
import me.rerere.zeroagent.ui.pages.stats.StatsVM
import me.rerere.zeroagent.ui.pages.webview.WebViewPage
import me.rerere.zeroagent.ui.theme.LocalDarkMode
import me.rerere.zeroagent.utils.JsonInstant
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.uuid.Uuid

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "zh-rTW-w393dp-h800dp-mdpi")
class ZeroFlowUtilityScreenshotTest {
    private val compose = createZeroFlowComposeRule()
    @get:Rule val rules = withZeroFlowTestActivity(compose)

    private lateinit var scope: AppScope
    private lateinit var store: SettingsStore
    private lateinit var database: AppDatabase
    private lateinit var client: HttpClient
    private var usageDatabase: UsageLedgerDatabase? = null
    private lateinit var conversations: ConversationRepository

    @Before
    fun setUp() {
        scope = AppScope()
        val app = RuntimeEnvironment.getApplication()
        database = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java).build()
        client = HttpClient(OkHttp) {
            engine { config { addInterceptor { error("Network disabled for utility screenshots") } } }
        }
        val files = FilesManager(app, FilesRepository(database.managedFileDao()), scope)
        conversations = ConversationRepository(
            database.conversationDao(), database.conversationCompactionDao(), database.messageNodeDao(),
            database.favoriteDao(), database, files, MessageFtsManager(database), app,
        )
        val koin = startKoin {
            modules(module {
                single { PebbleEngine.Builder().build() }
                single { SettingsStore(app, scope) }
                single { client }
                single { conversations }
                single { files }
                single { WorkspaceTerminalSessionManager(app, AppScope().also { it.cancel() }) }
                viewModel<ShareHandlerVM> { params -> ShareHandlerVM(params.get(), get()) }
            })
        }.koin
        store = koin.get()
    }

    @After
    fun cleanUp() {
        compose.activity.viewModelStore.clear()
        scope.cancel()
        client.close()
        usageDatabase?.close()
        database.close()
        stopKoin()
    }

    @Test
    fun favoriteShowsTheStoredConversationTitleAndPreview() {
        val title = "週末小旅行"
        val preview = "博物館上午十點開門，先確認特展票券與交通時間。"
        val ref = NodeFavoriteRef(Uuid.random(), Uuid.random())
        val key = NodeFavoriteAdapter.buildRefKey(ref.conversationId.toString(), ref.nodeId.toString())
        val favorite = FavoriteEntity(
            id = key,
            type = FavoriteType.NODE.value,
            refKey = key,
            refJson = JsonInstant.encodeToString(ref),
            snapshotJson = "",
            metaJson = JsonInstant.encodeToString(FavoriteMeta(title = title, previewText = preview)),
            createdAt = 1_764_288_000_000,
            updatedAt = 1_764_288_000_000,
        )
        lateinit var vm: FavoriteVM
        compose.activityRule.scenario.onActivity { activity ->
            vm = ViewModelProvider.create(activity, viewModelFactory {
                initializer { FavoriteVM(FavoriteRepository(FavoriteFixture(favorite))) }
            })[FavoriteVM::class]
        }
        compose.setContent { UtilitySurface(Navigator(mutableListOf(Screen.Favorite))) { FavoritePage(vm) } }
        assertString(R.string.favorite_page_title)
        compose.onNodeWithText(title).assertIsDisplayed()
        compose.onNodeWithText(preview).assertIsDisplayed()
        capture("utility-favorite-dark")
    }

    @Test
    fun promptLibraryHasDistinctPromptAndLorebookTabs() {
        lateinit var vm: PromptVM
        compose.activityRule.scenario.onActivity { activity ->
            vm = ViewModelProvider.create(activity, viewModelFactory {
                initializer { PromptVM(store) }
            })[PromptVM::class]
        }
        compose.setContent { UtilitySurface(Navigator(mutableListOf(Screen.Prompts))) { PromptPage(vm) } }
        assertString(R.string.prompt_page_title)
        assertString(R.string.prompt_page_mode_injection_tab)
        capture("utility-prompt-library-dark")
        compose.onNodeWithText(compose.activity.getString(R.string.prompt_page_lorebook_tab)).performClick()
        assertString(R.string.prompt_page_lorebook_empty)
        capture("utility-lorebook-dark")
    }

    @Test
    fun shareHandlerKeepsSharedTextAndAssistantChoiceVisible() {
        val incoming = "新竹一日遊。早上先到玻璃工藝博物館，下午再安排市區散步。"
        compose.setContent {
            UtilitySurface(Navigator(mutableListOf()), dark = false) {
                ShareHandlerPage(text = incoming, image = null)
            }
        }
        assertString(R.string.share_handler_page_title)
        compose.onNodeWithText(incoming).assertIsDisplayed()
        val configuredAssistants = compose.onAllNodesWithText("ZeroAgent")
        compose.waitUntil(timeoutMillis = 5_000) { configuredAssistants.fetchSemanticsNodes().isNotEmpty() }
        configuredAssistants[0].assertIsDisplayed()
        capture("utility-share-handler-light")
    }

    @Test
    fun productivityOpensTheSelectedUtilityRoute() {
        val stack = mutableListOf<NavKey>(Screen.Productivity())
        compose.setContent { UtilitySurface(Navigator(stack)) { ProductivityPage() } }
        compose.onNodeWithText("效率工具").assertIsDisplayed()
        val compare = compose.onNodeWithText("多模型比較").assertIsDisplayed()
        capture("utility-productivity-dark")
        compare.performClick()
        compose.runOnIdle { check(stack.last() == Screen.ModelCompare) }
    }

    @Test
    fun projectsShowsHowToCreateTheFirstProject() {
        compose.setContent { UtilitySurface(Navigator(mutableListOf(Screen.Projects()))) { ProjectsPage() } }
        compose.onNodeWithText("專案空間").assertIsDisplayed()
        compose.onNodeWithText("建立專案").assertIsDisplayed()
        capture("utility-projects-empty-dark")
    }

    @Test
    fun sharingLinksShowsS3SetupBeforeUploading() {
        compose.setContent {
            UtilitySurface(Navigator(mutableListOf(Screen.ConversationLinks()))) { ConversationLinksPage() }
        }
        compose.onNodeWithText("對話分享連結").assertIsDisplayed()
        compose.onNodeWithText("設定 S3 儲存服務").assertIsDisplayed()
        capture("utility-conversation-links-dark")
    }

    @Test
    fun autoModelExposesSelectionCriteria() {
        compose.setContent { UtilitySurface(Navigator(mutableListOf(Screen.AutoModel))) { AutoModelPage() } }
        compose.onNodeWithText("依任務選模").assertIsDisplayed()
        compose.onNodeWithText("只使用本機模型").assertIsDisplayed()
        capture("utility-auto-model-dark")
    }

    @Test
    fun statsPageShowsTheHistoryOverview() {
        val ledger = Room.inMemoryDatabaseBuilder(compose.activity, UsageLedgerDatabase::class.java).build()
        usageDatabase = ledger
        lateinit var stats: StatsVM
        compose.activityRule.scenario.onActivity { activity ->
            stats = ViewModelProvider.create(activity, viewModelFactory {
                initializer {
                    StatsVM(database.conversationDao(), database.messageNodeDao(), store,
                        UsageLedger(ledger.usageRecordDao()), AgentRunRepository(database.agentRunDao()))
                }
            })[StatsVM::class]
        }
        compose.runOnIdle {
            // Keep this screenshot on the loaded state without depending on the VM reload delay.
            stats.viewModelScope.cancel()
            val field = StatsVM::class.java.getDeclaredField("_stats").apply { isAccessible = true }
            @Suppress("UNCHECKED_CAST")
            val state = field.get(stats) as MutableStateFlow<AppStats>
            state.value = AppStats(isLoading = false, totalConversations = 7, totalMessages = 42,
                totalPromptTokens = 9_840, totalCompletionTokens = 2_312, totalCachedTokens = 1_200, launchCount = 32)
        }
        compose.setContent { UtilitySurface(Navigator(mutableListOf(Screen.Stats))) { StatsPage(stats) } }
        assertString(R.string.stats_page_total_conversations)
        assertString(R.string.stats_page_title)
        capture("utility-stats-dark")
    }

    @Test
    fun debugPageKeepsTheRecoveryTabVisible() {
        lateinit var debug: DebugVM
        compose.activityRule.scenario.onActivity { activity ->
            debug = ViewModelProvider.create(activity, viewModelFactory {
                initializer { DebugVM(store, conversations) }
            })[DebugVM::class]
        }
        compose.setContent { UtilitySurface(Navigator(mutableListOf(Screen.Debug))) { DebugPage(debug) } }
        compose.onNodeWithText("Debug Mode").assertIsDisplayed()
        compose.onNodeWithText("Recovery").assertIsDisplayed()
        capture("utility-debug-dark")
    }

    @Test
    fun embeddedWebPageRendersItsChromeForLocalHtml() {
        val id = WebViewContentCache.store(compose.activity.cacheDir, "<html><body><p>ZeroAgent UI</p></body></html>")
        compose.setContent {
            UtilitySurface(Navigator(mutableListOf()), dark = false) {
                WebViewPage(url = "", contentId = id)
            }
        }
        compose.onNodeWithContentDescription(compose.activity.getString(R.string.accessibility_refresh_page)).assertIsDisplayed()
        capture("utility-webview-controls-light")
    }

    @Test
    fun terminalShowsControlsWithNoShellProcess() {
        compose.setContent {
            UtilitySurface(Navigator(mutableListOf())) { WorkspaceTerminalPage("android-shell") }
        }
        compose.onNodeWithContentDescription(compose.activity.getString(R.string.workspace_terminal_new_tab)).assertIsDisplayed()
        capture("utility-terminal-controls-dark")
    }

    @Composable
    private fun UtilitySurface(navigator: Navigator, dark: Boolean = true, content: @Composable () -> Unit) {
        ZeroTheme.Provide(dark) {
            CompositionLocalProvider(
                LocalNavController provides navigator,
                LocalDarkMode provides dark,
                LocalSettings provides Settings(),
                LocalToaster provides rememberToasterState(),
                content = content,
            )
        }
    }

    private fun assertString(id: Int) {
        compose.onNodeWithText(compose.activity.getString(id)).assertIsDisplayed()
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

private class FavoriteFixture(favorite: FavoriteEntity) : FavoriteDAO {
    private val entries = MutableStateFlow(listOf(favorite))

    override suspend fun upsert(favorite: FavoriteEntity) {
        entries.value = entries.value.filterNot { it.id == favorite.id } + favorite
    }

    override fun listAll() = entries
    override fun listByType(type: String) = entries
    override suspend fun getRefKeysByType(type: String) = entries.value.filter { it.type == type }.map { it.refKey }
    override suspend fun getFavoriteNodeIdsOfConversation(conversationId: String) = emptyList<String>()
    override suspend fun getByRefKey(refKey: String) = entries.value.firstOrNull { it.refKey == refKey }
    override suspend fun existsByRefKey(refKey: String) = getByRefKey(refKey) != null
    override suspend fun deleteByRefKey(refKey: String) = removeMatching { it.refKey == refKey }
    override suspend fun deleteById(id: String) = removeMatching { it.id == id }

    private fun removeMatching(predicate: (FavoriteEntity) -> Boolean): Int {
        val previous = entries.value.size
        entries.value = entries.value.filterNot(predicate)
        return previous - entries.value.size
    }
}
