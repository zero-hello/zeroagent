package me.rerere.zeroagent.ui.designsystem.glass

import androidx.compose.ui.geometry.Offset
import me.rerere.zeroagent.ui.pages.setting.supportedPanelRate
import org.junit.Assert.*
import org.junit.Test

class TetheredControlTest {
    @Test fun limitAppliesToDiagonalAndOvershoot() {
        for (d in listOf(0f, 2f, 30f, -10000f)) {
            assertTrue(tetherOffset(Offset(d, -d), 4f).getDistance() <= 4.00001f)
            assertTrue(controlScale(d, false, 48f) in .99f..1.08f)
            assertTrue(controlScale(d, true, 154f) in .98f..1.003f)
        }
        assertEquals(Offset.Zero, tetherOffset(Offset.Zero, 4f))
        assertEquals(.98f, controlScale(1f, true, 200f), .0001f)
    }
    @Test fun displayModeTakesPriorityAndInvalidReadingsAreNotInvented() {
        assertEquals(120f, supportedPanelRate(120f, 480f))
        assertEquals(60f, supportedPanelRate(480f, 60f))
        assertNull(supportedPanelRate(Float.NaN, 480f))
    }
}
