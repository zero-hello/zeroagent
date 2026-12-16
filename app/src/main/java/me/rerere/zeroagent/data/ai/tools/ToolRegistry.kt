package me.rerere.zeroagent.data.ai.tools

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import me.rerere.ai.core.Tool
import me.rerere.ai.ui.UIMessagePart

/** Built-in capabilities, independent of mutable MCP connections and installed plug-ins. */
data class RegistryTool(
    val id: String,
    val name: String,
    val category: String,
    val risk: String,
    val description: String,
    val parameters: String,
    val readOnly: Boolean,
)

object ToolRegistry {
    @Volatile private var instance: ToolDirectory? = null
    private fun directory(context: Context): ToolDirectory = instance ?: synchronized(this) {
        instance ?: createToolDirectory(context.applicationContext).also { instance = it }
    }

    fun all(context: Context): List<RegistryTool> = directory(context).entries

    fun search(context: Context, query: String, limit: Int = 6): List<RegistryTool> =
        directory(context).search(query, limit)

    /** Safe for foreground diagnostics and assistant calls. No direct gateway to session-bound tools. */
    suspend fun executeReadOnly(context: Context, id: String, arguments: JsonObject): String =
        withContext(Dispatchers.Default) { directory(context).executeReadOnly(id, arguments) }

    fun assistantTools(context: Context): List<Tool> = directory(context).readOnlyRouter()
}

private fun createToolDirectory(context: Context): ToolDirectory {
    val public = WorldBankTools({ context.assets.open("world_bank_indicators.tsv").bufferedReader().use { it.readLines() } })
    return ToolDirectory(public.entries, AndroidActions.tools(context), me.rerere.zeroagent.data.ai.tools.local.deviceDiagnosticTools(context))
}

/** All built-in contracts are listed, but only pure functions are available without a live session. */
internal class ToolDirectory(
    publicData: List<ToolCatalogEntry>,
    android: List<ToolCatalogEntry>,
    private val diagnostics: List<Tool> = emptyList(),
) {
    val functions = pureOperations + publicData + android
    private val standalone = (pureOperations.map { it.tool } + diagnostics).associateBy { it.name }
    val entries = (functions.map(::describe) + sessionEntries.values.map { it.copy(readOnly = it.id in standalone) })
        .also { check(it.size == it.map(RegistryTool::id).distinct().size) { "Duplicate built-in tool ID" } }
    private val labels = entries.associateBy { it.id }
    fun search(query: String, limit: Int): List<RegistryTool> {
        val q = query.trim().lowercase()
        val out = if (q.isEmpty()) entries else entries.filter { row ->
            row.id.contains(q) || row.name.lowercase().contains(q) || row.category.lowercase().contains(q) || row.description.lowercase().contains(q)
        }.sortedByDescending { when { it.id == q -> 4; it.name == q -> 3; it.name.contains(q) -> 2; else -> 1 } }
        return out.take(limit.coerceIn(1,100))
    }

    suspend fun executeReadOnly(id: String, arguments: JsonObject): String {
        val tool = requireNotNull(standalone[id]) { "請在已授權的對話中使用此工具。" }
        return tool.execute(arguments).filterIsInstance<UIMessagePart.Text>().joinToString("\n") { it.text }
    }

    fun readOnlyRouter(): List<Tool> = registryRouter(
        pureOperations + diagnostics.map { ToolCatalogEntry(it.name, labels.getValue(it.name).description, ToolCatalogSource.LOCAL, it) },
        ToolActivationState(), emptySet(), standalone.keys,
    )
}
