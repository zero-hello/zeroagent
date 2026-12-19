package me.rerere.zeroagent.ui.zeroflow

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
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import java.io.File
import me.rerere.zeroagent.R
import me.rerere.zeroagent.ui.designsystem.ZeroIcons
import me.rerere.zeroagent.ui.designsystem.ZeroTheme
import me.rerere.zeroagent.ui.designsystem.glass.ZeroDockLensTag
import me.rerere.zeroagent.ui.designsystem.glass.ZeroGlassHost
import me.rerere.zeroagent.ui.designsystem.glass.ZeroLiquidBottomBar
import me.rerere.zeroagent.ui.designsystem.glass.ZeroLiquidNavItem
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "zh-rTW-w393dp-h800dp-xxhdpi")
class ZeroLiquidDockScreenshotTest {
    private val compose = createZeroFlowComposeRule()
    @get:Rule val rules = withZeroFlowTestActivity(compose)
    private val selected = mutableIntStateOf(0)
    private val searching = mutableStateOf(false)
    private val selections = mutableListOf<Int>()
    private val query = mutableStateOf("")

    @Test
    fun pressLiftsBeforeMovementAndDragOnlySelectsOnRelease() {
        setDock()
        val first = compose.onNodeWithContentDescription("對話")
        val last = compose.onNodeWithContentDescription("我的")
        val lens = compose.onNodeWithTag(ZeroDockLensTag)
        val start = first.fetchSemanticsNode().boundsInRoot.center
        val end = last.fetchSemanticsNode().boundsInRoot.center
        first.performTouchInput { down(center) }
        compose.mainClock.advanceTimeBy(350)
        lens.assertIsDisplayed()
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
    fun detachedSearchRestoresTabsOnClose() {
        setDock()
        val open = compose.onNodeWithContentDescription(compose.activity.getString(R.string.accessibility_search))
        val tabBounds = compose.onNodeWithContentDescription("我的").getUnclippedBoundsInRoot()
        val searchBounds = open.getUnclippedBoundsInRoot()
        check(tabBounds.right <= searchBounds.left)
        val tabCenterY = (tabBounds.top.value + tabBounds.bottom.value) / 2f
        val searchCenterY = (searchBounds.top.value + searchBounds.bottom.value) / 2f
        check(kotlin.math.abs(tabCenterY - searchCenterY) <= 2f)
        capture("dock-search-detached")
        open.performTouchInput { down(center) }
        compose.mainClock.advanceTimeBy(350)
        open.performTouchInput { up() }
        compose.onNode(hasSetTextAction()).performTextInput("旅行")
        compose.runOnIdle { check(query.value == "旅行") }
        compose.onNodeWithContentDescription(compose.activity.getString(android.R.string.cancel)).performClick()
        compose.onNode(hasSetTextAction()).assertDoesNotExist()
        compose.onNodeWithContentDescription("對話").assertIsSelected()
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
            val lens = compose.onNodeWithTag(ZeroDockLensTag).fetchSemanticsNode()
            val difference = kotlin.math.abs(lens.boundsInRoot.center.x - tab.fetchSemanticsNode().boundsInRoot.center.x)
            check(difference <= 1f) { "density=$density tab=$index offset=$difference px" }
        }
        check(selections == listOf(1, 2, 0))
    }

    private fun setDock() = compose.setContent {
        ZeroTheme.Provide(isDark = true) {
            ZeroGlassHost(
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
                    ZeroLiquidBottomBar(
                        modifier = Modifier.align(Alignment.BottomCenter),
                        items = listOf(
                            ZeroLiquidNavItem("對話", ZeroIcons.Chat),
                            ZeroLiquidNavItem("團隊", ZeroIcons.Puzzle),
                            ZeroLiquidNavItem("我的", ZeroIcons.User),
                        ),
                        selectedIndex = selected.intValue,
                        onSelect = { selections.add(it); selected.intValue = it },
                        searching = searching.value,
                        query = query.value,
                        onQueryChange = { query.value = it },
                        onSearchToggle = { searching.value = !searching.value },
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
