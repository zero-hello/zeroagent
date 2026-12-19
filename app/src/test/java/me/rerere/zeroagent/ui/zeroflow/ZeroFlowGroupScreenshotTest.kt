package me.rerere.zeroagent.ui.zeroflow

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.runtime.remember
import androidx.compose.ui.test.onNodeWithTag
import androidx.room.Room
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import me.rerere.tts.model.PlaybackState
import me.rerere.zeroagent.AppScope
import me.rerere.zeroagent.R
import me.rerere.zeroagent.Screen
import me.rerere.zeroagent.data.datastore.Settings
import me.rerere.zeroagent.data.datastore.SettingsStore
import me.rerere.zeroagent.data.db.AppDatabase
import me.rerere.zeroagent.data.files.FilesManager
import me.rerere.zeroagent.data.repository.FilesRepository
import me.rerere.zeroagent.ui.components.ai.ChatInput
import me.rerere.zeroagent.ui.components.message.ChatMessage
import me.rerere.zeroagent.ui.context.LocalNavController
import me.rerere.zeroagent.ui.context.LocalSettings
import me.rerere.zeroagent.ui.context.LocalTTSState
import me.rerere.zeroagent.ui.context.Navigator
import me.rerere.zeroagent.ui.hooks.ChatInputState
import me.rerere.zeroagent.ui.hooks.CustomTtsState
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import androidx.core.net.toUri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import me.rerere.zeroagent.ui.pages.chat.GroupWorkStatus
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.printToString
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import me.rerere.zeroagent.ui.components.ui.rememberToasterState
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import me.rerere.ai.ui.UIMessage
import me.rerere.ai.ui.UIMessagePart
import me.rerere.zeroagent.data.groups.AgentGroup
import me.rerere.zeroagent.data.model.Assistant
import me.rerere.zeroagent.data.model.Avatar
import me.rerere.zeroagent.data.model.Conversation
import me.rerere.zeroagent.data.model.toMessageNode
import me.rerere.zeroagent.ui.context.LocalToaster
import me.rerere.zeroagent.ui.designsystem.ZeroTheme
import me.rerere.zeroagent.ui.designsystem.glass.ZeroGlassHost
import me.rerere.zeroagent.ui.pages.chat.ChatSharedFilesContent
import me.rerere.zeroagent.ui.pages.chat.GroupEditorSheet
import me.rerere.zeroagent.ui.pages.chat.GroupRoomHeader
import me.rerere.zeroagent.ui.pages.chat.title
import me.rerere.zeroagent.ui.pages.chat.sharedChatFiles
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "zh-rTW-w360dp-h480dp-mdpi")
class ZeroFlowGroupScreenshotTest {
    private val compose = createZeroFlowComposeRule()
    @get:Rule val rules = withZeroFlowTestActivity(compose)
    private val agents = List(8) { index ->
        Assistant(name = "協作成員 ${index + 1}", avatar = Avatar.Emoji(if (index % 2 == 0) "🌱" else "⭐", index), isChatAgent = true)
    }
    private val group = AgentGroup(name = "週末規劃", memberIds = agents.take(3).map(Assistant::id))

    @Test fun compactGroupEditorCanReachSave() {
        compose.setContent {
            ZeroTheme.Provide(isDark = true) {
                ZeroGlassHost(Modifier.fillMaxSize(), sampledContent = { Surface(Modifier.fillMaxSize()) {} }) {
                    Box {
                        GroupRoomHeader(group, agents.take(3), {}, {}, {}, {})
                        GroupEditorSheet(agents, group, onDismiss = {}, onSave = { _, _ -> }, onSharedFiles = {})
                    }
                }
            }
        }
        compose.onNodeWithText("群組資訊 · ${group.mode.title}").assertIsDisplayed()
        capture("group-editor-compact")
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("儲存變更"))
        compose.onNodeWithText("儲存變更").assertIsDisplayed().assertIsEnabled()
        capture("group-editor-compact-footer")
    }

    @Test
    @Config(qualifiers = "zh-rTW-w393dp-h800dp-mdpi")
    fun groupConversationShowsSpeakerAndStop() {
        val app = compose.activity.application
        val png = File(app.cacheDir, "群組週末路線.png")
        val bitmap = Bitmap.createBitmap(320, 120, Bitmap.Config.ARGB_8888)
        Canvas(bitmap).apply {
            drawColor(0xff234738.toInt())
            val route = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xff98d7ae.toInt()
                strokeWidth = 6f
                strokeCap = Paint.Cap.ROUND
            }
            drawLine(30f, 85f, 105f, 33f, route)
            drawLine(105f, 33f, 171f, 84f, route)
            drawLine(171f, 84f, 276f, 32f, route)
            drawCircle(276f, 32f, 10f, route)
        }
        png.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
        bitmap.recycle()
        val pdf = File(app.cacheDir, "週末備案.pdf")
        writeFixturePdf(pdf)
        val members = agents.take(3)
        val settings = Settings(assistants = members, assistantId = members.first().id)
        val turns = listOf(
            UIMessage.user("幫我整理週末的散步路線和備案。"),
            UIMessage.assistant("我把河濱散步路線整理成圖片了。").let { message ->
                message.copy(authorAgentId = members[0].id, parts = message.parts + UIMessagePart.Image(png.toUri().toString()))
            },
            UIMessage.assistant("下雨的話，可以改走這份室內行程。").let { message ->
                message.copy(authorAgentId = members[1].id, parts = message.parts + UIMessagePart.Document(pdf.toURI().toASCIIString(), pdf.name, "application/pdf"))
            },
        ).map { it.toMessageNode() }
        val scope = AppScope()
        val database = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java).build()
        val files = FilesManager(app, FilesRepository(database.managedFileDao()), scope)
        startKoin {
            modules(module {
                single { files }
                single { SettingsStore(app, scope) }
            })
        }
        try {
            var stopped = false
            compose.setContent {
                val navigator = remember { Navigator(mutableListOf(Screen.AgentHub)) }
                ZeroTheme.Provide(isDark = true) {
                    CompositionLocalProvider(
                        LocalNavController provides navigator,
                        LocalSettings provides settings,
                        LocalToaster provides rememberToasterState(),
                        LocalTTSState provides IdleTts,
                    ) {
                        ZeroGlassHost(Modifier.fillMaxSize(), sampledContent = { Surface(Modifier.fillMaxSize()) {} }) {
                            Column {
                                GroupRoomHeader(group, members, {}, {}, {}, {})
                                Column(
                                    Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp),
                                    verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.Bottom),
                                ) {
                                    turns.forEach { node ->
                                        ChatMessage(node = node, onFork = null, onRegenerate = {}, onEdit = {},
                                            onQuote = {}, onShare = {}, onDelete = {}, onUpdate = {})
                                    }
                                }
                                Box(Modifier.padding(horizontal = 16.dp)) {
                                    GroupWorkStatus(members, "協作成員 1 和另外 2 位正在處理…")
                                }
                                ChatInput(
                                    state = remember { ChatInputState().apply { appendText("也幫我標出捷運出口") } },
                                    loading = true, settings = settings, assistant = members.first(), model = null,
                                    onPickPhotos = {}, onPickFiles = {}, onCancelClick = { stopped = true },
                                    onSendClick = {}, onLongSendClick = {}, onUpdateChatModel = {},
                                )
                            }
                        }
                    }
                }
            }
            compose.onNodeWithText("週末規劃 (3)").assertIsDisplayed()
            compose.onNodeWithText("協作成員 1").assertIsDisplayed()
            compose.onNodeWithText("協作成員 2").assertIsDisplayed()
            compose.onNodeWithText("週末備案.pdf").assertIsDisplayed()
            compose.onNodeWithText("協作成員 1 和另外 2 位正在處理…").assertIsDisplayed()
            compose.onNodeWithText("也幫我標出捷運出口").assertIsDisplayed()
            compose.mainClock.advanceTimeBy(500)
            compose.waitForIdle()
            compose.onAllNodesWithContentDescription(compose.activity.getString(R.string.stop), useUnmergedTree = true)
                .assertCountEquals(1)
            compose.onNodeWithTag("composer_send").assertIsDisplayed().assertIsEnabled()
            compose.onNodeWithTag("composer_stop").assertIsDisplayed()
            capture("group-conversation-working-stop")
            compose.onNodeWithTag("composer_stop").performClick()
            check(stopped)
        } finally {
            stopKoin()
            scope.cancel()
            database.close()
        }
    }

    @Test
    @Config(qualifiers = "zh-rTW-w393dp-h800dp-mdpi")
    fun sharedFilesListsToolDocuments() {
        val cache = compose.activity.cacheDir
        val pdf = File(cache, "group-itinerary.pdf").also(::writeFixturePdf)
        val document = UIMessagePart.Document(pdf.toURI().toASCIIString(), pdf.name, "application/pdf")
        val thumbnail = File(cache, "group-route.png")
        val bitmap = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888)
        Canvas(bitmap).apply {
            drawColor(0xff234738.toInt())
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xff98d7ae.toInt(); strokeWidth = 14f; strokeCap = Paint.Cap.ROUND }
            drawLine(18f, 105f, 53f, 55f, paint)
            drawLine(53f, 55f, 86f, 81f, paint)
            drawLine(86f, 81f, 111f, 24f, paint)
            drawCircle(111f, 24f, 12f, paint)
        }
        thumbnail.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
        bitmap.recycle()
        val image = UIMessagePart.Image(thumbnail.toURI().toASCIIString())
        val result = UIMessagePart.Tool("preview", "export", "{}", output = listOf(document, image))
        val chat = Conversation(id = group.id, assistantId = group.id,
            messageNodes = listOf(UIMessage.assistant("").copy(parts = listOf(result)).toMessageNode()))
        assertEquals(listOf(thumbnail.name to true, pdf.name to false), chat.sharedChatFiles().map { it.name to it.isImage })
        compose.setContent {
            ZeroTheme.Provide(isDark = true) {
                CompositionLocalProvider(LocalToaster provides rememberToasterState()) {
                    Surface(Modifier.fillMaxSize()) { ChatSharedFilesContent(chat) }
                }
            }
        }
        compose.waitForIdle()
        try {
            val imageRow = compose.onNodeWithText(thumbnail.name, useUnmergedTree = true)
            val documentRow = compose.onNodeWithText(pdf.name, useUnmergedTree = true)
            compose.onNodeWithText("圖片").performClick()
            imageRow.assertIsDisplayed()
            documentRow.assertDoesNotExist()
            compose.waitUntil(10_000) {
                compose.onAllNodesWithContentDescription("${thumbnail.name} 縮圖", useUnmergedTree = true)
                    .fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty()
            }
            compose.onNodeWithText("全部").performClick()
            imageRow.assertIsDisplayed()
            documentRow.assertIsDisplayed()
            compose.waitUntil(10_000) {
                compose.onAllNodesWithContentDescription("${thumbnail.name} 縮圖", useUnmergedTree = true)
                    .fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty()
            }
            capture("group-shared-files")
            compose.onNodeWithText("文件").performClick()
            documentRow.assertIsDisplayed()
            imageRow.assertDoesNotExist()
        } catch (failure: AssertionError) {
            capture("group-shared-files-diagnostic")
            throw AssertionError(compose.onRoot(useUnmergedTree = true).printToString(), failure)
        }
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

    private fun writeFixturePdf(file: File) {
        val pageText = "BT /F1 14 Tf 18 120 Td (Weekend backup plan) Tj ET\n"
        val objects = listOf(
            "<< /Type /Catalog /Pages 2 0 R >>",
            "<< /Type /Pages /Kids [3 0 R] /Count 1 >>",
            "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 240 160] /Resources << /Font << /F1 5 0 R >> >> /Contents 4 0 R >>",
            "<< /Length ${pageText.length} >>\nstream\n${pageText}endstream",
            "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>",
        )
        val pdf = StringBuilder("%PDF-1.4\n")
        val offsets = objects.mapIndexed { index, value ->
            val start = pdf.length
            pdf.append("${index + 1} 0 obj\n$value\nendobj\n")
            start
        }
        val xref = pdf.length
        pdf.append("xref\n0 ${objects.size + 1}\n0000000000 65535 f \n")
        offsets.forEach { pdf.append(it.toString().padStart(10, '0')).append(" 00000 n \n") }
        pdf.append("trailer\n<< /Size ${objects.size + 1} /Root 1 0 R >>\nstartxref\n$xref\n%%EOF\n")
        file.writeText(pdf.toString(), Charsets.US_ASCII)
    }

    @OptIn(ExperimentalRoborazziApi::class)
    private fun capture(name: String) {
        val directory = System.getProperty("zeroagent.screenshot.dir") ?: return
        val target = File(directory, "$name.png")
        require(target.isAbsolute)
        check(target.parentFile?.let { it.isDirectory || it.mkdirs() } == true)
        captureScreenRoboImage(target.absolutePath)
        check(target.isFile && target.length() > 0)
    }
}
