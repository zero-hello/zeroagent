package me.rerere.zeroagent.ui.pages.setting

import org.junit.Assert.*
import org.junit.Test

class OrbitFlightTest {
    @Test fun sixTapsMustFitInOneWindow() {
        val taps = OrbitTapWindow()
        repeat(5) { taps.tap(it * 400L) }
        assertEquals(5, taps.tap(2001))
        assertEquals(6, taps.tap(2100))
        assertEquals(1, taps.tap(2110))
    }

    @Test fun chargeReleaseLandAndTakeOff() {
        val worlds = orbitWorlds(5)
        var flight = OrbitFlight()
        repeat(40) { flight = flight.step(.016f, true, 0f, 0f, worlds) }
        repeat(20) { flight = flight.step(.016f, false, 0f, 0f, worlds) }
        assertEquals(0f, flight.charge, .001f)
        repeat(140) { flight = flight.step(.016f, true, 0f, 0f, worlds) }
        assertTrue(flight.flying)
        repeat(450) { flight = flight.step(.016f, false, 0f, 0f, worlds) }
        assertEquals(setOf("ZeroFlow"), flight.visited)
        assertEquals("ZeroFlow", flight.docked)
        assertNull(flight.step(.016f, false, 1f, 0f, worlds).docked)
    }
}
