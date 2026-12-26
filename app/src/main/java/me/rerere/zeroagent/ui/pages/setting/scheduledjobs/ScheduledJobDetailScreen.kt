package me.rerere.zeroagent.ui.pages.setting.scheduledjobs

import app.zeroagent.mochi.mochiRoundedShape

import ui.feice.mochi.navigation.MochiTitleBar
import ui.feice.mochi.effect.glass.LocalMochiBackdrop
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiButtonDefaults


import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState

import me.rerere.zeroagent.ui.mochi.Notice

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import me.rerere.zeroagent.ui.mochi.ActionDialog as AlertDialog
import ui.feice.mochi.basic.MochiButton as Button
import androidx.compose.material3.MaterialTheme
import me.rerere.zeroagent.ui.mochi.RouteScaffold as Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import me.rerere.zeroagent.R
import me.rerere.zeroagent.Screen
import me.rerere.zeroagent.data.db.entity.ScheduledJobEntity
import me.rerere.zeroagent.data.db.entity.ScheduledJobRunEntity
import me.rerere.zeroagent.ui.components.nav.BackButton
import me.rerere.zeroagent.ui.context.LocalNavController
import me.rerere.zeroagent.ui.theme.CustomColors
import me.rerere.zeroagent.utils.base64Encode
import me.rerere.zeroagent.utils.formatRelativeAgo
import me.rerere.zeroagent.utils.plus
import org.koin.androidx.compose.koinViewModel

@Composable
fun ScheduledJobDetailScreen(
    jobId: String,
    vm: ScheduledJobsViewModel = koinViewModel(),
) {
    val nav = LocalNavController.current
    val ctx = LocalContext.current
    val localizedResources = androidx.compose.ui.platform.LocalResources.current
    val scope = rememberCoroutineScope()

    val snackbarHostState = remember { SnackbarHostState() }

    var job by remember { mutableStateOf<ScheduledJobEntity?>(null) }
    var history by remember { mutableStateOf<List<ScheduledJobRunEntity>>(emptyList()) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showRunConfirm by remember(jobId) { mutableStateOf(false) }
    var requestingRun by remember(jobId) { mutableStateOf(false) }

    LaunchedEffect(jobId) {
        job = vm.get(jobId)
        history = vm.history(jobId)
    }

    val current = job
    if (current == null) {
        Scaffold(
            topBar = {
                MochiTitleBar(
                    title = stringResource(R.string.setting_page_scheduled_jobs),
                    backdrop = LocalMochiBackdrop.current,
                    navigationIcon = { BackButton() },
                )
            },
            containerColor = CustomColors.topBarColors.containerColor,
        ) { padding ->
            Column(modifier = Modifier.padding(padding).fillMaxSize()) {
                Text(
                    text = stringResource(R.string.setting_page_scheduled_jobs_empty),
                    modifier = Modifier.padding(16.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        return
    }

    if (showRunConfirm) {
        AlertDialog(
            onDismissRequest = { showRunConfirm = false },
            title = { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_run_now_365, current.name)) },
            text = {
                Text(if (current.mode == "direct") {
                    "將執行此排程的工具清單。需要逐次確認的工具無法在背景執行。"
                } else {
                    "將把此排程的提示送給助理設定的模型。若使用付費服務，這次執行可能產生費用。"
                })
            },
            confirmButton = {
                MochiButton(
                    onClick = {
                    showRunConfirm = false
                    requestingRun = true
                    scope.launch {
                        try {
                            val outcome = vm.runNow(current.id)
                            history = vm.history(current.id)
                            job = vm.get(current.id)
                            val message = when (outcome) {
                                ScheduledJobsViewModel.RunNowOutcome.Fired -> R.string.setting_page_scheduled_jobs_run_now_fired
                                ScheduledJobsViewModel.RunNowOutcome.Disabled -> R.string.setting_page_scheduled_jobs_run_now_disabled
                                ScheduledJobsViewModel.RunNowOutcome.NotFound -> R.string.setting_page_scheduled_jobs_run_now_not_found
                            }
                            snackbarHostState.showSnackbar(localizedResources.getString(message))
                        } finally {
                            requestingRun = false
                        }
                    }
                },
                    style = MochiButtonStyle.Tonal,
                    minHeight = MochiButtonDefaults.IconSizeSmall,
                    contentPadding = MochiButtonDefaults.BarContentPadding,
                ) { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_run_now_366)) }
            },
            dismissButton = { MochiButton(
                onClick = { showRunConfirm = false },
                style = MochiButtonStyle.Tonal,
                minHeight = MochiButtonDefaults.IconSizeSmall,
                contentPadding = MochiButtonDefaults.BarContentPadding,
            ) { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_cancel)) } },
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(stringResource(R.string.setting_page_scheduled_jobs_delete_confirm_title)) },
            text = { Text(stringResource(R.string.setting_page_scheduled_jobs_delete_confirm_body)) },
            confirmButton = {
                MochiButton(
                    onClick = {
                    showDeleteConfirm = false
                    vm.delete(current.id) { nav.popBackStack() }
                },
                    style = MochiButtonStyle.Tonal,
                    minHeight = MochiButtonDefaults.IconSizeSmall,
                    contentPadding = MochiButtonDefaults.BarContentPadding,
                ) {
                    Text(
                        stringResource(R.string.setting_page_scheduled_jobs_delete_confirm_yes),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                MochiButton(
                    onClick = { showDeleteConfirm = false },
                    style = MochiButtonStyle.Tonal,
                    minHeight = MochiButtonDefaults.IconSizeSmall,
                    contentPadding = MochiButtonDefaults.BarContentPadding,
                ) {
                    Text(stringResource(R.string.setting_page_scheduled_jobs_delete_confirm_no))
                }
            },
        )
    }

    Scaffold(
        topBar = {
            MochiTitleBar(
                title = current.name,
                backdrop = LocalMochiBackdrop.current,
                navigationIcon = { BackButton() },
            )
        },
        // Sticky bottom bar so Run-now / Edit / Delete stay reachable as history grows.
        bottomBar = {
            me.rerere.zeroagent.ui.mochi.ActionDock {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                ) {
                    Button(enabled = !requestingRun, onClick = { showRunConfirm = true }) {
                        Text(stringResource(R.string.setting_page_scheduled_jobs_run_now))
                    }
                    MochiButton(
                        onClick = {
                        nav.navigate(
                            Screen.Chat(
                                id = kotlin.uuid.Uuid.random().toString(),
                                text = localizedResources.getString(
                                    R.string.setting_page_scheduled_jobs_edit_prefill,
                                    current.name,
                                ).base64Encode(),
                            )
                        )
                    },
                        style = MochiButtonStyle.Tonal,
                        minHeight = MochiButtonDefaults.IconSizeSmall,
                        contentPadding = MochiButtonDefaults.BarContentPadding,
                    ) {
                        Text(stringResource(R.string.setting_page_scheduled_jobs_edit))
                    }
                    MochiButton(
                        onClick = { showDeleteConfirm = true },
                        style = MochiButtonStyle.Tonal,
                        minHeight = MochiButtonDefaults.IconSizeSmall,
                        contentPadding = MochiButtonDefaults.BarContentPadding,
                    ) {
                        Text(
                            stringResource(R.string.setting_page_scheduled_jobs_delete),
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        },
        snackbarHost = { me.rerere.zeroagent.ui.components.ui.TopSnackbar(snackbarHostState) },

        containerColor = CustomColors.topBarColors.containerColor,
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = innerPadding + PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            current.description?.takeIf { it.isNotBlank() }?.let { desc ->
                item {
                    SectionHeader(stringResource(R.string.setting_page_scheduled_jobs_section_description))
                    Text(desc, style = MaterialTheme.typography.bodyMedium)
                }
            }
            item {
                SectionHeader(stringResource(R.string.setting_page_scheduled_jobs_section_schedule))
                Text(summariseSchedule(current))
                current.timezone?.takeIf { it.isNotBlank() }?.let {
                    Text(
                        stringResource(R.string.setting_page_scheduled_jobs_schedule_tz, it),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                current.startAtUnixMs?.let {
                    Text(
                        stringResource(R.string.setting_page_scheduled_jobs_schedule_starts, formatAbsoluteForDetail(it)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                current.endAtUnixMs?.let {
                    Text(
                        stringResource(R.string.setting_page_scheduled_jobs_schedule_ends, formatAbsoluteForDetail(it)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            item {
                SectionHeader(stringResource(R.string.setting_page_scheduled_jobs_section_what_runs))
                Text(modeLabel(current))
                if (current.mode == "llm") {
                    current.prompt?.takeIf { it.isNotBlank() }?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier
                                .padding(top = 6.dp)
                                .fillMaxWidth()
                                .background(
                                    MaterialTheme.colorScheme.surfaceVariant,
                                    mochiRoundedShape(8.dp),
                                )
                                .padding(8.dp),
                        )
                    }
                } else {
                    val actions = remember(current.actionsJson) { parseActions(current.actionsJson) }
                    if (actions.isEmpty()) {
                        Text(
                            stringResource(R.string.setting_page_scheduled_jobs_no_actions),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(top = 6.dp),
                        ) {
                            actions.forEachIndexed { idx, a -> ActionRow(idx + 1, a) }
                        }
                    }
                }
            }
            item {
                SectionHeader(stringResource(R.string.setting_page_scheduled_jobs_section_stats))
                StatsBlock(current)
            }
            item {
                SectionHeader(stringResource(R.string.setting_page_scheduled_jobs_section_history))
                if (history.isEmpty()) {
                    Text(stringResource(R.string.setting_page_scheduled_jobs_history_empty))
                } else {
                    val rel = relativeStrings()
                    val nowMs by rememberTickingNowMs()
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        for (r in history) {
                            val ago = formatRelativeAgo(r.startedAtMs, nowMs, rel)
                            val line = "$ago — ${r.outcome}" +
                                (r.errorMessage?.let { " — ${it.take(60)}" } ?: "")
                            Text(line, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            // Run now / Edit / Delete moved to the Scaffold's bottomBar so they stay
            // pinned and visible regardless of how long the history grows.
        }
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(bottom = 4.dp),
    )
}

private data class ParsedAction(val tool: String, val argsBlock: String)

/**
 * Parse the actions JSON the LLM stored. We don't ship the LLM's WorkflowAction model
 * here — the cron-jobs side stores raw JSON — so we render it best-effort: tool name on
 * the header line, args dump in a "show args" expand.
 */
private fun parseActions(actionsJson: String?): List<ParsedAction> {
    if (actionsJson.isNullOrBlank()) return emptyList()
    return runCatching {
        val arr = Json.parseToJsonElement(actionsJson) as? JsonArray ?: return emptyList()
        arr.mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            val tool = obj["tool"]?.jsonPrimitive?.content ?: return@mapNotNull null
            val args = obj["args"]?.toString().orEmpty()
            ParsedAction(tool, args)
        }
    }.getOrDefault(emptyList())
}

@Composable
private fun ActionRow(index: Int, action: ParsedAction) {
    var expanded by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                MaterialTheme.colorScheme.surfaceVariant,
                mochiRoundedShape(8.dp),
            )
            .padding(8.dp),
    ) {
        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Text("$index. ", style = MaterialTheme.typography.bodyMedium)
            Text(
                action.tool,
                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
            )
        }
        if (action.argsBlock.isNotBlank() && action.argsBlock != "{}") {
            val expandActionLabel = if (expanded) stringResource(R.string.code_block_collapse) else stringResource(R.string.code_block_expand)
            MochiButton(
                onClick = { expanded = !expanded },
                modifier = Modifier.semantics {
                    contentDescription = "$index. ${action.tool} ($expandActionLabel)"
                },
                style = MochiButtonStyle.Tonal,
                minHeight = MochiButtonDefaults.IconSizeSmall,
                contentPadding = MochiButtonDefaults.BarContentPadding,
            ) {
                Text(
                    if (expanded) stringResource(R.string.setting_page_scheduled_jobs_hide_args)
                    else stringResource(R.string.setting_page_scheduled_jobs_show_args),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            if (expanded) {
                Text(
                    action.argsBlock,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun StatsBlock(job: ScheduledJobEntity) {
    val rel = relativeStrings()
    val nowMs by rememberTickingNowMs()
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        val lastRun = job.lastRunAtMs?.let {
            stringResource(
                R.string.setting_page_scheduled_jobs_stat_last_run,
                formatRelativeAgo(it, nowMs, rel),
            )
        } ?: stringResource(R.string.setting_page_scheduled_jobs_stat_last_run_never)
        Text(lastRun, style = MaterialTheme.typography.bodySmall)

        val nextRun = job.nextRunAtMs?.let {
            stringResource(
                R.string.setting_page_scheduled_jobs_stat_next_run,
                formatAbsoluteForDetail(it),
            )
        } ?: stringResource(R.string.setting_page_scheduled_jobs_stat_next_run_unscheduled)
        Text(nextRun, style = MaterialTheme.typography.bodySmall)

        val runs = job.maxRuns?.let {
            stringResource(R.string.setting_page_scheduled_jobs_stat_runs_capped, job.runsSoFar, it)
        } ?: stringResource(R.string.setting_page_scheduled_jobs_stat_runs, job.runsSoFar)
        Text(runs, style = MaterialTheme.typography.bodySmall)

        if (job.scheduleType == "cron") {
            Text(
                stringResource(R.string.setting_page_scheduled_jobs_stat_catchup, job.catchup),
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}
