package me.rerere.zeroagent.ui.components.ui

import io.github.neoruaa.glasmio.core.glassOptics
import org.junit.Assert.*
import org.junit.Test
import kotlin.time.Duration.Companion.seconds

class GlassOverlayTest {
    @Test fun bannerUsesNativeCadenceUpTo120Hz() {
        for (hz in listOf(60f, 90f, 120f, 120.01f, Float.NaN)) assertEquals(0L, noticeWaitMillis(hz, 0))
        assertEquals(4L, noticeWaitMillis(240f, 0L))
        assertEquals(14L, noticeWaitMillis(480f, 0L))
        assertEquals(9L, noticeWaitMillis(480f, 5_000_000L))
        assertEquals(0L, noticeWaitMillis(480f, 20_000_000L))
    }
    @Test fun onlyTopmostOwnerClosesOnBack() {
        val first = Any(); val second = Any()
        val stack = mutableListOf(first, second)
        assertFalse(handlesBack(stack, first))
        assertTrue(handlesBack(stack, second))
        stack.removeLast()
        assertTrue(handlesBack(stack, first))
        stack.clear()
        assertFalse(handlesBack(stack, first))
    }
    @Test fun newestNoticeSurvivesStaleTimeout() {
        val state = ToasterState()
        val old = Banner("old", 1.seconds)
        state.offer(old)
        repeat(80) { state.show(it.toString()) }
        state.dismiss(old)
        assertEquals("79", state.active?.message)
        state.dismiss()
        assertNull(state.active)
    }
    @Test fun oneExitPerOpening() {
        val gate = OverlayGate()
        repeat(10) {
            assertTrue(gate.begin())
            repeat(5) { assertFalse(gate.begin()) }
            gate.reset()
        }
    }
    @Test fun predictiveBackScalesTheWholeOpaquePanel() {
        assertEquals(.86f, OverlayPhysics.dialogScale(0f), .0001f)
        assertEquals(1f, OverlayPhysics.dialogScale(1f), .0001f)
        assertTrue(OverlayPhysics.dialogScale(1.03f) > 1f)
        for (step in 0..100) {
            val fraction = OverlayPhysics.progress(1f, step / 100f)
            assertEquals(1f, OverlayPhysics.alpha(fraction), 0f)
            assertTrue(OverlayPhysics.dialogScale(fraction) in .95f..1f)
        }
    }
    @Test fun dragTracksDownAndDampsUp() {
        assertEquals(100f, OverlayPhysics.drag(100f, 800f), 0f)
        assertTrue(OverlayPhysics.drag(-800f, 800f) in -56f..0f)
        assertFalse(OverlayPhysics.dismiss(130f, 800f, 0f, 3f))
        assertTrue(OverlayPhysics.dismiss(360f, 800f, 0f, 3f))
        assertTrue(OverlayPhysics.dismiss(130f, 800f, 4700f, 3f))
    }
    @Test fun sheetExitStartsAtFingerAndEndsBeyondViewport() {
        assertEquals(240f, OverlayPhysics.sheetOffset(1f, 240f, 800f, 64f), 0f)
        assertEquals(552f, OverlayPhysics.sheetOffset(.5f, 240f, 800f, 64f), 0f)
        assertEquals(864f, OverlayPhysics.sheetOffset(0f, 240f, 800f, 64f), 0f)
    }
    @Test fun monotonicRealOpticsAndFiniteDefaults() {
        assertEquals(.85f, glassOptics(Float.NaN).level, 0f)
        assertTrue(glassOptics(0f).travel in .07f.. .14f)
        assertTrue(glassOptics(0f).edge >= .35f)
        assertTrue(glassOptics(1f).highlight in 1f..1.1f)
        assertTrue(glassOptics(1f).frost < 1f)
        for (i in 1..100) {
            val a = glassOptics((i - 1) / 100f); val b = glassOptics(i / 100f)
            assertTrue(b.wall > a.wall && b.wall * .385f < .39f)
            assertTrue(b.travel > a.travel && b.edge > a.edge && b.highlight > a.highlight)
            assertTrue(b.frost < a.frost && b.panelFrost < a.panelFrost && b.panelVeil < a.panelVeil)
        }
    }
}
