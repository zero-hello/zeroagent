package me.rerere.zeroagent.ui.designsystem.glass

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import me.rerere.zeroagent.ui.components.ai.ComposerActionRow
import me.rerere.zeroagent.ui.components.ui.AgentCharacter
import me.rerere.zeroagent.ui.designsystem.ZeroAnimatedSwitch
import me.rerere.zeroagent.ui.designsystem.ZeroIcons
import me.rerere.zeroagent.ui.designsystem.ZeroTheme
import me.rerere.zeroagent.ui.pages.chat.ChatRoomHeader
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Opt-in device captures use the actual window and the production Glasmio RenderNodes. */
@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = 33)
class ZeroGlassDeviceScenesTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private fun setup(content: @androidx.compose.runtime.Composable BoxScope.() -> Unit) {
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(3f)) {
                ZeroTheme.Provide(isDark = true) {
                    Box(Modifier.fillMaxSize().background(ZeroTheme.colors.background).testTag("scene"), content = content)
                }
            }
        }
        compose.runOnIdle { check(compose.activity.window.decorView.isHardwareAccelerated) }
    }

    private fun capture(name: String) {
        if (InstrumentationRegistry.getArguments().getString("glassCapture") != "true") return
        compose.waitForIdle()
        val image = compose.onNodeWithTag("scene").captureToImage().asAndroidBitmap()
        val folder = File(compose.activity.cacheDir, "glass-review").apply { mkdirs() }
        File(folder, "$name.png").outputStream().use { check(image.compress(Bitmap.CompressFormat.PNG, 100, it)) }
    }

    @Test fun chatAndBackGesture() {
        val dx = mutableFloatStateOf(0f)
        setup {
            ZeroGlassHost(Modifier.fillMaxSize().graphicsLayer { translationX = dx.floatValue; scaleX = 1f - dx.floatValue / 2000f; scaleY = scaleX }, sampledContent = {
                LazyColumn(Modifier.fillMaxSize().background(ZeroTheme.colors.background).testTag("messages")) {
                    items(40) { i ->
                        Text("第 $i 則訊息　光影與風景，沿著海岸散步。", color = ZeroTheme.colors.textPrimary,
                            modifier = Modifier.padding(8.dp).background(ZeroTheme.colors.surfaceElevated).padding(14.dp))
                    }
                }
            }, overlayContent = {
                ChatRoomHeader("Zero", {}, {}) { AgentCharacter(4, Modifier.size(44.dp)) }
                ComposerActionRow(false, false, {}, {}, {}, {}, {}, null,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(12.dp)) { slot ->
                    ZeroGlassSurface(slot.height(48.dp), role = GlassRole.Composer) {
                        Text("長按說話，輕觸輸入", color = ZeroTheme.colors.textPrimary)
                    }
                }
            })
        }
        compose.onNodeWithTag("messages").performTouchInput { swipeUp() }
        capture("chat-scrolled")
        compose.runOnIdle { dx.floatValue = 116.625f }
        capture("chat-swipe")
    }

    @Test fun dockAndMenu() {
        val selections = mutableListOf<Int>()
        setup {
            ZeroGlassHost(Modifier.fillMaxSize(), sampledContent = {
                Column(Modifier.fillMaxSize()) {
                    repeat(14) { i ->
                        Row(Modifier.fillMaxWidth().weight(1f).background(Brush.linearGradient(listOf(
                            if (i % 2 == 0) Color(0xff214658) else Color(0xff392449), Color(0xff273041)))),
                            verticalAlignment = Alignment.CenterVertically) {
                            AgentCharacter(i, Modifier.padding(horizontal = 12.dp).size(44.dp))
                            Text("第 $i 個對話　上次的旅行計畫", color = ZeroTheme.colors.textPrimary)
                        }
                    }
                }
            }, overlayContent = {
                ZeroLiquidBottomBar(listOf(ZeroLiquidNavItem("對話", io.github.neoruaa.glasmio.icons.SfSymbol.House), ZeroLiquidNavItem("團隊", io.github.neoruaa.glasmio.icons.SfSymbol.Layers),
                    ZeroLiquidNavItem("我的", io.github.neoruaa.glasmio.icons.SfSymbol.PersonFilled)), 0, { selections.add(it) }, Modifier.align(Alignment.BottomCenter))
                ZeroLiquidActionMenu(ZeroIcons.Add, "開啟選單", listOf(ZeroLiquidMenuAction("建立 Agent", ZeroIcons.User) {},
                    ZeroLiquidMenuAction("建立群組團隊", ZeroIcons.Puzzle) {}), Modifier.align(Alignment.TopEnd).padding(16.dp))
            })
        }
        val first = compose.onNodeWithContentDescription("對話")
        capture("dock-idle")
        first.performTouchInput { down(center); moveTo(Offset(centerX + width * 1.65f, centerY), 80) }
        compose.mainClock.advanceTimeBy(400)
        first.assertIsDisplayed()
        capture("dock-drag")
        first.performTouchInput { moveTo(Offset(centerX + width * 2f, centerY), 100) }
        compose.mainClock.advanceTimeBy(400)
        capture("dock-centered")
        check(selections.isEmpty())
        first.performTouchInput { up() }
        compose.runOnIdle { check(selections == listOf(2)) }
        compose.onNodeWithContentDescription("開啟選單").performClick()
        compose.mainClock.advanceTimeBy(600)
        capture("menu-open")
        compose.mainClock.autoAdvance = false
        compose.onNodeWithText("建立 Agent").performClick()
        compose.mainClock.advanceTimeBy(128)
        capture("menu-closing")
        compose.mainClock.autoAdvance = true
    }

    @Test fun previewSliderAndSwitch() {
        val degree = mutableFloatStateOf(0f)
        val checked = mutableStateOf(false)
        setup {
            Column(Modifier.fillMaxWidth().padding(12.dp)) {
                ZeroGlassCustomizer(degree.floatValue, { degree.floatValue = it }, {})
                ZeroAnimatedSwitch(checked.value, { checked.value = it }, Modifier.testTag("sound"))
            }
        }
        for (percent in listOf(0, 50, 100)) {
            compose.runOnIdle { degree.floatValue = percent / 100f }
            capture("preview-$percent")
        }
        val slider = compose.onNodeWithTag(GlassDensitySliderTag)
        slider.performTouchInput { down(center); moveTo(Offset(width * .61f, centerY), 80) }
        compose.mainClock.advanceTimeBy(250)
        capture("slider-drag")
        slider.performTouchInput { up() }
        val toggle = compose.onNodeWithTag("sound")
        toggle.performTouchInput { down(Offset(8f, centerY)); moveTo(Offset(width * .68f, centerY), 90) }
        compose.mainClock.advanceTimeBy(250)
        capture("switch-drag")
        toggle.performTouchInput { up() }
    }
}
