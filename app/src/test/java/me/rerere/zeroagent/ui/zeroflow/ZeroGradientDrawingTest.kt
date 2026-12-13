package me.rerere.zeroagent.ui.zeroflow

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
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
import me.rerere.zeroagent.ui.designsystem.glass.ZERO_GLASS_AGSL
import me.rerere.zeroagent.ui.designsystem.glass.bindZeroOptics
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

    @Test
    fun dockShaderCompilesAndBindsForRestingAndLiftedStates() {
        val lens = RuntimeShader(ZERO_GLASS_AGSL)
        for (role in GlassRole.entries) for (lift in listOf(0f, 1f)) {
            val params = zeroGlassOptics(lift, role, lift)
            lens.bindZeroOptics(Size(96f, 48f), 1f, 24f, role, params, false, lift > 0f)
            val effect = RenderEffect.createRuntimeShaderEffect(lens, "content")
            if (params.diffusion > 0f) RenderEffect.createChainEffect(effect, RenderEffect.createBlurEffect(
                params.diffusion, params.diffusion, android.graphics.Shader.TileMode.CLAMP))
        }
    }

    @Test fun shaderRendersClearCornersUndistortedCenterAndMagnifiedDetail() {
        val source = Bitmap.createBitmap(120, 80, Bitmap.Config.ARGB_8888)
        val result = Bitmap.createBitmap(120, 80, Bitmap.Config.ARGB_8888)
        try {
            source.eraseColor(0xff232323.toInt())
            Canvas(source).drawRect(34f, 0f, 85f, 80f, android.graphics.Paint().apply { color = 0xffdddddd.toInt() })
            val runtime = RuntimeShader(ZERO_GLASS_AGSL)
            val clamp = android.graphics.Shader.TileMode.CLAMP
            runtime.setInputShader("content", android.graphics.BitmapShader(source, clamp, clamp))
            val ink = android.graphics.Paint().apply { shader = runtime }
            fun render(role: GlassRole, d: Float, lift: Float) {
                result.eraseColor(0)
                runtime.bindZeroOptics(Size(120f, 80f), 1f, 40f, role, zeroGlassOptics(d,role,lift), false, false)
                ink.shader = runtime
                // Robolectric native graphics uses Skia's raster backend. Allow the runtime
                // effect only for this offscreen test canvas. This is not an HWUI benchmark.
                val canvas = Canvas(result)
                Canvas::class.java.getMethod("setHwFeaturesInSwModeEnabled", Boolean::class.javaPrimitiveType)
                    .invoke(canvas, true)
                canvas.drawRect(0f, 0f, 120f, 80f, ink)
                check(result.getPixel(1, 1) == 0 && result.getPixel(118, 78) == 0)
                check(android.graphics.Color.alpha(result.getPixel(60, 40)) == 255)
            }
            render(GlassRole.DockLens, 1f, 0f)
            val original = android.graphics.Color.red(result.getPixel(32, 40))
            render(GlassRole.DockLens, 1f, 1f)
            check(android.graphics.Color.red(result.getPixel(32, 40)) > original + 40)
            check(kotlin.math.abs(android.graphics.Color.red(result.getPixel(60, 40))-221) <= 2)
            render(GlassRole.Composer, 1f, 1f)
            check(android.graphics.Color.red(result.getPixel(32,40)) < 55)
            val matte = (0..2).map { step ->
                render(GlassRole.Preview, step * .5f, 0f)
                (0 until 12).sumOf { y -> (8 until 112).sumOf { x -> android.graphics.Color.red(result.getPixel(x,y)) } }
            }
            check(matte.distinct().size == 3)
            render(GlassRole.Menu, .5f, 0f)
            render(GlassRole.Thumb, 1f, 1f)
        } finally { result.recycle(); source.recycle() }
    }

    @Test
    fun degreeMovesEveryOpticalParameterAcrossTheFullRange() {
        val (min, half, max) = listOf(0f, .5f, 1f).map(::zeroGlassOptics)
        check(min.refractionAmount < half.refractionAmount && half.refractionAmount < max.refractionAmount)
        check(min.refractionHeight < half.refractionHeight && half.refractionHeight < max.refractionHeight)
        check(min.dispersion < half.dispersion && half.dispersion < max.dispersion)
        check(min.specular < half.specular && half.specular < max.specular)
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
