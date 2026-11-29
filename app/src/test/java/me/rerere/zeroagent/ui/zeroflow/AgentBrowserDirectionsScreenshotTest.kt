package me.rerere.zeroagent.ui.zeroflow

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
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
import me.rerere.zeroagent.R
import me.rerere.zeroagent.browser.BrowserAiAction
import me.rerere.zeroagent.browser.BrowserAiActionKind
import me.rerere.zeroagent.browser.BrowserAiActionOutcome
import me.rerere.zeroagent.ui.pages.chat.AgentBrowserPreviewCard
import me.rerere.zeroagent.ui.pages.chat.AgentBrowserThumbnail
import me.rerere.zeroagent.ui.pages.chat.AgentBrowserLiveContent
import me.rerere.zeroagent.ui.designsystem.ZeroHairlineCard
import me.rerere.zeroagent.ui.designsystem.ZeroStatusDot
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
class AgentBrowserDirectionsScreenshotTest {
    private val compose = createZeroFlowComposeRule()
    @get:Rule val rules = withZeroFlowTestActivity(compose)

    @Test
    fun compareThreeBrowserCardsUsingTheSamePage() {
        var direction by mutableIntStateOf(1)
        compose.setContent {
            ZeroTheme.Provide(isDark = true) {
                Column(
                    Modifier.fillMaxSize().background(ZeroTheme.colors.background).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
                ) {
                    Text("週日開放到幾點？", style = MaterialTheme.typography.titleLarge)
                    ZeroHairlineCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (direction != 2) DirectionHeading()
                            if (direction == 3) {
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Box(Modifier.weight(1f)) { AgentBrowserFixturePage(Modifier.aspectRatio(1.1f)) }
                                    Column(Modifier.weight(.65f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text("步驟 2", style = MaterialTheme.typography.labelMedium)
                                        Text("正在讀取開放時間", style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            } else {
                                AgentBrowserFixturePage(Modifier.aspectRatio(1.6f))
                                if (direction == 2) DirectionHeading()
                                Text("步驟 2 · 正在讀取開放時間", style = MaterialTheme.typography.bodySmall,
                                    color = ZeroTheme.colors.textSecondary)
                            }
                        }
                    }
                }
            }
        }
        val directory = System.getProperty("zeroagent.screenshot.dir") ?: return
        for (choice in 1..3) {
            compose.runOnIdle { direction = choice }
            val target = File(directory, "agent-browser-direction-$choice-dark.png")
            target.parentFile.mkdirs()
            compose.onRoot().captureRoboImage(target.absolutePath)
            check(target.isFile && target.length() > 0)
        }
    }
}

@Composable
private fun DirectionHeading() {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ZeroStatusDot()
        Text("museum.example", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
        Text("展開", style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
internal fun AgentBrowserFixturePage(modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(ZeroTheme.colors.surfaceElevated).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("市立美術館", style = MaterialTheme.typography.titleMedium)
        Text("參觀資訊", style = MaterialTheme.typography.labelLarge, color = ZeroTheme.colors.textSecondary)
        Spacer(Modifier.height(3.dp))
        Text("週日 10:00–18:00", style = MaterialTheme.typography.bodyMedium)
    }
}

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "zh-rTW-w393dp-h800dp-mdpi")
class AgentBrowserSurfacesScreenshotTest {
    private val compose = createZeroFlowComposeRule()
    @get:Rule val rules = withZeroFlowTestActivity(compose)
    private val open = BrowserAiAction(1L, BrowserAiActionKind.OPEN, "https://museum.example/visit", BrowserAiActionOutcome.OK, 0L, 1)
    private val read = BrowserAiAction(2L, BrowserAiActionKind.READ, "開放時間", BrowserAiActionOutcome.OK, 1L, 2)

    @Test
    fun showsCurrentAndCompletedPreviewWithTheSameFinalFrame() {
        var active by mutableStateOf(true)
        var expansions = 0
        val pageFrame = createFixtureBrowserFrame()
        compose.setContent {
            ZeroTheme.Provide(isDark = true) {
                Column(Modifier.fillMaxSize().background(ZeroTheme.colors.background).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically)) {
                    Text("週日開放到幾點？", style = MaterialTheme.typography.titleLarge)
                    AgentBrowserPreviewCard(
                        "museum.example", active, read, { expansions++ },
                        preview = { AgentBrowserThumbnail(pageFrame, active, it) },
                    )
                }
            }
        }
        compose.onNodeWithText(compose.activity.getString(R.string.zeroflow_browser_open_live)).assertIsDisplayed()
        capture("agent-browser-active-dark")
        compose.runOnIdle { active = false }
        compose.onNodeWithText("museum.example").assertIsDisplayed()
        capture("agent-browser-finished-dark")
        compose.onNode(hasClickAction() and hasText("museum.example")).performClick()
        compose.runOnIdle { check(expansions == 1) }
    }

    @Test
    @Config(qualifiers = "en-w320dp-h560dp-mdpi")
    fun viewerExposesTimelineAndManualControlInANarrowWindow() {
        var manual by mutableStateOf(false)
        var reloads = 0
        compose.setContent {
            ZeroTheme.Provide(isDark = true) {
                AgentBrowserLiveContent(
                    url = "https://museum.example/visit", progress = if (manual) 100 else 45,
                    active = true, manual = manual, waiting = false, actions = listOf(read, open),
                    onDismiss = {}, onCopy = {}, onRefresh = { reloads++ }, onToggleManual = { manual = !manual },
                    viewport = { AgentBrowserFixturePage(it) },
                )
            }
        }
        compose.onNodeWithText("Agent in control").assertIsDisplayed()
        compose.onNodeWithContentDescription("Refresh page").assertIsNotEnabled()
        capture("agent-browser-live-agent-dark-narrow")
        compose.onNodeWithText("Show steps").performClick()
        compose.onNodeWithText("Step 1", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Take over").performClick()
        compose.onNodeWithText("Manual control").assertIsDisplayed()
        capture("agent-browser-live-manual-dark-narrow")
        compose.onNodeWithContentDescription("Refresh page").performClick()
        compose.onNodeWithText("Return to Agent").performClick()
        compose.onNodeWithText("Agent in control").assertIsDisplayed()
        compose.runOnIdle { check(reloads == 1) }
    }

    private fun capture(name: String) {
        val directory = System.getProperty("zeroagent.screenshot.dir") ?: return
        val target = File(directory, "$name.png")
        target.parentFile.mkdirs()
        compose.onRoot().captureRoboImage(target.absolutePath)
        check(target.isFile && target.length() > 0)
    }
}

private fun createFixtureBrowserFrame(): Bitmap = Bitmap.createBitmap(480, 300, Bitmap.Config.ARGB_8888).also { image ->
    val canvas = Canvas(image)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    canvas.drawColor(Color.rgb(246, 246, 242))
    paint.color = Color.rgb(30, 31, 28)
    paint.typeface = Typeface.DEFAULT_BOLD
    paint.textSize = 36f
    canvas.drawText("City Art Museum", 26f, 55f, paint)
    paint.typeface = Typeface.DEFAULT
    paint.textSize = 25f
    canvas.drawText("Sunday hours", 26f, 140f, paint)
    paint.textSize = 40f
    canvas.drawText("10:00–18:00", 26f, 196f, paint)
    paint.color = Color.rgb(122, 139, 105)
    canvas.drawRect(26f, 84f, 454f, 88f, paint)
    canvas.drawRect(26f, 247f, 454f, 252f, paint)
}
