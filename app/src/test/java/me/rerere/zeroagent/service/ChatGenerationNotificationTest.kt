package me.rerere.zeroagent.service

import kotlinx.coroutines.Job
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import kotlin.uuid.Uuid

class ChatGenerationNotificationTest {
    @Test
    fun onlyOneRunningGenerationCanBeStoppedFromTheNotification() {
        val one = Uuid.random()
        val two = Uuid.random()
        val running = Job()
        val completed = Job().apply { complete() }
        val cancelled = Job().apply { cancel() }
        assertNull(singleActiveNotificationGeneration(emptyMap()))
        assertNull(singleActiveNotificationGeneration(mapOf(one to completed, two to cancelled)))
        assertEquals(one to running, singleActiveNotificationGeneration(mapOf(one to running, two to completed)))
        assertNull(singleActiveNotificationGeneration(mapOf(one to running, two to Job())))
    }
}
