package me.rerere.zeroagent.data.datastore

import me.rerere.zeroagent.data.ai.prompts.DEFAULT_OCR_PROMPT
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PromptDefaultsTest {
    @Test fun factoryTextIsRemovedEvenAfterWindowsNewlinesButUserTextSurvives() {
        val legacy = " \n" + LEGACY_ASSISTANT_PROMPT.replace("\n", "\r\n") + "\t"
        assertEquals("", legacy.withoutFactoryPrompt())
        assertEquals("", DEFAULT_OCR_PROMPT.withoutFactoryPrompt(DEFAULT_OCR_PROMPT))
        val custom = "  這是我的標題格式\n第二行\n"
        assertEquals(custom, custom.withoutFactoryPrompt())
        assertTrue(DEFAULT_ASSISTANTS.all { it.systemPrompt.isEmpty() })
    }
}
