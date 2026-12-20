package me.rerere.zeroagent.voice

import org.junit.Assert.*
import org.junit.Test

class VoicePolicyTest {
    @Test fun optInRequiresEveryGate() {
        val o = VoiceOptions(standby = true)
        assertFalse(canMonitor(VoiceOptions(), true, false, true, true, false))
        assertTrue(canMonitor(o, true, false, true, true, false))
        assertFalse(canMonitor(o, true, true, true, true, false))
        assertFalse(canMonitor(o, true, false, true, true, true))
        assertFalse(canMonitor(o, true, false, false, true, false))
        assertFalse(canMonitor(o, true, false, true, false, false))
    }
    @Test fun duplicatePartialCannotProlongOrResend() {
        for (pause in VoiceOptions.pauses) {
            val vad = VoiceEndpoint(pause)
            assertFalse(vad.claim(0, ""))
            vad.partial(100, "Zero")
            vad.speech(160)
            vad.partial(240, "Zero")
            assertFalse(vad.claim(159L + pause, "Zero"))
            assertTrue(vad.claim(160L + pause, "Zero"))
            assertFalse(vad.claim(260L + pause, "Zero"))
        }
    }
    @Test fun keywordScoreUsesTheGigaSpeechOperatingPoint() {
        assertEquals(.20f, wakeAcousticThreshold(10), .00001f)
        assertEquals(.25f, wakeAcousticThreshold(VoiceOptions().threshold), .00001f)
        assertEquals(.30f, wakeAcousticThreshold(90), .00001f)
        for (p in 65..74) assertTrue(wakeAcousticThreshold(p + 1) > wakeAcousticThreshold(p))
    }
    @Test fun validPreferences() {
        assertEquals(70, VoiceOptions().threshold)
        assertEquals(65, VoiceOptions(threshold = 1).normalized().threshold)
        assertEquals(75, VoiceOptions(threshold = 82).normalized().threshold)
        assertEquals(1000, VoiceOptions(silenceMs = 4).normalized().silenceMs)
    }
    @Test fun speechSplitsWithoutDroppingTail() {
        val text = "你好。再試一次"
        assertEquals(3, sentenceEnd(text, 0, false))
        assertEquals(3, sentenceEnd(text, 3, false))
        assertEquals(text.length, sentenceEnd(text, 3, true))
        assertEquals(false, SmartSystemTtsVoiceSelector.gender("zh-TW-female-local"))
        assertEquals(true, SmartSystemTtsVoiceSelector.gender("zh-TW-male"))
        assertNull(SmartSystemTtsVoiceSelector.gender("en-us-neural"))
    }
}
