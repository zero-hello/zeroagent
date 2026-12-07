package me.rerere.zeroagent.ui.zeroflow

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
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
import me.rerere.zeroagent.data.repository.FilesRepository
import me.rerere.zeroagent.data.repository.WorkspaceRepository
import me.rerere.zeroagent.ui.components.ai.ChatInput
import me.rerere.zeroagent.ui.context.LocalNavController
import me.rerere.zeroagent.ui.context.LocalSettings
import me.rerere.zeroagent.ui.context.LocalToaster
import me.rerere.zeroagent.ui.context.Navigator
import me.rerere.zeroagent.ui.designsystem.ZeroTheme
import me.rerere.zeroagent.ui.designsystem.glass.ZeroGlassHost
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
        }
    }

    @After
    fun releaseFixtures() {
        scope.cancel()
        stopKoin()
    }

    @Test
    fun composerAttachmentOnlyOffersPhotosAndFilesAndDispatchesBoth() =
        exerciseComposer(dark = true, outputName = "composer-floating-entry-dark")

    @Test
    @Config(qualifiers = "zh-rTW-w320dp-h560dp-mdpi")
    fun composerAttachmentOpensInACompactWindow() =
        exerciseComposer(dark = false, outputName = "composer-floating-entry-compact-light")

    @Test
    @Config(qualifiers = "zh-rTW-w960dp-h480dp-land-mdpi")
    fun composerAndToolsRemainVisibleInTabletLandscape() =
        exerciseComposer(dark = true, outputName = "composer-floating-entry-tablet-landscape")

    @OptIn(ExperimentalRoborazziApi::class)
    private fun exerciseComposer(dark: Boolean, outputName: String) {
        val settings = Settings()
        val assistant = Assistant(name = "截圖測試")
        val model = Model(modelId = "fixture-media", displayName = "測試模型",
            inputModalities = listOf(Modality.TEXT, Modality.AUDIO, Modality.VIDEO, Modality.IMAGE))
        var photoPicks = 0
        var filePicks = 0
        compose.setContent {
            val nav = remember { Navigator(mutableListOf(Screen.Setting)) }
            ZeroTheme.Provide(isDark = dark) {
                CompositionLocalProvider(
                    LocalNavController provides nav,
                    LocalSettings provides settings,
                    LocalToaster provides rememberToasterState(),
                ) {
                    ZeroGlassHost(
                        modifier = Modifier.fillMaxSize(),
                        sampledContent = {
                            Box(Modifier.fillMaxSize().background(ZeroTheme.colors.background))
                        },
                        overlayContent = {
                            ChatInput(
                                state = remember { ChatInputState() }, loading = false, settings = settings,
                                assistant = assistant, model = model,
                                onPickPhotos = { photoPicks++ }, onPickFiles = { filePicks++ },
                                onCancelClick = {}, onSendClick = {}, onLongSendClick = {},
                                onStartVoiceMode = {}, onUpdateChatModel = {},
                                modifier = Modifier.align(Alignment.BottomCenter),
                            )
                        },
                    )
                }
            }
        }
        val context = compose.activity
        val attachment = compose.onNodeWithTag("composer_attach").assertIsDisplayed()
        attachment.performClick()
        val photos = compose.onNodeWithText(context.getString(R.string.zero_chat_attach_photos)).assertIsDisplayed()
        val files = compose.onNodeWithText(context.getString(R.string.zero_chat_attach_files)).assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.zeroflow_media_camera)).assertDoesNotExist()
        compose.onNodeWithText(context.getString(R.string.video)).assertDoesNotExist()
        compose.onNodeWithText(context.getString(R.string.audio)).assertDoesNotExist()
        System.getProperty("zeroagent.screenshot.dir")?.let { directory ->
            val target = File(directory, "$outputName.png")
            require(target.isAbsolute)
            check(target.parentFile?.let { it.isDirectory || it.mkdirs() } == true)
            captureScreenRoboImage(target.absolutePath)
            check(target.isFile && target.length() > 0)
        }
        photos.performClick()
        compose.runOnIdle { check(photoPicks == 1 && filePicks == 0) }
        attachment.performClick()
        files.performClick()
        compose.runOnIdle { check(photoPicks == 1 && filePicks == 1) }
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
