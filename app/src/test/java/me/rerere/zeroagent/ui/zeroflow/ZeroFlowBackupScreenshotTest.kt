package me.rerere.zeroagent.ui.zeroflow

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.room.Room
import com.dokar.sonner.rememberToasterState
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureRoboImage
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.pebbletemplates.pebble.PebbleEngine
import java.io.File
import java.io.IOException
import kotlinx.coroutines.cancel
import me.rerere.zeroagent.AppScope
import me.rerere.zeroagent.R
import me.rerere.zeroagent.Screen
import me.rerere.zeroagent.data.datastore.SettingsStore
import me.rerere.zeroagent.data.db.AppDatabase
import me.rerere.zeroagent.data.db.fts.MessageFtsManager
import me.rerere.zeroagent.data.files.FilesManager
import me.rerere.zeroagent.data.repository.ConversationRepository
import me.rerere.zeroagent.data.repository.FilesRepository
import me.rerere.zeroagent.data.sync.BackupManager
import me.rerere.zeroagent.data.sync.S3Sync
import me.rerere.zeroagent.data.sync.webdav.WebDavSync
import me.rerere.zeroagent.ui.context.LocalNavController
import me.rerere.zeroagent.ui.context.LocalToaster
import me.rerere.zeroagent.ui.context.Navigator
import me.rerere.zeroagent.ui.designsystem.ZeroTheme
import me.rerere.zeroagent.ui.pages.backup.BackupVM
import me.rerere.zeroagent.ui.pages.backup.tabs.ReminderTab
import me.rerere.zeroagent.ui.pages.backup.tabs.S3Tab
import me.rerere.zeroagent.ui.pages.backup.tabs.WebDavTab
import me.rerere.zeroagent.utils.JsonInstant
import org.junit.After
import org.junit.Before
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
class ZeroFlowBackupScreenshotTest {
    private val compose = createZeroFlowComposeRule()
    @get:Rule val rules = withZeroFlowTestActivity(compose)

    private lateinit var appScope: AppScope
    private lateinit var database: AppDatabase
    private lateinit var httpClient: HttpClient
    private lateinit var viewModels: ViewModelProvider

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
        startKoin { modules(module { single { PebbleEngine.Builder().build() } }) }
        val store = SettingsStore(app, appScope)
        val backupManager = BackupManager(app, database, store, JsonInstant)
        httpClient = HttpClient(OkHttp) {
            engine {
                config {
                    addInterceptor { throw IOException("Network disabled for backup screenshots") }
                }
            }
        }
        viewModels = ViewModelProvider.create(compose.activity, viewModelFactory {
            initializer {
                BackupVM(store, WebDavSync(backupManager, app, httpClient), S3Sync(backupManager, app, httpClient), conversations, files)
            }
        })
    }

    @After
    fun releaseFixtures() {
        if (::viewModels.isInitialized) compose.activity.viewModelStore.clear()
        if (::appScope.isInitialized) appScope.cancel()
        if (::httpClient.isInitialized) httpClient.close()
        if (::database.isInitialized) database.close()
        stopKoin()
    }

    @Test
    fun webDavBackupDark() {
        showBackup(dark = true) { WebDavTab(it, onShowRestartDialog = {}) }
        assertVisible(R.string.backup_page_webdav_server_address)
        capture("backup-webdav-dark")
    }

    @Test
    fun s3BackupDark() {
        showBackup(dark = true) { S3Tab(it, onShowRestartDialog = {}) }
        assertVisible(R.string.backup_page_s3_endpoint)
        capture("backup-s3-dark")
    }

    @Test
    @Config(qualifiers = "zh-rTW-w320dp-h560dp-mdpi")
    fun backupReminderCompactLight() {
        showBackup(dark = false) { ReminderTab(it) }
        assertVisible(R.string.backup_page_reminder_enable)
        capture("backup-reminder-compact-light")
    }

    private fun showBackup(dark: Boolean, content: @Composable (BackupVM) -> Unit) {
        val backup = viewModels[BackupVM::class]
        compose.setContent {
            val navigator = remember { Navigator(mutableListOf(Screen.Setting, Screen.Backup)) }
            ZeroTheme.Provide(isDark = dark) {
                CompositionLocalProvider(
                    LocalNavController provides navigator,
                    LocalToaster provides rememberToasterState(),
                ) {
                    Box(Modifier.fillMaxSize()) { content(backup) }
                }
            }
        }
    }

    private fun assertVisible(text: Int) {
        compose.onNodeWithText(compose.activity.getString(text)).assertIsDisplayed()
    }

    @OptIn(ExperimentalRoborazziApi::class)
    private fun capture(name: String) {
        val output = System.getProperty("zeroagent.screenshot.dir") ?: return
        val target = File(output, "$name.png")
        require(target.isAbsolute) { "Use an absolute screenshot output directory" }
        target.parentFile.mkdirs()
        compose.onRoot().captureRoboImage(target.absolutePath)
        check(target.isFile && target.length() > 0) { "No PNG produced at $target" }
    }
}
