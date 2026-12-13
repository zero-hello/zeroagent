package me.rerere.zeroagent.ui.designsystem.glass

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import me.rerere.zeroagent.ui.designsystem.ZeroTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.abs

@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = 33)
class ZeroGlassHardwareTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun clearPreviewBendsTheColorBoundaryInTheCompositedWindow() {
        val degree = mutableFloatStateOf(0f)
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(3f)) {
                ZeroTheme.Provide(isDark = true) {
                    ZeroGlassHost(Modifier.size(200.dp, 110.dp).testTag("boundary"), sampledContent = {
                        // Place a red/blue boundary 7 dp below the top of the actual glass.
                        Box(Modifier.fillMaxSize().background(Color(0xff2244ee)).drawBehind {
                            drawRect(Color(0xffee4422), size = size.copy(height = 34.dp.toPx()))
                        })
                    }, overlayContent = {
                        ZeroGlassSurface(Modifier.align(Alignment.Center).size(112.dp, 56.dp),
                            role = GlassRole.Preview, amountOverride = degree.floatValue) {}
                    })
                }
            }
        }
        compose.runOnIdle { check(compose.activity.window.decorView.isHardwareAccelerated) }
        val shifts = listOf(0f, .5f, 1f).map { amount ->
            compose.runOnIdle { degree.floatValue = amount }
            val pixels = compose.onNodeWithTag("boundary").captureToImage().toPixelMap()
            val edge = pixels[300, 85] // 4.5 px inside the 480 dpi lens
            val middle = pixels[300, 165]
            check(middle.blue > middle.red + .4f)
            edge.blue - edge.red
        }
        android.util.Log.i("ZeroGlassProbe", "480dpi composited blue minus red = $shifts")
        check(shifts.first() < -.15f && shifts.last() > .15f && shifts.zipWithNext().all { (a,b) -> b > a }) {
            "The Clear lens did not move the 7 dp boundary through the probe: $shifts"
        }
    }

    @Test fun liftedLensSamplesTheGlyphPortalAtFullDensity() {
        val lift = mutableFloatStateOf(0f)
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(3f)) {
                ZeroTheme.Provide(isDark = true) {
                    ZeroGlassHost(Modifier.size(200.dp, 110.dp).testTag("scene"), sampledContent = {
                        Box(Modifier.fillMaxSize().background(Color(0xff1c324c)))
                    }, overlayContent = {
                        ZeroControlLayer(Modifier.fillMaxSize(), includePage = true, splitPortal = true, sampledContent = {
                            Box(Modifier.fillMaxSize().drawBehind {
                                for (i in -3..3) drawLine(Color(0xffffdf54),
                                    center + Offset(i * 11.dp.toPx(), -14.dp.toPx()),
                                    center + Offset(i * 11.dp.toPx(), 14.dp.toPx()), 3.dp.toPx())
                            })
                        }, overlayContent = {
                            if (lift.floatValue > 0f) ZeroGlassSurface(
                                Modifier.align(Alignment.Center).size(92.dp, 70.dp),
                                role = GlassRole.DockLens, lensScale = lift.floatValue,
                            ) {}
                        })
                    })
                }
            }
        }
        compose.runOnIdle { check(compose.activity.window.decorView.isHardwareAccelerated) }
        fun capture() = compose.onNodeWithTag("scene").captureToImage().toPixelMap()
        val before = capture()
        compose.runOnIdle { lift.floatValue = 1f }
        compose.waitForIdle()
        val after = capture()
        check(after.width == 600 && after.height == 330)
        for ((x, y) in listOf(165 to 64, 434 to 64, 165 to 265, 434 to 265)) {
            check(before[x, y] == after[x, y]) { "Lens escaped its silhouette" }
        }
        // Look for spatial motion of a narrow portal line. A tint could change the
        // entire screen, but cannot move a bright peak into the dark adjacent column.
        val row = after.height / 2
        check(after[300, row].red > .6f)
        check((175..425).any { x -> before[x,row].red < .35f && after[x,row].red > .65f })
        val stripe = (278..322).filter { after[it, row].red > .65f }
        check(stripe.isNotEmpty() && abs(stripe.average() - 299.5) < 1.0)
    }
}
