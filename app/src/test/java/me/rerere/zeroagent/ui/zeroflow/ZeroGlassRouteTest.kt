package me.rerere.zeroagent.ui.zeroflow

import me.rerere.zeroagent.ui.designsystem.glass.GlassRole
import me.rerere.zeroagent.ui.designsystem.glass.LocalZeroGlassBackdrop
import me.rerere.zeroagent.ui.designsystem.glass.LocalZeroMenuHost
import me.rerere.zeroagent.ui.designsystem.glass.ZeroForeground
import android.app.Application
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsOff
import me.rerere.zeroagent.ui.designsystem.glass.ZeroGlassSurface
import me.rerere.zeroagent.ui.designsystem.glass.ZeroLiquidActionMenu
import me.rerere.zeroagent.ui.designsystem.glass.ZeroLiquidMenuAction
import me.rerere.zeroagent.ui.designsystem.ZeroAnimatedSwitch
import me.rerere.zeroagent.ui.pages.chat.ChatRoomHeader
import me.rerere.zeroagent.ui.components.ai.ComposerActionRow
import me.rerere.zeroagent.ui.components.ui.AgentAvatarBadge
import me.rerere.zeroagent.data.model.Avatar
import androidx.compose.foundation.background
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import java.io.File
import me.rerere.zeroagent.ui.designsystem.ZeroIcons
import me.rerere.zeroagent.ui.designsystem.ZeroTheme
import me.rerere.zeroagent.ui.designsystem.glass.ZeroGlassHost
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "zh-rTW-w393dp-h800dp-xxhdpi")
class ZeroGlassRouteTest {
    private val compose = createZeroFlowComposeRule()
    @get:Rule val rules = withZeroFlowTestActivity(compose)

    @Test fun movingRouteKeepsSourceAndControlsAligned() {
        val translation = mutableStateOf(0f)
        lateinit var source: LayoutCoordinates
        lateinit var header: LayoutCoordinates
        lateinit var tray: LayoutCoordinates
        compose.setContent {
            ZeroTheme.Provide(isDark = true) {
                ZeroGlassHost(Modifier.fillMaxSize().graphicsLayer { translationX = translation.value; scaleX = 1f - translation.value / 1800f; scaleY = scaleX }, sampledContent = {
                    LazyColumn(Modifier.fillMaxSize().background(ZeroTheme.colors.background).testTag("messages")
                        .onGloballyPositioned { source = it }) {
                        items(35) { i ->
                            Text("第 $i 則訊息   停在這裡，看看後面的文字。", color = ZeroTheme.colors.textPrimary,
                                modifier = Modifier.padding(8.dp).background(ZeroTheme.colors.surfaceElevated).padding(14.dp))
                        }
                    }
                }, overlayContent = {
                    Box(Modifier.onGloballyPositioned { header = it }) {
                        me.rerere.zeroagent.ui.pages.chat.ChatHeaderFade(Modifier.matchParentSize())
                        ChatRoomHeader("Zero", {}, {}) { AgentAvatarBadge("ZeroAgent", Avatar.Dummy, Modifier.size(44.dp)) }
                    }
                    me.rerere.zeroagent.ui.pages.chat.ChatComposerFade(
                        Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(116.dp))
                    Box(Modifier.align(Alignment.BottomCenter).padding(12.dp).onGloballyPositioned { tray = it }) {
                        ComposerActionRow(false, false, {}, {}, {}, {}, {}, null, modifier = Modifier) { slot ->
                            ZeroGlassSurface(slot.height(48.dp), role = GlassRole.Composer) {
                                Text("長按說話，輕觸輸入", color = ZeroTheme.colors.textPrimary)
                            }
                        }
                    }
                })
            }
        }
        fun relative() = listOf(header, tray).map { node ->
            val matrix = androidx.compose.ui.graphics.Matrix()
            node.transformFrom(source, matrix)
            val delta = node.localPositionOf(source, Offset.Zero)
            check((matrix.map(Offset.Zero) - delta).getDistance() < .5f)
            delta
        }
        val baseline = compose.runOnIdle { relative() }
        compose.onNodeWithTag("messages").performTouchInput { swipeUp() }
        capture("chat-scrolled")
        for (dx in listOf(47.25f, 116.625f, 0f)) {
            compose.runOnIdle { translation.value = dx }
            compose.waitForIdle()
            if (dx == 116.625f) capture("chat-swipe")
            compose.runOnIdle { check(relative().zip(baseline).all { (a, b) -> (a - b).getDistance() < .5f }) }
        }
    }

    @Test fun sourceAndPromotedControlsCannotSampleEachOther() {
        var foregroundDraws = 0
        compose.setContent {
            ZeroTheme.Provide(isDark = true) {
                ZeroGlassHost(Modifier.fillMaxSize(), sampledContent = {
                    check(LocalZeroGlassBackdrop.current == null)
                    ZeroForeground {
                        check(LocalZeroGlassBackdrop.current != null)
                        androidx.compose.runtime.SideEffect { foregroundDraws++ }
                    }
                }, overlayContent = { check(LocalZeroGlassBackdrop.current != null) })
            }
        }
        compose.runOnIdle { check(foregroundDraws > 0) }
    }

    @Test fun pageMenuFadesAndDispatchesOnce() {
        var calls = 0
        compose.setContent {
            ZeroTheme.Provide(isDark = true) {
                ZeroGlassHost(Modifier.fillMaxSize(), sampledContent = {
                    Box(Modifier.fillMaxSize().background(ZeroTheme.colors.background).padding(24.dp)) {
                        Text("Zero　原來我們都叫 Zero！", Modifier.padding(top = 64.dp), color = ZeroTheme.colors.textPrimary)
                    }
                }, overlayContent = {
                    if (LocalZeroMenuHost.current?.isMenuVisible != true) {
                        Text("回到最新回覆", Modifier.align(Alignment.BottomCenter))
                    }
                    ZeroLiquidActionMenu(ZeroIcons.Add, "開啟選單", listOf(
                        ZeroLiquidMenuAction("建立 Agent", ZeroIcons.User) { calls++ },
                        ZeroLiquidMenuAction("建立群組團隊", ZeroIcons.Puzzle) { calls++ },
                    ), Modifier.align(Alignment.TopEnd).padding(16.dp))
                })
            }
        }
        val jump = compose.onNodeWithText("回到最新回覆")
        jump.assertIsDisplayed()
        compose.onNodeWithContentDescription("開啟選單").performClick()
        compose.mainClock.advanceTimeBy(650)
        compose.onNodeWithText("建立 Agent").assertIsDisplayed()
        jump.assertDoesNotExist()
        capture("menu-open")
        compose.mainClock.autoAdvance = false
        compose.onNodeWithText("建立 Agent").performClick()
        compose.mainClock.advanceTimeBy(64)
        compose.onNodeWithText("建立 Agent").assertExists()
        compose.runOnIdle { check(calls == 0) }
        compose.mainClock.advanceTimeBy(96)
        // The V2 popup retains its layout during the collapse, after fading its content.
        compose.runOnIdle { check(calls == 0) }
        jump.assertDoesNotExist()
        capture("menu-closing")
        compose.mainClock.advanceTimeBy(500)
        compose.mainClock.autoAdvance = true
        compose.onNodeWithText("建立 Agent").assertDoesNotExist()
        jump.assertIsDisplayed()
        compose.runOnIdle { check(calls == 1) }
    }

    @Test fun thumbUsesOneTrackForTapAndDrag() {
        val checked = mutableStateOf(false)
        compose.setContent {
            ZeroTheme.Provide(isDark = true) {
                Row(Modifier.fillMaxWidth().background(ZeroTheme.colors.surface).padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text("互動音效", Modifier.weight(1f), color = ZeroTheme.colors.textPrimary)
                    ZeroAnimatedSwitch(checked.value, { checked.value = it }, Modifier.testTag("sound"))
                }
            }
        }
        val toggle = compose.onNode(isToggleable() and hasAnyAncestor(hasTestTag("sound")))
        toggle.performClick().assertIsOn()
        toggle.performTouchInput { down(Offset(width - 5f, centerY)); moveTo(Offset(6f, centerY), 120) }
        compose.mainClock.advanceTimeBy(160)
        capture("switch-drag")
        toggle.performTouchInput { up() }
        toggle.assertIsOff()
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
