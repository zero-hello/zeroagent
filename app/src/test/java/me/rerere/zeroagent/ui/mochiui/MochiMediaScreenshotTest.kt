package me.rerere.zeroagent.ui.mochiui

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.room.Room
import me.rerere.zeroagent.ui.components.ui.rememberToasterState
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import io.pebbletemplates.pebble.PebbleEngine
import java.io.File
import kotlinx.coroutines.cancel
import me.rerere.ai.provider.Model
import me.rerere.ai.provider.ProviderManager
import me.rerere.ai.provider.ProviderSetting
import me.rerere.zeroagent.AppScope
import me.rerere.zeroagent.R
import me.rerere.zeroagent.Screen
import me.rerere.zeroagent.data.datastore.Settings
import me.rerere.zeroagent.data.datastore.SettingsStore
import me.rerere.zeroagent.data.db.AppDatabase
import me.rerere.zeroagent.data.files.FilesManager
import me.rerere.zeroagent.data.model.Assistant
import me.rerere.zeroagent.data.repository.FilesRepository
import me.rerere.zeroagent.data.repository.GenMediaRepository
import me.rerere.zeroagent.ui.context.LocalNavController
import me.rerere.zeroagent.ui.context.LocalSettings
import me.rerere.zeroagent.ui.context.LocalToaster
import me.rerere.zeroagent.ui.context.Navigator
import me.rerere.zeroagent.ui.mochi.AppPalette
import me.rerere.zeroagent.ui.pages.chat.RealtimeVoicePage
import me.rerere.zeroagent.ui.pages.imggen.ImageGenPage
import me.rerere.zeroagent.ui.pages.imggen.ImgGenVM
import me.rerere.zeroagent.ui.theme.LocalDarkMode
import okhttp3.Dns
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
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
class MochiMediaScreenshotTest {
    private val compose = createMochiComposeRule()
    @get:Rule val rules = withMochiTestActivity(compose)

    private var scope: AppScope? = null
    private var database: AppDatabase? = null
    private val client = OkHttpClient.Builder()
        .dns(object : Dns {
            override fun lookup(hostname: String): List<java.net.InetAddress> =
                error("Media screenshot tests must not connect to $hostname")
        })
        .build()

    @After
    fun cleanUp() {
        compose.activity.viewModelStore.clear()
        scope?.cancel()
        database?.close()
        stopKoin()
    }

    @Test
    fun voicePageDisplaysItsIdleControlsWithoutMicrophoneAccess() {
        val context = compose.activity.applicationContext
        check(ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED)
        startKoin { modules(module { single { client } }) }
        val model = Model(modelId = "fixture-realtime", displayName = "即時語音示範")
        compose.setContent {
            me.rerere.zeroagent.ui.mochi.AppStyle(isDark = true) {
                CompositionLocalProvider(LocalSettings provides Settings()) {
                    RealtimeVoicePage(model, ProviderSetting.OpenAI(), Assistant(), onDismiss = {})
                }
            }
        }
        compose.onNodeWithText(model.displayName).assertIsDisplayed()
        compose.onNodeWithText(compose.activity.getString(R.string.zeroagent_voice_connecting)).assertIsDisplayed()
        compose.onNodeWithContentDescription(compose.activity.getString(R.string.zero_v6_hang_up)).assertIsDisplayed()
        capture("realtime-voice-before-permission-dark")
    }

    @Test
    fun imageGenerationShowsDraftAndOpensAnEmptyGallery() {
        val app = RuntimeEnvironment.getApplication()
        val appScope = AppScope().also { scope = it }
        val db = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java).build().also { database = it }
        val settings = SettingsStore(app, appScope)
        val files = FilesManager(app, FilesRepository(db.managedFileDao()), appScope)
        startKoin { modules(module { single { files }; single { PebbleEngine.Builder().build() } }) }
        val factory = viewModelFactory {
            initializer { ImgGenVM(app, settings, ProviderManager(client, app), GenMediaRepository(db.genMediaDao()), files) }
        }
        val vm = ViewModelProvider.create(compose.activity, factory)[ImgGenVM::class]
        val draft = "在薄霧中的山屋，黑白構圖"
        vm.updatePrompt(draft)
        compose.setContent {
            val navigator = remember { Navigator(mutableListOf(Screen.Setting, Screen.ImageGen)) }
            me.rerere.zeroagent.ui.mochi.AppStyle(isDark = true) {
                CompositionLocalProvider(
                    LocalNavController provides navigator,
                    LocalDarkMode provides true,
                    LocalSettings provides Settings(),
                    LocalToaster provides rememberToasterState(),
                ) { ImageGenPage(vm = vm) }
            }
        }
        compose.onNodeWithText(draft).assertIsDisplayed()
        capture("image-generation-draft-dark")

        compose.onNodeWithContentDescription(compose.activity.getString(R.string.imggen_page_gallery)).performClick()
        val emptyGallery = compose.activity.getString(R.string.imggen_page_no_generated_images)
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithText(emptyGallery).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText(emptyGallery).assertIsDisplayed()
        capture("image-generation-gallery-empty-dark")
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
