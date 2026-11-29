package me.rerere.zeroagent.ui.zeroflow

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureRoboImage
import java.io.File
import me.rerere.zeroagent.ui.designsystem.ZeroTheme
import me.rerere.zeroagent.ui.theme.JetbrainsMono
import me.rerere.zeroagent.ui.theme.ZeroAgentFontFamily
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "zh-rTW-w393dp-h800dp-mdpi")
class ZeroFlowTypographyScreenshotTest {
    private val compose = createZeroFlowComposeRule()
    @get:Rule val rules = withZeroFlowTestActivity(compose)

    @Test
    fun traditionalChineseUsesBundledTypography() = captureTypography(
        title = "繁體中文與 English",
        expected = ZeroAgentFontFamily,
        name = "typography-zh-tw",
    )

    @Test
    @Config(qualifiers = "en-w393dp-h800dp-mdpi")
    fun englishUsesBundledTypography() = captureTypography(
        title = "English with 繁體中文",
        expected = ZeroAgentFontFamily,
        name = "typography-en",
    )

    @Test
    @Config(qualifiers = "ja-w393dp-h800dp-mdpi")
    fun japaneseUsesManropeWithJapaneseGlyphFallback() = captureTypography(
        title = "日本語と English",
        expected = ZeroAgentFontFamily,
        name = "typography-ja",
    )

    @OptIn(ExperimentalRoborazziApi::class)
    private fun captureTypography(title: String, expected: FontFamily, name: String) {
        compose.setContent {
            ZeroTheme.Provide(isDark = true) {
                val typography = MaterialTheme.typography
                check(typography.bodyLarge.fontFamily == expected)
                check(typography.titleLarge.fontFamily == expected)
                Column(
                    Modifier.fillMaxWidth().background(ZeroTheme.colors.surface).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(title, style = typography.titleLarge)
                    Text("模型名稱 Model · 131 tok/s", style = typography.bodyLarge)
                    Text("val count = 131  // 詞元", fontFamily = JetbrainsMono)
                }
            }
        }
        compose.onNodeWithText(title).assertIsDisplayed()
        val output = System.getProperty("zeroagent.screenshot.dir") ?: return
        val target = File(output, "$name.png")
        require(target.isAbsolute)
        target.parentFile.mkdirs()
        compose.onRoot().captureRoboImage(target.absolutePath)
        check(target.isFile && target.length() > 0)
    }
}
