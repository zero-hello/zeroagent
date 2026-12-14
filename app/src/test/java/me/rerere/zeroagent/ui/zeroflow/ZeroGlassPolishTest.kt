package me.rerere.zeroagent.ui.zeroflow

import me.rerere.zeroagent.ui.designsystem.glass.GlassRole
import me.rerere.zeroagent.ui.designsystem.glass.GlassMaterial
import me.rerere.zeroagent.ui.designsystem.glass.filteredDockSpeed
import me.rerere.zeroagent.ui.designsystem.glass.zeroGlassOptics
import me.rerere.zeroagent.ui.pages.home.hubPreviewText
import me.rerere.zeroagent.ui.designsystem.glass.glassMagnification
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
        assertEquals(1.06f, zeroDockJellyWidth(zeroDockJellySpeed(1_000f)), .001f)
        assertEquals(1.12f, zeroDockJellyWidth(zeroDockJellySpeed(5_000f)), .001f)
        assertEquals(1f / kotlin.math.sqrt(1.12f), zeroDockJellyHeight(zeroDockJellySpeed(-5_000f)), .001f)
    }

    @Test fun clearTracksAndRegularTextUseSeparateFrequencyBands() {
        for (step in 0..100) {
            val d = step / 100f
            for (role in GlassRole.entries) {
                val optics = zeroGlassOptics(d, role, 1f)
                assertEquals(d, optics.degree, 0f)
                if (role.material == GlassMaterial.Clear) assertTrue(optics.tint <= .04f)
                assertTrue(optics.dispersion in 0f..0.14f)
                assertTrue(optics.tint in 0f..0.06f)
                if (role.zoom > 1f) {
                    assertEquals(GlassMaterial.Clear, role.material)
                    assertEquals(0f, optics.diffusion, 0f)
                    assertTrue(optics.tint <= .04f)
                    assertEquals(role.zoom, optics.magnification, .0001f)
                } else if (role.material == GlassMaterial.Regular) {
                    assertEquals(1f, optics.magnification, 0f)
                }
            }
            for (role in GlassRole.entries) {
                val optics = zeroGlassOptics(d, role)
                assertEquals(0f, optics.tint, 0f)
                assertEquals(optics.diffusion, zeroGlassOptics(d, role, 1f).diffusion, 0f)
                if (role.zoom == 1f) {
                    if (step == 0) assertTrue(optics.diffusion in 0f..2f)
                    if (step == 100) assertTrue(optics.diffusion >= 10f)
                    if (step > 0) assertTrue(optics.diffusion > zeroGlassOptics((step-1)/100f, role).diffusion)
                }
                if (step > 0) assertTrue(optics.refractionAmount < zeroGlassOptics((step-1)/100f, role).refractionAmount)
            }
        }
    }

    @Test fun dockIsMonotonicAndHoldsTheSelectedGlyphWithinItsLens() {
        val samples = (-50..350).map { me.rerere.zeroagent.ui.designsystem.glass.dockPosition(it / 100f, 3) }
        assertEquals(0f, samples.first(), 0f)
        assertEquals(3f, samples.last(), 0f)
        assertTrue(samples.zipWithNext().all { (x,y) -> x <= y })
        assertEquals(1.65f, me.rerere.zeroagent.ui.designsystem.glass.dockPosition(1.65f, 3), 0f)
    }

    @Test fun velocityResponseIsTimeBasedAndConservesVolume() {
        val first = filteredDockSpeed(0f, 1f, 8)
        assertTrue(first > 0f && first < 1f)
        assertEquals(filteredDockSpeed(0f,1f,16), filteredDockSpeed(first,1f,8), .0001f)
        for (v in -40..40) {
            val x = zeroDockJellyWidth(v/20f)
            val y = zeroDockJellyHeight(v/20f)
            assertEquals(1f, x*y*y, .0001f)
            assertTrue(x in 1f..1.12f)
        }
    }

    @Test fun readablePreviewKeepsCodeAndEmoji() {
        assertEquals("原來我們都叫 Zero ! 😊", hubPreviewText("原來我們都叫 **Zero** ! 😊"))
        assertEquals("Zero OK 測試 foo_bar_baz", hubPreviewText("## __Zero__ \n`OK` *測試* foo_bar_baz"))
        assertEquals("連結", hubPreviewText("[連結](https://example.org)"))
        assertEquals(1.1f, glassMagnification(2f), .0001f)
        assertEquals(1f, glassMagnification(-1f), .0001f)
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
