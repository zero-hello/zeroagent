package me.rerere.zeroagent.ui.zeroflow

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.*
import com.github.takahirom.roborazzi.captureRoboImage
import me.rerere.zeroagent.ui.pages.chat.AgentAppViewerInput
import me.rerere.zeroagent.R
import me.rerere.zeroagent.ui.designsystem.ZeroTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "zh-rTW-w393dp-h800dp-mdpi")
class AgentAppPreviewScreenshotTest {
    private val compose = createZeroFlowComposeRule()
    @get:Rule val rules = withZeroFlowTestActivity(compose)

    @Test
    fun externalAppPreviewKeepsChatAndExpandControlVisible() {
        val appFrame = Bitmap.createBitmap(180, 300, Bitmap.Config.ARGB_8888)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        Canvas(appFrame).apply {
            drawColor(Color.rgb(235, 235, 235))
            paint.color = Color.rgb(31, 31, 31)
            drawRect(0f, 0f, 180f, 38f, paint)
            paint.color = Color.rgb(211, 211, 211)
            repeat(4) { i -> drawRect(12f, 51f + 56f * i, 168f, 92f + 56f * i, paint) }
        }
        var expanded = false
        compose.setContent {
            ZeroTheme.Provide(isDark = true) {
                Column(Modifier.fillMaxSize().background(ZeroTheme.colors.background)) {
                    Text("ZeroAgent", Modifier.padding(16.dp), style = MaterialTheme.typography.titleLarge)
                    Box(Modifier.weight(1f).fillMaxWidth().padding(16.dp)) {
                        Text("幫我看看商品規格", Modifier.align(Alignment.TopStart))
                        me.rerere.zeroagent.ui.pages.chat.AgentAppPreviewCard("商店", appFrame, false, false,
                            { expanded = true }, Modifier.align(Alignment.CenterEnd))
                    }
                    AgentAppViewerInput({}) {}
                }
            }
        }
        compose.onNodeWithText("幫我看看商品規格").assertIsDisplayed()
        capture("agent-app-picture-in-picture-dark")
        compose.onNodeWithTag("agent_app_preview_expand").assertIsDisplayed().performClick()
        compose.runOnIdle { check(expanded) }
    }

    @Test
    fun appAccessibilityGuideOffersSettingsAndSystemBrowser() {
        var selected = ""
        compose.setContent {
            ZeroTheme.Provide(isDark = true) {
                me.rerere.zeroagent.ui.pages.chat.AgentAppAccessibilityGuide(
                    onSettings = { selected = "settings" }, onBrowser = { selected = "browser" },
                    modifier = Modifier.padding(16.dp),
                )
            }
        }
        capture("agent-app-accessibility-guide-dark")
        compose.onNodeWithText(compose.activity.getString(R.string.setting_page_accessibility_open_settings))
            .assertIsDisplayed().performClick()
        compose.runOnIdle { check(selected == "settings") }
        compose.onNodeWithText(compose.activity.getString(R.string.shopping_platform_browser))
            .assertIsDisplayed().performClick()
        compose.runOnIdle { check(selected == "browser") }
    }

    private fun capture(name: String) {
        val directory = System.getProperty("zeroagent.screenshot.dir") ?: return
        val target = File(directory, "$name.png")
        target.parentFile.mkdirs()
        compose.onRoot().captureRoboImage(target.absolutePath)
        check(target.isFile && target.length() > 0)
    }
}

