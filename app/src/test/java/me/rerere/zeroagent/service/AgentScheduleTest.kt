package me.rerere.zeroagent.service

import java.time.Instant
import kotlin.uuid.Uuid
import me.rerere.zeroagent.data.ai.tools.local.createAgentScheduledJob
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class AgentScheduleTest {
    private val agentId = Uuid.random()
    private val now = Instant.parse("2026-12-05T00:00:00Z").toEpochMilli()

    @Test fun `daily and weekly schedules preserve owner and local time`() {
        val daily = createAgentScheduledJob(agentId, "Today", "daily", "08:30", "Review mail", now)
        val weekly = createAgentScheduledJob(agentId, "Week", "weekly", "MON 18:30", "Review calendar", now)
        assertEquals(agentId.toString(), daily.assistantId)
        assertEquals("30 8 * * *", daily.cronExpression)
        assertEquals("30 18 * * MON", weekly.cronExpression)
        assertNull(daily.atUnixMs)
    }

    @Test fun `fixed intervals are anchored to the previous execution`() {
        val job = createAgentScheduledJob(agentId, "Every few hours", "interval", "5h", "Review mail", now)
        val intervalMs = 5 * 60 * 60 * 1000L
        assertEquals(now + intervalMs, CronJobScheduler.nextRunMs(job, now))
        val firstRun = now + intervalMs + 4500L
        assertEquals(firstRun + intervalMs, CronJobScheduler.nextRunMs(job.copy(lastRunAtMs = firstRun), firstRun))
        assertNull(CronJobScheduler.nextRunMs(job.copy(enabled = false), now))
    }

    @Test fun `one-time tasks require a future instant`() {
        val time = "2026-12-05T02:00:00Z"
        val job = createAgentScheduledJob(agentId, "One time", "once", time, "Review mail", now)
        assertEquals(Instant.parse(time).toEpochMilli(), CronJobScheduler.nextRunMs(job, now))
        assertThrows(IllegalArgumentException::class.java) {
            createAgentScheduledJob(agentId, "Past", "once", "2026-12-04T00:00:00Z", "Review mail", now)
        }
        assertThrows(IllegalArgumentException::class.java) {
            createAgentScheduledJob(agentId, "Invalid", "daily", "24:00", "Review mail", now)
        }
    }
}
