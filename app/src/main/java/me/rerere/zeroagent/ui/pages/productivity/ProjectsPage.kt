package me.rerere.zeroagent.ui.pages.productivity

import ui.feice.mochi.basic.MochiHorizontalDivider
import ui.feice.mochi.basic.MochiProgressBar
import me.rerere.zeroagent.ui.mochi.PreferenceField
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiButtonDefaults
import ui.feice.mochi.navigation.MochiTitleBar
import ui.feice.mochi.effect.glass.LocalMochiBackdrop

import me.rerere.zeroagent.ui.mochi.ContentCard

import me.rerere.zeroagent.ui.components.ui.Switch
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import me.rerere.zeroagent.ui.mochi.ActionDialog as AlertDialog
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.rerere.zeroagent.Screen
import me.rerere.zeroagent.data.datastore.SettingsStore
import me.rerere.zeroagent.data.datastore.getCurrentAssistant
import me.rerere.zeroagent.data.model.Conversation
import me.rerere.zeroagent.data.productivity.ChatProject
import me.rerere.zeroagent.data.productivity.ProjectStore
import me.rerere.zeroagent.data.repository.ConversationRepository
import me.rerere.zeroagent.ui.components.nav.BackButton
import me.rerere.zeroagent.ui.mochi.RouteScaffold as Scaffold
import me.rerere.zeroagent.ui.context.LocalNavController
import org.koin.compose.koinInject
import kotlin.uuid.Uuid

@Composable
fun ProjectsPage(currentConversationId: String? = null) {
    val context = LocalContext.current
    val loaded = remember { runCatching { ProjectStore.get(context) } }
    if (loaded.isFailure) {
        Scaffold(topBar = { MochiTitleBar(
            title = androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_project_space),
            navigationIcon = { BackButton() },
            backdrop = LocalMochiBackdrop.current,
        ) }) {
            Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_project_data_cannot_be_read_the_original), Modifier.padding(it).padding(24.dp))
        }
        return
    }
    val store = loaded.getOrThrow()
    val projects by store.projects.collectAsStateWithLifecycle()
    val settingsStore: SettingsStore = koinInject()
    val repository: ConversationRepository = koinInject()
    val conversationFlow = remember(repository) { repository.getAllConversations() }
    val conversations by conversationFlow.collectAsStateWithLifecycle(emptyList())
    val nav = LocalNavController.current
    val scope = rememberCoroutineScope()
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    val selected = projects.firstOrNull { it.id == selectedId }
    var name by rememberSaveable { mutableStateOf("") }
    var instructions by rememberSaveable { mutableStateOf("") }
    var decisions by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var deleteConfirm by remember { mutableStateOf(false) }
    fun perform(block: suspend () -> Unit) {
        if (busy) return
        busy = true; error = null
        scope.launch {
            try { block() }
            catch (cancel: CancellationException) { throw cancel }
            catch (failure: Exception) { error = failure.message ?: "操作失敗，資料未變更。" }
            finally { busy = false }
        }
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val projectId = selectedId
        if (uri != null && projectId != null) perform {
            val document = store.importDocument(uri)
            withContext(Dispatchers.IO) {
                val latest = store.projects.value.first { it.id == projectId }
                store.save(latest.copy(documents = latest.documents + document))
            }
        }
    }
    Scaffold(topBar = { MochiTitleBar(
        title = selected?.name ?: "專案空間",
        navigationIcon = { BackButton() },
        backdrop = LocalMochiBackdrop.current,
    ) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_the_project_saves_its_own_instructions_conversations))
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            if (busy) MochiProgressBar(Modifier.fillMaxWidth())
            if (selected == null) {
                PreferenceField(name, { name = it }, label = { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_name_of_the_new_project)) }, modifier = Modifier.fillMaxWidth())
                PreferenceField(instructions, { instructions = it }, label = { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_common_instructions_and_targets)) },
                    minLines = 3, modifier = Modifier.fillMaxWidth())
                MochiButton(
                    style = MochiButtonStyle.Filled,
                    enabled = name.isNotBlank() && !busy,
                    onClick = { perform {
                    val project = ChatProject(name = name.trim(), instructions = instructions.trim())
                    settingsStore.update { settings ->
                        val profile = settings.getCurrentAssistant().copy(id = Uuid.parse(project.id), name = project.name,
                            enableMemory = true, useGlobalMemory = false, enableRecentChatsReference = false,
                            workspaceId = null, coldMemoryEnabled = false)
                        settings.copy(assistants = settings.assistants + profile)
                    }
                    withContext(Dispatchers.IO) { store.save(project) }
                    selectedId = project.id; name = project.name; instructions = project.instructions; decisions = project.decisions
                } },
                ) { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_new_project)) }
                if (projects.isEmpty()) Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_there_are_currently_no_projects_you_can))
                projects.forEach { project ->
                    ContentCard(onClick = { selectedId = project.id; instructions = project.instructions; decisions = project.decisions; name = project.name },
                        modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(project.name, style = MaterialTheme.typography.titleLarge)
                            Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_chats_documents, project.conversationIds.size, project.documents.size))
                        }
                    }
                }
            } else {
                MochiButton(
                    onClick = { selectedId = null; name = ""; instructions = ""; decisions = "" },
                    style = MochiButtonStyle.Tonal,
                    minHeight = MochiButtonDefaults.IconSizeSmall,
                    contentPadding = MochiButtonDefaults.BarContentPadding,
                ) { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_back_to_projects)) }
                PreferenceField(name.ifBlank { selected.name }, { name = it }, label = { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_project_name)) }, modifier = Modifier.fillMaxWidth())
                PreferenceField(instructions, { instructions = it }, label = { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_common_instructions_and_targets)) }, minLines = 3,
                    modifier = Modifier.fillMaxWidth())
                PreferenceField(decisions, { if (it.length <= 6_000) decisions = it }, label = { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_confirmed_decision)) },
                    minLines = 3, maxLines = 8, modifier = Modifier.fillMaxWidth())
                MochiButton(
                    style = MochiButtonStyle.Filled,
                    enabled = !busy,
                    onClick = { perform {
                    withContext(Dispatchers.IO) { store.save(selected.copy(name = name.trim().ifBlank { selected.name }, instructions = instructions, decisions = decisions.trim())) }
                } },
                ) { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_save_goals_and_decisions)) }
                MochiButton(
                    style = MochiButtonStyle.Filled,
                    enabled = !busy,
                    onClick = { perform {
                    val conversation = Conversation.ofId(Uuid.random(), assistantId = Uuid.parse(selected.id))
                    repository.insertConversation(conversation)
                    withContext(Dispatchers.IO) { store.save(selected.copy(conversationIds = selected.conversationIds + conversation.id.toString())) }
                    nav.navigate(Screen.Chat(conversation.id.toString()))
                } },
                ) { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_start_a_project_chat)) }
                if (currentConversationId != null && store.forConversation(currentConversationId) == null) {
                    MochiButton(
                        enabled = !busy,
                        onClick = { perform {
                        withContext(Dispatchers.IO) { store.save(selected.copy(conversationIds = selected.conversationIds + currentConversationId)) }
                    } },
                        style = MochiButtonStyle.Tonal,
                    ) { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_join_the_current_conversation_in_this_project)) }
                }
                MochiButton(
                    onClick = { nav.navigate(Screen.AssistantMemory(selected.id)) },
                    style = MochiButtonStyle.Tonal,
                    minHeight = MochiButtonDefaults.IconSizeSmall,
                    contentPadding = MochiButtonDefaults.BarContentPadding,
                ) { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_view_edit_and_delete_project_memories)) }
                MochiHorizontalDivider()
                Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_project_documents_and_knowledge_base), style = MaterialTheme.typography.titleLarge)
                Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_supports_pdf_docx_pptx_epub_txt_markdown))
                MochiButton(
                    enabled = !busy,
                    onClick = { importer.launch(arrayOf("application/pdf", "application/epub+zip",
                    "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                    "application/vnd.openxmlformats-officedocument.presentationml.presentation", "text/*", "application/json")) },
                    style = MochiButtonStyle.Tonal,
                ) { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_imported_documents)) }
                selected.documents.forEach { doc ->
                    ContentCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(doc.name, style = MaterialTheme.typography.titleMedium)
                            Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_characters_local_index, doc.text.length))
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Switch(checked = doc.included, enabled = !busy, onCheckedChange = { included -> perform {
                                    withContext(Dispatchers.IO) { store.save(selected.copy(documents = selected.documents.map {
                                        if (it.id == doc.id) it.copy(included = included) else it
                                    })) }
                                } })
                                Text(if (doc.included) "允許用於專案回答" else "已排除此文件")
                            }
                            MochiButton(
                                enabled = !busy,
                                onClick = { perform {
                                withContext(Dispatchers.IO) { store.save(selected.copy(documents = selected.documents.filterNot { it.id == doc.id })) }
                            } },
                                style = MochiButtonStyle.Tonal,
                                minHeight = MochiButtonDefaults.IconSizeSmall,
                                contentPadding = MochiButtonDefaults.BarContentPadding,
                            ) { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_delete_file)) }
                        }
                    }
                }
                Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_project_chats), style = MaterialTheme.typography.titleLarge)
                conversations.filter { it.id.toString() in selected.conversationIds }.forEach { conversation ->
                    MochiButton(
                        onClick = { nav.navigate(Screen.Chat(conversation.id.toString())) },
                        style = MochiButtonStyle.Tonal,
                    ) {
                        Text(conversation.title.ifBlank { "新對話" })
                    }
                }
                MochiButton(
                    enabled = !busy,
                    onClick = { deleteConfirm = true },
                    style = MochiButtonStyle.Tonal,
                    minHeight = MochiButtonDefaults.IconSizeSmall,
                    contentPadding = MochiButtonDefaults.BarContentPadding,
                ) { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_remove_project)) }
            }
        }
    }
    if (deleteConfirm && selected != null) AlertDialog(onDismissRequest = { deleteConfirm = false },
        title = { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_remove_this_project)) },
        text = { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_project_instructions_and_document_indexes_will_be)) },
        confirmButton = { MochiButton(
            onClick = { deleteConfirm = false; perform {
            withContext(Dispatchers.IO) { store.delete(selected.id) }; selectedId = null; name = ""; instructions = ""; decisions = ""
        } },
            style = MochiButtonStyle.Tonal,
            minHeight = MochiButtonDefaults.IconSizeSmall,
            contentPadding = MochiButtonDefaults.BarContentPadding,
        ) { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_removed)) } }, dismissButton = { MochiButton(
            onClick = { deleteConfirm = false },
            style = MochiButtonStyle.Tonal,
            minHeight = MochiButtonDefaults.IconSizeSmall,
            contentPadding = MochiButtonDefaults.BarContentPadding,
        ) { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_cancel)) } })
}
