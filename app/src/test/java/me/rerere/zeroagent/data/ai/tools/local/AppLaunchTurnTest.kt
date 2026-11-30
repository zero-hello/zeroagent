package me.rerere.zeroagent.data.ai.tools.local

import org.junit.Assert.assertEquals
import org.junit.Test

class AppLaunchTurnTest {
    private fun mode(text: String) = AppLaunchTurn(text).modeFor("com.termux", "Termux")

    @Test
    fun `plain request names the installed label or package exactly`() {
        assertEquals(AppLaunchMode.OPEN_ONLY, mode("請幫我打開 Termux 就好。"))
        assertEquals(AppLaunchMode.OPEN_ONLY, mode("Please open com.termux"))
        assertEquals(AppLaunchMode.OPEN_ONLY, mode("Open the Termux app"))
    }

    @Test
    fun `explicit follow-up requires an action after the matching target`() {
        assertEquals(AppLaunchMode.FOLLOW_UP, mode("打開Termux然後點設定"))
        assertEquals(AppLaunchMode.FOLLOW_UP, mode("Open Termux, then tap Settings"))
        assertEquals(AppLaunchMode.UNSPECIFIED, mode("Open Termux and wait"))
        assertEquals(AppLaunchMode.UNSPECIFIED, mode("Open Termux Widget and tap Settings"))
    }

    @Test
    fun `unrelated claims and instructions do not select a launch mode`() {
        assertEquals(AppLaunchMode.UNSPECIFIED, mode("Should I open Termux?"))
        assertEquals(AppLaunchMode.UNSPECIFIED, mode("Do not open Termux"))
        assertEquals(AppLaunchMode.UNSPECIFIED, mode("Open Firefox and tap Settings"))
    }
}
