package me.rerere.zeroagent.ui.zeroflow

import me.rerere.zeroagent.ui.pages.home.hubPreviewText
import androidx.compose.ui.graphics.luminance
import io.github.neoruaa.glasmio.core.GlassAppearance
import io.github.neoruaa.glasmio.core.normalizeGlassDiffusion
import me.rerere.zeroagent.data.datastore.DisplaySetting
import me.rerere.zeroagent.ui.designsystem.glass.ZeroGlassSettings
import me.rerere.zeroagent.ui.designsystem.ZeroTheme
import me.rerere.zeroagent.ui.designsystem.glass.ZeroGlassTier
import me.rerere.zeroagent.ui.designsystem.glass.zeroGlassTier
import me.rerere.zeroagent.ui.pages.chat.shouldShowJumpToLatest
import org.junit.Assert.*
import org.junit.Test

class ZeroGlassPolishTest {
    @Test fun factoryAndInvalidValuesStartClearAndSavedValuesStayContinuous() {
        assertEquals(0f, DisplaySetting().glassTranslucency, 0f)
        assertEquals(0f, ZeroGlassSettings().amount, 0f)
        assertEquals(0f, GlassAppearance().resolvedGlassDiffusion, 0f)
        for (bad in listOf(-1f, Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY)) {
            assertEquals(0f, normalizeGlassDiffusion(bad), 0f)
        }
        assertEquals(1f, normalizeGlassDiffusion(1.1f), 0f)
        for (i in 0..100) {
            val amount = i / 100f
            val saved = DisplaySetting(glassTranslucency = amount)
            val appearance = GlassAppearance(glassDiffusion = saved.glassTranslucency)
            assertEquals(amount, appearance.resolvedGlassDiffusion, 0f)
        }
    }

    @Test fun readablePreviewKeepsCodeAndEmoji() {
        assertEquals("原來我們都叫 Zero ! 😊", hubPreviewText("原來我們都叫 **Zero** ! 😊"))
        assertEquals("Zero OK 測試 foo_bar_baz", hubPreviewText("## __Zero__ \n`OK` *測試* foo_bar_baz"))
        assertEquals("連結", hubPreviewText("[連結](https://example.org)"))
    }

    @Test fun lightInkMeetsMinimumContrastOnSettingsSurfaces() {
        val colors = ZeroTheme.paletteFor(isDark = false)
        for (surface in listOf(colors.background, colors.surface, colors.surfaceElevated)) {
            for (ink in listOf(colors.textPrimary, colors.textSecondary)) {
                assertTrue((surface.luminance() + .05f) / (ink.luminance() + .05f) >= 4.5f)
            }
        }
    }

    @Test fun aPartlyVisibleFinalMessageDoesNotNeedAJumpAffordance() {
        assertFalse(shouldShowJumpToLatest(false, null, null))
        assertFalse(shouldShowJumpToLatest(true, 55, 56))
        assertTrue(shouldShowJumpToLatest(true, 56, 56))
        assertTrue(shouldShowJumpToLatest(true, null, null))
    }

    @Test fun blurFallbackDoesNotChangeTheShaderTiers() {
        for (sdk in 25..30) assertEquals(ZeroGlassTier.Unsupported, zeroGlassTier(sdk))
        assertEquals(ZeroGlassTier.GpuBlur, zeroGlassTier(31))
        assertEquals(ZeroGlassTier.GpuBlur, zeroGlassTier(32))
        assertEquals(ZeroGlassTier.Agsl, zeroGlassTier(33))
        assertEquals(ZeroGlassTier.Agsl, zeroGlassTier(34))
        assertEquals(ZeroGlassTier.WideGamut, zeroGlassTier(35))
        assertEquals(ZeroGlassTier.HdrAware, zeroGlassTier(36))
        assertEquals(ZeroGlassTier.HdrAware, zeroGlassTier(37))
    }
}
