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

    @Test fun frostingStrictlyReducesPatternContrastAtBothDensities() {
        val degree = mutableFloatStateOf(0f)
        val density = mutableFloatStateOf(3f)
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density.floatValue)) {
                ZeroTheme.Provide(isDark = true) {
                    ZeroGlassHost(Modifier.size(200.dp, 110.dp).testTag("boundary"), sampledContent = {
                        // A 24dp repeat stays measurable at 50% and is strongly attenuated at 100%.
                        Box(Modifier.fillMaxSize().background(Color(0xff194888)).drawBehind {
                            val period = 24.dp.toPx()
                            for (i in -5..5) drawRect(Color(0xfff2cb81),
                                topLeft = Offset(center.x + i * period - period / 4, 0f),
                                size = size.copy(width = period / 2))
                        })
                    }, overlayContent = {
                        ZeroGlassSurface(Modifier.align(Alignment.Center).size(112.dp, 56.dp),
                            role = GlassRole.Preview, amountOverride = degree.floatValue) {}
                    })
                }
            }
        }
        compose.runOnIdle { check(compose.activity.window.decorView.isHardwareAccelerated) }
        for (scale in listOf(2.625f, 3f)) {
            compose.runOnIdle { density.floatValue = scale }
            val contrast = listOf(0f, .5f, 1f).map { amount ->
                compose.runOnIdle { degree.floatValue = amount }
                compose.waitForIdle()
                val image = compose.onNodeWithTag("boundary").captureToImage().toPixelMap()
                val row = image.height / 2
                val center = image.width / 2
                val radius = (31 * scale).toInt()
                val values = (center-radius..center+radius).map { x -> image[x, row].red }
                if (amount == 0f) {
                    val bright = (center - (10 * scale).toInt()..center + (10 * scale).toInt())
                        .filter { x -> image[x, row].red > .55f }
                    check(bright.isNotEmpty())
                    val error = abs(bright.average() + .5 - image.width / 2.0)
                    android.util.Log.i("ZeroGlassProbe", "density=$scale stripe center error=$error px")
                    check(error <= 1.0)
                }
                values.max() - values.min()
            }
            android.util.Log.i("ZeroGlassProbe", "density=$scale 0/50/100% red-channel contrast=$contrast")
            check(contrast.first() > .6f && contrast.zipWithNext().all { (left, right) -> left > right }) {
                "Frosting must reduce contrast at $scale: $contrast"
            }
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
        check(stripe.isNotEmpty())
        val error = abs(stripe.average() - 299.5)
        android.util.Log.i("ZeroGlassProbe", "density=3.0 lifted glyph center error=$error px")
        check(error < 1.0)
    }
}
