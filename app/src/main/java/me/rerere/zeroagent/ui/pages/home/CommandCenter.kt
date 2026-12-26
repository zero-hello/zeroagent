package me.rerere.zeroagent.ui.pages.home
import ui.feice.mochi.basic.MochiRadioButton
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiButtonDefaults
import app.zeroagent.mochi.mochiRoundedShape
import ui.feice.mochi.shape.MochiCapsule


import me.rerere.zeroagent.R
import androidx.compose.ui.res.stringResource
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkQuery
import me.rerere.zeroagent.service.CronJobWorker
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import me.rerere.zeroagent.Screen
import me.rerere.zeroagent.data.ai.mcp.McpManager
import me.rerere.zeroagent.data.ai.mcp.McpStatus
import me.rerere.zeroagent.data.ai.tools.LocalToolOption
import me.rerere.zeroagent.data.datastore.Settings
import me.rerere.zeroagent.data.db.entity.ScheduledJobEntity
import me.rerere.zeroagent.data.groups.AgentGroup
import me.rerere.zeroagent.data.groups.GroupMode
import me.rerere.zeroagent.ui.pages.chat.title
import me.rerere.zeroagent.data.model.Assistant
import me.rerere.zeroagent.data.repository.ScheduledJobRepository
import me.rerere.zeroagent.data.repository.ScheduledJobRunRepository
import me.rerere.zeroagent.service.CronJobScheduler
import me.rerere.zeroagent.ui.components.ui.Switch
import me.rerere.zeroagent.ui.mochi.ContentSheet
import me.rerere.zeroagent.ui.context.LocalNavController
import me.rerere.zeroagent.ui.mochi.AutomationActivityChart
import me.rerere.zeroagent.ui.mochi.ZeroIcons
import me.rerere.zeroagent.ui.mochi.GlossyBadge
import me.rerere.zeroagent.ui.mochi.PanelKind
import me.rerere.zeroagent.ui.mochi.RoutePanel
import me.rerere.zeroagent.ui.pages.assistant.detail.NewAgentScheduleDialog
import org.koin.compose.koinInject
import java.time.ZoneId

internal enum class ExpertPreset(val titleResource: Int, val role: String, val tools: List<LocalToolOption>) {
    Ops(R.string.chrome_ops, "檢查裝置健康、可用空間與系統資源", listOf(LocalToolOption.DeviceDiagnostics, LocalToolOption.StorageInfo)),
    Personal(R.string.chrome_personal, "規劃每日重點、行程與定時提醒", listOf(LocalToolOption.CronJobs)),
    Debug(R.string.chrome_debug, "分析程式碼、錯誤堆疊與執行環境", listOf(LocalToolOption.DeviceDiagnostics)),
}

internal enum class SchedulePreset(val labelResource: Int, val time: String, val task: String) {
    Brief(R.string.chrome_brief, "08:30", "整理今天的待辦與重要提醒，列出三項優先行動。"),
    Status(R.string.chrome_status, "12:00", "檢查目前裝置的記憶體、電池溫度與剩餘儲存空間，摘要異常。"),
    Reminder(R.string.chrome_reminder, "18:00", "提醒我確認今天未完成的事項。"),
}

internal fun nextCommandJob(jobs: List<ScheduledJobEntity>): ScheduledJobEntity? =
    jobs.filter { it.enabled }.minByOrNull { it.nextRunAtMs ?: Long.MAX_VALUE } ?: jobs.firstOrNull()

internal fun commandCountdown(next: Long?, now: Long): String {
    if (next == null) return "等待排程"
    if (next <= now) return "即將執行"
    val minutes = 1L + (next - now - 1L) / 60_000L
    return when {
        minutes >= 1440 -> "${minutes / 1440} 天 ${minutes % 1440 / 60} 小時後"
        minutes >= 60 -> "${minutes / 60} 小時 ${minutes % 60} 分後"
        else -> "$minutes 分鐘後"
    }
}

/** Keep the click and accessibility node inside the lazy row so scrolling wins over tap slop. */
@Composable
internal fun CommandCard(
    modifier: Modifier,
    shape: Shape = MochiCapsule,
    onClick: () -> Unit,
    content: @Composable BoxScope.() -> Unit,
) {
    RoutePanel(modifier, onClick = onClick,
        shape = shape, role = PanelKind.Card, content = content)
}

@Composable
internal fun TeamCreateCard(modifier: Modifier, onCreate: () -> Unit) {
    CommandCard(modifier.heightIn(min = 154.dp), shape = mochiRoundedShape(22.dp), onClick = onCreate) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(ZeroIcons.Add, null, Modifier.size(32.dp), tint = MaterialTheme.colorScheme.primary)
            Text(stringResource(R.string.ui_create_expert), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleSmall)
        }
    }
}

@Composable
internal fun TeamJoinCard(agentCount: Int, onCreateAgent: () -> Unit, onGroup: () -> Unit) {
    val enough = agentCount >= 2
    CommandCard(Modifier.fillMaxWidth(), shape = mochiRoundedShape(22.dp), onClick = if (enough) onGroup else onCreateAgent) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(ZeroIcons.Chat, null, tint = MaterialTheme.colorScheme.primary)
            Column(Modifier.weight(1f)) {
                Text(if (enough) stringResource(R.string.chrome_quick_group) else stringResource(R.string.chrome_add_experts), style = MaterialTheme.typography.titleSmall)
                Text(stringResource(R.string.ui_delegate_tasks_consult_multiple_models_or_pass), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(ZeroIcons.Next, null, Modifier.size(16.dp))
        }
    }
}

@Composable
internal fun CommandGroupModePicker(
    group: AgentGroup, saving: Boolean, onDismiss: () -> Unit, onSelect: (GroupMode) -> Unit,
) {
    ContentSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp)) {
            Text(group.name, style = MaterialTheme.typography.titleLarge)
            Text(stringResource(R.string.ui_use_collaboration_mode_on_the_next_message), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            GroupMode.entries.forEach { mode ->
                Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable(enabled = !saving) {
                    if (group.mode == mode) onDismiss() else onSelect(mode)
                }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MochiRadioButton(selected = group.mode == mode, onClick = null)
                    Text(mode.title)
                }
            }
        }
    }
}

@Composable
internal fun ExtensionStatus(settings: Settings) {
    val navigator = LocalNavController.current
    val connected = if (settings.mcpServers.isEmpty()) 0 else {
        val manager: McpManager = koinInject()
        val statuses by manager.syncingStatus.collectAsStateWithLifecycle()
        settings.mcpServers.count { statuses[it.id] == McpStatus.Connected }
    }
    val skills = remember(settings.assistants) { settings.assistants.flatMap { it.enabledSkills }.distinct().size }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.ui_extensions), style = MaterialTheme.typography.titleLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            CommandCard(Modifier.weight(1f).heightIn(min = 48.dp), onClick = { navigator.navigate(Screen.SettingMcp) }) {
                Row(Modifier.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    GlossyBadge(ZeroIcons.Box, 24.dp)
                    Text(stringResource(R.string.ui_mcp_connected, connected), style = MaterialTheme.typography.labelMedium)
                }
            }
            CommandCard(Modifier.weight(1f).heightIn(min = 48.dp), onClick = { navigator.navigate(Screen.Skills) }) {
                Row(Modifier.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    GlossyBadge(ZeroIcons.Puzzle, 24.dp)
                    Text(stringResource(R.string.ui_skills_enabled, skills), style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
internal fun CommandSchedulePanel(
    schedules: List<ScheduledJobEntity>, agents: List<Assistant>, onFailure: () -> Unit,
) {
    val navigator = LocalNavController.current
    val context = LocalContext.current.applicationContext
    val active = if (schedules.isEmpty()) 0 else {
        val running by remember(context) {
            val query = WorkQuery.Builder.fromTags(listOf(CronJobWorker::class.java.name))
                .addStates(listOf(WorkInfo.State.RUNNING)).build()
            WorkManager.getInstance(context).getWorkInfosFlow(query)
        }.collectAsStateWithLifecycle(emptyList())
        running.size
    }
    val runs: ScheduledJobRunRepository = koinInject()
    val repository: ScheduledJobRepository = koinInject()
    val scheduler: CronJobScheduler = koinInject()
    val scope = rememberCoroutineScope()
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
            while (true) { now = System.currentTimeMillis(); delay(30_000) }
        }
    }
    val zone = ZoneId.systemDefault()
    val today = java.time.Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    val starts by remember(runs, today, zone) {
        runs.observeStartTimes(null, today.minusDays(6).atStartOfDay(zone).toInstant().toEpochMilli(),
            today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli())
    }.collectAsStateWithLifecycle(emptyList())
    val next = remember(schedules) { nextCommandJob(schedules) }
    var expanded by rememberSaveable { mutableStateOf(false) }
    var template by rememberSaveable { mutableStateOf<SchedulePreset?>(null) }
    var busy by remember { mutableStateOf(false) }
    val hasActivity = next != null || starts.isNotEmpty() || active > 0
    fun change(job: ScheduledJobEntity, enable: Boolean?) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                val current = repository.getById(job.id) ?: return@launch
                when (enable) {
                    null -> if (current.enabled) scheduler.triggerNow(current.id)
                    true -> {
                        val updated = current.copy(enabled = true, nextRunAtMs = null)
                        require(CronJobScheduler.nextRunMs(updated, System.currentTimeMillis()) != null)
                        scheduler.schedule(updated)
                    }
                    false -> {
                        repository.update(current.copy(enabled = false, nextRunAtMs = null))
                        scheduler.cancel(current.id)
                    }
                }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { onFailure() }
            finally { busy = false }
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        CommandCard(Modifier.fillMaxWidth().heightIn(min = 48.dp), onClick = {
            if (hasActivity) expanded = !expanded else navigator.navigate(Screen.SettingScheduledJobs)
        }) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(ZeroIcons.Clock, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                Text(if (next == null) stringResource(R.string.chrome_no_tasks) else "${schedules.count { it.enabled }} 項排程啟用中", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                Text(if (active > 0) "$active 項執行中" else "7 天 · ${starts.size} 次", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Icon(if (!hasActivity) ZeroIcons.Next else if (expanded) ZeroIcons.Up else ZeroIcons.Down, null, Modifier.size(16.dp))
            }
        }
        if (next != null) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f).clickable { navigator.navigate(Screen.ScheduledJobDetail(next.id)) }.padding(vertical = 8.dp)) {
                    Text(next.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(if (next.enabled) commandCountdown(next.nextRunAtMs, now) else stringResource(R.string.chrome_paused), style = MaterialTheme.typography.bodySmall)
                }
                MochiButton(
                    enabled = next.enabled && !busy,
                    onClick = { change(next, null) },
                    style = MochiButtonStyle.Tonal,
                    minHeight = MochiButtonDefaults.IconSizeSmall,
                    contentPadding = MochiButtonDefaults.BarContentPadding,
                ) { Text(stringResource(R.string.ui_run_now)) }
                Switch(next.enabled, { if (!busy) change(next, it) })
            }
        } else if (agents.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SchedulePreset.entries.forEach { item ->
                    CommandCard(Modifier.weight(1f).heightIn(min = 44.dp), onClick = { template = item }) {
                        Text(stringResource(item.labelResource), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
        AnimatedVisibility(expanded && hasActivity) {
            Column {
                if (starts.isNotEmpty()) AutomationActivityChart()
                MochiButton(
                    onClick = { navigator.navigate(Screen.SettingScheduledJobs) },
                    style = MochiButtonStyle.Tonal,
                    minHeight = MochiButtonDefaults.IconSizeSmall,
                    contentPadding = MochiButtonDefaults.BarContentPadding,
                ) { Text(stringResource(R.string.ui_all_scheduled_tasks_and_runs)) }
            }
        }
    }
    template?.let { preset -> agents.firstOrNull()?.let { agent ->
        CommandNewSchedule(agent, preset, { template = null }, onFailure)
    } }
}

@Composable
private fun CommandNewSchedule(agent: Assistant, preset: SchedulePreset?, onDismiss: () -> Unit, onFailure: () -> Unit) {
    val repository: ScheduledJobRepository = koinInject()
    val scheduler: CronJobScheduler = koinInject()
    val scope = rememberCoroutineScope()
    var saving by remember { mutableStateOf(false) }
    NewAgentScheduleDialog(agent.id, null, onDismiss = { if (!saving) onDismiss() },
        presetName = preset?.let { stringResource(it.labelResource) }.orEmpty(), presetTime = preset?.time.orEmpty(), presetTask = preset?.task.orEmpty()) { job ->
        if (!saving) {
            saving = true
            scope.launch {
                try {
                    // A navigation or list disposal between these calls must not leave an unscheduled row.
                    kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) {
                        repository.upsert(job)
                        try {
                            scheduler.schedule(job)
                        } catch (e: Exception) {
                            repository.update(job.copy(enabled = false, nextRunAtMs = null))
                            throw e
                        }
                    }
                    onDismiss()
                } catch (e: CancellationException) { throw e }
                catch (_: Exception) { onFailure() }
                finally { saving = false }
            }
        }
    }
}

@Composable
internal fun CommandSchedulePicker(agents: List<Assistant>, onDismiss: () -> Unit, onCreateAgent: () -> Unit, onFailure: () -> Unit) {
    val navigator = LocalNavController.current
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    val owner = agents.firstOrNull { it.id.toString() == selected }
    if (owner != null) {
        CommandNewSchedule(owner, null, onDismiss, onFailure)
        return
    }
    ContentSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.ui_add_schedule_or_workflow), style = MaterialTheme.typography.titleLarge)
            MochiButton(
                onClick = { onDismiss(); navigator.navigate(Screen.SettingWorkflows) },
                style = MochiButtonStyle.Tonal,
                minHeight = MochiButtonDefaults.IconSizeSmall,
                contentPadding = MochiButtonDefaults.BarContentPadding,
            ) { Text(stringResource(R.string.ui_create_workflow)) }
            Text(stringResource(R.string.ui_choose_an_expert_to_run_the_schedule), style = MaterialTheme.typography.titleSmall)
            agents.forEach { agent -> MochiButton(
                onClick = { selected = agent.id.toString() },
                style = MochiButtonStyle.Tonal,
                minHeight = MochiButtonDefaults.IconSizeSmall,
                contentPadding = MochiButtonDefaults.BarContentPadding,
            ) { Text(agent.name) } }
            if (agents.isEmpty()) MochiButton(
                onClick = onCreateAgent,
                style = MochiButtonStyle.Tonal,
                minHeight = MochiButtonDefaults.IconSizeSmall,
                contentPadding = MochiButtonDefaults.BarContentPadding,
            ) { Text(stringResource(R.string.ui_create_expert)) }
        }
    }
}
