package me.rerere.zeroagent.ui.pages.setting

import org.junit.Assert.*
import org.junit.Test

class BurstCycleTest {
    @Test fun sixTapsInsideTwoSeconds() {
        val taps = BurstTapWindow()
        repeat(5) { taps.tap(it * 400L) }
        assertEquals(5, taps.tap(2001))
        assertEquals(6, taps.tap(2100))
        assertEquals(1, taps.tap(2200))
    }
    @Test fun interruptedChargeDecaysWithoutFiring() {
        val cycle = BurstCycle()
        cycle.press(100); cycle.update(1100)
        assertTrue(cycle.energy in .30f.. .48f)
        cycle.release(1100); cycle.update(1250)
        assertTrue(cycle.energy in .01f.. .30f)
        cycle.update(1600)
        assertEquals(BurstPhase.Ready, cycle.phase)
        assertEquals(0, cycle.count)
    }
    @Test fun oneBurstPerPressAndRebuild() {
        val cycle = BurstCycle()
        cycle.press(0); cycle.update(2000)
        assertEquals(BurstPhase.Burst, cycle.phase)
        cycle.update(3550); assertEquals(BurstPhase.Rebuild, cycle.phase)
        cycle.update(4350); assertEquals(BurstPhase.Ready, cycle.phase)
        cycle.press(4700); cycle.update(6750); assertEquals(1, cycle.count)
        cycle.release(6800); cycle.press(6900); cycle.update(8900)
        assertEquals(2, cycle.count)
    }
}
