package me.rerere.zeroagent.ui.mochiui

import androidx.compose.ui.test.onNodeWithText

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import java.io.File
import me.rerere.zeroagent.R
import me.rerere.zeroagent.ui.mochi.ZeroIcons
import me.rerere.zeroagent.ui.mochi.AppPalette
import me.rerere.zeroagent.ui.mochi.RouteLayers
import me.rerere.zeroagent.ui.mochi.DestinationBar
import me.rerere.zeroagent.ui.mochi.DockDestination
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "zh-rTW-w393dp-h800dp-xxhdpi")
class NavigationBindingTest {
    private val compose = createMochiComposeRule()
    @get:Rule val rules = withMochiTestActivity(compose)
    private val selected = mutableIntStateOf(0)
    private val bounds = mutableMapOf<Int, androidx.compose.ui.geometry.Rect>()
    private val selections = mutableListOf<Int>()

    @Test
    fun pressedTabKeepsItsTargetAndDragOnlySelectsOnRelease() {
        setDock()
        val first = compose.onNodeWithContentDescription("對話")
        val last = compose.onNodeWithContentDescription("我的")
        val start = first.fetchSemanticsNode().boundsInRoot.center
        val end = last.fetchSemanticsNode().boundsInRoot.center
        first.performTouchInput { down(center) }
        compose.mainClock.advanceTimeBy(350)
        first.assertIsDisplayed()
        check(bounds.getValue(0).width > 0f)
        first.assertIsSelected()
        first.performTouchInput { moveTo(center + Offset((end.x - start.x) * .55f, 0f), 80) }
        compose.mainClock.advanceTimeBy(240)
        first.assertIsSelected()
        compose.runOnIdle { check(selections.isEmpty()) }
        // Last move and up are closer than the tracking delay. The finger, not the
        // delayed lens or its velocity, must select the third destination.
        first.performTouchInput {
            moveTo(center + Offset(end.x - start.x, 0f), 8)
            up()
        }
        compose.mainClock.advanceTimeBy(750)
        last.assertIsSelected()
        compose.runOnIdle { check(selections == listOf(2)) }
    }

    @Test
    fun verticalAndCancelledGesturesLeaveCurrentTabSelected() {
        setDock()
        val first = compose.onNodeWithContentDescription("對話")
        first.performTouchInput {
            down(center)
            moveTo(Offset(centerX, centerY - height))
            up()
        }
        first.assertIsSelected()
        first.performTouchInput {
            down(center)
            moveTo(Offset(centerX + width * 1.65f, centerY))
            cancel()
        }
        first.assertIsSelected()
        compose.runOnIdle { check(selections.isEmpty()) }
    }

    @Test
    fun horizontalDragKeepsTrackingOutsideTheBarUntilRelease() {
        setDock()
        val first = compose.onNodeWithContentDescription("對話")
        val last = compose.onNodeWithContentDescription("我的")
        val distance = last.fetchSemanticsNode().boundsInRoot.center.x - first.fetchSemanticsNode().boundsInRoot.center.x
        first.performTouchInput {
            down(center)
            moveTo(center + Offset(distance / 2f, 0f))
            moveTo(center + Offset(distance, -height.toFloat()))
        }
        first.assertIsSelected()
        first.performTouchInput { up() }
        last.assertIsSelected()
        compose.runOnIdle { check(selections == listOf(2)) }
    }

    @Test
    fun dockKeepsOnlyTheThreeTabs() {
        setDock()
        compose.onNodeWithContentDescription(compose.activity.getString(R.string.accessibility_search)).assertDoesNotExist()
        compose.onNodeWithContentDescription("對話").assertIsSelected()
        listOf("對話", "團隊", "我的").forEach { compose.onNodeWithText(it).assertDoesNotExist() }
        compose.onNodeWithContentDescription("團隊").assertIsDisplayed()
        compose.onNodeWithContentDescription("我的").assertIsDisplayed()
    }

    @Test @Config(qualifiers = "zh-rTW-w393dp-h800dp-420dpi")
    fun releaseTracksTheFingerAt420Dpi() = verifyCenters(2.625f)

    @Test fun releaseTracksTheFingerAt480Dpi() = verifyCenters(3f)

    private fun verifyCenters(density: Float) {
        setDock()
        check(compose.activity.resources.displayMetrics.density == density)
        val tags = listOf("對話", "團隊", "我的")
        for (index in listOf(1, 2, 0)) {
            val tab = compose.onNodeWithContentDescription(tags[index])
            tab.performTouchInput { down(center); up() }
            compose.mainClock.advanceTimeBy(900)
            tab.assertIsSelected()
            val difference = kotlin.math.abs(bounds.getValue(index).center.x - tab.fetchSemanticsNode().boundsInWindow.center.x)
            check(difference <= 1f) { "density=$density tab=$index offset=$difference px" }
        }
        check(selections == listOf(1, 2, 0))
    }

    private fun setDock() = compose.setContent {
        me.rerere.zeroagent.ui.mochi.AppStyle(isDark = true) {
            RouteLayers(
                hasDock = true,
                modifier = Modifier.fillMaxSize(),
                sampledContent = {
                    Box(Modifier.fillMaxSize().background(Brush.linearGradient(
                        listOf(Color(0xFF25364F), Color(0xFF9E5B73), Color(0xFF36554F)),
                    )).drawBehind {
                        val gap = 58.dp.toPx()
                        val height = 106.dp.toPx()
                        for (index in 0..(size.width / gap).toInt()) {
                            val x = gap * index
                            drawLine(
                                color = if (index % 2 == 0) Color(0xFF62BFBB) else Color(0xFFCE93AE),
                                start = Offset(x, size.height),
                                end = Offset(x + 40.dp.toPx(), size.height - height),
                                strokeWidth = 5.dp.toPx(),
                            )
                        }
                    })
                },
                overlayContent = {
                    DestinationBar(
                        modifier = Modifier.align(Alignment.BottomCenter),
                        items = listOf(
                            DockDestination("對話", io.github.neoruaa.glasmio.icons.SfSymbol.House),
                            DockDestination("團隊", io.github.neoruaa.glasmio.icons.SfSymbol.Layers),
                            DockDestination("我的", io.github.neoruaa.glasmio.icons.SfSymbol.PersonFilled),
                        ),
                        selectedIndex = selected.intValue,
                        onItemBounds = { index, rect -> bounds[index] = rect },
                        onSelect = { selections.add(it); selected.intValue = it },
                    )
                },
            )
        }
    }

    @OptIn(ExperimentalRoborazziApi::class)
    private fun capture(name: String) {
        val output = System.getProperty("zeroagent.screenshot.dir") ?: return
        val target = File(output, "$name.png")
        require(target.isAbsolute)
        check(target.parentFile?.let { it.isDirectory || it.mkdirs() } == true)
        captureScreenRoboImage(target.absolutePath)
        check(target.isFile && target.length() > 0)
    }
}
