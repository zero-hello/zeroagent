package me.rerere.zeroagent.data.ai.tools

import kotlinx.serialization.json.*
import me.rerere.ai.core.InputSchema
import me.rerere.ai.core.Tool
import me.rerere.ai.ui.UIMessagePart

/** Bind only the current conversation's surface. Never keep a process-global mutable executor. */
internal fun registryRouter(
    tools: List<ToolCatalogEntry>,
    activation: ToolActivationState,
    direct: Set<String>,
    pure: Set<String>,
): List<Tool> {
    val catalog by lazy(LazyThreadSafetyMode.PUBLICATION) {
        ToolCatalog(tools.distinctBy { it.name }.map { e ->
            val label = localizedSummary(e)
            e.copy(summary = if (label == e.summary) label else "$label ${e.summary.take(130)}")
        })
    }
    fun response(body: JsonObject) = listOf(UIMessagePart.Text(body.toString()))
    fun text(value: JsonElement?) = (value as? JsonPrimitive)?.takeIf { it.isString }?.content
    return listOf(
        Tool("search_tools", "以繁中或英文搜尋工具，傳回前 1 到 6 個相符的名稱、風險與參數，並掛載最相關的工具。若工具已掛載請直接以工具名稱呼叫。",
            parameters = { InputSchema.Obj(buildJsonObject {
                put("query", buildJsonObject { put("type", "string") })
                put("limit", buildJsonObject { put("type", "integer"); put("minimum", 1); put("maximum", 6) })
            }, listOf("query")) }, execute = { raw ->
                val args = raw as? JsonObject
                val query = text(args?.get("query")).orEmpty().take(160)
                val limit = ((args?.get("limit") as? JsonPrimitive)?.intOrNull ?: 4).coerceIn(1, 6)
                val hits = catalog.search(query, limit)
                val activated = activation.activate(catalog, hits.map { it.name }.filterNot(direct::contains), replaceOldest = true)
                response(buildJsonObject {
                    put("results", buildJsonArray {
                        for (item in hits) {
                            val schema = item.tool.parameters() as? InputSchema.Obj
                            add(buildJsonObject {
                                put("tool_id", item.name); put("summary", item.summary.take(180))
                                put("risk", if (item.name in pure) "唯讀" else registryRisk(item.name))
                                put("parameters", schema?.summary().orEmpty().take(420))
                                put("active", item.name in direct || item.name in activated.activated || item.name in activated.alreadyActive)
                            })
                        }
                    })
                })
            }),
        Tool("invoke_tool", "以 tool_id 與 arguments 呼叫已搜尋的本機純資料工具。需要權限、網路或會改變狀態的工具只掛載，不代為執行，下一步必須以原工具名稱和原參數呼叫。",
            parameters = { InputSchema.Obj(buildJsonObject {
                put("tool_id", buildJsonObject { put("type", "string") })
                put("arguments", buildJsonObject { put("type", "object") })
            }, listOf("tool_id", "arguments")) }, execute = { raw ->
                val args = raw as? JsonObject
                val id = text(args?.get("tool_id")).orEmpty()
                val input = args?.get("arguments") as? JsonObject
                val found = catalog.entry(id)
                when {
                    input == null || found == null -> response(buildJsonObject { put("error", "沒有可使用的工具或參數格式不正確，請先使用 search_tools。") })
                    id in pure && id in activation.active() && found.source == ToolCatalogSource.LOCAL -> found.tool.execute(input)
                    else -> {
                        // A nested call may never substitute its own identity for the target's identity.
                        // The next turn uses the full original approval/hardline/persistence pipeline.
                        if (id !in direct) activation.activate(catalog, listOf(id), replaceOldest = true)
                        response(buildJsonObject { put("execute_directly_next_turn", id); put("executed", false) })
                    }
                }
            }),
    )
}

internal fun InputSchema.Obj.summary(): String = properties.entries.joinToString("、") { (key, raw) ->
    val obj = raw as? JsonObject
    key + (if (key in required.orEmpty()) "*" else "") + ":" + ((obj?.get("type") as? JsonPrimitive)?.content ?: "json")
}.ifEmpty { "無" }

internal val pureOperations: List<ToolCatalogEntry> by lazy { PersonalUtilityTools.entries + DataTools.entries }
internal val pureIds: Set<String> by lazy { pureOperations.mapTo(linkedSetOf()) { it.name } }
