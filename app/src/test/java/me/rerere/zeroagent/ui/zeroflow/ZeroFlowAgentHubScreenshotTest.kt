package me.rerere.zeroagent.ui.zeroflow

import android.app.Application
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.room.Room
import com.dokar.sonner.rememberToasterState
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import io.pebbletemplates.pebble.PebbleEngine
import java.io.File
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import me.rerere.ai.ui.UIMessage
import me.rerere.zeroagent.AppScope
import me.rerere.zeroagent.R
import me.rerere.zeroagent.Screen
import me.rerere.zeroagent.data.datastore.Settings
import me.rerere.zeroagent.data.datastore.SettingsStore
import me.rerere.zeroagent.data.db.AppDatabase
import me.rerere.zeroagent.data.db.fts.MessageFtsManager
import me.rerere.zeroagent.data.files.FilesManager
import me.rerere.zeroagent.data.model.Assistant
import me.rerere.zeroagent.data.model.Conversation
import me.rerere.zeroagent.data.model.MessageNode
import me.rerere.zeroagent.data.repository.ConversationRepository
import me.rerere.zeroagent.data.repository.FilesRepository
import me.rerere.zeroagent.ui.context.LocalNavController
import me.rerere.zeroagent.ui.context.LocalToaster
import me.rerere.zeroagent.ui.context.Navigator
import me.rerere.zeroagent.ui.designsystem.ZeroTheme
import me.rerere.zeroagent.ui.pages.home.AgentHubContent
import me.rerere.zeroagent.ui.pages.home.LauncherIconPage
import org.junit.After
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
class ZeroFlowAgentHubScreenshotTest {
    private val compose = createZeroFlowComposeRule()
    @get:Rule val rules = withZeroFlowTestActivity(compose)
    private var database: AppDatabase? = null
    private var appScope: AppScope? = null

    @After
    fun closeFixtures() {
        appScope?.cancel()
        if (database != null) stopKoin()
        database?.close()
    }

    @Test
    fun listMenuCreateAndProfile() {
        val settings = configureHub()
        val jobs = flowOf(emptyMap<kotlin.uuid.Uuid, kotlinx.coroutines.Job?>())
        compose.setContent {
            ZeroTheme.Provide(isDark = true) {
                CompositionLocalProvider(
                    LocalNavController provides Navigator(mutableListOf(Screen.AgentHub)),
                    LocalToaster provides rememberToasterState(),
                ) {
                    AgentHubContent(settings, jobs)
                }
            }
        }
        val recent = "整理會議重點"
        compose.waitUntil(10_000) {
            compose.onAllNodesWithText(recent).fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty()
        }
        compose.onNodeWithText("專案助理").assertIsDisplayed()
        compose.onNodeWithText("旅行規劃").assertIsDisplayed()
        capture("agent-hub-chat-list")

        val createActions = compose.onAllNodesWithContentDescription(text(R.string.agent_hub_create))
        val header = createActions.fetchSemanticsNodes().withIndex().minBy { it.value.boundsInWindow.top }.index
        createActions[header].performClick()
        compose.onNodeWithText(text(R.string.agent_hub_create)).assertIsDisplayed()
        capture("agent-hub-create-menu")

        compose.onNodeWithText(text(R.string.agent_hub_create)).performClick()
        compose.onNodeWithText(text(R.string.skill_detail_page_create)).assertIsNotEnabled()
        capture("agent-hub-create-sheet")
        compose.onNodeWithContentDescription(text(R.string.cancel)).performClick()

        compose.onNodeWithContentDescription(text(R.string.agent_hub_me)).performClick()
        compose.onNodeWithText("Zero").assertIsDisplayed()
        compose.onNodeWithText(text(R.string.agent_hub_providers)).assertIsDisplayed()
        capture("agent-hub-profile")
    }

    @Test
    @Config(qualifiers = "zh-rTW-w320dp-h650dp-mdpi")
    fun launcherIconTonesAndSelection() {
        compose.setContent {
            ZeroTheme.Provide(isDark = true) {
                CompositionLocalProvider(LocalNavController provides Navigator(mutableListOf(Screen.AgentHub, Screen.SettingLauncherIcon))) {
                    LauncherIconPage()
                }
            }
        }
        val apply = text(R.string.agent_hub_apply)
        val icon = text(R.string.agent_hub_app_icon)
        compose.onNodeWithText(apply).assertIsNotEnabled()
        compose.onNodeWithContentDescription("$icon 1").assertIsDisplayed()
        capture("settings-launcher-icons-dark")
        compose.onNodeWithText(text(R.string.agent_hub_light)).performClick()
        compose.onNodeWithContentDescription("$icon 2").performClick()
        compose.onNodeWithText(apply).assertIsEnabled()
        capture("settings-launcher-icons-light-selected")
    }

    private fun configureHub(): Settings {
        val app = RuntimeEnvironment.getApplication()
        val scope = AppScope().also { appScope = it }
        val db = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java).build().also { database = it }
        val files = FilesManager(app, FilesRepository(db.managedFileDao()), scope)
        val conversations = ConversationRepository(
            db.conversationDao(), db.conversationCompactionDao(), db.messageNodeDao(),
            db.favoriteDao(), db, files, MessageFtsManager(db), app,
        )
        val store = SettingsStore(app, scope)
        val project = Assistant(name = "專案助理", isChatAgent = true)
        val travel = Assistant(name = "旅行規劃", isChatAgent = true)
        startKoin {
            androidContext(app)
            modules(module {
                single { store }
                single { conversations }
                single { files }
                single { PebbleEngine.Builder().build() }
            })
        }
        runBlocking {
            conversations.insertConversation(
                Conversation(
                    title = "會議記錄",
                    assistantId = project.id,
                    messageNodes = listOf(MessageNode.of(UIMessage.assistant("整理會議重點"))),
                ),
                updateSearchIndex = false,
            )
        }
        return Settings(assistants = listOf(project, travel), assistantId = project.id).let { settings ->
            settings.copy(displaySetting = settings.displaySetting.copy(userNickname = "Zero"))
        }
    }

    private fun text(id: Int): String = compose.activity.getString(id)

    @OptIn(ExperimentalRoborazziApi::class)
    private fun capture(name: String) {
        val output = System.getProperty("zeroagent.screenshot.dir") ?: return
        val target = File(output, "$name.png")
        require(target.isAbsolute)
        check(target.parentFile?.let { it.isDirectory || it.mkdirs() } == true)
        captureScreenRoboImage(target.absolutePath)
        check(target.isFile && target.length() > 0)
    }
}
