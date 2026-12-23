package me.rerere.zeroagent.voice

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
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
    enum class Phase { Missing, Checking, Downloading, Importing, Installing, Installed, Loading, Loaded, Failed }
    data class Status(
        val ready: Boolean = false, val phase: Phase = Phase.Missing,
        val message: String = "尚未下載", val revision: Long = 0, val bytes: Long = 0,
    ) {
        val busy get() = when (phase) {
            Phase.Checking, Phase.Downloading, Phase.Importing, Phase.Installing, Phase.Loading -> true
            else -> false
        }
        val progress get() = (bytes.toFloat() / ARCHIVE_SIZE).coerceIn(0f, 1f)
    }
    private const val ARCHIVE_SIZE = 17626723L
    @Volatile private var transfer: Job? = null

    @Synchronized fun request(scope: CoroutineScope, context: Context, uri: Uri?) {
        if (transfer?.isCompleted == false || state.value.busy) return
        val app = context.applicationContext
        val job = scope.launch(Dispatchers.IO, start = CoroutineStart.LAZY) { install(app, uri) }
        transfer = job
        job.start()
    }

    @Synchronized fun cancel() { transfer?.cancel() }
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

    private fun recover(target: File) {
        val previous = File(target.parentFile, "previous")
        if (!target.exists() && previous.isDirectory && valid(previous)) check(previous.renameTo(target))
    }

    suspend fun reload(c: Context, force: Boolean = false) = withContext(Dispatchers.IO) {
        if (!force && transfer?.isCompleted == false) return@withContext
        if (!lock.tryLock()) return@withContext
        val old = state.value
        try {
            val target = directory(c)
            if (force) state.value = old.copy(phase = Phase.Checking, message = "正在檢查本機模型…")
            recover(target)
            val ok = valid(target)
            if (!force && old.ready == ok && old.phase in setOf(Phase.Loaded, Phase.Failed)) return@withContext
            if (!ok) {
                state.value = Status(message = "未安裝或檔案不完整，請下載或匯入官方 GigaSpeech 模型", revision = old.revision)
            } else if (!force) {
                state.value = Status(true, Phase.Installed, "已安裝 · 檔案驗證通過", old.revision)
            } else {
                state.value = old.copy(phase = Phase.Loading, message = "正在載入本機 KWS…")
                verifyWakeStream(target)
                state.value = Status(true, Phase.Loaded, "已安裝 · KWS 載入成功", old.revision + 1)
            }
        } catch (cancel: CancellationException) {
            state.value = old
            throw cancel
        } catch (_: LinkageError) {
            state.value = old.copy(phase = Phase.Failed, message = "無法載入 KWS 原生程式庫")
        } catch (_: Exception) {
            state.value = old.copy(phase = Phase.Failed, message = "本機檢查或 KWS 載入失敗，請重試")
        } finally { lock.unlock() }
    }

    private suspend fun install(c: Context, uri: Uri?) {
        val target = directory(c)
        installFrom(target, uri != null, ::verifyWakeStream, waitForLocalCheck = true) { consume ->
            if (uri != null) requireNotNull(c.contentResolver.openInputStream(uri)).use { consume(it) }
            else {
                val conn = URL(URL_ARCHIVE).openConnection() as HttpsURLConnection
                try {
                    conn.connectTimeout = 20000
                    conn.readTimeout = 45000
                    conn.instanceFollowRedirects = true
                    conn.useCaches = false
                    check(conn.responseCode == 200)
                    conn.inputStream.use { consume(it) }
                } finally { conn.disconnect() }
            }
        }
    }

    internal suspend fun installFrom(
        target: File, importing: Boolean, probe: (File) -> Unit, waitForLocalCheck: Boolean = false,
        readSource: suspend (suspend (InputStream) -> Unit) -> Unit,
    ) {
        // The app-scoped job is already single-flight. Wait for an in-progress page-entry check.
        if (waitForLocalCheck) lock.lock() else if (!lock.tryLock()) return
        try {
            val previous = state.value
            val phase = if (importing) Phase.Importing else Phase.Downloading
            val label = if (importing) "正在匯入" else "正在下載"
            state.value = previous.copy(phase = phase, message = label, bytes = 0)
            val parent = requireNotNull(target.parentFile).apply { mkdirs() }
            val archive = File(parent, "model.part")
            val stage = File(parent, "staging")
            val backup = File(parent, "previous")
            try {
                stage.deleteRecursively()
                check(stage.mkdir())
                recover(target)
                readSource { input ->
                    archive.outputStream().use { sink ->
                        val bytes = ByteArray(65536)
                        var size = 0L
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val n = input.read(bytes)
                            if (n < 0) break
                            size += n
                            require(size <= ARCHIVE_SIZE)
                            sink.write(bytes, 0, n)
                            val percent = (100 * size / ARCHIVE_SIZE).toInt()
                            if (percent != (100 * state.value.bytes / ARCHIVE_SIZE).toInt()) {
                                state.value = state.value.copy(message = "$label $percent%", bytes = size)
                            }
                        }
                    }
                }
                state.value = state.value.copy(phase = Phase.Installing, message = "正在驗證並安裝模型…")
                check(archive.length() == ARCHIVE_SIZE && archive.digest() == ARCHIVE_SHA)
                TarArchiveInputStream(BZip2CompressorInputStream(archive.inputStream().buffered())).use { tar ->
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val entry = tar.nextEntry ?: break
                        val name = entry.name.substringAfterLast('/')
                        if (name !in hashes || !entry.isFile || entry.isLink || entry.isSymbolicLink) continue
                        File(stage, name).outputStream().use { tar.copyTo(it) }
                    }
                }
                File(stage, "keywords.txt").writeText(KEYWORDS + "\n")
                check(valid(stage))
                state.value = state.value.copy(phase = Phase.Loading, message = "正在測試 KWS 載入…")
                probe(stage)
                currentCoroutineContext().ensureActive()
                backup.deleteRecursively()
                if (target.exists()) check(target.renameTo(backup))
                if (!stage.renameTo(target)) {
                    backup.renameTo(target)
                    error("Model swap failed")
                }
                backup.deleteRecursively()
                state.value = Status(true, Phase.Loaded, "已安裝 · KWS 載入成功", previous.revision + 1)
            } catch (e: CancellationException) {
                state.value = previous.copy(message = if (previous.ready) "已取消 · 保留原模型" else "已取消下載")
                throw e
            } catch (_: LinkageError) {
                state.value = previous.copy(phase = Phase.Failed, message = "KWS 載入失敗，請檢查裝置支援")
            } catch (_: Exception) {
                state.value = previous.copy(phase = Phase.Failed, message = "下載或安裝失敗，請檢查網路或選擇官方 GigaSpeech .tar.bz2（通用版）")
            } finally {
                archive.delete()
                stage.deleteRecursively()
            }
        } finally { lock.unlock() }
    }
}
