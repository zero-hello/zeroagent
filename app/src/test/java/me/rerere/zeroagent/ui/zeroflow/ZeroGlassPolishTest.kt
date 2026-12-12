package me.rerere.zeroagent.ui.zeroflow

import androidx.compose.ui.graphics.luminance
import me.rerere.zeroagent.ui.designsystem.ZeroTheme
import me.rerere.zeroagent.ui.designsystem.glass.ZeroGlassTier
import me.rerere.zeroagent.ui.designsystem.glass.zeroDockJellyHeight
import me.rerere.zeroagent.ui.designsystem.glass.zeroDockJellySpeed
import me.rerere.zeroagent.ui.designsystem.glass.zeroDockJellyWidth
import me.rerere.zeroagent.ui.designsystem.glass.zeroGlassTier
import me.rerere.zeroagent.ui.pages.chat.shouldShowJumpToLatest
import org.junit.Assert.*
import org.junit.Test

class ZeroGlassPolishTest {
    @Test fun jellyReactsToSpeedInBothDirectionsAndCapsTheDeformation() {
        assertEquals(1f, zeroDockJellyWidth(zeroDockJellySpeed(Float.NaN)), .001f)
        assertEquals(1.09f, zeroDockJellyWidth(zeroDockJellySpeed(1_000f)), .001f)
        assertEquals(1.18f, zeroDockJellyWidth(zeroDockJellySpeed(5_000f)), .001f)
        assertEquals(.88f, zeroDockJellyHeight(zeroDockJellySpeed(-5_000f)), .001f)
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
        assertEquals(ZeroGlassTier.GpuBlur, zeroGlassTier(31))
        assertEquals(ZeroGlassTier.GpuBlur, zeroGlassTier(32))
        assertEquals(ZeroGlassTier.Agsl, zeroGlassTier(33))
        assertEquals(ZeroGlassTier.Agsl, zeroGlassTier(34))
        assertEquals(ZeroGlassTier.WideGamut, zeroGlassTier(35))
        assertEquals(ZeroGlassTier.HdrAware, zeroGlassTier(36))
        assertEquals(ZeroGlassTier.HdrAware, zeroGlassTier(37))
    }
}
