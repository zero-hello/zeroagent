package me.rerere.zeroagent.ui.zeroflow

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.unit.dp
import me.rerere.zeroagent.ui.components.ui.AgentAvatarBadge
import me.rerere.zeroagent.data.model.Avatar
import me.rerere.zeroagent.ui.designsystem.ZeroTheme
import me.rerere.zeroagent.ui.designsystem.glass.LocalZeroGlassSettings
import me.rerere.zeroagent.ui.designsystem.glass.LocalZeroHdrDisplayOverride
import me.rerere.zeroagent.ui.designsystem.glass.ZeroGlassSettings
import me.rerere.zeroagent.ui.designsystem.glass.ZeroGlassSurface
import me.rerere.zeroagent.ui.designsystem.glass.ZeroGlassHost
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import me.rerere.zeroagent.ui.designsystem.glass.zeroGlassHdrActive
import me.rerere.zeroagent.ui.designsystem.normalizeColorSpace
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35])
class ZeroGradientDrawingTest {
    private val compose = createZeroFlowComposeRule()
    @get:Rule val rules = withZeroFlowTestActivity(compose)

    @Test fun hdrGlassOnHdrDisplayDrawsWithExtendedColorStops() = draw(hdr = true)
    @Test fun sdrGlassOnHdrDisplayDrawsWithStandardColorStops() = draw(hdr = false)

    private fun draw(hdr: Boolean) {
        compose.setContent {
            ZeroTheme.Provide(isDark = true) {
                CompositionLocalProvider(
                    LocalZeroHdrDisplayOverride provides true,
                    LocalZeroGlassSettings provides ZeroGlassSettings(hdrEnabled = hdr),
                ) {
                    check(zeroGlassHdrActive() == hdr)
                    Column {
                        ZeroGlassHost(
                            modifier = Modifier.size(140.dp, 56.dp),
                            sampledContent = { Box(Modifier.fillMaxSize().background(ZeroTheme.colors.surface)) },
                            overlayContent = { ZeroGlassSurface(Modifier.fillMaxSize()) {} },
                        )
                        ComposeCanvas(Modifier.size(160.dp, 56.dp)) {
                            val space = if (hdr) ColorSpaces.ExtendedSrgb else ColorSpaces.Srgb
                            val high = Color(1.4f, .8f, .6f, 1f, ColorSpaces.ExtendedSrgb)
                            val stops = listOf(high, Color.Blue, Color.Transparent).normalizeColorSpace(space)
                            check(stops.all { it.colorSpace == space })
                            if (hdr) check(stops.first().red > 1f)
                            listOf(
                                Brush.linearGradient(stops, Offset.Zero, Offset(size.width, size.height)),
                                Brush.verticalGradient(stops),
                                Brush.horizontalGradient(stops),
                                Brush.radialGradient(stops),
                                Brush.sweepGradient(stops),
                            ).forEach { drawRect(it) }
                        }
                        repeat(4) { row ->
                            Row {
                                repeat(6) { column ->
                                    AgentAvatarBadge("ZeroAgent", Avatar.Dummy, Modifier.size(36.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
        compose.runOnIdle {
            val decor = compose.activity.window.decorView
            val bitmap = Bitmap.createBitmap(decor.width, decor.height, Bitmap.Config.RGBA_F16)
            try {
                decor.draw(Canvas(bitmap))
            } finally {
                bitmap.recycle()
            }
        }
    }
}
