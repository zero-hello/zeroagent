package me.rerere.zeroagent.data.ai

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import okhttp3.Interceptor
import okhttp3.Response
import okhttp3.ResponseBody
import okio.Buffer
import okio.ForwardingSource
import okio.buffer
import java.io.IOException
import java.util.concurrent.atomic.AtomicLong

internal data class ApiTrace(val id: Long, val endpoint: String, val status: String, val ms: Long, val tokens: String = "—")

/** Keep transport metadata only. Never store request bodies, headers, query strings or arbitrary URL paths. */
internal object ApiTraces {
    val rows = MutableStateFlow<List<ApiTrace>>(emptyList())
    val sequence = AtomicLong()
    @Volatile var enabled = false
    private val routes = listOf("chat/completions", "responses", "embeddings", "models", "messages", "images/generations", "audio/transcriptions", "generateContent", "streamGenerateContent")
    fun endpoint(url: okhttp3.HttpUrl): String? {
        val route = routes.firstOrNull { url.encodedPath.trimEnd('/').endsWith("/$it") || url.encodedPath.endsWith(":$it") } ?: return null
        val host = url.host.split('.').joinToString(".") { if (it.length > 24 || it.startsWith("sk-")) "***" else it }
        return "${url.scheme}://$host${if (url.port in listOf(80, 443)) "" else ":${url.port}"}/…/$route"
    }
    fun record(row: ApiTrace) = rows.update { if (enabled) (listOf(row) + it).take(32) else emptyList() }
    fun clear() { rows.value = emptyList() }
}

class AIRequestInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        if (!ApiTraces.enabled) return chain.proceed(request)
        val endpoint = ApiTraces.endpoint(request.url) ?: return chain.proceed(request)
        val id = ApiTraces.sequence.incrementAndGet()
        val start = System.nanoTime()
        fun record(status: String) = ApiTraces.record(ApiTrace(id, endpoint, status, (System.nanoTime() - start) / 1_000_000))
        val response = try { chain.proceed(request) } catch (e: IOException) {
            record(e.javaClass.simpleName)
            throw e
        }
        record(if (response.isSuccessful) response.code.toString() else "${response.code} ${when (response.code) {
            401, 403 -> "授權失敗"
            429 -> "請求額度受限"
            in 500..599 -> "服務端錯誤"
            else -> "請求失敗"
        }}")
        val body = response.body
        if (!response.isSuccessful || body.contentType()?.subtype !in setOf("event-stream", "json", "x-ndjson")) return response
        // Inspect a bounded window of bytes already read by the caller. No prefetch or second stream.
        val stream = object : ForwardingSource(body.source()) {
            private var tail = ""
            private var input: Long? = null
            private var output: Long? = null
            private var total: Long? = null
            override fun read(sink: Buffer, byteCount: Long): Long {
                val count = super.read(sink, byteCount)
                if (count <= 0 || !ApiTraces.enabled) return count
                val view = Buffer()
                val length = minOf(count, 8192L)
                sink.copyTo(view, sink.size - length, length)
                val window = tail + view.readUtf8()
                tail = window.takeLast(80)
                var changed = false
                for (match in usage.findAll(window)) {
                    val number = match.groupValues[2].toLongOrNull() ?: continue
                    when (match.groupValues[1]) {
                        "total_tokens", "totalTokenCount" -> total = number
                        "input_tokens", "prompt_tokens", "promptTokenCount" -> input = number
                        else -> output = number
                    }
                    changed = true
                }
                if (changed) ApiTraces.rows.update { entries -> entries.map {
                    if (it.id != id) it else it.copy(tokens = "${total ?: ((input ?: 0L) + (output ?: 0L))} (↑${input ?: "—"} ↓${output ?: "—"})")
                } }
                return count
            }
        }.buffer()
        return response.newBuilder().body(object : ResponseBody() {
            override fun contentType() = body.contentType()
            override fun contentLength() = body.contentLength()
            override fun source() = stream
        }).build()
    }
    private companion object {
        val usage = Regex(""""(total_tokens|input_tokens|output_tokens|prompt_tokens|completion_tokens|promptTokenCount|candidatesTokenCount|totalTokenCount)"\s*:\s*(\d+)(?=\s*[,}])""")
    }
}
