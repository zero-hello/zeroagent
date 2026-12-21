package me.rerere.zeroagent.utils

import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class UpdateRangeTest {
    @Test fun appendOnlyAnExactSuffix() {
        assertEquals(20L, updateResponseStart(20, 206, "bytes 20-99/100", 100))
        assertEquals(0L, updateResponseStart(20, 200, null, 100))
        assertEquals(0L, updateResponseStart(0, 206, "bytes 0-99/100", null))
    }

    @Test fun rejectHolesOverlapsAndChangedTotals() {
        for (range in listOf(null, "bytes 30-99/100", "bytes 0-99/100", "bytes 20-89/100", "bytes 20-100/101")) {
            assertThrows(IOException::class.java) { updateResponseStart(20, 206, range, 100) }
        }
    }
}
