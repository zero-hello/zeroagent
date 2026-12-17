package me.rerere.zeroagent.data.ai.tools

import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import me.rerere.ai.core.InputSchema
import me.rerere.ai.core.Tool
import me.rerere.ai.ui.UIMessagePart
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.time.OffsetDateTime
import java.time.ZoneId

class ToolRegistryTest {
    private val directory by lazy {
        val source = sequenceOf("src/main/assets", "app/src/main/assets").map { File(it, "world_bank_indicators.tsv") }.first(File::isFile)
        ToolDirectory(WorldBankTools({ source.readLines() }).entries, AndroidActions.tools(null))
    }

    @Test fun exportEveryRegisteredToolAndVerifyRoundTrip() {
        val rows = directory.entries.sortedWith(compareBy({ it.category }, { it.id }))
        val ids = rows.map { it.id }
        assertEquals(ids.size, ids.distinct().size)
        assertEquals(423, rows.size)
        assertTrue(ids.containsAll(listOf("world_bank_query", "search_tools", "web_extract", "web_fetch", "android_open_wifi_settings", "create_calendar_event", "list_contacts", "search_contacts", "create_contact")))
        assertFalse(ids.any { it in setOf("tool_search", "open_wifi_settings", "scrape_web") || it.startsWith("wdi_") || it.startsWith("google_") || it.startsWith("gmail_") || it.startsWith("calendar_") })
        assertTrue(rows.none { it.category == "Google 連接服務" })
        assertTrue(rows.filter { it.id.startsWith("stats_") }.all { it.category == "統計與試算" })
        for (entry in directory.functions) {
            assertTrue(entry.tool.parameters() is InputSchema.Obj)
            assertEquals(entry.name, entry.tool.name)
            assertTrue(entry.name in ids)
        }
        val body = buildString {
            appendLine("ZeroAgent v3.3.1　內建 AI 工具清冊")
            appendLine("匯出時間：${OffsetDateTime.now(ZoneId.of("Asia/Taipei"))}")
            appendLine("已註冊工具總數：${rows.size}")
            appendLine("適用範圍：內建功能。個別工具視 Android 版本、權限、使用者啟用項目、帳戶與對話情境提供。外接 MCP 伺服器及使用者安裝的外掛不計入。")
            appendLine("參數後的 * 表示必填。")
            appendLine()
            appendLine("各分類數量")
            for ((group, count) in rows.groupingBy { it.category }.eachCount()) appendLine("$group：$count")
            appendLine()
            for ((i, item) in rows.withIndex()) {
                assertTrue(item.description.any { it in '\u3400'..'\u9fff' })
                assertTrue(item.parameters.isNotBlank() && item.risk.isNotBlank() && item.name.isNotBlank())
                appendLine("[${i+1}] ${item.name} (${item.id}) | ${item.category} | ${item.risk} | 功能說明：${item.description} | 主要參數：${item.parameters}")
            }
        }
        val dest = if (File("E:/").isDirectory) File("E:/AI_Tools.txt") else File("build/reports/AI_Tools.txt")
        val parent = checkNotNull(dest.parentFile)
        parent.mkdirs()
        val stage = Files.createTempFile(parent.toPath(), "AI_Tools", ".tmp")
        try {
            Files.writeString(stage, body, Charsets.UTF_8)
            val pattern = Regex("""^\[\d+] .+ \(([a-z0-9_]+)\) \| .+ \| .+ \| 功能說明：.+ \| 主要參數：.+$""")
            fun checkRows(data: String) {
                assertEquals(ids, data.lineSequence().filter { it.startsWith('[') }.map { pattern.matchEntire(it)?.groupValues?.get(1) }.toList())
            }
            checkRows(Files.readString(stage, Charsets.UTF_8))
            Files.move(stage, dest.toPath(), StandardCopyOption.REPLACE_EXISTING)
            assertTrue(dest.isFile && dest.canRead())
            checkRows(dest.readText(Charsets.UTF_8))
        } finally { Files.deleteIfExists(stage) }
    }

    @Test fun chineseSearchLoadsBoundedSchemasAndCannotDispatchMutations() = runBlocking {
        val state = ToolActivationState()
        var called = false
        val test = Tool("side_effect", "系統操作", needsApproval = { true }, execute = { called = true; emptyList() })
        val routing = registryRouter(directory.functions + ToolCatalogEntry(test.name, test.description, ToolCatalogSource.LOCAL, test), state, emptySet(), pureIds)
        assertEquals(listOf("search_tools", "invoke_tool"), routing.map { it.name })
        suspend fun request(which: Int, payload: String) = Json.parseToJsonElement((routing[which].execute(Json.parseToJsonElement(payload)).single() as UIMessagePart.Text).text).jsonObject
        val hits = request(0, """{"query":"矩陣乘法","limit":100}""").getValue("results").jsonArray
        assertTrue(hits.size in 1..6)
        assertEquals("matrix_multiply", hits.first().jsonObject.getValue("tool_id").jsonPrimitive.content)
        assertEquals("[[11.0]]", request(1, """{"tool_id":"matrix_multiply","arguments":{"a":[[1,2]],"b":[[3],[4]]}}""")["result"].toString())
        request(0, """{"query":"side_effect"}""")
        assertEquals(false, request(1, """{"tool_id":"side_effect","arguments":{}}""").getValue("executed").jsonPrimitive.boolean)
        assertFalse(called)
        assertTrue(state.active().size <= 6)
        assertTrue("error" in request(1, """{"tool_id":"invalid","arguments":{}}"""))
        assertTrue(directory.search("開啟藍牙", 4).any { it.id == "android_open_bluetooth_settings" })
        assertTrue(directory.search("捲動", 4).any { it.id == "scroll" })
    }

    @Test fun everySessionLabelHasAnActualImplementation() {
        val root = sequenceOf("src/main/java", "app/src/main/java").map { File(it, "me/rerere/zeroagent") }.first(File::isDirectory)
        val toolFiles = root.walkTopDown().filter { it.isFile && it.extension == "kt" && ("Tool" in it.name || it.name in setOf("RegistryRouter.kt", "ChatExtras.kt")) && it.name != "RegistrySessionTools.kt" }
        val named = Regex("""(?:name\s*=|const val [A-Z_]+\s*=|(?:agentTool|deviceDiagnostic|Tool)\()\s*"([a-z][a-z0-9_]+)"""" )
        val definitions = toolFiles.flatMap { file -> named.findAll(file.readText()).map { it.groupValues[1] } }.toSet()
        assertTrue("No implementation: ${sessionEntries.keys - definitions}", (sessionEntries.keys - definitions).isEmpty())
        assertEquals(PersonalUtilityTools.names, directory.functions.map { it.name }.filter { it.startsWith("util_") }.toSet())
    }

    @Test fun offlineToolsValidateInputsAndParseStructuredFormats() = runBlocking {
        suspend fun run(id: String, text: String): JsonObject = Json.parseToJsonElement(directory.executeReadOnly(id, buildJsonObject { put("text", text) })).jsonObject
        assertEquals("b,c", run("csv_to_json", "a,\"b,c\"").getValue("result").jsonArray.first().jsonArray.last().jsonPrimitive.content)
        assertEquals(12, run("yaml_to_json", "answer: 12").getValue("result").jsonObject.getValue("answer").jsonPrimitive.int)
        assertTrue("error" in run("yaml_to_json", "!!java.lang.ProcessBuilder {}"))
        assertTrue("error" in run("xml_outline", "<!DOCTYPE foo><foo/>"))
        assertEquals("root", run("xml_outline", "<root><node/></root>")["result"]!!.jsonObject.getValue("root").jsonPrimitive.content)
        assertTrue(runCatching { directory.executeReadOnly("tap", JsonObject(emptyMap())) }.isFailure)
    }
}
