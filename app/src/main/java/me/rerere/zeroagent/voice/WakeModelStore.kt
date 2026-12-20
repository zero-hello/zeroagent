package me.rerere.zeroagent.voice

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream
import java.io.File
import java.io.InputStream
import java.net.URL
import java.security.MessageDigest
import javax.net.ssl.HttpsURLConnection

/** Only the signed-off GigaSpeech release (the fixed-shape mobile encoder fails the streaming reshape) is accepted, including for local imports. */
internal object WakeModelStore {
    private const val URL_ARCHIVE = "https://github.com/k2-fsa/sherpa-onnx/releases/download/kws-models/sherpa-onnx-kws-zipformer-gigaspeech-3.3M-2024-01-01.tar.bz2"
    private const val ARCHIVE_SHA = "f170013b4716e41b62b9bfd809687c207cef798ef9bc6534d524e17af9b6561a"
    private const val FOLDER = "hey-zero/gigaspeech-20240101"
    const val KEYWORDS = "▁HE Y ▁ Z ER O @HEY_ZERO"
    private val hashes = mapOf(
        "encoder-epoch-12-avg-2-chunk-16-left-64.int8.onnx" to "1e721676515bcd42a186979733981213c66c80db680e1cc582dfedf3be76e678",
        "decoder-epoch-12-avg-2-chunk-16-left-64.onnx" to "f61ebd3eed3773a44d088d53dfae92dbb6aec4839f4dcaee2d402414741663a3",
        "joiner-epoch-12-avg-2-chunk-16-left-64.int8.onnx" to "eae9da0c7e1e6c6a3f4cc42d167899c388f6c6701b94cb96320e4f55df79624c",
        "tokens.txt" to "fd2ded4050a55d2b1578870ba8697d02371980217806b7558bd0a5cc60f3ba53",
    )
    private val lock = Mutex()
    data class Status(val ready: Boolean = false, val busy: Boolean = false, val message: String = "尚未下載", val revision: Long = 0)
    private val state = MutableStateFlow(Status())
    val status = state.asStateFlow()
    fun directory(c: Context) = File(c.noBackupFilesDir, FOLDER)
    private fun File.digest(): String {
        val sha = MessageDigest.getInstance("SHA-256")
        inputStream().buffered().use { src ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val n = src.read(buffer)
                if (n < 0) break
                sha.update(buffer, 0, n)
            }
        }
        return sha.digest().joinToString("") { "%02x".format(it) }
    }
    private fun valid(dir: File) = hashes.all { (name, hash) ->
        val f = File(dir, name)
        f.isFile && f.digest() == hash
    } && File(dir, "keywords.txt").let { it.isFile && it.readText().trim() == KEYWORDS }

    suspend fun reload(c: Context, force: Boolean = false) = withContext(Dispatchers.IO) {
        lock.withLock {
            val old = state.value
            val ok = runCatching { valid(directory(c)) }.getOrDefault(false)
            state.value = Status(ok, false, if (ok) "模型已驗證" else "請下載或匯入官方 GigaSpeech 模型", old.revision + if (force) 1 else 0)
        }
    }
    suspend fun install(c: Context, uri: Uri?) = withContext(Dispatchers.IO) {
        lock.withLock {
            val previous = state.value
            state.value = previous.copy(busy = true, message = "正在取得並驗證模型…")
            val target = directory(c)
            val parent = requireNotNull(target.parentFile).apply { mkdirs() }
            val archive = File(parent, "model.part")
            val stage = File(parent, "staging")
            val backup = File(parent, "previous")
            try {
                stage.deleteRecursively()
                check(stage.mkdir())
                val conn = if (uri == null) (URL(URL_ARCHIVE).openConnection() as HttpsURLConnection).apply {
                    connectTimeout = 20000
                    readTimeout = 45000
                    instanceFollowRedirects = true
                } else null
                try {
                    val source = conn?.inputStream ?: requireNotNull(c.contentResolver.openInputStream(requireNotNull(uri)))
                    source.use { input -> archive.outputStream().use { sink ->
                        val bytes = ByteArray(65536)
                        var size = 0L
                        while (true) {
                            ensureActive()
                            val n = input.read(bytes)
                            if (n < 0) break
                            size += n
                            require(size <= 17626723L)
                            sink.write(bytes, 0, n)
                        }
                    } }
                } finally { conn?.disconnect() }
                check(archive.digest() == ARCHIVE_SHA)
                TarArchiveInputStream(BZip2CompressorInputStream(archive.inputStream().buffered())).use { tar ->
                    while (true) {
                        ensureActive()
                        val entry = tar.nextEntry ?: break
                        val name = entry.name.substringAfterLast('/')
                        if (name !in hashes || !entry.isFile || entry.isLink || entry.isSymbolicLink) continue
                        File(stage, name).outputStream().use { tar.copyTo(it) }
                    }
                }
                File(stage, "keywords.txt").writeText(KEYWORDS + "\n")
                check(valid(stage))
                backup.deleteRecursively()
                if (target.exists()) check(target.renameTo(backup))
                if (!stage.renameTo(target)) {
                    backup.renameTo(target)
                    error("Model swap failed")
                }
                backup.deleteRecursively()
                state.value = Status(true, false, "模型已驗證", previous.revision + 1)
            } catch (e: CancellationException) {
                state.value = previous
                throw e
            } catch (_: Exception) {
                state.value = previous.copy(message = "安裝失敗，請檢查網路或選擇官方 GigaSpeech .tar.bz2（通用版）")
            } finally {
                archive.delete()
                stage.deleteRecursively()
            }
        }
    }
}
