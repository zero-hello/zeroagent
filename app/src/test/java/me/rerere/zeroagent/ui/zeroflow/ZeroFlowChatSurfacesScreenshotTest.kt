package me.rerere.zeroagent.ui.zeroflow

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import java.io.File
import me.rerere.ai.provider.Model
import me.rerere.ai.provider.ProviderSetting
import me.rerere.zeroagent.R
import me.rerere.zeroagent.data.datastore.Settings
import me.rerere.zeroagent.ui.components.richtext.MarkdownBlock
import me.rerere.zeroagent.ui.context.LocalSettings
import me.rerere.zeroagent.ui.designsystem.ZeroAppearance
import me.rerere.zeroagent.ui.designsystem.ZeroHairlineCard
import me.rerere.zeroagent.ui.designsystem.ZeroQuotePreviewCard
import me.rerere.zeroagent.ui.designsystem.ZeroTheme
import me.rerere.zeroagent.ui.pages.chat.ChatModelSetupCard
import me.rerere.zeroagent.ui.pages.chat.ZeroChatModelSelector
import me.rerere.zeroagent.ui.pages.developer.ZeroUiTestScreen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "zh-rTW-w393dp-h800dp-mdpi")
class ZeroFlowChatSurfacesScreenshotTest {
    private val compose = createZeroFlowComposeRule()
    @get:Rule val rules = withZeroFlowTestActivity(compose)

    @Test
    @Config(qualifiers = "zh-rTW-w320dp-h560dp-mdpi")
    fun firstModelSetupChoosesACloudProviderOnANarrowWindow() {
        RuntimeEnvironment.setFontScale(1.3f)
        val provider = ProviderSetting.OpenAI(name = "範例供應商")
        var selected: ProviderSetting? = null
        compose.setContent {
            ZeroTheme.Provide(isDark = false) {
                Box(
                    Modifier.fillMaxSize().background(ZeroTheme.colors.background),
                    contentAlignment = Alignment.Center,
                ) {
                    ChatModelSetupCard(
                        providers = listOf(provider),
                        onProviderClick = { selected = it },
                        onAllProvidersClick = {},
                        canOfferLocal = false,
                    )
                }
            }
        }
        val activity = compose.activity
        compose.onNodeWithText(activity.getString(R.string.chat_setup_title)).assertIsDisplayed()
        capture("first-model-setup-light-narrow")
        compose.onNodeWithText(activity.getString(R.string.chat_setup_provider)).assertIsDisplayed().performClick()
        val providerOption = compose.onNodeWithText(provider.name).assertIsDisplayed()
        capture("first-model-provider-menu-light-narrow", includePopup = true)
        providerOption.performClick()
        compose.runOnIdle { check(selected == provider) }
    }

    @Test
    fun markdownReplyKeepsTheHeadingQuoteAndTableReadable() {
        compose.setContent {
            ChatSurface(isDark = true) {
                ZeroHairlineCard(Modifier.fillMaxWidth()) {
                    MarkdownBlock(
                        content = """
                            # 旅行規劃

                            先保留兩小時給博物館。**交通時間**請另外估算。

                            > 建議先確認週末開館時間。

                            | 行程 | 時間 |
                            | --- | --- |
                            | 博物館 | 10:00 |
                            | 午餐 | 12:30 |
                        """.trimIndent(),
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                    )
                }
            }
        }
        compose.onNodeWithText("旅行規劃", substring = true).assertIsDisplayed()
        compose.onNodeWithText("建議先確認週末開館時間。", substring = true).assertIsDisplayed()
        capture("markdown-reply-dark")
    }

    @Test
    fun developerShowcaseDisplaysItsSemanticColorPalette() {
        compose.setContent { ZeroUiTestScreen(onBack = {}) }
        compose.onNodeWithText(compose.activity.getString(R.string.zero_v6_showcase)).assertIsDisplayed()
        compose.onNodeWithText("surfaceElevated").assertIsDisplayed()
        compose.onNodeWithText("accentOlive").assertIsDisplayed()
        capture("developer-showcase-palette-light")
    }

    @Test
    @Config(qualifiers = "zh-rTW-w320dp-h560dp-mdpi")
    fun chatModelSelectorSeparatesCloudAndLocalModels() {
        RuntimeEnvironment.setFontScale(1.3f)
        val cloudModel = Model(modelId = "cloud-fixture", displayName = "Cloud Chat")
        val localModel = Model(modelId = "local-fixture", displayName = "Local Chat")
        val cloud = ProviderSetting.OpenAI(name = "Cloud", models = listOf(cloudModel))
        val local = ProviderSetting.LiteRtLocal(enabled = true, models = listOf(localModel))
        var selected by mutableStateOf(cloudModel)
        compose.activityRule.scenario.onActivity { ZeroAppearance.get(it.applicationContext).updateSoundPreference(false) }
        compose.setContent {
            ChatSurface(isDark = true) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                    ZeroChatModelSelector(selected, listOf(cloud, local), onSelect = { selected = it })
                }
            }
        }
        val activity = compose.activity
        val currentModel = compose.onNodeWithText("Cloud: Cloud Chat")
        currentModel.assertIsDisplayed()
        capture("chat-model-selector-dark-narrow")
        currentModel.performClick()
        compose.onNodeWithText(activity.getString(R.string.zero_v6_model_cloud)).assertIsDisplayed()
        compose.onNodeWithText(activity.getString(R.string.zero_v6_model_local)).assertIsDisplayed()
        val localOption = compose.onNodeWithText(localModel.displayName).assertIsDisplayed()
        capture("chat-model-menu-dark-narrow", includePopup = true)
        localOption.performClick()
        compose.onNodeWithText("${local.name}: ${localModel.displayName}").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "zh-rTW-w320dp-h560dp-mdpi")
    fun quickAskSelectedTextPreviewCanBeDismissedAtLargeTextSize() {
        RuntimeEnvironment.setFontScale(1.3f)
        val quote = "先搭車到市中心，再沿河散步。這段選取文字保留在引用預覽內，方便針對原文繼續提問。"
        val closeDescription = compose.activity.getString(R.string.quick_chat_close)
        compose.setContent {
            ChatSurface(isDark = false) {
                var showQuote by remember { mutableStateOf(true) }
                if (showQuote) ZeroQuotePreviewCard(quote, closeDescription, onClose = { showQuote = false })
            }
        }
        val preview = compose.onNodeWithText(quote)
        preview.assertIsDisplayed()
        capture("quick-ask-quote-light-narrow")
        compose.onNodeWithContentDescription(closeDescription).assertIsDisplayed().performClick()
        preview.assertDoesNotExist()
    }

    @Composable
    private fun ChatSurface(isDark: Boolean, content: @Composable () -> Unit) {
        ZeroTheme.Provide(isDark = isDark) {
            CompositionLocalProvider(LocalSettings provides Settings()) {
                Box(
                    Modifier.fillMaxSize()
                        .background(ZeroTheme.colors.background)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                ) { content() }
            }
        }
    }

    @OptIn(ExperimentalRoborazziApi::class)
    private fun capture(name: String, includePopup: Boolean = false) {
        val output = System.getProperty("zeroagent.screenshot.dir") ?: return
        val target = File(output, "$name.png")
        require(target.isAbsolute) { "Use an absolute screenshot output directory" }
        check(target.parentFile?.let { it.isDirectory || it.mkdirs() } == true)
        if (includePopup) captureScreenRoboImage(target.absolutePath)
        else compose.onRoot().captureRoboImage(target.absolutePath)
        check(target.isFile && target.length() > 0) { "No PNG produced at $target" }
    }
}
