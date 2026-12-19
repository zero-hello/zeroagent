package me.rerere.zeroagent.ui.pages.developer

import io.github.neoruaa.glasmio.core.GlassAppearance
import io.github.neoruaa.glasmio.core.GlassInspection
import me.rerere.zeroagent.ui.designsystem.glass.ZeroGlassSettings
import org.junit.Assert.*
import org.junit.Test

class GlassDeveloperTest {
    @Test fun transientOpticalOverrideRestoresTheActualUserSetting() {
        val glass = GlassAppearance(glassIntensity = .37f)
        val settings = ZeroGlassSettings(amount = glass.glassIntensity)
        val original = GlassInspection.intensityOverride.value
        try {
            for (forced in listOf(0f, .85f, 1f)) {
                GlassInspection.intensityOverride.value = forced
                assertEquals(forced, glass.resolvedGlassIntensity, 0f)
                assertEquals(glass.resolvedGlassIntensity, settings.resolvedIntensity, 0f)
                assertEquals(.37f, settings.amount, 0f)
                assertEquals(.11f - .075f * forced, glass.resolvedGlassDiffusion, .0001f)
            }
            GlassInspection.intensityOverride.value = null
            assertEquals(.37f, glass.resolvedGlassIntensity, 0f)
            for (intensity in listOf(-1f, 0f, .37f, .85f, 1f, 2f, Float.NaN)) {
                assertEquals(glass.copy(glassIntensity = intensity).resolvedGlassIntensity,
                    settings.copy(amount = intensity).resolvedIntensity, 0f)
            }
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
