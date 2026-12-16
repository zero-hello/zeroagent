package me.rerere.ai.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import me.rerere.ai.provider.Model
import me.rerere.ai.provider.ModelGenerationSettings
import me.rerere.ai.provider.withCatalogCapabilities
import org.junit.Assert.*
import org.junit.Test

class ReasoningDetectionTest {
    @Test fun declarationsOverrideFamily() {
        val raw = Json.parseToJsonElement("""{"capabilities":{"reasoning":{"levels":[{"effort":"xhigh"},"ultra"]}}}""").jsonObject
        val model = Model("gpt-5.2").withCatalogCapabilities(raw)
        assertEquals(listOf(ReasoningLevel.XHIGH, ReasoningLevel.ULTRA), ReasoningCapabilities.selectable(model))
        assertEquals("ultra", ReasoningCapabilities.effective(model, null, ReasoningLevel.ULTRA).effort)
        val disabled = Json.parseToJsonElement("""{"capabilities":{"reasoning":false}}""").jsonObject
        assertTrue(ReasoningCapabilities.selectable(Model("gpt-6").withCatalogCapabilities(disabled)).isEmpty())
    }
    @Test fun catalogFlagsAndExplicitEmptyLists() {
        val catalog = Json.parseToJsonElement("""{"capabilities":{"effort":{"supported":true,"low":{"supported":true},"medium":false,"max":true}}}""").jsonObject
        val model = Model("claude-opus-4-6").withCatalogCapabilities(catalog)
        assertEquals(listOf(ReasoningLevel.LOW, ReasoningLevel.MAX), ReasoningCapabilities.selectable(model))
        val empty = Json.parseToJsonElement("""{"supported_reasoning_efforts":[]}""").jsonObject
        assertTrue(ReasoningCapabilities.selectable(Model("gpt-5").withCatalogCapabilities(empty)).isEmpty())
        val off = Json.parseToJsonElement("""{"thinking":false}""").jsonObject
        assertFalse(ReasoningCapabilities.canSend(Model("gemini-3-flash").withCatalogCapabilities(off)))
    }
    @Test fun defaultsAndManualOverrides() {
        for (id in listOf("gpt-5", "gpt-6.3-astra", "o3-mini", "claude-thinking", "gemini-3-flash", "deepseek-r1", "deepseek-v4", "qwen3-thinking")) {
            assertTrue(id, ReasoningLevel.HIGH in ReasoningCapabilities.selectable(Model(id)))
        }
        for (id in listOf("gpt-image-2", "private-chat", "gpt-5-realtime")) assertTrue(ReasoningCapabilities.selectable(Model(id)).isEmpty())
        val disabled = Model("gpt-5", generation = ModelGenerationSettings(enabledReasoningLevels = emptySet()))
        assertTrue(ReasoningCapabilities.selectable(disabled).isEmpty())
        assertFalse(ReasoningCapabilities.canSend(disabled))
        val chosen = disabled.copy(generation = disabled.generation.copy(enabledReasoningLevels = setOf(ReasoningLevel.ULTRA)))
        assertEquals(listOf(ReasoningLevel.ULTRA), ReasoningCapabilities.selectable(chosen))
    }
}
