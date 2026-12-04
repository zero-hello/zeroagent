package me.rerere.zeroagent.data.ai

import android.os.SystemClock
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext

/** One flow's cancellation latch; inherited by tool timeouts and child coroutines. */
internal class AgentRunControl(
    private val onPause: () -> Unit = {},
    private val onManualControlChanged: suspend (Boolean) -> Unit = {},
) :
    AbstractCoroutineContextElement(Key) {
    companion object Key : CoroutineContext.Key<AgentRunControl>

    private val paused = AtomicBoolean(false)
    @Volatile private var job: Job? = null

    private val manualWaitMs = AtomicLong(0)

    fun elapsedMs(sinceMs: Long): Long =
        (SystemClock.elapsedRealtime() - sinceMs - manualWaitMs.get()).coerceAtLeast(0L)

    suspend fun waitForBrowserControl(wait: suspend () -> Unit) {
        val startMs = SystemClock.elapsedRealtime()
        try {
            onManualControlChanged(true)
            wait()
            onManualControlChanged(false)
        } finally {
            manualWaitMs.addAndGet(SystemClock.elapsedRealtime() - startMs)
        }
    }

    fun bind(job: Job) {
        this.job = job
        if (paused.get()) job.cancel(CancellationException("Agent paused by user"))
    }

    fun pause() {
        if (!paused.compareAndSet(false, true)) return
        // Pause the owning chat queue before cancellation can trigger its completion hook.
        try {
            onPause()
        } finally {
            job?.cancel(CancellationException("Agent paused by user"))
        }
    }

    fun ensureRunning() {
        if (paused.get()) throw CancellationException("Agent paused by user")
    }
}

/** Check directly before a side effect as well as at dispatch boundaries. */
internal suspend fun ensureAgentExecutionActive() {
    val context = currentCoroutineContext()
    context.ensureActive()
    context[AgentRunControl]?.ensureRunning()
}
