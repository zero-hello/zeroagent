package me.rerere.zeroagent.data.voice

import org.junit.Assert.assertEquals
import org.junit.Test

class RamblerTest {
    @Test fun mixedLanguage() {
        assertEquals("明天開會，please check the API。", Rambler.clean("呃，明天開會，嗯，please um check the API。"))
        assertEquals("send the report", Rambler.clean("uh, like, you know, send the report"))
        assertEquals("請檢查 Android 17", Rambler.clean("那個，然後呢，阿就，請檢查 Android 17"))
        assertEquals("Hola Zero", Rambler.clean("erm, Hola Zero"))
        assertEquals("完成。", Rambler.clean("完成，嗯。"))
        assertEquals("All set!", Rambler.clean("All set, um!"))
        assertEquals("", Rambler.clean("嗯，呃…"))
    }
    @Test fun lexicalMeaningsSurvive() {
        for (text in listOf("I like coffee", "Do you know the answer?", "那個人來了。", "嗯哼", "column number", "日本語 English 中文")) {
            assertEquals(text, Rambler.clean(text))
        }
    }
}
