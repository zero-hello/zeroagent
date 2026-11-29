package me.rerere.zeroagent.ui.zeroflow

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.dokar.sonner.rememberToasterState
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import io.pebbletemplates.pebble.PebbleEngine
import java.io.File
import java.lang.reflect.Proxy
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.flowOf
import me.rerere.ai.provider.Modality
import me.rerere.ai.provider.Model
import me.rerere.workspace.RootfsInstaller
import me.rerere.workspace.WorkspaceManager
import me.rerere.zeroagent.AppScope
import me.rerere.zeroagent.R
import me.rerere.zeroagent.Screen
import me.rerere.zeroagent.data.ai.mcp.McpManager
import me.rerere.zeroagent.data.datastore.Settings
import me.rerere.zeroagent.data.datastore.SettingsStore
import me.rerere.zeroagent.data.db.dao.ManagedFileDAO
import me.rerere.zeroagent.data.db.dao.WorkspaceDAO
import me.rerere.zeroagent.data.db.entity.WorkspaceEntity
import me.rerere.zeroagent.data.files.FilesManager
import me.rerere.zeroagent.data.google.GoogleAccountRepository
import me.rerere.zeroagent.data.model.Assistant
import me.rerere.zeroagent.data.model.Conversation
import me.rerere.zeroagent.data.repository.FilesRepository
import me.rerere.zeroagent.data.repository.WorkspaceRepository
import me.rerere.zeroagent.ui.components.ai.ChatInput
import me.rerere.zeroagent.ui.components.ai.ComposerToolActions
import me.rerere.zeroagent.ui.components.ai.FilesPicker
import me.rerere.zeroagent.ui.components.ui.ZeroAgentFloatingToolSheet
import me.rerere.zeroagent.ui.context.LocalNavController
import me.rerere.zeroagent.ui.context.LocalSettings
import me.rerere.zeroagent.ui.context.LocalToaster
import me.rerere.zeroagent.ui.context.Navigator
import me.rerere.zeroagent.ui.designsystem.ZeroTheme
import me.rerere.zeroagent.ui.hooks.ChatInputState
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "zh-rTW-w393dp-h800dp-mdpi")
class ZeroFlowComposerScreenshotTest {
    private val compose = createZeroFlowComposeRule()
    @get:Rule val rules = withZeroFlowTestActivity(compose)
    private val scope = AppScope()
    private lateinit var mcpManager: McpManager

    @Before
    fun createFixtures() {
        val app = compose.activity.application
        val files = FilesManager(app, FilesRepository(readOnlyDao<ManagedFileDAO>()), scope)
        startKoin {
            modules(module {
                single { PebbleEngine.Builder().build() }
                single { files }
                single { SettingsStore(app, scope) }
                single { GoogleAccountRepository(app, scope) }
                single {
                    val manager = WorkspaceManager(app.filesDir.resolve("screenshot-workspaces"))
                    WorkspaceRepository(
                        readOnlyDao<WorkspaceDAO>("listFlow" to flowOf(emptyList<WorkspaceEntity>())),
                        manager,
                        RootfsInstaller(manager),
                        get(),
                    )
                }
                single { McpManager(get(), scope, files) }
            })
        }.koin.also { mcpManager = it.get() }
    }

    @After
    fun releaseFixtures() {
        scope.cancel()
        stopKoin()
    }

    @Test
    fun composerAttachmentOpensTheFloatingPanelAndDispatchesMediaAction() =
        exerciseComposer(dark = true, outputName = "composer-floating-entry-dark")

    @Test
    @Config(qualifiers = "zh-rTW-w320dp-h560dp-mdpi")
    fun composerAttachmentOpensInACompactWindow() =
        exerciseComposer(dark = false, outputName = "composer-floating-entry-compact-light")

    @Test
    @Config(qualifiers = "zh-rTW-w960dp-h480dp-land-mdpi")
    fun composerAndToolsRemainVisibleInTabletLandscape() =
        exerciseComposer(dark = true, outputName = "composer-floating-entry-tablet-landscape")

    @OptIn(ExperimentalMaterial3Api::class, ExperimentalRoborazziApi::class)
    private fun exerciseComposer(dark: Boolean, outputName: String) {
        val settings = Settings()
        val assistant = Assistant(name = "截圖測試")
        val conversation = Conversation(assistantId = assistant.id, messageNodes = emptyList())
        val model = Model(modelId = "fixture-media", displayName = "測試模型",
            inputModalities = listOf(Modality.TEXT, Modality.AUDIO, Modality.VIDEO, Modality.IMAGE))
        var cameraPicks = 0
        compose.setContent {
            val nav = remember { Navigator(mutableListOf(Screen.Setting)) }
            var tools by remember { mutableStateOf<ComposerToolActions?>(null) }
            ZeroTheme.Provide(isDark = dark) {
                CompositionLocalProvider(
                    LocalNavController provides nav,
                    LocalSettings provides settings,
                    LocalToaster provides rememberToasterState(),
                ) {
                    Box(Modifier.fillMaxSize().background(ZeroTheme.colors.background), contentAlignment = Alignment.BottomCenter) {
                        ChatInput(
                            state = remember { ChatInputState() }, loading = false, settings = settings,
                            assistant = assistant, model = model, onUpdateReasoningLevel = {},
                            onMoreClick = { tools = it }, onCancelClick = {}, onSendClick = {},
                            onLongSendClick = {}, onStartVoiceMode = {}, onUpdateChatModel = {},
                        )
                    }
                    if (tools != null) {
                        val sheetState = rememberBottomSheetState(
                            initialValue = SheetValue.Hidden,
                            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
                        )
                        ZeroAgentFloatingToolSheet(
                            onDismissRequest = { tools = null },
                            sheetState = sheetState,
                        ) {
                            FilesPicker(
                                conversation = conversation, assistant = assistant, currentModel = model,
                                mcpManager = mcpManager, enableSearch = false, onUpdateSearchMode = {},
                                onUpdateChatModel = {}, onUpdateSearchService = {},
                                onCompressContext = { _, _, _ -> CompletableDeferred(Result.success(Unit)) },
                                onUpdateAssistant = {}, onUpdateConversation = {},
                                showInjectionSheet = false, onShowInjectionSheetChange = {},
                                showCompressDialog = false, onShowCompressDialogChange = {},
                                onDismiss = { tools = null }, onTakePic = { cameraPicks++; tools = null },
                                onPickImage = {}, onPickVideo = {}, onPickAudio = {}, onPickFile = {},
                                onStartVoiceMode = {}, otherActions = {},
                            )
                        }
                    }
                }
            }
        }
        val context = compose.activity
        val attachment = compose.onNodeWithTag("composer_attach").assertIsDisplayed()
        attachment.performClick()
        val images = compose.onNodeWithText(context.getString(R.string.zeroflow_media_images)).assertIsDisplayed()
        val camera = compose.onNodeWithText(context.getString(R.string.zeroflow_media_camera)).assertIsDisplayed()
        val files = compose.onNodeWithText(context.getString(R.string.zeroflow_media_attachment)).assertIsDisplayed()
        check(images.fetchSemanticsNode().boundsInRoot.left < camera.fetchSemanticsNode().boundsInRoot.left)
        check(camera.fetchSemanticsNode().boundsInRoot.left < files.fetchSemanticsNode().boundsInRoot.left)
        compose.onNodeWithText(context.getString(R.string.video)).assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.audio)).assertIsDisplayed()
        System.getProperty("zeroagent.screenshot.dir")?.let { directory ->
            val target = File(directory, "$outputName.png")
            require(target.isAbsolute)
            check(target.parentFile?.let { it.isDirectory || it.mkdirs() } == true)
            captureScreenRoboImage(target.absolutePath)
            check(target.isFile && target.length() > 0)
        }
        camera.performClick()
        compose.runOnIdle { check(cameraPicks == 1) }
        attachment.assertIsDisplayed()
    }

    private inline fun <reified T : Any> readOnlyDao(vararg responses: Pair<String, Any>): T {
        val methods = responses.toMap()
        val type = T::class.java
        return type.cast(Proxy.newProxyInstance(type.classLoader, arrayOf(type)) { _, method, _ ->
            methods[method.name] ?: error("Unexpected ${type.simpleName}.${method.name} in composer screenshot")
        })
    }
}
