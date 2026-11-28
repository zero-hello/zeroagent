package me.rerere.zeroagent.ui.zeroflow

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import com.dokar.sonner.rememberToasterState
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import java.io.File
import java.lang.reflect.Proxy
import kotlinx.coroutines.cancel
import me.rerere.zeroagent.AppScope
import me.rerere.zeroagent.Screen
import me.rerere.zeroagent.data.db.dao.ManagedFileDAO
import me.rerere.zeroagent.data.files.FilesManager
import me.rerere.zeroagent.data.repository.FilesRepository
import me.rerere.hugeicons.HugeIcons
import me.rerere.hugeicons.stroke.Brain02
import me.rerere.hugeicons.stroke.MusicNote03
import me.rerere.hugeicons.stroke.Package
import me.rerere.hugeicons.stroke.Package01
import me.rerere.hugeicons.stroke.Search01
import me.rerere.hugeicons.stroke.Video01
import me.rerere.hugeicons.stroke.Voice
import me.rerere.zeroagent.data.usage.TurnFooter
import me.rerere.zeroagent.data.usage.TurnUsageView
import me.rerere.zeroagent.data.usage.UsageCallView
import me.rerere.zeroagent.data.usage.UsagePurpose
import me.rerere.zeroagent.R
import me.rerere.zeroagent.data.datastore.Settings
import me.rerere.zeroagent.ui.context.LocalSettings
import me.rerere.zeroagent.ui.context.LocalToaster
import me.rerere.zeroagent.ui.components.ai.ComposerPanelLayout
import me.rerere.zeroagent.ui.components.ai.ComposerToolRow
import me.rerere.zeroagent.ui.components.message.TurnUsageLine
import me.rerere.zeroagent.ui.components.ui.UpdateInstallDialog
import me.rerere.zeroagent.ui.designsystem.ZeroTheme
import me.rerere.zeroagent.ui.hooks.useEditState
import me.rerere.zeroagent.ui.pages.chat.DrawerFooter
import me.rerere.zeroagent.ui.pages.chat.ZeroChatDrawerLayout
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import org.junit.Rule
import org.junit.runner.RunWith
import org.junit.Test
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "zh-rTW-w393dp-h800dp-mdpi")
class ZeroFlowScreenshotTest {
    private val compose = createZeroFlowComposeRule()
    @get:Rule val rules = withZeroFlowTestActivity(compose)

    @Test
    fun usageAtPhoneWidth() = renderUsage(dark = true, name = "usage-dark")

    @Test
    @Config(qualifiers = "en-w320dp-h560dp-mdpi")
    fun usageOnNarrowWindowWithLargeText() {
        RuntimeEnvironment.setFontScale(1.3f)
        renderUsage(dark = false, name = "usage-light-narrow")
    }

    @Test
    fun toolPanelUsesOneScrollRegionAndKeepsMediaOrder() {
        var selected = ""
        compose.setContent {
            ZeroTheme.Provide(isDark = true) {
                Box(Modifier.fillMaxSize().background(ZeroTheme.colors.background).padding(12.dp),
                    contentAlignment = Alignment.BottomCenter) {
                    ComposerPanelLayout(
                        onPickImage = { selected = "image" },
                        onTakePic = { selected = "camera" },
                        onPickFile = { selected = "attachment" },
                        modifier = Modifier.heightIn(max = 390.dp).background(ZeroTheme.colors.surface),
                    ) {
                        listOf("影片", "音訊", "語音模式", "模型", "搜尋服務", "擴充功能", "壓縮歷史", "全螢幕編輯").forEach { label ->
                            ComposerToolRow(HugeIcons.Video01, label, onClick = { selected = label })
                        }
                    }
                }
            }
        }
        val image = compose.onNodeWithText("圖片").assertIsDisplayed()
        val camera = compose.onNodeWithText("相機").assertIsDisplayed()
        val attachment = compose.onNodeWithText("附件").assertIsDisplayed()
        check(image.fetchSemanticsNode().boundsInRoot.left < camera.fetchSemanticsNode().boundsInRoot.left)
        check(camera.fetchSemanticsNode().boundsInRoot.left < attachment.fetchSemanticsNode().boundsInRoot.left)
        camera.performClick()
        check(selected == "camera")
        capture("composer-tools-dark")
        compose.onNodeWithText("全螢幕編輯").performScrollTo().assertIsDisplayed().performClick()
        check(selected == "全螢幕編輯")
        capture("composer-tools-scrolled-dark")
    }

    @Test
    fun composerPanelAtPhoneWidth() = renderComposerPanel(dark = true, name = "composer-dark")

    @Test
    @Config(qualifiers = "zh-rTW-w320dp-h560dp-mdpi")
    fun composerPanelOnNarrowWindow() {
        RuntimeEnvironment.setFontScale(1.3f)
        renderComposerPanel(dark = false, name = "composer-light-narrow")
    }

    @Test
    fun drawerAtPhoneWidth() {
        val scope = AppScope()
        val dao = Proxy.newProxyInstance(
            ManagedFileDAO::class.java.classLoader,
            arrayOf(ManagedFileDAO::class.java),
        ) { _, method, _ -> error("The drawer avatar must not access file storage: ${method.name}") } as ManagedFileDAO
        val files = FilesManager(RuntimeEnvironment.getApplication(), FilesRepository(dao), scope)
        startKoin { modules(module { single { files } }) }
        try {
            renderDrawer(dark = true, width = 290, name = "drawer-dark", verifyFooter = true)
        } finally {
            scope.cancel()
            stopKoin()
        }
    }

    @Test
    @Config(qualifiers = "zh-rTW-w320dp-h500dp-mdpi")
    fun drawerInCompactWindow() = renderDrawer(dark = false, width = 220, name = "drawer-light-compact")

    @Test
    fun updateReadyDialog() {
        var installs = 0
        compose.setContent {
            ZeroTheme.Provide(isDark = true) {
                CompositionLocalProvider(LocalSettings provides Settings()) {
                    UpdateInstallDialog(
                        version = "2.6.1", changelog = "更新檔已通過完整性檢查。",
                        ready = true, downloading = false, transfer = null,
                        onInstall = { installs++ }, onDismiss = {},
                    )
                }
            }
        }
        val context = compose.activity
        compose.onNodeWithText(context.getString(R.string.update_apk_ready)).assertIsDisplayed()
        val install = compose.onNodeWithText(context.getString(R.string.update_install_ready_apk))
        install.assertIsDisplayed()
        capture("update-ready-dark", includeDialog = true)
        install.performClick()
        compose.runOnIdle { check(installs == 1) }
    }

    private fun renderComposerPanel(dark: Boolean, name: String) {
        var imagePicks = 0
        compose.setContent {
            ZeroTheme.Provide(isDark = dark) {
                Box(Modifier.fillMaxSize().background(ZeroTheme.colors.background).padding(12.dp), contentAlignment = Alignment.BottomCenter) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp),
                        color = ZeroTheme.colors.surface, border = BorderStroke(1.dp, ZeroTheme.colors.borderSubtle),
                    ) {
                        ComposerPanelLayout(onPickImage = { imagePicks++ }, onTakePic = {}, onPickFile = {}, modifier = Modifier.heightIn(max = 530.dp)) {
                            ComposerToolRow(HugeIcons.Video01, stringResource(R.string.video), onClick = {})
                            ComposerToolRow(HugeIcons.MusicNote03, stringResource(R.string.audio), onClick = {})
                            ComposerToolRow(HugeIcons.Voice, stringResource(R.string.chat_page_voice_title), onClick = {})
                            ComposerToolRow(HugeIcons.Brain02, stringResource(R.string.chat_page_input_model_label), status = "OpenAI: GPT", onClick = {})
                            ComposerToolRow(HugeIcons.Search01, stringResource(R.string.chat_page_input_search_label), onClick = {})
                            ComposerToolRow(HugeIcons.Package, stringResource(R.string.assistant_page_tab_extensions), onClick = {})
                            ComposerToolRow(HugeIcons.Package01, stringResource(R.string.chat_page_compress_context), subtitle = stringResource(R.string.chat_page_compress_context_desc), onClick = {})
                        }
                    }
                }
            }
        }
        val context = compose.activity
        val image = compose.onNodeWithText(context.getString(R.string.zeroflow_media_images))
        image.assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.zeroflow_media_camera)).assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.zeroflow_media_attachment)).assertIsDisplayed()
        capture(name)
        image.performClick()
        compose.runOnIdle { check(imagePicks == 1) }
    }

    private fun renderDrawer(dark: Boolean, width: Int, name: String, verifyFooter: Boolean = false) {
        var searches = 0
        var destination: Screen? = null
        val defaultSettings = Settings()
        val userNickname = "測試使用者"
        val drawerSettings = defaultSettings.copy(displaySetting = defaultSettings.displaySetting.copy(userNickname = userNickname))
        compose.setContent {
            ZeroTheme.Provide(isDark = dark) {
                Box(Modifier.fillMaxSize().background(ZeroTheme.colors.background)) {
                    Box(Modifier.width(width.dp)) {
                        ZeroChatDrawerLayout(
                            onNewChat = {}, onSearch = { searches++ }, onHistory = {}, onShowDetails = {},
                            footer = {
                                if (verifyFooter) {
                                    CompositionLocalProvider(LocalToaster provides rememberToasterState()) {
                                        DrawerFooter(
                                            settings = drawerSettings,
                                            nicknameEditState = useEditState {},
                                            onNavigate = { destination = it },
                                            onAvatarUpdate = {},
                                        )
                                    }
                                }
                            },
                        ) { modifier ->
                            Column(modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                                Text("旅行行程", modifier = Modifier.padding(vertical = 12.dp))
                                Text("整理工作筆記", modifier = Modifier.padding(vertical = 12.dp))
                            }
                        }
                    }
                }
            }
        }
        val context = compose.activity
        val search = compose.onNodeWithText(context.getString(R.string.chat_page_search_chats))
        search.assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.chat_page_history)).assertIsDisplayed()
        val setting = compose.onNodeWithText(context.getString(R.string.settings))
        if (verifyFooter) {
            compose.onNodeWithText(context.getString(R.string.embedded_terminal_title)).assertIsDisplayed()
            compose.onNodeWithText(context.getString(R.string.zeroagent6_tasks)).assertIsDisplayed()
            compose.onNodeWithText(userNickname).assertIsDisplayed()
            setting.assertIsDisplayed()
        }
        capture(name)
        search.performClick()
        if (verifyFooter) setting.performClick()
        compose.runOnIdle {
            check(searches == 1)
            if (verifyFooter) check(destination == Screen.Setting)
        }
    }

    private fun renderUsage(dark: Boolean, name: String) {
        val main = call(UsagePurpose.MAIN, 35_600, 35, 32_000, 1_750)
        val tool = call(UsagePurpose.TOOL_LOOP, 36_500, 339, 34_000, 2_588)
        val usage = TurnUsageView(listOf(main, tool), 72_100L, 374L, 66_000L, 72_100L, true, null, null)
        compose.setContent {
            ZeroTheme.Provide(isDark = dark) {
                Box(Modifier.fillMaxSize().background(ZeroTheme.colors.background).verticalScroll(rememberScrollState()).padding(16.dp)) {
                    TurnUsageLine(TurnFooter(usage, 10_000L, 27_100L, running = false))
                }
            }
        }
        val toggle = compose.onNode(hasClickAction() and hasText("tok/s", substring = true))
        toggle.assertIsDisplayed()
        capture("$name-collapsed")
        toggle.performClick()

        capture("$name-expanded")
        val speed = compose.onNodeWithText("131 tok/s")
        if (name.contains("narrow")) {
            speed.performScrollTo().assertIsDisplayed()
            capture("$name-expanded-scrolled")
            toggle.performScrollTo()
        } else {
            speed.assertIsDisplayed()
        }
        toggle.performClick()
        compose.onNodeWithText("131 tok/s").assertDoesNotExist()
    }

    @OptIn(ExperimentalRoborazziApi::class)
    private fun capture(name: String, includeDialog: Boolean = false) {
        val output = System.getProperty("zeroagent.screenshot.dir") ?: return
        val target = File(output, "$name.png")
        require(target.isAbsolute) { "Use an absolute screenshot output directory" }
        check(target.parentFile?.let { it.isDirectory || it.mkdirs() } == true)
        if (includeDialog) captureScreenRoboImage(target.absolutePath)
        else compose.onRoot().captureRoboImage(target.absolutePath)
        check(target.isFile && target.length() > 0) { "No PNG produced at $target" }
    }

    private fun call(purpose: UsagePurpose, input: Int, output: Int, cached: Int, latency: Long) =
        UsageCallView(purpose.name, input, output, cached, true, null, null, latency, true, 10_000L)
}
