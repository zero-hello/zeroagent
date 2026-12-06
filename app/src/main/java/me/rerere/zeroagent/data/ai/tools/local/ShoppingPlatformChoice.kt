package me.rerere.zeroagent.data.ai.tools.local

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import me.rerere.ai.ui.ToolApprovalState
import me.rerere.ai.ui.UIMessagePart

internal const val SHOPPING_CHOICE_KEY = "zeroagent.shopping_platform_choice"
private const val QUESTION_ID = "shopping_platform"
internal data class ShoppingApp(val label: String, val packageName: String)

private fun JsonElement?.asObject() = this as? JsonObject
private fun JsonElement?.asString() = (this as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull
private fun String.parseObject() = runCatching { Json.parseToJsonElement(this).asObject() }.getOrNull()

internal fun shoppingApps(calls: List<UIMessagePart.Tool>): List<ShoppingApp> = calls.asSequence()
    .filter { it.toolName == SHOPPING_DISCOVERY_TOOL && it.executionStartedAt != null }
    .flatMap { it.output.asSequence().filterIsInstance<UIMessagePart.Text>() }
    .flatMap { (it.text.parseObject()?.get("apps") as? JsonArray).orEmpty().asSequence() }
    .mapNotNull { entry ->
        val app = entry.asObject() ?: return@mapNotNull null
        if ((app["has_launcher"] as? JsonPrimitive)?.booleanOrNull != true) return@mapNotNull null
        val packageName = app["package"].asString() ?: return@mapNotNull null

        val label = app["label"].asString()?.trim()?.take(64)?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
        val relevance = app["shopping_relevance"].asString() ?: classifyShoppingApp(packageName, label).wireValue
        if (relevance != ShoppingRelevance.RELEVANT.wireValue) return@mapNotNull null
        ShoppingApp(label, packageName)
    }
    .distinctBy { it.packageName }
    .sortedWith(compareBy(ShoppingApp::label, ShoppingApp::packageName))
    .toList()

internal fun UIMessagePart.Tool.isShoppingPlatformChoice(): Boolean =
    toolName == "ask_user" && metadata?.get(SHOPPING_CHOICE_KEY) is JsonObject

internal fun shoppingChoiceTool(
    id: String,
    apps: List<ShoppingApp>,
    question: String,
    browserLabel: String,
): UIMessagePart.Tool {
    val used = mutableSetOf(browserLabel)
    val options = apps.associate { app ->
        val label = if (used.add(app.label)) app.label else "${app.label} (${app.packageName})"
        label to app.packageName
    }
    return UIMessagePart.Tool(
        toolCallId = id,
        toolName = "ask_user",
        input = buildJsonObject {
            putJsonArray("questions") {
                addJsonObject {
                    put("id", QUESTION_ID)
                    put("question", question)
                    put("selection_type", "single")
                    putJsonArray("options") {
                        options.keys.forEach { add(it) }
                        add(browserLabel)
                    }
                }
            }
        }.toString(),
        approvalState = ToolApprovalState.Pending,
        metadata = buildJsonObject {
            put(SHOPPING_CHOICE_KEY, buildJsonObject {
                options.forEach { (label, packageName) -> put(label, packageName) }
                put(browserLabel, "")
            })
        },
    )
}

internal fun selectedShoppingAppPackage(calls: List<UIMessagePart.Tool>): String? {
    val choice = calls.lastOrNull { it.isShoppingPlatformChoice() } ?: return null
    val answer = (choice.approvalState as? ToolApprovalState.Answered)?.answer ?: return null
    val option = answer.parseObject()?.get("answers").asObject()?.get(QUESTION_ID).asString() ?: return null
    return choice.metadata?.get(SHOPPING_CHOICE_KEY).asObject()?.get(option).asString()
}

internal fun shoppingPlatformIssue(
    calls: List<UIMessagePart.Tool>,
    tool: UIMessagePart.Tool,
): String? {
    if (tool.toolName !in setOf("open_url", "launch_app", "launch_activity")) return null
    val choice = calls.lastOrNull { it.isShoppingPlatformChoice() }
    if (choice == null && shoppingApps(calls).isEmpty()) return null
    val selected = selectedShoppingAppPackage(calls)
        ?: return "Pause for the user's installed shopping platform choice before opening a platform."
    if (selected.isEmpty() && tool.toolName == "open_url" &&
        tool.inputAsJson().asObject()?.get("package_name").asString().isNullOrEmpty()) return null
    val proposedPackage = tool.inputAsJson().asObject()?.get("package_name").asString()
    if (selected.isNotEmpty() && proposedPackage == selected) return null
    return if (selected.isEmpty()) {
        "The user selected the browser. Use open_url without specifying an app package."
    } else {
        "The user selected package $selected. Use only that installed shopping app for this request."
    }
}
