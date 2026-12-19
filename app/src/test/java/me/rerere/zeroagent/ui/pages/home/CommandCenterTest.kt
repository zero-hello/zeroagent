package me.rerere.zeroagent.ui.pages.home

import me.rerere.zeroagent.data.db.entity.ScheduledJobEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CommandCenterTest {
    private fun job(id: String, next: Long?, enabled: Boolean = true) = ScheduledJobEntity(
        id = id, name = id, assistantId = "owner", scheduleType = "cron",
        enabled = enabled, createdAtMs = 0L, nextRunAtMs = next,
    )

    @Test fun nextJobPrefersSoonestActiveAndKeepsAPausedJobReachable() {
        val paused = job("paused", 1L, false)
        val unknown = job("unknown", null)
        val closest = job("next", 2L)
        assertNull(nextCommandJob(emptyList()))
        assertEquals(closest, nextCommandJob(listOf(paused, unknown, job("later", 30L), closest)))
        assertEquals(unknown, nextCommandJob(listOf(paused, unknown)))
        assertEquals(paused, nextCommandJob(listOf(paused)))
    }

    @Test fun countdownRoundsUpAndNeverShowsNegativeOrZeroMinutes() {
        assertEquals("等待排程", commandCountdown(null, 50L))
        assertEquals("即將執行", commandCountdown(10L, 50L))
        assertEquals("1 分鐘後", commandCountdown(51L, 50L))
        assertEquals("1 小時 0 分後", commandCountdown(3_600_000L, 0L))
        assertEquals("1 天 1 小時後", commandCountdown(90_000_000L, 0L))
    }
}
