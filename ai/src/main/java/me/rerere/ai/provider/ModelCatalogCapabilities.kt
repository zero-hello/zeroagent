package me.rerere.ai.provider

import kotlinx.serialization.json.*
import me.rerere.ai.core.ReasoningCapabilities

/** Catalog declarations take precedence; known image families repair older text-only defaults. */
fun Model.withCatalogCapabilities(metadata: JsonObject? = null): Model {
    val id = modelId.lowercase()
    val declared = (metadata?.get("output_modalities") as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }.orEmpty()
    val image = "image" in declared || id.startsWith("gpt-image") || id.startsWith("dall-e") || id.startsWith("imagen") ||
        (id.startsWith("gemini") && ("image" in id || "nano-banana" in id))
    val output = if (image) { if ("text" in declared || id.startsWith("gemini")) listOf(Modality.TEXT, Modality.IMAGE) else listOf(Modality.IMAGE) } else outputModalities
    val parameters = (metadata?.get("supported_parameters") as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull } ?: supportedParameters
    val flags = metadata?.get("capabilities") as? JsonObject
    val reasoning = flags?.get("reasoning") ?: metadata?.get("reasoning") ?: flags?.get("thinking") ?: metadata?.get("thinking")
    val effort = flags?.get("effort") as? JsonObject
    fun JsonElement?.supported(): Boolean? = when (this) {
        is JsonPrimitive -> booleanOrNull
        is JsonObject -> (get("supported") as? JsonPrimitive)?.booleanOrNull
        else -> null
    }
    val declarations = listOfNotNull(metadata, flags, reasoning as? JsonObject, effort)
        .firstNotNullOfOrNull { source ->
            listOf("supported_reasoning_efforts", "supported_reasoning_levels", "reasoning_efforts", "supported_efforts", "supported_thinking_levels", "thinkingLevels", "efforts", "levels")
                .firstNotNullOfOrNull { source[it] as? JsonArray }
        }
    // Some catalogs publish one supported flag per level instead of a list.
    val byLevel = effort?.filterKeys { it in setOf("none", "minimal", "low", "medium", "high", "xhigh", "max", "ultra") }
        ?.takeIf { it.isNotEmpty() }?.filterValues { it.supported() == true }?.keys?.toList()
    val catalog = declarations?.mapNotNull { entry ->
        if (entry.supported() == false) return@mapNotNull null
        val value = (entry as? JsonObject)?.let { it["effort"] ?: it["level"] ?: it["id"] } ?: entry
        (value as? JsonPrimitive)?.contentOrNull?.lowercase()
    }?.distinct() ?: byLevel ?: supportedReasoningEfforts
    val disabled = reasoning.supported() == false || effort.supported() == false ||
        ((declarations != null || byLevel != null) && catalog.isEmpty())
    val efforts = when {
        image || disabled -> emptyList()
        catalog.isNotEmpty() -> catalog
        parameters.isNotEmpty() && parameters.none { it in setOf("reasoning", "reasoning_effort", "thinking", "include_reasoning") } -> emptyList()
        else -> ReasoningCapabilities.familyLevels(id)
    }
    return copy(
        supportedReasoningEfforts = efforts,
        abilities = when {
            disabled -> abilities - ModelAbility.REASONING
            efforts.isNotEmpty() -> (abilities + ModelAbility.REASONING).distinct()
            else -> abilities
        },
        catalogReasoningDisabled = disabled || catalogReasoningDisabled && metadata == null,
        type = if (image && type == ModelType.CHAT) ModelType.IMAGE else type,
        outputModalities = output, inputModalities = if (image && (id.startsWith("gpt-image") || id.startsWith("gemini"))) (inputModalities + Modality.IMAGE).distinct() else inputModalities,
        supportedParameters = parameters)
}
