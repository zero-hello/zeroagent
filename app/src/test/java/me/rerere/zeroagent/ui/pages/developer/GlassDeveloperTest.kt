package me.rerere.zeroagent.ui.pages.developer

import io.github.neoruaa.glasmio.core.GlassAppearance
import me.rerere.zeroagent.ui.designsystem.glass.GlassInspection
import me.rerere.zeroagent.ui.designsystem.glass.effectiveDiffusion
import org.junit.Assert.*
import org.junit.Test

class GlassDeveloperTest {
    @Test fun transientOpticalOverrideRestoresTheActualUserSetting() {
        val glass = GlassAppearance(glassDiffusion = .37f)
        val original = GlassInspection.intensityOverride.value
        try {
            for (forced in listOf(0f, .85f, 1f)) {
                GlassInspection.intensityOverride.value = forced
                assertEquals(forced, effectiveDiffusion(glass.glassDiffusion), 0f)
                assertEquals(.37f, glass.resolvedGlassDiffusion, 0f)
            }
            GlassInspection.intensityOverride.value = null
            assertEquals(.37f, effectiveDiffusion(glass.glassDiffusion), 0f)
        } finally { GlassInspection.intensityOverride.value = original }
    }

    @Test fun logExportsMaskCredentialsAndDoNotExposeQueryValues() {
        val masked = redact("D/GET https://example.invalid/?id=privateValue\nAuthorization: Bearer exampleToken\napi_key=privateKey")
        assertTrue(masked.contains("D/GET"))
        for (marker in listOf("privateValue", "exampleToken", "privateKey")) assertFalse(masked.contains(marker))
    }

    @Test fun logLevelIntersectsKeywordAndIncludesFatalAndAnrInErrors() {
        val rows = listOf("V/A", "D/Frame", "I/Agent", "W/Frame", "E/network", "F/Frame")
        assertEquals("D/Frame", filterDiagnosticLogs(rows, "D", " frame ", ""))
        assertEquals("D/Frame\nW/Frame\nF/Frame", filterDiagnosticLogs(rows, "全部", "frame", ""))
        assertEquals("E/Crash & ANR\nFrame timeout\nF/Frame", filterDiagnosticLogs(rows, "E", "FRAME", "Frame timeout"))
        assertEquals("目前沒有符合的紀錄", filterDiagnosticLogs(rows, "I", "Frame", ""))
    }
}
