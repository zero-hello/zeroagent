package me.rerere.zeroagent.ui.mochiui

import android.app.Application
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.room.Room
import me.rerere.zeroagent.ui.components.ui.rememberToasterState
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import io.pebbletemplates.pebble.PebbleEngine
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import me.rerere.zeroagent.data.datastore.ProviderCredentialsMigrationTest.Companion.testProviderCredentialCipher
import java.io.File
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import me.rerere.ai.ui.UIMessage
import me.rerere.zeroagent.AppScope
import me.rerere.zeroagent.R
import me.rerere.zeroagent.Screen
import me.rerere.zeroagent.data.datastore.Settings
import me.rerere.zeroagent.data.datastore.SettingsStore
import me.rerere.zeroagent.data.db.AppDatabase
import me.rerere.zeroagent.data.db.entity.ScheduledJobEntity
import me.rerere.zeroagent.data.db.entity.ScheduledJobRunEntity
import me.rerere.zeroagent.data.db.fts.MessageFtsManager
import me.rerere.zeroagent.data.files.FilesManager
import me.rerere.zeroagent.data.model.Assistant
import me.rerere.zeroagent.data.model.Avatar
import me.rerere.zeroagent.data.model.Conversation
import me.rerere.zeroagent.data.model.MessageNode
import me.rerere.zeroagent.data.repository.ConversationRepository
import me.rerere.zeroagent.data.repository.FilesRepository
import me.rerere.zeroagent.ui.context.LocalNavController
import me.rerere.zeroagent.ui.context.LocalToaster
import me.rerere.zeroagent.ui.context.Navigator
import me.rerere.zeroagent.ui.mochi.AppPalette
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import me.rerere.zeroagent.data.ai.tools.local.agentProfileTools
import me.rerere.zeroagent.data.repository.MemoryRepository
import me.rerere.zeroagent.data.repository.ScheduledJobRepository
import me.rerere.zeroagent.data.repository.ScheduledJobRunRepository
import me.rerere.zeroagent.data.repository.ensurePrimaryAgentChat
import me.rerere.zeroagent.service.CronJobScheduler
import me.rerere.zeroagent.ui.pages.assistant.detail.ChatAgentProfilePage
import me.rerere.zeroagent.ui.pages.home.AgentHubContent
import org.koin.core.context.GlobalContext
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
class MochiAgentHubScreenshotTest {
    private val compose = createMochiComposeRule()
    @get:Rule val rules = withMochiTestActivity(compose)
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
        compose.setMochiContent {
            me.rerere.zeroagent.ui.mochi.AppStyle(isDark = true) {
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

        compose.onNodeWithContentDescription(text(R.string.accessibility_search)).assertDoesNotExist()
        compose.onNodeWithText("旅行規劃").performTouchInput { longClick() }
        compose.onNodeWithText(text(R.string.hub_delete_chat_title)).assertDoesNotExist()
        compose.onNodeWithText(text(R.string.pin_chat)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.delete)).performClick()
        compose.onNodeWithText(text(R.string.hub_delete_chat_title)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.cancel)).performClick()
        compose.onNodeWithText(text(R.string.hub_delete_chat_title)).assertDoesNotExist()
        compose.onNodeWithText("旅行規劃").assertIsDisplayed()

        val createActions = compose.onAllNodesWithContentDescription(text(R.string.agent_hub_create))
        val header = createActions.fetchSemanticsNodes().withIndex().minBy { it.value.boundsInWindow.top }.index
        createActions[header].performClick()
        compose.onNodeWithText("建立專屬 Agent").assertIsDisplayed()
        compose.onNodeWithText("建立協作群組").assertIsDisplayed()
        compose.onNodeWithText("新增排程或工作流").assertIsDisplayed()
        capture("agent-hub-create-menu")

        compose.onNodeWithText("建立專屬 Agent").performClick()
        compose.onMochiAction(text(R.string.skill_detail_page_create)).assertIsNotEnabled()
        compose.onNodeWithText(text(R.string.zero_hub_required_name)).assertIsDisplayed()
        capture("agent-hub-create-page")
        compose.onNodeWithContentDescription(text(R.string.agent_avatar_edit)).performClick()
        compose.onNodeWithText(text(R.string.agent_avatar_photo)).assertIsDisplayed()
        capture("agent-avatar-photo")
        compose.onNodeWithText(text(R.string.agent_avatar_restore)).performClick()
        compose.onNodeWithContentDescription(text(R.string.cancel)).performClick()

        compose.onNodeWithContentDescription(text(R.string.zero_hub_team)).performClick()
        compose.onNodeWithText(text(R.string.command_center_title)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.zero_automation_activity_week)).assertDoesNotExist()
        compose.onNodeWithText("尚無排程").assertIsDisplayed()
        compose.onNodeWithText("每日重點").assertIsDisplayed()
        compose.onNodeWithText("狀態檢查").assertIsDisplayed()
        compose.onNodeWithText("定時提醒").assertIsDisplayed()
        compose.onNodeWithText("專案助理 · 主要").assertIsDisplayed()
        compose.onNodeWithText("建立專家").assertIsDisplayed()
        capture("agent-hub-team")
        compose.onNodeWithText("快速組隊").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("擴充能力").performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription(text(R.string.agent_hub_me)).performClick()
        compose.onNodeWithText("Zero").assertIsDisplayed()
        compose.onNodeWithText(text(R.string.settings)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.agent_hub_providers)).assertDoesNotExist()
        capture("agent-hub-profile")
    }

    @Test
    fun agentProfileAndAutomationLibrary() {
        val settings = configureHub()
        val koin = GlobalContext.get()
        val scheduleName = "每日行程摘要"
        val scheduledAt = java.time.Instant.parse("2026-12-06T00:30:00Z").toEpochMilli()
        val schedule = ScheduledJobEntity(
            id = "daily-agenda",
            name = scheduleName,
            assistantId = settings.assistantId.toString(),
            prompt = "整理今日行事曆，列出會議時間與準備事項。",
            scheduleType = "cron",
            cronExpression = "30 8 * * *",
            timezone = "Asia/Taipei",
            createdAtMs = scheduledAt,
            lastRunAtMs = scheduledAt,
            nextRunAtMs = scheduledAt + 86_400_000L,
            runsSoFar = 1,
        )
        withFixture {
            koin.get<SettingsStore>().update(settings)
            koin.get<ScheduledJobRepository>().upsert(schedule)
            koin.get<ScheduledJobRunRepository>().insert(
                ScheduledJobRunEntity(
                    id = "daily-agenda-run",
                    jobId = schedule.id,
                    mode = schedule.mode,
                    scheduledAtMs = scheduledAt,
                    startedAtMs = scheduledAt,
                    finishedAtMs = scheduledAt + 4_000L,
                    outcome = "success",
                ),
            )
        }
        compose.setMochiContent {
            me.rerere.zeroagent.ui.mochi.AppStyle(isDark = true) {
                CompositionLocalProvider(
                    LocalNavController provides Navigator(mutableListOf(Screen.AgentHub)),
                    LocalToaster provides rememberToasterState(),
                ) {
                    ChatAgentProfilePage(settings.assistantId.toString()) {}
                }
            }
        }
        compose.onNodeWithText("專案助理").assertIsDisplayed()
        compose.onNodeWithText(text(R.string.agent_profile_shared_files)).assertIsDisplayed()
        capture("chat-agent-profile")
        compose.onNodeWithText(text(R.string.agent_profile_automations)).performClick()
        compose.onNodeWithText(text(R.string.agent_profile_automation_new)).assertIsDisplayed()
        compose.waitUntil(10_000) {
            compose.onAllNodesWithText(scheduleName).fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty()
        }
        compose.onNodeWithText(scheduleName).assertIsDisplayed()
        val nextRunLabel = compose.activity.getString(R.string.setting_page_scheduled_jobs_stat_next_run, "").trim()
        compose.onNodeWithText(nextRunLabel, substring = true).assertIsDisplayed()
        capture("chat-agent-automations")
        compose.onNodeWithText(scheduleName).performClick()
        val runOutcome = " · ${text(R.string.agent_profile_run_success)} · "
        compose.waitUntil(10_000) {
            compose.onAllNodesWithText(runOutcome, substring = true)
                .fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty()
        }
        compose.onNodeWithText(runOutcome, substring = true).assertIsDisplayed()
        capture("chat-agent-automation-history")
    }

    @Test
    fun reopeningBeforeModelSelectionDoesNotCreateAnEmptyThread() {
        val settings = configureHub()
        val store = GlobalContext.get().get<SettingsStore>()
        val repository = GlobalContext.get().get<ConversationRepository>()
        val agent = Assistant(name = "Pending", isChatAgent = true)
        withFixture {
            store.update(settings.copy(assistants = settings.assistants + agent))
            val before = repository.countConversations()
            val first = repository.ensurePrimaryAgentChat(store, agent.id, deferEmptyInsert = true)
            val reopened = repository.ensurePrimaryAgentChat(store, agent.id, deferEmptyInsert = true)
            org.junit.Assert.assertEquals(first.id, reopened.id)
            org.junit.Assert.assertEquals(agent.id, reopened.assistantId)
            org.junit.Assert.assertEquals(before, repository.countConversations())
            val configured = repository.ensurePrimaryAgentChat(store, agent.id)
            org.junit.Assert.assertEquals(first.id, configured.id)
            org.junit.Assert.assertEquals(before + 1, repository.countConversations())
        }
    }

    @Test
    fun primaryChatReusesHistoryAndDoesNotCreateDuplicateThreads() {
        val settings = configureHub()
        val store = GlobalContext.get().get<SettingsStore>()
        val repository = GlobalContext.get().get<ConversationRepository>()
        withFixture {
            store.update(settings)
            repository.insertConversation(Conversation(assistantId = settings.assistantId, messageNodes = emptyList()),
                updateSearchIndex = false)
            val first = repository.ensurePrimaryAgentChat(store, settings.assistantId)
            val second = repository.ensurePrimaryAgentChat(store, settings.assistantId)
            org.junit.Assert.assertEquals("會議記錄", first.title)
            org.junit.Assert.assertEquals(first.id, second.id)
            org.junit.Assert.assertEquals(2, repository.countConversations())
            repository.setHubPin(first.id, true)
            org.junit.Assert.assertTrue(repository.getConversationSummary(first.id)!!.isPinned)
            repository.setHubPin(first.id, false)
            org.junit.Assert.assertFalse(repository.getConversationSummary(first.id)!!.isPinned)
        }
    }

    @Test
    fun selfManagementRenamesOnlyTheCallerAndCannotDeleteAnotherAgentsMemory() {
        val settings = configureHub()
        val koin = GlobalContext.get()
        val store = koin.get<SettingsStore>()
        val memory = koin.get<MemoryRepository>()
        val caller = settings.assistants.first()
        val other = settings.assistants.last()
        withFixture {
            store.update(settings)
            val privateRecord = memory.addMemory(other.id.toString(), "旅行的預算")
            val tools = agentProfileTools(caller.id, store, memory, koin.get(), koin.get()).associateBy { it.name }
            tools.getValue("update_agent_profile").execute(buildJsonObject { put("name", "6767") })
            tools.getValue("delete_agent_memory").execute(buildJsonObject { put("id", privateRecord.id) })
            org.junit.Assert.assertEquals("6767", store.settingsFlow.value.assistants.first { it.id == caller.id }.name)
            org.junit.Assert.assertEquals(other.name, store.settingsFlow.value.assistants.first { it.id == other.id }.name)
            org.junit.Assert.assertEquals(listOf(privateRecord), memory.getMemoriesOfAssistant(other.id.toString()))
        }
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
        val preferences = PreferenceDataStoreFactory.create(
            scope = CoroutineScope(scope.coroutineContext + Dispatchers.IO),
        ) { File(app.filesDir, "agent-hub.preferences_pb") }
        val store = SettingsStore(preferences, scope, testProviderCredentialCipher())
        val project = Assistant(name = "專案助理", avatar = Avatar.Character(2), isChatAgent = true)
        val travel = Assistant(name = "旅行規劃", avatar = Avatar.Character(6), isChatAgent = true)
        startKoin {
            androidContext(app)
            modules(module {
                single { store }
                single { conversations }
                single { inactiveChatService() }
                single { files }
                single { MemoryRepository(db.memoryDao()) }
                single { ScheduledJobRepository(db.scheduledJobDao()) }
                single { ScheduledJobRunRepository(db.scheduledJobRunDao()) }
                single { CronJobScheduler(app, get()) }
                single { PebbleEngine.Builder().build() }
            })
        }
        withFixture {
            conversations.insertConversation(
                Conversation(
                    title = "會議記錄",
                    assistantId = project.id,
                    messageNodes = listOf(MessageNode.of(UIMessage.assistant("整理會議重點"))),
                ),
                updateSearchIndex = false,
            )
        }
        return Settings(assistants = listOf(project, travel), assistantId = project.id, primaryChatAgentId = project.id).let { settings ->
            settings.copy(displaySetting = settings.displaySetting.copy(userNickname = "Zero"))
        }
    }

    private fun withFixture(block: suspend () -> Unit) = runBlocking {
        withTimeout(20_000) { block() }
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
