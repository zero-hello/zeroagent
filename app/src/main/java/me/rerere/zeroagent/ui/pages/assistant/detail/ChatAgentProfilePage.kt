package me.rerere.zeroagent.ui.pages.assistant.detail

import ui.feice.mochi.basic.MochiSurface
import ui.feice.mochi.basic.MochiHorizontalDivider
import app.zeroagent.mochi.mochiRoundedShape

import me.rerere.zeroagent.ui.mochi.PreferenceField

import ui.feice.mochi.navigation.MochiTitleBar
import ui.feice.mochi.effect.glass.LocalMochiBackdrop
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiButtonDefaults

import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics

import me.rerere.zeroagent.ui.mochi.Notice
import ui.feice.mochi.basic.MochiIconButton as IconButton
import me.rerere.zeroagent.ui.mochi.RouteScaffold as Scaffold
import me.rerere.zeroagent.ui.components.ui.Switch
import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import me.rerere.zeroagent.ui.mochi.ActionDialog as AlertDialog
import me.rerere.zeroagent.ui.context.LocalNavController
import me.rerere.zeroagent.Screen
import me.rerere.zeroagent.data.datastore.getCurrentChatModel
import me.rerere.zeroagent.data.datastore.findModelById
import me.rerere.zeroagent.ui.components.ai.ReasoningButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.uuid.Uuid
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import me.rerere.ai.provider.ModelType
import me.rerere.zeroagent.R
import me.rerere.zeroagent.data.datastore.withoutFactoryPrompt
import me.rerere.zeroagent.data.ai.tools.local.createAgentScheduledJob
import me.rerere.zeroagent.data.datastore.SettingsStore
import me.rerere.zeroagent.data.db.entity.ScheduledJobEntity
import me.rerere.zeroagent.data.db.entity.ScheduledJobRunEntity
import me.rerere.zeroagent.data.model.Conversation
import me.rerere.zeroagent.data.repository.ConversationRepository
import me.rerere.zeroagent.data.repository.MemoryRepository
import me.rerere.zeroagent.data.repository.ScheduledJobRepository
import me.rerere.zeroagent.data.repository.ScheduledJobRunRepository
import me.rerere.zeroagent.data.repository.ensurePrimaryAgentChat
import me.rerere.zeroagent.service.CronJobScheduler
import me.rerere.zeroagent.ui.components.ai.matchesPickerType
import me.rerere.zeroagent.ui.components.ui.AgentAvatarContent
import me.rerere.zeroagent.ui.mochi.ZeroIcons
import me.rerere.zeroagent.ui.mochi.AutomationActivityChart
import me.rerere.zeroagent.ui.pages.chat.ChatSharedFilesSheet
import org.koin.compose.koinInject

private enum class ProfileSection(val title: Int, val icon: ImageVector) {
    Instructions(R.string.agent_profile_instructions, ZeroIcons.Edit),
    Memory(R.string.assistant_page_tab_memory, ZeroIcons.Book),
    Automations(R.string.agent_profile_automations, ZeroIcons.Calendar),
    Model(R.string.agent_profile_model_access, ZeroIcons.Brain),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ChatAgentProfilePage(rawId: String, onBack: () -> Unit) {
    val id = Uuid.parseOrNull(rawId) ?: return
    val context = LocalContext.current
    val navigator = LocalNavController.current
    val settings: SettingsStore = koinInject()
    val conversations: ConversationRepository = koinInject()
    val memories: MemoryRepository = koinInject()
    val jobs: ScheduledJobRepository = koinInject()
    val runs: ScheduledJobRunRepository = koinInject()
    val scheduler: CronJobScheduler = koinInject()
    val state by settings.settingsFlow.collectAsStateWithLifecycle()
    val agent = state.assistants.firstOrNull { it.id == id } ?: return
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val error = stringResource(R.string.agent_profile_action_failed)
    var section by rememberSaveable(id.toString()) { mutableStateOf<ProfileSection?>(null) }
    var showSharedFiles by rememberSaveable(id.toString()) { mutableStateOf(false) }
    var sharedConversation by remember(id) { mutableStateOf<Conversation?>(null) }
    var editName by rememberSaveable { mutableStateOf(false) }
    var delete by rememberSaveable { mutableStateOf(false) }
    var createSchedule by rememberSaveable { mutableStateOf(false) }
    var editingSchedule by remember { mutableStateOf<ScheduledJobEntity?>(null) }
    var editMemory by remember { mutableStateOf<Pair<Int?, String>?>(null) }
    var selectedJob by remember { mutableStateOf<ScheduledJobEntity?>(null) }
    var notificationsGranted by remember(context) {
        mutableStateOf(Build.VERSION.SDK_INT < 33 || context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
            == android.content.pm.PackageManager.PERMISSION_GRANTED)
    }
    val notifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        notificationsGranted = granted
    }
    fun act(action: suspend () -> Unit) {
        scope.launch {
            try {
                action()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                snackbar.showSnackbar(error)
            }
        }
    }
    fun update(transform: (me.rerere.zeroagent.data.model.Assistant) -> me.rerere.zeroagent.data.model.Assistant) = act {
        settings.update { current -> current.copy(assistants = current.assistants.map { if (it.id == id) transform(it) else it }) }
    }
    LaunchedEffect(showSharedFiles, id) {
        if (!showSharedFiles) {
            sharedConversation = null
            return@LaunchedEffect
        }
        try {
            val chat = conversations.ensurePrimaryAgentChat(settings, id)
            sharedConversation = conversations.getConversationById(chat.id) ?: chat
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            showSharedFiles = false
            snackbar.showSnackbar(error)
        }
    }
    fun back() { if (section == null) onBack() else section = null }
    BackHandler(section != null) { back() }

    Scaffold(
        snackbarHost = { me.rerere.zeroagent.ui.components.ui.TopSnackbar(snackbar) },
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            MochiTitleBar(
                title = section?.title?.let { stringResource(it) } ?: stringResource(R.string.agent_profile_title),
                backdrop = LocalMochiBackdrop.current,
                navigationIcon = {
                    IconButton(onClick = ::back) { Icon(ZeroIcons.Back, stringResource(R.string.agent_profile_back)) }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                start = 20.dp, end = 20.dp,
                top = padding.calculateTopPadding() + 12.dp, bottom = padding.calculateBottomPadding() + 12.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            when (section) {
                null -> {
                    item {
                        Column(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            AgentAvatarContent(agent.name, agent.avatar, Modifier.size(84.dp), onUpdate = { avatar -> update { it.copy(avatar = avatar) } })
                            MochiButton(
                                onClick = { editName = true },
                                style = MochiButtonStyle.Tonal,
                                minHeight = MochiButtonDefaults.IconSizeSmall,
                                contentPadding = MochiButtonDefaults.BarContentPadding,
                            ) {
                                Text(agent.name, style = MaterialTheme.typography.headlineSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                    item {
                        ProfileCard {
                            ProfileSection.entries.forEachIndexed { index, entry ->
                                if (index > 0) MochiHorizontalDivider(Modifier.padding(start = 52.dp))
                                if (entry == ProfileSection.Model) {
                                    ProfileRow(ZeroIcons.Folder, stringResource(R.string.agent_profile_shared_files)) {
                                        showSharedFiles = true
                                    }
                                    MochiHorizontalDivider(Modifier.padding(start = 52.dp))
                                }
                                ProfileRow(entry.icon, stringResource(entry.title)) {
                                    section = entry
                                }
                            }
                        }
                    }
                    item {
                        ProfileCard {
                            ProfileRow(ZeroIcons.Pin, stringResource(if (state.primaryChatAgentId == id) R.string.agent_profile_primary_selected else R.string.agent_profile_primary)) {
                                act { settings.update { it.copy(primaryChatAgentId = id) } }
                            }
                            MochiHorizontalDivider(Modifier.padding(start = 52.dp))
                            ProfileRow(ZeroIcons.Trash, stringResource(R.string.agent_profile_delete), destructive = true) { delete = true }
                        }
                    }
                }
                ProfileSection.Instructions -> item {
                    val extraPrompt = remember(agent.systemPrompt) { agent.systemPrompt.withoutFactoryPrompt() }
                    var instructions by rememberSaveable(id.toString(), extraPrompt) { mutableStateOf(extraPrompt) }
                    PreferenceField(instructions, { instructions = it.take(12000) }, Modifier.fillMaxWidth(),
                        placeholder = { Text(stringResource(R.string.extra_prompt_placeholder)) },
                        label = { Text(stringResource(R.string.agent_profile_instructions)) }, minLines = 5, maxLines = 12)
                    MochiButton(
                        style = MochiButtonStyle.Filled,
                        onClick = { update { it.copy(systemPrompt = instructions) } },
                        enabled = instructions != extraPrompt,
                    ) {
                        Text(stringResource(R.string.agent_profile_save))
                    }
                }
                ProfileSection.Memory -> item {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_use_separate_memory), Modifier.weight(1f))
                        Switch(agent.enableMemory && !agent.useGlobalMemory, { enabled ->
                            update { it.copy(enableMemory = enabled, useGlobalMemory = false) }
                        })
                    }
                    val memoryFlow = remember(id) { memories.getMemoriesOfAssistantFlow(id.toString()) }
                    val records by memoryFlow.collectAsStateWithLifecycle(emptyList())
                    MochiButton(style = MochiButtonStyle.Filled, onClick = { editMemory = null to "" }) { Text(stringResource(R.string.agent_profile_memory_new)) }
                    if (records.isEmpty()) Text(stringResource(R.string.agent_profile_memory_empty), Modifier.padding(vertical = 12.dp))
                    records.forEach { record ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(record.content, Modifier.weight(1f).clickable { editMemory = record.id to record.content }.padding(vertical = 12.dp))
                            IconButton(onClick = { act { memories.deleteOwnedMemory(id.toString(), record.id) } }) {
                                Icon(ZeroIcons.Trash, stringResource(R.string.agent_profile_remove))
                            }
                        }
                    }
                }
                ProfileSection.Automations -> {
                    item("automation-activity") { AutomationActivityChart(agentId = id.toString()) }
                    item {
                        MochiButton(style = MochiButtonStyle.Filled, onClick = { createSchedule = true }) { Text(stringResource(R.string.agent_profile_automation_new)) }
                        if (!notificationsGranted) {
                            MochiButton(
                                onClick = { notifications.launch(Manifest.permission.POST_NOTIFICATIONS) },
                                style = MochiButtonStyle.Tonal,
                                minHeight = MochiButtonDefaults.IconSizeSmall,
                                contentPadding = MochiButtonDefaults.BarContentPadding,
                            ) {
                                Text(stringResource(R.string.agent_profile_allow_notifications))
                            }
                        }
                    }
                    item {
                        val jobFlow = remember(id) { jobs.observeAll().map { rows -> rows.filter { it.assistantId == id.toString() } } }
                        val records by jobFlow.collectAsStateWithLifecycle(emptyList())
                        if (records.isEmpty()) Text(stringResource(R.string.agent_profile_automation_empty))
                        records.forEach { record ->
                            ProfileCard {
                                Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f).clickable { selectedJob = record }.padding(vertical = 14.dp)) {
                                        Text(record.name)
                                        record.nextRunAtMs?.let {
                                            Text(
                                                stringResource(R.string.setting_page_scheduled_jobs_stat_next_run, formatProfileDate(it)),
                                                style = MaterialTheme.typography.bodySmall,
                                            )
                                        }
                                    }
                                    Switch(record.enabled, { enabled -> act {
                                        val latest = jobs.getById(record.id) ?: return@act
                                        val updated = latest.copy(enabled = enabled, nextRunAtMs = null)
                                        require(!enabled || CronJobScheduler.nextRunMs(updated, System.currentTimeMillis()) != null)
                                        jobs.update(updated)
                                        if (enabled) scheduler.schedule(updated) else scheduler.cancel(updated.id)
                                    } })
                                }
                            }
                        }
                    }
                }
                ProfileSection.Model -> {
                    item("agent-bindings") {
                        val model = state.findModelById(agent.chatModelId) ?: state.getCurrentChatModel()
                        ProfileCard {
                            Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_default_reasoning_effort), Modifier.weight(1f))
                                ReasoningButton(model = model, reasoningLevel = agent.reasoningLevel,
                                    onUpdateReasoningLevel = { level -> update { it.copy(reasoningLevel = level) } })
                            }
                            ProfileRow(ZeroIcons.Settings, "本機工具 · ${agent.localTools.size}") { navigator.navigate(Screen.AssistantLocalTool(rawId)) }
                            ProfileRow(ZeroIcons.Puzzle, "MCP 伺服器 · ${agent.mcpServers.size}") { navigator.navigate(Screen.AssistantMcp(rawId)) }
                        }
                    }
                    item {
                        Text(stringResource(R.string.agent_profile_model), style = MaterialTheme.typography.titleMedium)
                        ProfileCard {
                            ProfileRow(ZeroIcons.Brain, stringResource(R.string.agent_profile_default_model), checked = agent.chatModelId == null) {
                                update { it.copy(chatModelId = null, reasoningLevel = me.rerere.ai.core.ReasoningLevel.AUTO) }
                            }
                        }
                    }
                    items(
                        state.providers.filter { it.enabled }
                            .flatMap { it.models }
                            .filter { it.matchesPickerType(ModelType.CHAT) }
                            .distinctBy { it.id },
                        key = { it.id.toString() },
                    ) { model ->
                        ProfileCard {
                            ProfileRow(ZeroIcons.Chip, model.displayName.ifBlank { model.modelId }, checked = agent.chatModelId == model.id) {
                                update { it.copy(chatModelId = model.id, reasoningLevel = me.rerere.ai.core.ReasoningLevel.AUTO) }
                            }
                        }
                    }
                    item {
                    }
                }
            }
        }
    }

    if (showSharedFiles) sharedConversation?.let { conversation ->
        ChatSharedFilesSheet(conversation, onDismiss = { showSharedFiles = false })
    }
    if (editName) ProfileTextDialog(R.string.agent_profile_name, agent.name, 80, { editName = false }) { value ->
        update { it.copy(name = value) }
        editName = false
    }
    editMemory?.let { (memoryId, original) ->
        ProfileTextDialog(R.string.assistant_page_tab_memory, original, 4000, { editMemory = null }) { value ->
            act { if (memoryId == null) memories.addMemory(id.toString(), value) else memories.updateContent(memoryId, value) }
            editMemory = null
        }
    }
    if (delete) AlertDialog(
        onDismissRequest = { delete = false }, title = { Text(stringResource(R.string.agent_profile_delete)) },
        text = { Text(stringResource(R.string.agent_profile_delete_body, agent.name)) },
        confirmButton = { MochiButton(
            onClick = {
            act {
                jobs.getAll().filter { it.assistantId == id.toString() }.forEach { job ->
                    jobs.deleteById(job.id)
                    scheduler.cancelIncludingManual(job.id)
                }
                settings.update { current -> current.copy(
                    assistants = current.assistants.filterNot { it.id == id },
                    primaryChatAgentId = current.primaryChatAgentId.takeUnless { it == id },
                ) }
                onBack()
            }
            delete = false
        },
            style = MochiButtonStyle.Tonal,
            minHeight = MochiButtonDefaults.IconSizeSmall,
            contentPadding = MochiButtonDefaults.BarContentPadding,
        ) { Text(stringResource(R.string.agent_profile_remove), color = MaterialTheme.colorScheme.error) } },
        dismissButton = { MochiButton(
            onClick = { delete = false },
            style = MochiButtonStyle.Tonal,
            minHeight = MochiButtonDefaults.IconSizeSmall,
            contentPadding = MochiButtonDefaults.BarContentPadding,
        ) { Text(stringResource(R.string.agent_profile_cancel)) } },
    )
    if (createSchedule || editingSchedule != null) {
        val original = editingSchedule
        val close = { createSchedule = false; editingSchedule = null }
        NewAgentScheduleDialog(id, original, onDismiss = close) { job ->
            act {
                val revision = if (original == null) job else job.copy(id = original.id, enabled = original.enabled)
                jobs.upsert(revision)
                if (revision.enabled) scheduler.schedule(revision)
                close()
            }
        }
    }
    selectedJob?.let { job ->
        var history by remember(job.id) { mutableStateOf(emptyList<ScheduledJobRunEntity>()) }
        LaunchedEffect(job.id) { history = runs.getRecent(job.id, 10) }
        AlertDialog(
            onDismissRequest = { selectedJob = null }, title = { Text(job.name) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    job.prompt?.let { Text(it, maxLines = 3, overflow = TextOverflow.Ellipsis) }
                    if (job.mode == "llm") MochiButton(
                        onClick = { editingSchedule = job; selectedJob = null },
                        style = MochiButtonStyle.Tonal,
                        minHeight = MochiButtonDefaults.IconSizeSmall,
                        contentPadding = MochiButtonDefaults.BarContentPadding,
                    ) {
                        Text(stringResource(R.string.agent_profile_edit_automation))
                    }
                    Text(stringResource(R.string.agent_profile_automation_history))
                    if (history.isEmpty()) Text(stringResource(R.string.agent_profile_automation_no_runs))
                    history.take(5).forEach { run ->
                        val seconds = (run.finishedAtMs ?: run.startedAtMs).minus(run.startedAtMs).coerceAtLeast(0L) / 1000L
                        val outcome = when (run.outcome) {
                            "success" -> R.string.agent_profile_run_success
                            "running" -> R.string.agent_profile_run_running
                            "failed" -> R.string.agent_profile_run_failed
                            "timed_out" -> R.string.agent_profile_run_timed_out
                            "skipped_catchup", "concurrent_skip" -> R.string.agent_profile_run_skipped
                            "process_killed_replay" -> R.string.agent_profile_run_interrupted
                            else -> R.string.agent_profile_run_unknown
                        }
                        Text(
                            stringResource(
                                R.string.agent_profile_run_entry,
                                formatProfileDate(run.startedAtMs),
                                stringResource(outcome),
                                seconds,
                            ),
                            style = MaterialTheme.typography.bodySmall,
                        )
                        run.errorMessage?.let { Text(it, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                    }
                }
            },
            confirmButton = { MochiButton(
                onClick = { act { scheduler.triggerNow(job.id); selectedJob = null } },
                style = MochiButtonStyle.Tonal,
                minHeight = MochiButtonDefaults.IconSizeSmall,
                contentPadding = MochiButtonDefaults.BarContentPadding,
            ) {
                Text(stringResource(R.string.agent_profile_automation_test))
            } },
            dismissButton = { MochiButton(
                onClick = { act {
                jobs.deleteById(job.id)
                scheduler.cancelIncludingManual(job.id)
                selectedJob = null
            } },
                style = MochiButtonStyle.Tonal,
                minHeight = MochiButtonDefaults.IconSizeSmall,
                contentPadding = MochiButtonDefaults.BarContentPadding,
            ) { Text(stringResource(R.string.agent_profile_remove), color = MaterialTheme.colorScheme.error) } },
        )
    }
}


@Composable
private fun ProfileCard(content: @Composable () -> Unit) {
    val shape = mochiRoundedShape(22.dp)
    MochiSurface(Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape),
        shape = shape, color = MaterialTheme.colorScheme.surfaceContainer) {
        Column { content() }
    }
}

@Composable
private fun ProfileRow(icon: ImageVector, name: String, checked: Boolean = false, destructive: Boolean = false, onClick: () -> Unit) {
    val tint = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 17.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(icon, null, Modifier.size(22.dp), tint = tint)
        Text(name, Modifier.weight(1f), color = if (destructive) tint else MaterialTheme.colorScheme.onSurface,
            maxLines = 2, overflow = TextOverflow.Ellipsis)
        Icon(if (checked) ZeroIcons.Check else ZeroIcons.Next, null, Modifier.size(18.dp), tint = tint)
    }
}

@Composable
private fun ProfileTextDialog(title: Int, value: String, limit: Int, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf(value) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text(stringResource(title)) },
        text = { PreferenceField(text, { text = it.take(limit) }, singleLine = limit <= 80) },
        confirmButton = { MochiButton(
            style = MochiButtonStyle.Filled,
            enabled = text.isNotBlank(),
            onClick = { onSave(text.trim()) },
        ) { Text(stringResource(R.string.agent_profile_save)) } },
        dismissButton = { MochiButton(
            onClick = onDismiss,
            style = MochiButtonStyle.Tonal,
            minHeight = MochiButtonDefaults.IconSizeSmall,
            contentPadding = MochiButtonDefaults.BarContentPadding,
        ) { Text(stringResource(R.string.agent_profile_cancel)) } })
}

@Composable
internal fun NewAgentScheduleDialog(
    id: Uuid, original: ScheduledJobEntity?, onDismiss: () -> Unit,
    presetName: String = "", presetTime: String = "", presetTask: String = "",
    onSave: (ScheduledJobEntity) -> Unit,
) {
    val (initialKind, initialTime) = remember(original) { agentScheduleForm(original) }
    var title by rememberSaveable { mutableStateOf(original?.name ?: presetName) }
    var time by rememberSaveable { mutableStateOf(presetTime.ifBlank { initialTime }) }
    var prompt by rememberSaveable { mutableStateOf(original?.prompt ?: presetTask) }
    var kind by rememberSaveable { mutableStateOf(initialKind) }
    var invalid by rememberSaveable { mutableStateOf(false) }
    val kindOptions = listOf("daily" to R.string.agent_profile_daily, "weekly" to R.string.agent_profile_weekly,
        "interval" to R.string.agent_profile_interval, "once" to R.string.agent_profile_once)
    AlertDialog(onDismissRequest = onDismiss,
        title = { Text(stringResource(if (original == null) R.string.agent_profile_automation_new else R.string.agent_profile_edit_automation)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PreferenceField(title, { title = it.take(80) }, label = { Text(stringResource(R.string.agent_profile_name)) }, singleLine = true)
                kindOptions.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { (value, label) ->
                            MochiButton(
                                onClick = { if (kind != value) { kind = value; time = ""; invalid = false } },
                                modifier = Modifier.semantics { this.selected = kind == value },
                                style = if (kind == value) MochiButtonStyle.Filled else MochiButtonStyle.Tonal,
                                minHeight = MochiButtonDefaults.IconSizeSmall,
                                contentPadding = MochiButtonDefaults.BarContentPadding,
                            ) { Text(stringResource(label)) }
                        }
                    }
                }
                val example = when (kind) {
                    "weekly" -> "MON 08:30"
                    "interval" -> "2h"
                    "once" -> "2027-01-01T08:30:00+08:00"
                    else -> "08:30"
                }
                PreferenceField(time, { time = it; invalid = false }, label = { Text(stringResource(R.string.agent_run_time)) }, placeholder = { Text(example) }, isError = invalid, singleLine = true,
                    supportingText = if (invalid) { { Text(stringResource(R.string.agent_profile_timing_invalid)) } } else null)
                PreferenceField(prompt, { prompt = it.take(4000) }, label = { Text(stringResource(R.string.agent_profile_automation_prompt)) }, maxLines = 3)
            }
        },
        confirmButton = { MochiButton(
            style = MochiButtonStyle.Filled,
            enabled = title.isNotBlank() && time.isNotBlank() && prompt.isNotBlank(),
            onClick = {
            runCatching { createAgentScheduledJob(id, title, kind, time.trim(), prompt) }
                .onSuccess(onSave).onFailure { invalid = true }
        },
        ) { Text(stringResource(R.string.agent_profile_save)) } },
        dismissButton = { MochiButton(
            onClick = onDismiss,
            style = MochiButtonStyle.Tonal,
            minHeight = MochiButtonDefaults.IconSizeSmall,
            contentPadding = MochiButtonDefaults.BarContentPadding,
        ) { Text(stringResource(R.string.agent_profile_cancel)) } })
}

private fun agentScheduleForm(job: ScheduledJobEntity?): Pair<String, String> {
    if (job?.scheduleType == "once") return "once" to (job.atUnixMs?.let { Instant.ofEpochMilli(it).toString() }.orEmpty())
    if (job?.scheduleType == "agent_interval") return "interval" to (job.intervalSeconds?.div(3600)?.let { "${it}h" }.orEmpty())
    val fields = job?.cronExpression?.trim()?.split(' ')
    if (fields?.size == 5 && fields[2] == "*" && fields[3] == "*") {
        val hour = fields[1].toIntOrNull()
        val minute = fields[0].toIntOrNull()
        if (hour != null && minute != null && hour in 0..23 && minute in 0..59) {
            val time = "${hour.toString().padStart(2, '0')}:${minute.toString().padStart(2, '0')}"
            if (fields[4] == "*") return "daily" to time
            if (fields[4] in setOf("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN")) {
                return "weekly" to "${fields[4]} $time"
            }
        }
    }
    return "daily" to ""
}



private fun formatProfileDate(millis: Long): String = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
    .withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(millis))
