package me.rerere.zeroagent.ui.pages.developer

import me.rerere.zeroagent.ui.designsystem.ZeroTheme

import io.github.neoruaa.glasmio.glass.render.backdrops.rememberCanvasBackdrop

import io.github.neoruaa.glasmio.ui.GlasmioMenuItem

import io.github.neoruaa.glasmio.ui.GlasmioMenu

import io.github.neoruaa.glasmio.glass.GlassEmphasis
import io.github.neoruaa.glasmio.ui.GlasmioButton

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import me.rerere.zeroagent.data.ai.ApiTraces
import me.rerere.zeroagent.data.ai.tools.RegistryTool
import me.rerere.zeroagent.data.ai.tools.ToolRegistry

@Composable
internal fun ToolInspector() {
    val context = LocalContext.current.applicationContext
    val chain by ApiTraces.tools.collectAsStateWithLifecycle()
    val directory by produceState<List<RegistryTool>?>(null, context) {
        value = withContext(Dispatchers.Default) { ToolRegistry.all(context) }
    }
    val entries = directory ?: run { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_the_tool_registry_is_being_read)); return }
    var category by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf<RegistryTool?>(null) }
    val categories = remember(entries) { entries.groupingBy { it.category }.eachCount().toSortedMap() }
    val visible = remember(entries, category, query) {
        val q = query.trim()
        entries.filter { tool -> (category == null || category == tool.category) &&
            (tool.id.contains(q, true) || tool.name.contains(q, true) || tool.description.contains(q, true)) }
    }
    Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_registered_tools, entries.size), style = MaterialTheme.typography.titleMedium)
    OutlinedTextField(query, { query = it; selected = null }, modifier = Modifier.fillMaxWidth(),
        singleLine = true, label = { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_search_for_name_codename_or_function)) })
    var menu by remember { mutableStateOf(false) }
    Box {
        GlasmioMenu(
            expanded = menu, onExpandedChange = { menu = it },
            itemCount = categories.size + 1,
            backdrop = rememberCanvasBackdrop(ZeroTheme.colors.surfaceElevated),
            keepAnchorVisible = true, morphFromAnchor = false, exportChildBackdrop = false,
            anchor = { toggle ->
                GlasmioButton(onClick = { toggle() }) { Text("${category ?: "全部分類"} · ${visible.size}") }
            },
        ) { _, _ ->
            GlasmioMenuItem(
                title = androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_all_categories, entries.size),
                onClick = { category = null; menu = false; selected = null },
            )
            categories.forEach { (name, count) ->
                GlasmioMenuItem(
                    title = "$name · $count",
                    onClick = { category = name; menu = false; selected = null },
                )
            }
        }
    }
    val state = rememberLazyListState()
    LaunchedEffect(category, query) { state.scrollToItem(0) }
    LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 236.dp), state = state) {
        items(visible, key = { it.id }) { tool ->
            Column(Modifier.fillMaxWidth().clickable { selected = tool }.padding(vertical = 9.dp)) {
                Text(tool.name, style = MaterialTheme.typography.labelLarge,
                    color = if (selected?.id == tool.id) me.rerere.zeroagent.ui.designsystem.ZeroTheme.colors.accentOlive else MaterialTheme.colorScheme.onSurface)
                Text("${tool.id} · ${tool.risk}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    if (visible.isEmpty()) Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_no_matching_tools))
    selected?.let { tool -> key(tool.id) { InspectTool(tool) } }
    Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_recently_recently_called_latest_in_the_pre), style = MaterialTheme.typography.titleSmall)
    ReportView(chain.joinToString("\n").ifBlank { if (ApiTraces.enabled) "等待工具調用" else "請在網路與模型開啟請求記錄。" }, "tools")
}

@Composable
private fun InspectTool(tool: RegistryTool) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var arguments by remember { mutableStateOf("{}") }
    var running by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf("") }
    Text(tool.name, style = MaterialTheme.typography.titleSmall)
    Text(tool.description, style = MaterialTheme.typography.bodyMedium)
    Text(tool.parameters, style = MaterialTheme.typography.bodySmall)
    if (!tool.readOnly) {
        Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_this_tool_requires_permission_checks_in_a), style = MaterialTheme.typography.bodySmall)
        return
    }
    OutlinedTextField(arguments, { arguments = it; result = "" }, label = { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_json_parameters)) }, modifier = Modifier.fillMaxWidth(),
        maxLines = 5, enabled = !running)
    GlasmioButton(emphasis = GlassEmphasis.Prominent, enabled = !running, onClick = {
        running = true
        scope.launch {
            try {
                val input = Json.parseToJsonElement(arguments).jsonObject
                result = ToolRegistry.executeReadOnly(context, tool.id, input).take(8000)
            } catch (e: CancellationException) { throw e }
            catch (_: IllegalArgumentException) { result = "請檢查 JSON 格式與必要參數。" }
            catch (_: SecurityException) { result = "目前未授權此操作。" }
            catch (_: Exception) { result = "執行失敗，請檢查工具需求與裝置狀態。" }
            finally { running = false }
        }
    }) { Text(if (running) "測試中" else "執行唯讀測試") }
    if (result.isNotEmpty()) Text(redact(result), style = MaterialTheme.typography.bodySmall)
}
