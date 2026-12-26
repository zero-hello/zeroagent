package me.rerere.zeroagent.ui.mochiui

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.room.Room
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureRoboImage
import io.pebbletemplates.pebble.PebbleEngine
import java.io.File
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import me.rerere.ai.provider.ProviderManager
import me.rerere.zeroagent.AppScope
import me.rerere.zeroagent.R
import me.rerere.zeroagent.Screen
import me.rerere.zeroagent.data.agentdef.AgentDefinitionDatabase
import me.rerere.zeroagent.data.datastore.SettingsStore
import me.rerere.zeroagent.data.db.AppDatabase
import me.rerere.zeroagent.data.db.entity.ConversationEntity
import me.rerere.zeroagent.data.db.fts.MessageFtsManager
import me.rerere.zeroagent.data.files.FilesManager
import me.rerere.zeroagent.data.repository.ConversationRepository
import me.rerere.zeroagent.data.repository.FilesRepository
import me.rerere.zeroagent.data.usage.UsageLedgerDatabase
import me.rerere.zeroagent.di.appModule
import me.rerere.zeroagent.di.dataSourceModule
import me.rerere.zeroagent.di.repositoryModule
import me.rerere.zeroagent.service.ChatService
import me.rerere.zeroagent.ui.context.LocalNavController
import me.rerere.zeroagent.ui.context.Navigator
import me.rerere.zeroagent.ui.mochi.AppPalette
import me.rerere.zeroagent.ui.pages.history.HistoryPage
import me.rerere.zeroagent.ui.pages.history.HistoryVM
import me.rerere.zeroagent.ui.pages.search.SearchPage
import me.rerere.zeroagent.ui.pages.search.SearchVM
import me.rerere.workspace.WorkspaceManager
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "zh-rTW-w393dp-h800dp-mdpi")
class MochiHistoryScreenshotTest {
    private val compose = createMochiComposeRule()
    @get:Rule val rules = withMochiTestActivity(compose)

    private lateinit var appScope: AppScope
    private lateinit var database: AppDatabase
    private lateinit var viewModels: ViewModelProvider
    private var chatService: ChatService? = null
    private val supportingDatabases = mutableListOf<androidx.room.RoomDatabase>()

    @Before
    fun createFixtures() {
        val app = RuntimeEnvironment.getApplication()
        appScope = AppScope()
        database = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java).build()
        val files = FilesManager(app, FilesRepository(database.managedFileDao()), appScope)
        val conversations = ConversationRepository(
            database.conversationDao(), database.conversationCompactionDao(), database.messageNodeDao(),
            database.favoriteDao(), database, files, MessageFtsManager(database), app,
        )
        val store = SettingsStore(app, appScope)
        val koin = startKoin {
            androidContext(app)
            modules(appModule, dataSourceModule, repositoryModule, module {
                single { appScope }
                single { database }
                single { store }
                single { files }
                single { conversations }
                single { PebbleEngine.Builder().build() }
                single {
                    OkHttpClient.Builder()
                        .addInterceptor { throw java.io.IOException("History screenshots are offline") }
                        .build()
                }
                single { ProviderManager(get(), app) }
                single { WorkspaceManager(File(app.filesDir, "history-fixture-workspaces")) }
                single {
                    Room.inMemoryDatabaseBuilder(app, UsageLedgerDatabase::class.java).build()
                        .also { supportingDatabases.add(it) }
                }
                single {
                    Room.inMemoryDatabaseBuilder(app, AgentDefinitionDatabase::class.java).build()
                        .also { supportingDatabases.add(it) }
                }
            })
        }.koin
        viewModels = ViewModelProvider.create(compose.activity, viewModelFactory {
            initializer { SearchVM(app, conversations, store) }
            initializer {
                val service = koin.get<ChatService>().also { chatService = it }
                HistoryVM(conversations, store, service)
            }
        })
    }

    @After
    fun releaseFixtures() {
        if (::viewModels.isInitialized) compose.activity.viewModelStore.clear()
        chatService?.cleanup()
        if (::appScope.isInitialized) appScope.cancel()
        supportingDatabases.forEach { it.close() }
        if (::database.isInitialized) database.close()
        stopKoin()
    }

    @Test
    fun messageSearchInitial() {
        showSearch(dark = true)
        compose.onNodeWithText(compose.activity.getString(R.string.search_page_title)).assertIsDisplayed()
        capture("message-search-dark")
    }

    @Test
    @Config(qualifiers = "zh-rTW-w320dp-h560dp-mdpi")
    fun messageSearchFilteredConversation() {
        val title = "整理旅行行程"
        val whenMs = 1_790_000_000_000L
        runBlocking {
            database.conversationDao().insert(ConversationEntity(
                id = "614c01e5-5bea-4643-a7b1-14633fe7a311", assistantId = "0950e2dc-9bd5-4801-afa3-aa887aa36b4e",
                title = title, nodes = "[]", createAt = whenMs, updateAt = whenMs, chatSuggestions = "[]", isPinned = false,
            ))
        }
        showSearch(dark = false)
        // The date filter exercises the real repository and search UI without requiring the device tokenizer.
        compose.onNode(hasSetTextAction()).performTextInput("after:2026-01-01")
        val results = compose.onAllNodesWithText(title)
        compose.waitUntil(10_000) { results.fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty() }
        check(results.fetchSemanticsNodes().indices.any { results[it].isDisplayed() })
        capture("message-search-filtered-light-compact")
    }

    @Test
    fun historyShowsPinnedAndRecentConversations() {
        val pinnedTitle = "整理旅行行程"
        val recentTitle = "整理工作筆記"
        val whenMs = 1_790_000_000_000L
        val assistantId = "0950e2dc-9bd5-4801-afa3-aa887aa36b4e"
        runBlocking {
            database.conversationDao().insert(ConversationEntity(
                id = "614c01e5-5bea-4643-a7b1-14633fe7a311", assistantId = assistantId,
                title = pinnedTitle, nodes = "[]", createAt = whenMs, updateAt = whenMs, chatSuggestions = "[]", isPinned = true,
            ))
            database.conversationDao().insert(ConversationEntity(
                id = "31da0996-f645-4f4c-8c78-0bf43518b355", assistantId = assistantId,
                title = recentTitle, nodes = "[]", createAt = whenMs + 86_400_000, updateAt = whenMs + 86_400_000,
                chatSuggestions = "[]", isPinned = false,
            ))
        }
        val history = viewModels[HistoryVM::class]
        compose.setContent {
            val navigator = remember { Navigator(mutableListOf(Screen.Setting, Screen.History)) }
            me.rerere.zeroagent.ui.mochi.AppStyle(isDark = true) {
                CompositionLocalProvider(LocalNavController provides navigator) {
                    Box(Modifier.fillMaxSize()) { HistoryPage(history) }
                }
            }
        }
        compose.onNodeWithText(compose.activity.getString(R.string.history_page_title)).assertIsDisplayed()
        val rows = compose.onAllNodesWithText(recentTitle)
        compose.waitUntil(10_000) { rows.fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty() }
        compose.onNodeWithText(pinnedTitle).assertIsDisplayed()
        compose.onNodeWithText(recentTitle).assertIsDisplayed()
        capture("chat-history-pinned-and-recent-dark")
    }

    private fun showSearch(dark: Boolean) {
        val search = viewModels[SearchVM::class]
        compose.setContent {
            val navigator = remember { Navigator(mutableListOf(Screen.Setting, Screen.MessageSearch)) }
            me.rerere.zeroagent.ui.mochi.AppStyle(isDark = dark) {
                CompositionLocalProvider(LocalNavController provides navigator) {
                    Box(Modifier.fillMaxSize()) { SearchPage(search) }
                }
            }
        }
    }

    @OptIn(ExperimentalRoborazziApi::class)
    private fun capture(name: String) {
        val output = System.getProperty("zeroagent.screenshot.dir") ?: return
        val target = File(output, "$name.png")
        require(target.isAbsolute) { "Use an absolute screenshot output directory" }
        check(target.parentFile?.let { it.isDirectory || it.mkdirs() } == true)
        compose.onRoot().captureRoboImage(target.absolutePath)
        check(target.isFile && target.length() > 0) { "No PNG produced at $target" }
    }
}
