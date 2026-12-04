package me.rerere.ai.provider.providers.google

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import me.rerere.ai.core.MessageRole
import me.rerere.ai.provider.Model
import me.rerere.ai.provider.TextGenerationParams
import me.rerere.ai.provider.TextGenerationResult
import me.rerere.ai.provider.stream.SseEvent
import me.rerere.ai.ui.GoogleThoughtMetadata
import me.rerere.ai.ui.HOST_GENERATED_TOOL
import me.rerere.ai.ui.StreamChunk
import me.rerere.ai.ui.StreamChunkHandler
import me.rerere.ai.ui.UIMessage
import me.rerere.ai.ui.UIMessagePart
import me.rerere.ai.ui.handleTextGenerationResult
import me.rerere.ai.util.json
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GoogleStreamDecoderTest {

    private fun partsEvent(vararg parts: JsonObject): SseEvent {
        val payload = buildJsonObject {
            put("candidates", buildJsonArray {
                add(buildJsonObject {
                    put("content", buildJsonObject {
                        put("parts", buildJsonArray { parts.forEach { add(it) } })
                    })
                })
            })
        }
        return SseEvent(data = json.encodeToString(payload))
    }

    private fun accept(vararg parts: JsonObject): List<StreamChunk> {
        val decoder = GoogleStreamDecoder(responseId = "resp-1", model = "gemini-2.5-pro")
        return decoder.accept(partsEvent(*parts)).chunks
    }

    @Test
    fun `thought part with signature carries thoughtSignature on reasoning metadata`() {
        val chunks = accept(
            buildJsonObject {
                put("text", "pondering")
                put("thought", true)
                put("thoughtSignature", "sig-abc")
            }
        )

        val start = chunks.filterIsInstance<StreamChunk.ReasoningStart>().single()
        val delta = chunks.filterIsInstance<StreamChunk.ReasoningDelta>().single()
        assertEquals("sig-abc", start.metadata?.let(::decodeSignature))
        assertEquals("sig-abc", delta.metadata?.let(::decodeSignature))
        assertEquals("pondering", delta.text)
    }

    @Test
    fun `unsigned thought keeps the response id without a signature`() {
        val chunks = accept(
            buildJsonObject {
                put("text", "pondering")
                put("thought", true)
            }
        )

        val delta = chunks.filterIsInstance<StreamChunk.ReasoningDelta>().single()
        assertNull(delta.metadata?.let(::decodeSignature))
        assertEquals("resp-1", delta.metadata?.get("googleResponseId")?.jsonPrimitive?.content)
    }

    @Test
    fun `signature-only thought part with empty text still emits reasoning chunks`() {
        val chunks = accept(
            buildJsonObject {
                put("text", "")
                put("thought", true)
                put("thoughtSignature", "sig-empty-text")
            }
        )

        val start = chunks.filterIsInstance<StreamChunk.ReasoningStart>().single()
        val delta = chunks.filterIsInstance<StreamChunk.ReasoningDelta>().single()
        assertEquals("sig-empty-text", start.metadata?.let(::decodeSignature))
        assertEquals("sig-empty-text", delta.metadata?.let(::decodeSignature))
        assertEquals("", delta.text)
    }

    private fun decodeSignature(metadata: JsonObject) =
        json.decodeFromJsonElement<GoogleThoughtMetadata>(metadata).thoughtSignature

    @Test
    fun `signed thought and unsigned function call are replayed in their original positions`() {
        val decoder = GoogleStreamDecoder(responseId = "resp-e2e", model = "gemini-2.5-pro")
        val thoughtChunks = decoder.accept(
            partsEvent(
                buildJsonObject {
                    put("text", "thinking")
                    put("thought", true)
                    put("thoughtSignature", "sig-e2e")
                }
            )
        ).chunks
        val toolChunks = decoder.accept(
            partsEvent(
                buildJsonObject {
                    put("functionCall", buildJsonObject {
                        put("name", "search")
                        put("args", buildJsonObject { put("q", "x") })
                    })
                }
            )
        ).chunks

        var messages = listOf(UIMessage.user("find x"), UIMessage(role = MessageRole.ASSISTANT, parts = emptyList()))
        val handler = StreamChunkHandler()
        (thoughtChunks + toolChunks).forEach { chunk -> messages = handler.handle(messages, chunk) }

        // Serialization only treats a Tool part as a functionCall once it has been executed
        // (UIMessagePart.Tool.isExecuted == output.isNotEmpty()); mirror what the app does after
        // running the tool, so this test exercises the same grouping the real continuation
        // request goes through.
        val assistant = messages.last()
        messages = messages.dropLast(1) + assistant.copy(parts = assistant.parts.map { part ->
            if (part is UIMessagePart.Tool) part.copy(output = listOf(UIMessagePart.Text("result"))) else part
        })

        val provider = GoogleProvider(OkHttpClient())
        val model = Model(modelId = "gemini-2.5-pro", displayName = "Gemini 2.5 Pro")
        val requestBody = provider.buildCompletionRequestBody(messages, TextGenerationParams(model = model))

        val parts = requestBody["contents"]!!.jsonArray
            .flatMap { it.jsonObject["parts"]!!.jsonArray }.map { it.jsonObject }
        val thought = parts.single { it.containsKey("thought") }
        assertEquals("sig-e2e", thought["thoughtSignature"]?.jsonPrimitive?.contentOrNull)
        assertNull(parts.single { it.containsKey("functionCall") }["thoughtSignature"])
    }

    @Test
    fun `signed parts and parallel tool responses survive a serialized history round trip`() {
        val firstRound = GoogleStreamDecoder("first", "gemini-3-pro")
        val secondRound = GoogleStreamDecoder("second", "gemini-3-pro")
        fun tool(id: String, signature: String? = null) = buildJsonObject {
            put("functionCall", buildJsonObject {
                put("id", id)
                put("name", "lookup")
                put("args", buildJsonObject { put("key", id) })
            })
            signature?.let { put("thoughtSignature", it) }
        }
        val handler = StreamChunkHandler()
        var messages = listOf(UIMessage.user("find x"))
        val chunks = firstRound.accept(partsEvent(tool("a", "sig-a"))).chunks +
            firstRound.accept(partsEvent(buildJsonObject { put("text", "checking") }, tool("b"))).chunks +
            firstRound.accept(partsEvent(buildJsonObject {
                put("text", "")
                put("thoughtSignature", "sig-empty")
            })).chunks + firstRound.onClosed() +
            secondRound.accept(partsEvent(tool("c", "sig-c"))).chunks + secondRound.onClosed()
        chunks.forEach { messages = handler.handle(messages, it) }
        val complete = messages.last().let { assistant -> assistant.copy(parts = assistant.parts.map {
            if (it is UIMessagePart.Tool) it.copy(output = listOf(UIMessagePart.Text("result"))) else it
        }) }
        val restored = json.decodeFromString<UIMessage>(json.encodeToString(complete))
        val provider = GoogleProvider(OkHttpClient())
        val model = Model(modelId = "gemini-3-pro", displayName = "Gemini 3 Pro")
        val body = provider.buildCompletionRequestBody(listOf(messages.first(), restored), TextGenerationParams(model = model))
        val contents = body.getValue("contents").jsonArray.map { it.jsonObject }
        assertEquals(listOf("user", "model", "user", "model", "user"), contents.map { it.getValue("role").jsonPrimitive.content })
        val parallel = contents[1].getValue("parts").jsonArray.map { it.jsonObject }
        assertEquals("sig-a", parallel[0]["thoughtSignature"]?.jsonPrimitive?.content)
        assertEquals("checking", parallel[1]["text"]?.jsonPrimitive?.content)
        assertNull(parallel[2]["thoughtSignature"])
        assertEquals("", parallel[3]["text"]?.jsonPrimitive?.content)
        assertEquals("sig-empty", parallel[3]["thoughtSignature"]?.jsonPrimitive?.content)
        val responses = contents[2].getValue("parts").jsonArray.map { it.jsonObject.getValue("functionResponse").jsonObject }
        assertEquals(listOf("a", "b"), responses.map { it.getValue("id").jsonPrimitive.content })
        assertEquals("sig-c", contents[3].getValue("parts").jsonArray.single().jsonObject["thoughtSignature"]?.jsonPrimitive?.content)
    }

    @Test
    fun `provider failures keep status for both valid and malformed HTTP error bodies`() {
        val invalidSignature = googleHttpFailure(400, """{"error":{"message":"Missing a thought_signature"}}""")
        assertEquals(400, invalidSignature.statusCode)
        assertEquals("INVALID_THOUGHT_SIGNATURE", invalidSignature.errorCode)
        assertEquals(400, googleHttpFailure(400, "not JSON").statusCode)
        assertEquals(503, googleHttpFailure(503, null).statusCode)
    }

    @Test
    fun `non streaming tool response keeps an empty signed part and parallel calls`() {
        val provider = GoogleProvider(OkHttpClient())
        val response = json.parseToJsonElement(
            """{"content":{"role":"model","parts":[{"functionCall":{"id":"first","name":"lookup","args":{}},"thoughtSignature":"signature-a"},{"text":"selection"},{"functionCall":{"id":"second","name":"lookup","args":{}}},{"text":"","thoughtSignature":"signature-tail"}]}}"""
        ).jsonObject
        val parser = GoogleProvider::class.java.getDeclaredMethod("parseMessage", JsonObject::class.java)
            .apply { isAccessible = true }
        val parsed = parser.invoke(provider, response) as UIMessage
        val completed = parsed.copy(parts = parsed.parts.map { part ->
            if (part is UIMessagePart.Tool) part.copy(output = listOf(UIMessagePart.Text("result"))) else part
        })
        val user = UIMessage.user("Look up two records")
        val emptyAssistant = UIMessage(role = MessageRole.ASSISTANT, parts = emptyList())
        val history = listOf(user, emptyAssistant).handleTextGenerationResult(
            TextGenerationResult(id = "fixture", model = "gemini-3-pro", message = completed, finishReason = "STOP", usage = null)
        )
        val params = TextGenerationParams(Model(modelId = "gemini-3-pro", displayName = "Gemini 3 Pro"))
        val contents = provider.buildCompletionRequestBody(history, params).getValue("contents").jsonArray
        assertEquals(3, contents.size)
        val modelParts = contents[1].jsonObject.getValue("parts").jsonArray.map { it.jsonObject }
        assertEquals("signature-a", modelParts[0]["thoughtSignature"]?.jsonPrimitive?.content)
        assertEquals("selection", modelParts[1]["text"]?.jsonPrimitive?.content)
        assertNull(modelParts[2]["thoughtSignature"])
        assertEquals("", modelParts[3]["text"]?.jsonPrimitive?.content)
        assertEquals("signature-tail", modelParts[3]["thoughtSignature"]?.jsonPrimitive?.content)
        assertEquals(2, contents[2].jsonObject.getValue("parts").jsonArray.size)
    }

    @Test
    fun `host preflight is model context without a model function call`() {
        val messages = listOf(UIMessage.user("Look up a public page"), UIMessage(
            role = MessageRole.ASSISTANT,
            parts = listOf(UIMessagePart.Tool(
                toolCallId = "host-lookup",
                toolName = "search_web",
                input = "{}",
                output = listOf(UIMessagePart.Text("Search result text")),
                metadata = buildJsonObject { put(HOST_GENERATED_TOOL, true) },
            )),
        ))
        val provider = GoogleProvider(OkHttpClient())
        val params = TextGenerationParams(Model(modelId = "gemini-3-pro", displayName = "Gemini 3 Pro"))
        val contents = provider.buildCompletionRequestBody(messages, params).getValue("contents").jsonArray
        assertEquals(2, contents.size)
        val host = contents[1].jsonObject
        assertEquals("user", host.getValue("role").jsonPrimitive.content)
        val part = host.getValue("parts").jsonArray.single().jsonObject
        assertEquals(setOf("text"), part.keys)
        org.junit.Assert.assertTrue(part.getValue("text").jsonPrimitive.content.contains("Search result text"))
    }
}
