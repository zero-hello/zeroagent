package me.rerere.zeroagent.ui.zeroflow

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import io.github.neoruaa.glasmio.glass.render.BackdropEffectScope
import io.github.neoruaa.glasmio.glass.render.RuntimeShader
import io.github.neoruaa.glasmio.glass.render.asAndroidRuntimeShader
import me.rerere.zeroagent.ui.designsystem.glass.applyZeroGlassLens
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
import me.rerere.zeroagent.ui.components.ui.AgentCharacter
import me.rerere.zeroagent.ui.designsystem.ZeroTheme
import me.rerere.zeroagent.ui.designsystem.glass.LocalZeroGlassSettings
import me.rerere.zeroagent.ui.designsystem.glass.LocalZeroHdrDisplayOverride
import me.rerere.zeroagent.ui.designsystem.glass.GlassRole
import androidx.compose.ui.geometry.Size
import me.rerere.zeroagent.ui.designsystem.glass.ZeroGlassSettings
import me.rerere.zeroagent.ui.designsystem.glass.ZeroGlassSurface
import me.rerere.zeroagent.ui.designsystem.glass.zeroGlassHdrActive
import me.rerere.zeroagent.ui.designsystem.glass.zeroGlassOptics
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

    private class LensScope(override val density: Float) : BackdropEffectScope {
        override val fontScale = 1f
        override val size = Size(112f * density, 56f * density)
        override val shape = com.kyant.capsule.ContinuousCapsule
        override val layoutDirection = androidx.compose.ui.unit.LayoutDirection.Ltr
        override var padding = 0f
        override var renderEffect: androidx.compose.ui.graphics.RenderEffect? = null
        lateinit var lens: android.graphics.RuntimeShader
        override fun obtainRuntimeShader(key: String, string: String): RuntimeShader =
            RuntimeShader(string).also { if (key == "Glasmio.SDF.Refraction") lens = it.asAndroidRuntimeShader() }
    }

    @Test fun glassUsesFullResolutionCoordinatesAtPhoneDensities() {
        val results = listOf(2.625f, 3f).map { density ->
            val measured = listOf(0f, .5f, 1f).map { degree ->
                val scope = LensScope(density)
                val optics = zeroGlassOptics(degree, GlassRole.Preview)
                val pixels = optics.inPixels(density, scope.size)
                scope.applyZeroGlassLens(pixels, optics)
                check(scope.renderEffect != null)
                check(pixels.blurRadius == optics.diffusion * density)
                val regular = zeroGlassOptics(degree, GlassRole.PreviewRegular).inPixels(density, scope.size)
                check(regular.blurRadius == zeroGlassOptics(degree, GlassRole.PreviewRegular).diffusion * density)
                check(scope.padding >= pixels.refractionAmount)
                val padding = scope.padding.toInt()
                check(padding.toFloat() == scope.padding)
                val width = scope.size.width.toInt() + padding * 2
                val height = scope.size.height.toInt() + padding * 2
                val source = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                val rendered = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                try {
                    // A one-code-point-per-pixel ramp makes green a direct readout of the
                    // source row. A symmetric Gaussian preserves its slope away from the ends.
                    for (y in 0 until height) {
                        val g = (y - padding + 36).coerceIn(0, 255)
                        source.setPixels(IntArray(width) { android.graphics.Color.rgb(g,g,g) }, 0, width, 0, y, width, 1)
                    }
                    val clamp = android.graphics.Shader.TileMode.CLAMP
                    scope.lens.setInputShader("content", android.graphics.BitmapShader(source, clamp, clamp))
                    val canvas = Canvas(rendered)
                    Canvas::class.java.getMethod("setHwFeaturesInSwModeEnabled", Boolean::class.javaPrimitiveType)
                        .invoke(canvas, true)
                    canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), android.graphics.Paint().apply { shader = scope.lens })
                    fun displacement(y: Int) = android.graphics.Color.green(rendered.getPixel(width / 2, y)) -
                        android.graphics.Color.green(source.getPixel(width / 2, y))
                    check(kotlin.math.abs(displacement(height / 2)) <= 1)
                    check(android.graphics.Color.alpha(rendered.getPixel(padding + 1, padding + 1)) == 0)
                    val y = padding + kotlin.math.round(1.5f * density).toInt()
                    val inward = displacement(y)
                    check(kotlin.math.abs(inward + displacement(height - 1 - y)) <= 3) { "At $density and $degree, rays=$inward / "+displacement(height - 1 - y) }
                    inward
                } finally { rendered.recycle(); source.recycle() }
            }
            println("Glasmio density=$density at 1.5dp inside top edge, 0/50/100% signed displacement (px)=$measured")
            check(measured[0] >= 4f * density && measured[0] > measured[1] && measured[1] > measured[2]) { "$density: $measured" }
            measured.first() / density
        }
        check(kotlin.math.abs(results.first() - results.last()) < 1.5f)
    }

    @Test fun regularGlassBindsTheGlasmioEffectForEachSizeAndPress() {
        for (role in GlassRole.entries.filter { it.zoom == 1f }) for (lift in listOf(0f, 1f)) {
            val scope = LensScope(3f)
            val optics = zeroGlassOptics(1f, role, lift)
            val px = optics.inPixels(scope.density, scope.size)
            scope.applyZeroGlassLens(px, optics, press = lift, morph = .5f)
            check(scope.renderEffect != null)
        }
    }

    @Test
    fun degreeMovesEveryOpticalParameterAcrossTheFullRange() {
        val (min, half, max) = listOf(0f, .5f, 1f).map(::zeroGlassOptics)
        check(min.refractionAmount > half.refractionAmount && half.refractionAmount > max.refractionAmount)
        check(min.refractionHeight > half.refractionHeight && half.refractionHeight > max.refractionHeight)
        check(min.dispersion > half.dispersion && half.dispersion > max.dispersion)
        check(min.specular > half.specular && half.specular > max.specular)
        check(min.diffusion < half.diffusion && half.diffusion < max.diffusion)
        check(max.tint < .1f)
    }

    private fun draw(hdr: Boolean) {
        compose.setContent {
            ZeroTheme.Provide(isDark = true) {
                CompositionLocalProvider(
                    LocalZeroHdrDisplayOverride provides true,
                    LocalZeroGlassSettings provides ZeroGlassSettings(hdrEnabled = hdr),
                ) {
                    check(zeroGlassHdrActive() == hdr)
                    Column {
                        ZeroGlassSurface(Modifier.size(140.dp, 56.dp)) {}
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
                                    AgentCharacter(row * 6 + column, Modifier.size(36.dp))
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
