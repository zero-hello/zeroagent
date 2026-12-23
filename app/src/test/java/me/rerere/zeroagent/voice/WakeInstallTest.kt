package me.rerere.zeroagent.voice

import java.io.File
import java.io.IOException
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class WakeInstallTest {
    @get:Rule val temp = TemporaryFolder()

    @Test fun brokenTransferCancellationAndDoubleTapDoNotReplaceInstalledFiles() = runBlocking {
        val target = temp.newFolder("model")
        val old = File(target, "working").apply { writeText("previous") }
        val started = CompletableDeferred<Unit>()
        var requests = 0
        val active = launch {
            WakeModelStore.installFrom(target, false, { error("incomplete") }) {
                requests++
                started.complete(Unit)
                awaitCancellation()
            }
        }
        started.await()
        assertEquals(WakeModelStore.Phase.Downloading, WakeModelStore.status.value.phase)
        WakeModelStore.installFrom(target, false, { error("duplicate") }) { requests++ }
        assertEquals(1, requests)
        active.cancelAndJoin()
        assertFalse(WakeModelStore.status.value.busy)
        WakeModelStore.installFrom(target, false, { error("offline") }) { throw IOException("offline") }
        assertEquals(WakeModelStore.Phase.Failed, WakeModelStore.status.value.phase)
        WakeModelStore.installFrom(target, true, { error("broken") }) { it(byteArrayOf(1).inputStream()) }
        assertEquals("previous", old.readText())
        assertFalse(File(temp.root, "model.part").exists())
        assertFalse(File(temp.root, "staging").exists())
    }

    @Test fun verifiedArchiveCleanInstallRepairAndReplacement() = runBlocking {
        val fixture = System.getProperty("zeroagent.test.kwsArchive")
        org.junit.Assume.assumeTrue(fixture != null)
        val archive = File(requireNotNull(fixture))
        val target = File(temp.root, "model")
        var probes = 0
        suspend fun install() = WakeModelStore.installFrom(target, false, { dir ->
            assertEquals(WakeModelStore.KEYWORDS, File(dir, "keywords.txt").readText().trim())
            assertEquals(3, dir.listFiles()!!.count { it.extension == "onnx" })
            probes++
        }) { consume -> archive.inputStream().use { consume(it) } }
        install()
        assertTrue(WakeModelStore.status.value.ready)
        val tokens = File(target, "tokens.txt")
        val size = tokens.length()
        assertTrue(size > 1)
        tokens.writeText("!")
        install()
        assertEquals(size, tokens.length())
        install()
        assertEquals(3, probes)
        WakeModelStore.installFrom(target, false, { error("native init failed") }) { consume -> archive.inputStream().use { consume(it) } }
        assertEquals(WakeModelStore.Phase.Failed, WakeModelStore.status.value.phase)
        assertEquals(size, tokens.length())
        assertTrue(WakeModelStore.status.value.ready)
    }
}
