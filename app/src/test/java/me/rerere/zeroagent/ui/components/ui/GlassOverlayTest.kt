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
    @Test fun monotonicRealOpticsAndFiniteDefaults() {
        assertEquals(.85f, glassOptics(Float.NaN).level, 0f)
        assertTrue(glassOptics(0f).travel < .02f)
        assertTrue(glassOptics(1f).highlight > 1.4f)
        for (i in 1..100) {
            val a = glassOptics((i - 1) / 100f); val b = glassOptics(i / 100f)
            assertTrue(b.wall > a.wall && b.wall * .385f < .39f)
            assertTrue(b.travel > a.travel && b.edge > a.edge && b.highlight > a.highlight)
            assertTrue(b.frost > a.frost && b.panelFrost > a.panelFrost && b.panelVeil < a.panelVeil)
        }
    }
}
