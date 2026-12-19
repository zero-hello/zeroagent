package me.rerere.zeroagent.ui.zeroflow

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.room.Room
import me.rerere.zeroagent.ui.components.ui.rememberToasterState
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
import me.rerere.zeroagent.service.ChatService
import me.rerere.zeroagent.ui.context.LocalNavController
import me.rerere.zeroagent.ui.context.LocalToaster
import me.rerere.zeroagent.ui.context.Navigator
import me.rerere.zeroagent.ui.designsystem.ZeroTheme
import me.rerere.zeroagent.ui.pages.backup.BackupPage
import me.rerere.zeroagent.ui.pages.backup.BackupVM
import me.rerere.zeroagent.ui.pages.backup.tabs.ImportExportTab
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
import sun.misc.Unsafe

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
        val store = SettingsStore(app, appScope)
        startKoin {
            modules(module {
                single { PebbleEngine.Builder().build() }
                single<AppDatabase> { database }
                single<ConversationRepository> { conversations }
                single<SettingsStore> { store }
                single<ChatService> { inactiveChatService() }
            })
        }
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
    fun fullBackupPageSwitchesTabs() {
        showBackup(dark = true) { BackupPage(vm = it) }

        assertVisible(R.string.backup_page_title)
        backupTab(R.string.backup_page_import_export).assertIsDisplayed().assertIsSelected()
        compose.onNodeWithText("開啟備份並預覽").assertIsDisplayed()
        capture("backup-page-import-export-dark")

        selectBackupTab(R.string.backup_page_webdav_backup)
        assertVisible(R.string.backup_page_webdav_server_address)
        capture("backup-page-webdav-dark")

        selectBackupTab(R.string.backup_page_s3_backup)
        assertVisible(R.string.backup_page_s3_endpoint)
        capture("backup-page-s3-dark")

        selectBackupTab(R.string.backup_page_reminder)
        assertVisible(R.string.backup_page_reminder_enable)
        capture("backup-page-reminder-dark")

        selectBackupTab(R.string.backup_page_import_export)
        compose.onNodeWithText("開啟備份並預覽").assertIsDisplayed()
    }

    private fun backupTab(label: Int): SemanticsNodeInteraction =
        compose.onNode(hasClickAction() and hasText(compose.activity.getString(label)))

    private fun selectBackupTab(label: Int) {
        val tab = backupTab(label)
        tab.performScrollTo().assertIsDisplayed().performClick()
        compose.waitForIdle()
        tab.assertIsSelected()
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

    @Test
    fun portableBackupDark() {
        showBackup(dark = true) { ImportExportTab(it, onShowRestartDialog = {}) }
        val chooseExport = compose.onNodeWithText("選擇資料並匯出")
        chooseExport.assertIsDisplayed()
        compose.onNodeWithText("開啟備份並預覽").assertIsDisplayed()
        capture("backup-import-export-dark")

        chooseExport.performClick()
        compose.onNodeWithText("選擇要匯出的資料").assertIsDisplayed()
        compose.onNodeWithText("外觀與閱讀設定").assertIsDisplayed()
        compose.onNodeWithText("匯出").assertIsNotEnabled()
        capture("backup-portable-export-chooser-dark", compose.onNode(isDialog()))
        compose.onNodeWithText("取消").performClick()
    }

    private fun inactiveChatService(): ChatService {
        // Reuse the constructor-free fixture pattern from ToolTestSupport. Opening the chooser
        // reads the in-memory repository. ChatService is only used when applying a replacement.
        val field = Unsafe::class.java.getDeclaredField("theUnsafe").apply { isAccessible = true }
        return (field.get(null) as Unsafe).allocateInstance(ChatService::class.java) as ChatService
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
                    Box(Modifier.fillMaxSize().background(ZeroTheme.colors.background)) { content(backup) }
                }
            }
        }
    }

    private fun assertVisible(text: Int) {
        compose.onNodeWithText(compose.activity.getString(text)).assertIsDisplayed()
    }

    @OptIn(ExperimentalRoborazziApi::class)
    private fun capture(name: String, node: SemanticsNodeInteraction = compose.onRoot()) {
        val output = System.getProperty("zeroagent.screenshot.dir") ?: return
        val target = File(output, "$name.png")
        require(target.isAbsolute) { "Use an absolute screenshot output directory" }
        target.parentFile.mkdirs()
        node.captureRoboImage(target.absolutePath)
        check(target.isFile && target.length() > 0) { "No PNG produced at $target" }
    }
}
