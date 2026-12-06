package me.rerere.zeroagent.ui.display

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ZeroDisplayPolicyTest {
    @Test fun selectsFastestModeAtTheExistingResolution() {
        val current = RefreshMode(1, 1080, 2400, 60f)
        val modes = listOf(current, current.copy(id = 2, hz = 165f), RefreshMode(3, 720, 1600, 180f))
        assertEquals(2, highestRefreshMode(current, modes).id)
    }

    @Test fun keepsCurrentModeWhenOtherModesDoNotImproveIt() {
        val current = RefreshMode(1, 1080, 2400, 120f)
        assertEquals(current, highestRefreshMode(current, listOf(current.copy(id = 2, hz = 90f))))
        assertEquals(current, highestRefreshMode(current, emptyList()))
    }

    @Test fun requiresAnHdrDisplayAndApi34() {
        assertFalse(supportsZeroHdr(33, true))
        assertFalse(supportsZeroHdr(37, false))
        assertTrue(supportsZeroHdr(34, true))
    }

    @Test fun requestedHeadroomRemainsInTheComfortRange() {
        assertEquals(1.35f, desiredZeroHdrHeadroom(Float.NaN))
        assertEquals(1.35f, desiredZeroHdrHeadroom(1f))
        assertEquals(1.5f, desiredZeroHdrHeadroom(1.5f))
        assertEquals(1.65f, desiredZeroHdrHeadroom(4f))
    }
}
