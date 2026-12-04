package me.rerere.zeroagent.data.ai.transformers

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.put
import me.rerere.ai.ui.UIMessage
import me.rerere.ai.ui.UIMessagePart
import me.rerere.zeroagent.data.ai.ContextCompactionPlanner
import java.security.MessageDigest

internal object AgentObservationBudget : InputMessageTransformer {
    override suspend fun transform(ctx: TransformerContext, messages: List<UIMessage>): List<UIMessage> =
        compactBrowserObservations(messages, ctx.model.contextLength)
}

/** Shapes model input only. Tool IDs, signed parts and the local transcript keep their original order. */
internal fun compactBrowserObservations(messages: List<UIMessage>, contextLength: Int?): List<UIMessage> {
    var remainingTokens = ((contextLength ?: 32_768) / 8).coerceIn(1_024, 8_192)
    var remainingSummaryTokens = remainingTokens / 4
    var fullObservations = 0
    var screenshots = 0
    val newestByHash = HashMap<String, String>()
    val newestFrameHashes = HashSet<String>()

    return messages.asReversed().map { message ->
        if (message.parts.none { it is UIMessagePart.Tool && it.isExecuted }) return@map message
        val parts = message.parts.asReversed().map partLoop@ { part ->
            if (part !is UIMessagePart.Tool || !part.isExecuted) return@partLoop part
            when (part.toolName) {
                "browser_observe" -> {
                    val raw = part.output.singleOrNull() as? UIMessagePart.Text ?: return@partLoop part
                    val observation = runCatching { Json.parseToJsonElement(raw.text) as? JsonObject }.getOrNull()
                        ?: return@partLoop part
                    val elements = observation["elements"] as? JsonArray ?: return@partLoop part
                    val sha = observationHash(observation, elements)
                    val newerId = newestByHash.putIfAbsent(sha, part.toolCallId)
                    val cost = ContextCompactionPlanner.estimateTokens(raw.text)
                    if (newerId == null && fullObservations < 4 && (fullObservations == 0 || cost <= remainingTokens)) {
                        fullObservations++
                        if (cost <= remainingTokens) {
                            remainingTokens -= cost
                            part
                        } else {
                            val trimmed = trimLatestObservation(observation, elements, remainingTokens)
                            remainingTokens -= ContextCompactionPlanner.estimateTokens(trimmed)
                            part.copy(output = listOf(raw.copy(text = trimmed)))
                        }
                    } else {
                        val summary = buildJsonObject {
                            put("observation_id", part.toolCallId)
                            put("dom_sha256", sha)
                            putPageMetadata(observation)
                            if (newerId != null) {
                                put("unchanged_from_newer_observation", newerId)
                            } else {
                                put("summary", (observation["summary"] as? JsonPrimitive)?.contentOrNull.orEmpty().take(160))
                                put("element_count", elements.size)
                            }
                            put("interactive_ids_expired", true)
                        }.toString()
                        val summaryCost = ContextCompactionPlanner.estimateTokens(summary)
                        val text = if (summaryCost <= remainingSummaryTokens) {
                            remainingSummaryTokens -= summaryCost
                            summary
                        } else {
                            // Keep the protocol's result for every tool call, even when
                            // the history budget cannot fit another observation summary.
                            """{"observation_archived":true,"interactive_ids_expired":true}"""
                        }
                        part.copy(output = listOf(raw.copy(text = text)))
                    }
                }
                "browser_screenshot" -> {
                    if (part.output.none { it is UIMessagePart.Image }) return@partLoop part
                    val raw = part.output.filterIsInstance<UIMessagePart.Text>().lastOrNull()?.text
                    val hash = raw?.let {
                        val envelope = runCatching { Json.parseToJsonElement(it) as? JsonObject }.getOrNull()
                        (envelope?.get("frame_sha256") as? JsonPrimitive)?.contentOrNull
                    }
                    val isNewFrame = hash == null || newestFrameHashes.add(hash)
                    if (isNewFrame && screenshots < 2) {
                        screenshots++
                        part
                    } else {
                        part.copy(output = part.output.filterNot { it is UIMessagePart.Image } + UIMessagePart.Text(
                            "Earlier screenshot retained in local history. Capture a current screenshot if needed."
                        ))
                    }
                }
                else -> part
            }
        }.asReversed()
        if (parts == message.parts) message else message.copy(parts = parts)
    }.asReversed()
}

private fun JsonObjectBuilder.putPageMetadata(observation: JsonObject) {
    for ((key, limit) in listOf("url" to 256, "title" to 120)) {
        (observation[key] as? JsonPrimitive)?.contentOrNull?.let { put(key, it.take(limit)) }
    }
    (observation["viewport"] as? JsonObject)?.let { viewport ->
        put("viewport", buildJsonObject {
            for (key in listOf("scroll_x", "scroll_y", "width", "height")) {
                (viewport[key] as? JsonPrimitive)?.contentOrNull?.toIntOrNull()?.let { put(key, it) }
            }
        })
    }
}

private fun trimLatestObservation(observation: JsonObject, elements: JsonArray, budget: Int): String {
    val base = buildJsonObject {
        putPageMetadata(observation)
        put("summary", (observation["summary"] as? JsonPrimitive)?.contentOrNull.orEmpty().take(160))
        put("elements", JsonArray(emptyList()))
        put("element_count", elements.size)
        put("elements_truncated", true)
    }
    var available = budget - ContextCompactionPlanner.estimateTokens(base.toString())
    val kept = buildList {
        for (element in elements) {
            val cost = ContextCompactionPlanner.estimateTokens(element.toString()) + 1
            if (cost > available) continue
            add(element)
            available -= cost
        }
    }
    return JsonObject(base + ("elements" to JsonArray(kept))).toString()
}

private fun observationHash(observation: JsonObject, elements: JsonArray): String {
    val stableElements = elements.map { element ->
        if (element is JsonObject) JsonObject(element - "element_id") else element
    }
    val stable = JsonObject(observation + ("elements" to JsonArray(stableElements)))
    return MessageDigest.getInstance("SHA-256").digest(stable.toString().encodeToByteArray()).toHexString()
}
