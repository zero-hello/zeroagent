package me.rerere.zeroagent.data.ai

import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class InterruptedAgentSurfaceTest {
    @Test
    fun `browser interruption observes the existing page without opening it`() {
        val tools = setOf("browser_open", "browser_observe", "read_window_tree")
        val observation = InterruptedAgentSurface.BROWSER.nextObservation(tools, emptySet())
        assertEquals("browser_observe", observation?.toolName)
        assertEquals("{}", observation?.arguments.toString())
        assertNull(InterruptedAgentSurface.BROWSER.nextObservation(tools, setOf("browser_observe")))
    }

    @Test
    fun `phone interruption asks for a fresh tree and honors disabled tools`() {
        val observation = InterruptedAgentSurface.PHONE.nextObservation(setOf("read_window_tree"), emptySet())
        assertEquals("read_window_tree", observation?.toolName)
        assertEquals(true, observation?.arguments?.get("full")?.jsonPrimitive?.booleanOrNull)
        assertNull(InterruptedAgentSurface.PHONE.nextObservation(setOf("browser_observe"), emptySet()))
    }
}
