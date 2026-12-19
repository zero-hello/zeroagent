package me.rerere.zeroagent.service

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.withLock
import me.rerere.zeroagent.data.model.Conversation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.uuid.Uuid

class ConversationSessionTest {
    @Test
    fun `replaced job finishing late cannot clear successor`() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val completions = mutableListOf<Throwable?>()
        val id = Uuid.random()
        val session = ConversationSession(
            id,
            Conversation.ofId(id),
            scope,
            {},
            { _, cause -> completions.add(cause) })
        try {
            val releaseOld = CompletableDeferred<Unit>()
            val releaseNew = CompletableDeferred<Unit>()
            val old = scope.launch(start = CoroutineStart.LAZY) {
                try {
                    awaitCancellation()
                } finally {
                    withContext(NonCancellable) { releaseOld.await() }
                }
            }
            session.setJob(old)
            val successor = scope.launch(start = CoroutineStart.LAZY) { releaseNew.await() }
            session.setJob(successor)

            releaseOld.complete(Unit)
            old.join()
            assertSame(successor, session.getJob())
            assertTrue(completions.isEmpty())

            releaseNew.complete(Unit)
            successor.join()
            assertNull(session.getJob())
            assertEquals(listOf<Throwable?>(null), completions)
        } finally {
            session.cleanup()
            scope.cancel()
        }
    }

    @Test
    fun admissionIsVisibleUntilTheModelJobTakesOver() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val id = Uuid.random()
        val session = ConversationSession(id, Conversation.ofId(id), scope, {})
        try {
            val start = CompletableDeferred<Unit>()
            val model = scope.launch(start = CoroutineStart.LAZY) { awaitCancellation() }
            val admission = scope.launch {
                session.beginSend(kotlinx.coroutines.currentCoroutineContext()[kotlinx.coroutines.Job]!!)
                start.await()
                session.setJob(model)
            }
            assertSame(admission, session.generationJob.value)
            start.complete(Unit)
            admission.join()
            assertSame(model, session.generationJob.value)
            session.cancelJobs().forEach { it.join() }
            assertNull(session.generationJob.value)
        } finally {
            session.cleanup()
            scope.cancel()
        }
    }

    @Test
    fun removingTheTaskCancelsEverySenderAndPreventsLateModelStartup() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val id = Uuid.random()
        val session = ConversationSession(id, Conversation.ofId(id), scope, {})
        try {
            val senders = List(2) { scope.launch { awaitCancellation() }.also(session::beginSend) }
            session.cancelAttendedWork().forEach { it.join() }
            assertTrue(senders.all { it.isCancelled })
            var started = false
            val late = scope.launch(start = CoroutineStart.LAZY) { started = true }
            session.startAdmittedJob(senders.first(), late)
            assertTrue(late.isCancelled)
            assertFalse(started)
            assertNull(session.generationJob.value)
        } finally {
            session.cleanup()
            scope.cancel()
        }
    }

    @Test
    fun `instant completion does not leave a stale generation job`() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val id = Uuid.random()
        val session = ConversationSession(id, Conversation.ofId(id), scope, {})
        try {
            session.setJob(scope.launch(start = CoroutineStart.LAZY) {})
            assertNull(session.getJob())
            assertFalse(session.isGenerating)
        } finally {
            session.cleanup()
            scope.cancel()
        }
    }

    @Test
    fun `direct send joins prior stream cleanup and preserves each user turn`() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val id = Uuid.random()
        val session = ConversationSession(id, Conversation.ofId(id), scope, {})
        val writes = mutableListOf<String>()
        try {
            suspend fun submit(text: String) = session.interactiveSend.withLock {
                session.cancelJobs().forEach { it.join() }
                writes += text
                session.setJob(scope.launch(start = CoroutineStart.LAZY) {
                    try { awaitCancellation() } finally { writes += "partial:$text" }
                })
            }
            submit("first")
            submit("second")
            submit("third")
            assertEquals(listOf("first", "partial:first", "second", "partial:second", "third"), writes)
            assertTrue(session.isGenerating)
            session.cancelJobs().forEach { it.join() }
            assertFalse(session.isInUse)
        } finally {
            session.cleanup()
            scope.cancel()
        }
    }
}
