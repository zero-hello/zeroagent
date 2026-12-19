package me.rerere.zeroagent.ui.designsystem.glass

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performTouchInput
import io.github.neoruaa.glasmio.glass.LocalClickGlowPeak
import me.rerere.zeroagent.ui.designsystem.ZeroIcons
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import me.rerere.zeroagent.ui.designsystem.ZeroTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.abs
import kotlin.math.roundToInt

@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = 33)
class ZeroGlassHardwareTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun intensityChangesRimWhilePreservingCentreContrastAtBothDensities() {
        val degree = mutableFloatStateOf(0f)
        val density = mutableFloatStateOf(3f)
        compose.setContent {
            CompositionLocalProvider(
                LocalDensity provides Density(density.floatValue),
                LocalZeroGlassSettings provides ZeroGlassSettings(amount = degree.floatValue),
            ) {
                ZeroTheme.Provide(isDark = true) {
                    ZeroGlassHost(Modifier.size(200.dp, 110.dp).testTag("boundary"), sampledContent = {
                        // A high-contrast stripe grid exposes changes in the bevel and preserves a centred fiducial.
                        Box(Modifier.fillMaxSize().background(Color(0xff194888)).drawBehind {
                            val period = 24.dp.toPx()
                            for (i in -5..5) drawRect(Color(0xfff2cb81),
                                topLeft = Offset(center.x + i * period - period / 4, 0f),
                                size = size.copy(width = period / 2))
                        })
                    }, overlayContent = {
                        ZeroGlassSurface(Modifier.align(Alignment.Center).size(112.dp, 56.dp),
                            role = GlassRole.Preview) {}
                    })
                }
            }
        }
        compose.runOnIdle { check(compose.activity.window.decorView.isHardwareAccelerated) }
        for (scale in listOf(2.625f, 3f)) {
            compose.runOnIdle { density.floatValue = scale }
            val edges = mutableListOf<List<Float>>()
            val contrast = listOf(0f, .85f, 1f).map { amount ->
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
                edges += (center + (46 * scale).toInt() until center + (55 * scale).toInt()).map { x -> image[x, row].red }
                values.max() - values.min()
            }
            android.util.Log.i("ZeroGlassProbe", "density=$scale 0/85/100% red-channel contrast=$contrast")
            check(contrast.all { it > .6f } && contrast.max() - contrast.min() < .05f) {
                "Optical strength must not blur the centre at $scale: $contrast"
            }
            check(edges.zipWithNext().all { (a, b) -> a.zip(b).any { (x, y) -> abs(x - y) > .05f } }) {
                "Expected a measurable edge displacement at each intensity on density $scale"
            }
        }
    }

    @Test fun clearPressKeepsInkReadableOnThePreviewPalette() {
        // A synthetic three-colour target taken from the unoccluded colour bands.
        // Run the real Glasmio press program and measure the face, not font antialiasing.
        val bands = listOf(Color(0xff5e5ca6), Color(0xffa88199), Color(0xff5998bb))
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(3f), LocalClickGlowPeak provides PreviewGlowPeak) {
                ZeroTheme.Provide(isDark = true) {
                    ZeroGlassHost(Modifier.size(144.dp, 88.dp).testTag("swatches"), sampledContent = {
                        Box(Modifier.fillMaxSize().drawBehind {
                            val width = 24.dp.toPx()
                            drawRect(bands[0])
                            drawRect(bands[1], topLeft = Offset(center.x - width / 2, 0f), size = size.copy(width = width))
                            drawRect(bands[2], topLeft = Offset(center.x + width / 2, 0f))
                        })
                    }, overlayContent = {
                        ZeroGlassSurface(Modifier.align(Alignment.Center).size(96.dp, 48.dp).testTag("hold"),
                            role = GlassRole.Preview, onClick = {}) {}
                    })
                }
            }
        }
        compose.runOnIdle { check(compose.activity.window.decorView.isHardwareAccelerated) }
        fun sample(): List<Float> {
            compose.waitForIdle()
            val pixels = compose.onNodeWithTag("swatches").captureToImage().toPixelMap()
            return listOf(-72, 0, 72).map { x ->
                val colour = pixels[pixels.width / 2 + x, pixels.height / 2]
                (colour.luminance() + .05f) / (PreviewControlInk.luminance() + .05f)
            }
        }
        val rest = sample()
        val target = compose.onNodeWithTag("hold")
        target.performTouchInput { down(center) }
        try {
            compose.mainClock.advanceTimeBy(600)
            val held = sample()
            android.util.Log.i("ZeroGlassProbe", "Clear swatch ink contrast at rest=$rest held=$held")
            check((rest + held).all { it >= 4.5f }) { "Lost contrast: rest=$rest held=$held" }
            check(held[1] > rest[1] && held[1] < rest[1] * 1.65f) { "Unexpected gain: $rest -> $held" }
        } finally {
            target.performTouchInput { cancel() }
        }
    }

    // Exercise the actual lazy-item hit target and the sibling that paints its glyphs.
    // Only the central button's pixel statistics are retained, never a screen capture.
    @Test fun previewLabelRemainsLegibleThroughTheInlinePress() {
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(3f)) {
                ZeroTheme.Provide(isDark = true) {
                    ZeroGlassHost(Modifier.size(328.dp, 540.dp), sampledContent = {
                        ZeroGlassCustomizer(0f, {}, {})
                    }, overlayContent = {})
                }
            }
        }
        val lens = compose.onNodeWithTag("zero-glass-preview-lens-1")
        fun measure(phase: String) {
            compose.waitForIdle()
            val p = lens.captureToImage().toPixelMap()
            val cx = p.width / 2
            val cy = p.height / 2
            val values = mutableListOf<Float>()
            for (y in cy - 32..cy + 32) for (x in cx - 68..cx + 68) {
                val ink = p[x, y]
                // Skip antialiased edges, then compare each solid glyph pixel with the
                // brightest exposed face within a two-dp radius (including the text shadow).
                if (ink.luminance() > PreviewControlInk.luminance() + .004f) continue
                var nearby = 0f
                for (dy in -6..6 step 2) for (dx in -6..6 step 2) {
                    if (dx * dx + dy * dy <= 36) nearby = maxOf(nearby, p[x + dx, y + dy].luminance())
                }
                values.add((nearby + .05f) / (ink.luminance() + .05f))
            }
            android.util.Log.i("ZeroGlassProbe", "inline phase=$phase inkN=${values.size} minimum=${values.minOrNull()}")
            check(values.size >= 60 && values.min() >= 4.5f) { "Lost preview ink at $phase: ${values.size}, ${values.minOrNull()}" }
        }
        measure("rest")
        lens.performTouchInput { down(center) }
        try {
            compose.mainClock.advanceTimeBy(160)
            measure("press")
            compose.mainClock.advanceTimeBy(440)
            measure("held")
        } finally {
            lens.performTouchInput { up() }
        }
        compose.mainClock.advanceTimeBy(600)
        measure("released")
    }

    @Test fun regularTextAreaSuppressesTwoRowsOfChineseStrokes() {
        val role = androidx.compose.runtime.mutableStateOf(GlassRole.Header)
        val scale = mutableFloatStateOf(3f)
        val showText = androidx.compose.runtime.mutableStateOf(false)
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(scale.floatValue)) {
                ZeroTheme.Provide(isDark = true) {
                    ZeroGlassHost(Modifier.size(248.dp, 120.dp), sampledContent = {
                        Box(Modifier.fillMaxSize().background(Color(0xff242e42)), contentAlignment = Alignment.Center) {
                            if (showText.value) androidx.compose.material3.Text(
                                "浮動標題後面的訊息\n照片與相簿檔案選單",
                                style = androidx.compose.material3.MaterialTheme.typography.bodyLarge,
                                color = Color(0xfff2f4f8),
                            )
                        }
                    }, overlayContent = {
                        val height = if (role.value == GlassRole.Header) 28.dp else 48.dp
                        ZeroGlassSurface(Modifier.align(Alignment.Center).size(180.dp, height)
                            .testTag("text-area"), role = role.value) {}
                    })
                }
            }
        }
        for (d in listOf(2.625f, 3f)) for (surface in listOf(GlassRole.Header, GlassRole.Composer)) {
            compose.runOnIdle { scale.floatValue = d; role.value = surface; showText.value = false }
            val area = compose.onNodeWithTag("text-area")
            compose.waitForIdle()
            val blank = area.captureToImage().toPixelMap()
            compose.runOnIdle { showText.value = true }
            compose.waitForIdle()
            val text = area.captureToImage().toPixelMap()
            // Compare one-dp luminance changes after removing the glass face itself.
            // A broad change in light transmission is expected. Sharp strokes must disappear.
            val step = d.roundToInt()
            val w = text.width
            val h = text.height
            val diff = FloatArray(w * h) { i -> text[i % w, i / w].luminance() - blank[i % w, i / w].luminance() }
            val inset = (4 * d).roundToInt()
            var edge = 0f
            var signal = 0f
            val margin = (24 * d).roundToInt()
            for (y in inset until h - inset) for (x in margin until w - margin) {
                val i = y * w + x
                signal = maxOf(signal, abs(diff[i]))
                if (y >= inset + step) edge = maxOf(edge, abs(diff[i] - diff[i - step * w]))
                if (x >= margin + step) edge = maxOf(edge, abs(diff[i] - diff[i - step]))
            }
            android.util.Log.i("ZeroGlassProbe", "density=$d role=$surface Han edge=$edge transmission=$signal")
            check(signal > .005f && edge < .05f) { "Unexpected $surface edge=$edge transmission=$signal at $d" }
        }
    }

    // Quantitative optical test. No screenshot output or product data is retained.
    @Test fun regularControlsSuppressFineStrokesButStillTransmitColour() {
        val role = androidx.compose.runtime.mutableStateOf(GlassRole.Header)
        val scale = mutableFloatStateOf(3f)
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(scale.floatValue)) {
                ZeroTheme.Provide(isDark = true) {
                    ZeroGlassHost(Modifier.size(220.dp, 128.dp).testTag("optical-bench"), sampledContent = {
                        Box(Modifier.fillMaxSize().background(Color(0xff174693)).drawBehind {
                            drawRect(Color(0xff9b4026), topLeft = Offset(center.x, 0f))
                            // A 2 dp white stroke in each 8 dp period over two broad colour fields.
                            val step = 8.dp.toPx()
                            for (i in -14..14) drawRect(Color(0xfff2f4f8),
                                topLeft = Offset(center.x + i * step, 0f), size = size.copy(width = step / 4))
                        })
                    }, overlayContent = {
                        val height = when (role.value) {
                            GlassRole.Header -> 28.dp
                            GlassRole.Composer -> 48.dp
                            else -> 108.dp
                        }
                        ZeroGlassSurface(Modifier.align(Alignment.Center).size(180.dp, height), role = role.value) {}
                    })
                }
            }
        }
        compose.runOnIdle { check(compose.activity.window.decorView.isHardwareAccelerated) }
        for (d in listOf(2.625f, 3f)) for (surface in listOf(GlassRole.Header, GlassRole.Composer, GlassRole.Menu)) {
            compose.runOnIdle { scale.floatValue = d; role.value = surface }
            compose.waitForIdle()
            val pixels = compose.onNodeWithTag("optical-bench").captureToImage().toPixelMap()
            val centre = pixels.width / 2
            val y = pixels.height / 2
            val left = ((20 * d).toInt()..(46 * d).toInt()).map { pixels[centre - it, y] }
            val right = ((20 * d).toInt()..(46 * d).toInt()).map { pixels[centre + it, y] }
            val stroke = listOf(left, right).maxOf { row -> row.maxOf { it.green } - row.minOf { it.green } }
            val colour = right.map { it.red - it.blue }.average() - left.map { it.red - it.blue }.average()
            android.util.Log.i("ZeroGlassProbe", "density=$d role=$surface green stroke=$stroke colour separation=$colour")
            check(stroke < .05f && colour > .25) { "Unexpected $surface stroke=$stroke colour=$colour at $d" }
        }
    }

    @Test fun sliderHasOneLiftedLensAtHalfAndClearsItsOldPosition() {
        val level = mutableFloatStateOf(0f)
        var saves = 0
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(3f)) {
                ZeroTheme.Provide(isDark = true) {
                    ZeroGlassHost(Modifier.size(328.dp, 540.dp), sampledContent = {
                        ZeroGlassCustomizer(level.floatValue, { level.floatValue = it }, { saves++ })
                    }, overlayContent = {})
                }
            }
        }
        val node = compose.onNodeWithTag(GlassDensitySliderTag)
        compose.waitForIdle()
        val before = node.captureToImage().toPixelMap()
        node.performTouchInput {
            down(Offset(55f, center.y))
            moveTo(Offset(center.x * .65f, center.y), 80)
            moveTo(center, 90)
        }
        try {
            compose.mainClock.advanceTimeBy(600)
            compose.waitForIdle()
            val p = node.captureToImage().toPixelMap()
            val cx = p.width / 2
            val cy = p.height / 2
            val bg = p[140, cy - 36]
            fun blueSpan(x: Int) = (cy - 35..cy + 35).count { y ->
                val c = p[x, y]
                c.blue - c.red > .2f && c.blue > .55f
            }
            // Measure the raised glass outside the 6 dp track. The original thumb must
            // have left this region. At 480 dpi the new control is about 172 px wide.
            val support = (0 until p.width).filter { x ->
                (24..54).any { y -> abs(p[x, cy - y].luminance() - bg.luminance()) > .025f }
            }
            val centreError = if (support.isEmpty()) Float.POSITIVE_INFINITY else
                abs((support.first() + support.last() + 1) / 2f - cx)
            val reference = blueSpan(156)
            val spans = (12..60 step 6).map { blueSpan(cx - it) }
            val old = abs(p[55, cy - 24].luminance() - bg.luminance())
            val original = abs(before[55, cy - 24].luminance() - bg.luminance())
            android.util.Log.i("ZeroGlassProbe", "slider value=${level.floatValue} left=${support.firstOrNull()} right=${support.lastOrNull()} error=$centreError original=$original old=$old track=$reference inside=$spans")
            check(abs(level.floatValue - .5f) < .002f && saves == 0)
            check(original > .3f && old < .01f && centreError <= 1f)
            check(reference in 17..19 && spans.max() > reference)
        } finally {
            node.performTouchInput { up() }
        }
        compose.runOnIdle { check(saves == 1) }
    }

    @Test fun attachmentPopupExcludesJumpUntilTheLastFrame() {
        var picks = 0
        val files = compose.activity.getString(me.rerere.zeroagent.R.string.zero_chat_attach_files)
        compose.setContent {
            ZeroTheme.Provide(isDark = true) {
                ZeroGlassHost(Modifier.fillMaxSize(), sampledContent = {
                    Box(Modifier.fillMaxSize().background(ZeroTheme.colors.background))
                }, overlayContent = {
                    if (LocalZeroMenuHost.current?.isMenuVisible != true) {
                        Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 120.dp)
                            .size(160.dp, 48.dp).testTag("jump").background(Color(0xff2175ef)))
                    }
                    me.rerere.zeroagent.ui.components.ai.ComposerActionRow(
                        loading = false, hasDraft = false, onPickPhotos = {}, onPickFiles = { picks++ },
                        onVoiceCall = {}, onSend = {}, onStop = {}, onModelOptions = null,
                        modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp),
                        input = { ZeroGlassSurface(it.height(48.dp), role = GlassRole.Composer) {} },
                    )
                })
            }
        }
        val jump = compose.onNodeWithTag("jump")
        jump.assertExists()
        val plus = compose.onNodeWithTag("composer_attach")
        plus.performClick()
        compose.mainClock.advanceTimeBy(900)
        compose.waitForIdle()
        val last = compose.onNodeWithText(files)
        last.assertIsDisplayed()
        jump.assertDoesNotExist()
        val composer = compose.onNodeWithTag("composer_actions").fetchSemanticsNode()
        val row = last.fetchSemanticsNode()
        val gap = compose.runOnIdle {
            val top = composer.layoutInfo.coordinates.localToScreen(Offset.Zero).y
            val bottom = row.layoutInfo.coordinates.localToScreen(Offset(0f, row.size.height.toFloat())).y
            (top - bottom) / compose.activity.resources.displayMetrics.density
        }
        android.util.Log.i("ZeroGlassProbe", "V2 last row to composer gap=$gap dp; jump hidden")
        check(gap >= 11.5f)
        compose.mainClock.autoAdvance = false
        try {
            last.performClick()
            for (delta in listOf(64L, 96L)) {
                compose.mainClock.advanceTimeBy(delta)
                jump.assertDoesNotExist()
                compose.runOnIdle { check(picks == 0) }
            }
            compose.mainClock.advanceTimeBy(1250)
        } finally {
            compose.mainClock.autoAdvance = true
        }
        last.assertDoesNotExist()
        jump.assertExists()
        compose.runOnIdle { check(picks == 1) }
        android.util.Log.i("ZeroGlassProbe", "V2 jump absent at 64/160 ms, restored on close; actions=$picks")
    }

    @Test fun liftedTabKeepsTheSelectedGlyphSharpAndCentred() {
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(3f)) {
                ZeroTheme.Provide(isDark = true) {
                    ZeroGlassHost(Modifier.fillMaxSize().testTag("scene"), sampledContent = {
                        Box(Modifier.fillMaxSize().background(Color(0xff1c324c)))
                    }, overlayContent = {
                        ZeroLiquidBottomBar(
                            items = listOf(ZeroLiquidNavItem("Chat", ZeroIcons.Chat),
                                ZeroLiquidNavItem("Team", ZeroIcons.Puzzle), ZeroLiquidNavItem("Me", ZeroIcons.User)),
                            selectedIndex = 1, onSelect = { error("Unexpected selection during a hold") },
                            searching = false, query = "", onQueryChange = {}, onSearchToggle = {},
                            modifier = Modifier.align(Alignment.Center),
                        )
                    })
                }
            }
        }
        compose.runOnIdle { check(compose.activity.window.decorView.isHardwareAccelerated) }
        val tab = compose.onNodeWithContentDescription("Team")
        val lens = compose.onNodeWithTag(ZeroDockLensTag)
        val rest = lens.fetchSemanticsNode().boundsInRoot
        tab.performTouchInput { down(center) }
        try {
            compose.mainClock.advanceTimeBy(500)
            compose.waitForIdle()
            val raised = lens.fetchSemanticsNode().boundsInRoot
            val target = tab.fetchSemanticsNode().boundsInRoot.center
            val errorPx = abs(target.x - raised.center.x)
            check(errorPx <= 1f) { "Tab lens centre error: $errorPx px" }
            val pixels = compose.onNodeWithTag("scene").captureToImage().toPixelMap()
            val origin = compose.onNodeWithTag("scene").fetchSemanticsNode().boundsInRoot.topLeft
            val x = (target.x - origin.x).toInt()
            val y = (target.y - origin.y).toInt()
            // Test the centre, excluding the rim. A hollow ring on uniform ink has no glyph edges.
            val edge = (-52..52).maxOf { dy -> (-40..40).maxOf { dx ->
                val a = pixels[x + dx, y + dy]
                val b = pixels[x + dx + 2, y + dy]
                maxOf(abs(a.red - b.red), abs(a.green - b.green), abs(a.blue - b.blue))
            } }
            android.util.Log.i("ZeroGlassProbe", "Tab offset=$errorPx px, glyph edge=$edge, rest=$rest, raised=$raised")
            check(edge > .18f) { "The raised lens lost the glyph: $edge" }
        } finally {
            tab.performTouchInput { cancel() }
        }
    }
}
