package me.rerere.zeroagent.service

import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import me.rerere.zeroagent.data.model.Conversation
import java.util.concurrent.atomic.AtomicInteger
import kotlin.uuid.Uuid

private const val TAG = "ConversationSession"
private const val IDLE_TIMEOUT_MS = 5_000L

class ConversationSession(
    val id: Uuid,
    initial: Conversation,
    private val scope: CoroutineScope,
    private val onIdle: (Uuid) -> Unit,
    private val onGenerationFinished: (Uuid, Throwable?) -> Unit = { _, _ -> },
) {
    // 会话状态
    val state = MutableStateFlow(initial)
    internal val reply = MutableStateFlow<AgentReply?>(null)
    internal val consent = me.rerere.zeroagent.data.ai.tools.SpokenConsent(id)
    internal val interactiveSend = Mutex()

    // 原子引用计数
    private val refCount = AtomicInteger(0)

    // 处理状态（如 OCR 识别中）
    val processingStatus = MutableStateFlow<String?>(null)

    // 生成任务（内聚在 session 中）
    private val _generationJob = MutableStateFlow<Job?>(null)
    private val activeJobs = mutableSetOf<Job>()
    // Observers (especially external automation) subscribe immediately after send(). Keep
    // the session busy throughout database admission, even before a model job exists.
    private val admissions = linkedSetOf<Job>()
    private val visibleWork = MutableStateFlow<Job?>(null)
    val generationJob: StateFlow<Job?> = visibleWork.asStateFlow()
    val isGenerating: Boolean get() = visibleWork.value?.isActive == true

    @Synchronized
    internal fun beginSend(job: Job) {
        admissions += job
        visibleWork.value = job
        job.invokeOnCompletion {
            synchronized(this) {
                admissions.remove(job)
                if (visibleWork.value === job) {
                    visibleWork.value = admissions.lastOrNull() ?: _generationJob.value
                }
            }
        }
    }
    val isInUse: Boolean
        get() = refCount.get() > 0 || visibleWork.value != null

    // 空闲检查任务
    private var idleCheckJob: Job? = null

    fun acquire(): Int = refCount.incrementAndGet().also {
        cancelIdleCheck()
        Log.d(TAG, "acquire $id (refs=$it)")
    }

    fun release(): Int = refCount.decrementAndGet().also {
        Log.d(TAG, "release $id (refs=$it)")
        if (it <= 0) scheduleIdleCheck()
    }

    // 作用域 API - 短请求（REST）
    inline fun <T> withRef(block: () -> T): T {
        acquire()
        try {
            return block()
        } finally {
            release()
        }
    }

    // 作用域 API - 长连接（SSE、挂起函数）
    suspend inline fun <T> withRefSuspend(block: () -> T): T {
        acquire()
        try {
            return block()
        } finally {
            release()
        }
    }

    @Synchronized
    fun setJob(job: Job?, cancelPrevious: Boolean = true) {
        val previous = _generationJob.value
        _generationJob.value = job
        reply.value = null
        if (admissions.isEmpty()) visibleWork.value = job
        if (cancelPrevious) previous?.cancel()
        if (job != null) activeJobs.add(job)
        job?.invokeOnCompletion { cause ->
            synchronized(this) {
                activeJobs.remove(job)
                // A cancelled continuation may never enter its coroutine body.
                if (!cancelPrevious && cause is CancellationException) previous?.cancel()
                // A replaced job must not clear or advance its successor.
                if (_generationJob.compareAndSet(job, null)) {
                        reply.value = null
                    if (admissions.isEmpty()) visibleWork.value = null
                    onGenerationFinished(id, cause)
                    if (refCount.get() <= 0) scheduleIdleCheck()
                }
            }
        }
        job?.start()
    }

    // Task removal can race a database write. Register and start only if the sender
    // still owns a live admission while holding the same monitor as cancellation.
    @Synchronized
    internal fun startAdmittedJob(sender: Job, generation: Job) {
        if (sender in admissions && sender.isActive) setJob(generation) else generation.cancel()
    }

    @Synchronized
    internal fun cancelAttendedWork(): List<Job> {
        consent.clear()
        val senders = admissions.toList()
        senders.asReversed().forEach { it.cancel() }
        return senders + cancelJobs()
    }

    fun getJob(): Job? = _generationJob.value

    @Synchronized
    fun cancelJobs(): List<Job> = activeJobs.toList().also { jobs ->
        // Cancel continuations before the generation they depend on.
        jobs.asReversed().forEach { it.cancel() }
    }

    private fun scheduleIdleCheck() {
        idleCheckJob?.cancel()
        idleCheckJob = scope.launch {
            delay(IDLE_TIMEOUT_MS)
            if (refCount.get() <= 0 && !isGenerating) {
                onIdle(id)
            }
        }
    }

    private fun cancelIdleCheck() {
        idleCheckJob?.cancel()
        idleCheckJob = null
    }

    @Synchronized
    fun cleanup() {
        _generationJob.value = null
        visibleWork.value = null
        cancelAttendedWork()
        admissions.clear()
        idleCheckJob?.cancel()
        idleCheckJob = null
    }
}
