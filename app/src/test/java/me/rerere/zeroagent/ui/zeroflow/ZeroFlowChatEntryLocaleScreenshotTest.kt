package me.rerere.zeroagent.ui.zeroflow

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureRoboImage
import java.io.File
import me.rerere.zeroagent.R
import me.rerere.zeroagent.Screen
import me.rerere.zeroagent.data.datastore.Settings
import me.rerere.zeroagent.ui.context.LocalNavController
import me.rerere.zeroagent.ui.context.LocalSettings
import me.rerere.zeroagent.ui.context.Navigator
import me.rerere.zeroagent.ui.designsystem.ZeroTheme
import me.rerere.zeroagent.ui.pages.chat.ChatModelSetupCard
import me.rerere.zeroagent.ui.pages.chat.WorkspaceWelcome
import me.rerere.zeroagent.ui.pages.chat.ZeroChatDrawerHeader
import me.rerere.zeroagent.ui.pages.gettingstarted.GettingStartedPage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w393dp-h800dp-mdpi")
class ZeroFlowChatEntryLocaleScreenshotTest {
    private val compose = createZeroFlowComposeRule()
    @get:Rule val rules = withZeroFlowTestActivity(compose)

    @Test
    @Config(qualifiers = "en-w393dp-h800dp-mdpi")
    fun english() = checkEntry(
        "en", "Connect a model, then choose the tools and access you need. You can add a project later.",
        "Set up your first model", "Hi! How can I help?", "Write", "Search Chats", "Chat History",
    )

    @Test
    @Config(qualifiers = "ja-w393dp-h800dp-mdpi")
    fun japanese() = checkEntry(
        "ja", "モデルを設定し、使いたいツールと必要な権限を選んでください。",
        "最初のモデルを設定", "こんにちは！何をお手伝いしましょうか？", "文章作成", "チャットを検索", "チャット履歴",
    )

    @Test
    @Config(qualifiers = "zh-rTW-w393dp-h800dp-mdpi")
    fun traditionalChinese() = checkEntry(
        "zh-tw", "先設定模型，再依需求啟用工具與授予權限。",
        "設定第一個模型", "嗨！有什麼可以幫忙的？", "寫作", "搜尋聊天", "聊天歷史",
    )

    @Test
    @Config(qualifiers = "zh-rCN-w393dp-h800dp-mdpi")
    fun simplifiedChinese() = checkEntry(
        "zh-cn", "先设置模型，再按需启用工具并授予权限。",
        "设置第一个模型", "嗨！有什么可以帮忙的？", "写作", "搜索聊天", "聊天历史",
    )

    private fun checkEntry(
        tag: String,
        intro: String,
        setup: String,
        welcome: String,
        write: String,
        search: String,
        history: String,
    ) {
        val page = mutableIntStateOf(0)
        val navigator = Navigator(mutableListOf(Screen.GettingStarted))
        var draft = ""
        compose.setContent {
            ZeroTheme.Provide(isDark = true) {
                CompositionLocalProvider(LocalSettings provides Settings(), LocalNavController provides navigator) {
                    Box(Modifier.fillMaxSize().background(ZeroTheme.colors.background)) {
                        when (page.intValue) {
                            0 -> GettingStartedPage()
                            1 -> ChatModelSetupCard(
                                providers = emptyList(), onProviderClick = {}, onAllProvidersClick = {},
                                canOfferLocal = false, modifier = Modifier.fillMaxSize(),
                            )
                            2 -> WorkspaceWelcome(onDraft = { draft = it }, taskOverview = {})
                            3 -> ZeroChatDrawerHeader(
                                onNewChat = {}, onSearch = {}, onHistory = {}, modifier = Modifier.width(290.dp),
                            )
                            else -> Unit
                        }
                    }
                }
            }
        }
        compose.onNodeWithText(intro).assertIsDisplayed()
        capture("onboarding-$tag")
        compose.runOnIdle { page.intValue = 1 }
        compose.onNodeWithText(setup).assertIsDisplayed()
        capture("chat-setup-$tag")
        compose.runOnIdle { page.intValue = 2 }
        compose.onNodeWithText(welcome).assertIsDisplayed()
        capture("chat-welcome-$tag")
        compose.onNodeWithText(write).performClick()
        compose.runOnIdle {
            check(draft == compose.activity.getString(R.string.zeroagent6_draft_write))
            page.intValue = 3
        }
        compose.onNodeWithText(search).assertIsDisplayed()
        compose.onNodeWithText(history).assertIsDisplayed()
        capture("chat-drawer-$tag")
    }

    @OptIn(ExperimentalRoborazziApi::class)
    private fun capture(name: String) {
        val output = System.getProperty("zeroagent.screenshot.dir") ?: return
        val target = File(output, "$name.png")
        require(target.isAbsolute)
        target.parentFile.mkdirs()
        compose.onRoot().captureRoboImage(target.absolutePath)
        check(target.isFile && target.length() > 0)
    }
}
