package me.rerere.zeroagent.ui.zeroflow

import android.app.Application
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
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
        val idleBounds = first.getUnclippedBoundsInRoot()
        capture("dock-idle")
        first.performTouchInput { down(center) }
        compose.mainClock.advanceTimeBy(350)
        lens.assertIsDisplayed()
        val liftedBounds = lens.getUnclippedBoundsInRoot()
        check((liftedBounds.bottom - liftedBounds.top) in 68.dp..72.dp)
        check(liftedBounds.left >= idleBounds.left && (liftedBounds.right - liftedBounds.left) <= (idleBounds.right - idleBounds.left) * 1.12f + 3.dp)
        first.assertIsSelected()
        capture("dock-lens-pressed")

        val density = compose.activity.resources.displayMetrics.density
        check(density == 3f)
        val origin = first.fetchSemanticsNode().boundsInRoot.left
        val errors = listOf(.61f, 1.87f, .45f, 2.60f, 1.65f).map { step ->
            var x = 0f
            first.performTouchInput {
                x = centerX + width * step
                moveTo(Offset(x, centerY), 24)
            }
            compose.mainClock.advanceTimeBy(32)
            val actual = lens.fetchSemanticsNode().boundsInRoot.center.x
            val error = kotlin.math.abs(actual - (origin + x))
            check(error < 1f) { "Expected "+(origin+x)+" px, got "+actual+" px" }
            check(selections.isEmpty())
            error
        }
        println("480dpi live dock absolute errors (px) = $errors")
        compose.mainClock.advanceTimeBy(350)
        last.assertIsNotSelected()
        lens.assertIsDisplayed()
        capture("dock-lens-drag-contact")
        first.performTouchInput { up() }
        last.assertIsSelected()
        check(selections == listOf(2))
        compose.mainClock.advanceTimeBy(700)
        lens.assertIsDisplayed()
        val settled = lens.fetchSemanticsNode().boundsInRoot.center.x
        check(kotlin.math.abs(settled - last.fetchSemanticsNode().boundsInRoot.center.x) <= 1f)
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
    }

    @Test
    fun searchSharesTabBoundsAndRestoresTabsOnClose() {
        setDock()
        val open = compose.onNodeWithContentDescription(compose.activity.getString(R.string.accessibility_search))
        val tabBounds = compose.onNodeWithContentDescription("我的").getUnclippedBoundsInRoot()
        val searchBounds = open.getUnclippedBoundsInRoot()
        check(tabBounds.right == searchBounds.left)
        check(tabBounds.top == searchBounds.top && tabBounds.bottom == searchBounds.bottom)
        capture("dock-search-integrated")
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
    fun pagerPositionIsPixelAlignedAt420Dpi() = checkPager(2.625f)

    @Test fun pagerPositionIsPixelAlignedAt480Dpi() = checkPager(3f)

    private fun checkPager(density: Float) {
        lateinit var pager: PagerState
        compose.setContent {
            val state = rememberPagerState { 3 }
            pager = state
            ZeroTheme.Provide(isDark = true) {
                ZeroGlassHost(Modifier.fillMaxSize(), sampledContent = {
                    HorizontalPager(state, Modifier.fillMaxSize()) {
                        Box(Modifier.fillMaxSize().background(ZeroTheme.colors.background))
                    }
                }, overlayContent = {
                    ZeroLiquidBottomBar(
                        listOf(ZeroLiquidNavItem("對話", ZeroIcons.Chat), ZeroLiquidNavItem("團隊", ZeroIcons.Puzzle),
                            ZeroLiquidNavItem("我的", ZeroIcons.User)), state.settledPage, {}, false, "", {}, {},
                        Modifier.align(Alignment.BottomCenter), pagerState = state,
                    )
                })
            }
        }
        check(compose.activity.resources.displayMetrics.density == density)
        val first = compose.onNodeWithContentDescription("對話").fetchSemanticsNode().boundsInRoot.left
        val last = compose.onNodeWithContentDescription(compose.activity.getString(R.string.accessibility_search))
            .fetchSemanticsNode().boundsInRoot.right
        val errors = listOf(0 to .25f, 1 to -.48f, 1 to .12f, 2 to -.03f, 1 to -.28f, 0 to 0f).map { (page, offset) ->
            compose.runOnIdle { pager.requestScrollToPage(page, offset) }
            compose.waitForIdle()
            val center = compose.onNodeWithTag(ZeroDockLensTag).fetchSemanticsNode().boundsInRoot.center.x
            val expected = first + (last - first) * (page + offset + .5f) / 4f
            kotlin.math.abs(center - expected)
        }
        println("Pager at density=$density, center errors in px: $errors")
        check(errors.all { it <= 1f }) { "Lens position mismatch: $errors" }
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
