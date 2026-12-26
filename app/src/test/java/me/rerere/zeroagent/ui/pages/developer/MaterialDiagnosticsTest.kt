package me.rerere.zeroagent.ui.pages.developer

import org.junit.Assert.*
import org.junit.Test

class MaterialDiagnosticsTest {
    @Test fun activeGlassRolesShareTheSameFrostedMaterial() {
        val glass = ui.feice.mochi.theme.MochiGlass(style = ui.feice.mochi.theme.MochiGlassStyle.Frosted)
        val m = ui.feice.mochi.theme.mochiGlassMaterials(glass = glass)
        for (material in listOf(m.bar, m.controlGlass, m.menuGlass, m.alertGlass, m.sheetGlass)) assertEquals(glass, material)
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
