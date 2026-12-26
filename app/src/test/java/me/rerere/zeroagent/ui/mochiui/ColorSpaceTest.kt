package me.rerere.zeroagent.ui.mochiui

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
import me.rerere.zeroagent.ui.mochi.AppPalette
import me.rerere.zeroagent.ui.mochi.RoutePanel
import me.rerere.zeroagent.ui.mochi.RouteLayers
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import me.rerere.zeroagent.ui.mochi.normalizeColorSpace
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35])
class ColorSpaceTest {
    private val compose = createMochiComposeRule()
    @get:Rule val rules = withMochiTestActivity(compose)

    @Test fun hdrGlassOnHdrDisplayDrawsWithExtendedColorStops() = draw(hdr = true)
    @Test fun sdrGlassOnHdrDisplayDrawsWithStandardColorStops() = draw(hdr = false)

    private fun draw(hdr: Boolean) {
        val space = if (hdr) ColorSpaces.ExtendedSrgb else ColorSpaces.Srgb
        val high = Color(1.4f, .8f, .6f, 1f, ColorSpaces.ExtendedSrgb)
        val stops = listOf(high, Color.Blue, Color.Transparent).normalizeColorSpace(space)
        check(stops.all { it.colorSpace == space })
        if (hdr) check(stops.first().red > 1f) else check(stops.first().red <= 1f)
        check(stops.last().alpha == 0f)
        check(me.rerere.zeroagent.ui.display.supportsZeroHdr(35, hdr) == hdr)
    }
}
