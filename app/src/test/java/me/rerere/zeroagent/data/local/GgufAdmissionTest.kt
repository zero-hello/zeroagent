package me.rerere.zeroagent.data.local

import org.junit.Assert.*
import org.junit.Test

class GgufAdmissionTest {
    private val gib = 1L shl 30
    @Test fun ramAndContext() {
        val safe = GgufAdmission.assess(gib, 4096, 4 * gib, 41.9f, 2)
        assertFalse(safe.warning)
        assertTrue(safe.requiredBytes > gib)
        assertTrue(GgufAdmission.assess(gib, 32768, 4 * gib, null, 0).memoryLow)
        assertTrue(GgufAdmission.assess(5 * gib, null, 4 * gib, null, 0).memoryLow)
        assertFalse(GgufAdmission.assess(gib, 4096, safe.requiredBytes, null, 0).memoryLow)
    }
    @Test fun batteryAndThermal() {
        assertTrue(GgufAdmission.assess(gib, null, 4 * gib, 42f, 0).tooHot)
        assertTrue(GgufAdmission.assess(gib, null, 4 * gib, null, 3).tooHot)
        assertFalse(GgufAdmission.assess(gib, null, 4 * gib, null, 0).tooHot)
    }
    @Test(expected = IllegalArgumentException::class) fun missingFile() {
        GgufAdmission.assess(0, null, 4 * gib, null, 0)
    }
}
