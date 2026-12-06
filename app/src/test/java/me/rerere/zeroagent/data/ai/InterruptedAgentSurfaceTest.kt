package me.rerere.zeroagent.data.ai

import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class InterruptedAgentSurfaceTest {
    @Test
    fun `phone interruption asks for a fresh tree and honors disabled tools`() {
        val observation = InterruptedAgentSurface.PHONE.nextObservation(setOf("read_window_tree"), emptySet())
        assertEquals("read_window_tree", observation?.toolName)
        assertEquals(true, observation?.arguments?.get("full")?.jsonPrimitive?.booleanOrNull)
        assertNull(InterruptedAgentSurface.PHONE.nextObservation(setOf("browser_observe"), emptySet()))
    }
}
