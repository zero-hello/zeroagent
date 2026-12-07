package me.rerere.zeroagent.ui.components.message

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GlassMessageSelectionTest {
    @Test
    fun `the liquid loupe requires Android 13 and hardware acceleration`() {
        assertFalse(usesGlassMessageSelection(sdk = 31, enabled = true, hardwareAccelerated = true))
        assertFalse(usesGlassMessageSelection(sdk = 32, enabled = true, hardwareAccelerated = true))
        assertTrue(usesGlassMessageSelection(sdk = 33, enabled = true, hardwareAccelerated = true))
        assertTrue(usesGlassMessageSelection(sdk = 37, enabled = true, hardwareAccelerated = true))
        assertFalse(usesGlassMessageSelection(sdk = 37, enabled = true, hardwareAccelerated = false))
    }

    @Test
    fun `turning off glass restores native text selection`() {
        assertFalse(usesGlassMessageSelection(sdk = 37, enabled = false, hardwareAccelerated = true))
    }
}
