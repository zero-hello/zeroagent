package me.rerere.zeroagent.workflow.ui

import app.zeroagent.mochi.mochiRoundedShape

import ui.feice.mochi.navigation.MochiTitleBar
import ui.feice.mochi.effect.glass.LocalMochiBackdrop
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiButtonDefaults


import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState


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
import androidx.compose.material3.MaterialTheme
import me.rerere.zeroagent.ui.mochi.RouteScaffold as Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import me.rerere.zeroagent.R
import me.rerere.zeroagent.Screen
import me.rerere.zeroagent.ui.components.nav.BackButton
import me.rerere.zeroagent.ui.context.LocalNavController
import me.rerere.zeroagent.ui.theme.CustomColors
import me.rerere.zeroagent.utils.base64Encode
import me.rerere.zeroagent.utils.formatRelativeAgo
import me.rerere.zeroagent.utils.plus
import me.rerere.zeroagent.workflow.model.WorkflowAction
import me.rerere.zeroagent.workflow.model.WorkflowRun
import me.rerere.zeroagent.workflow.repository.WorkflowRepository.Loaded
import org.koin.androidx.compose.koinViewModel

@Composable
fun WorkflowDetailScreen(
    workflowId: String,
    vm: WorkflowsViewModel = koinViewModel(),
) {
    val nav = LocalNavController.current
    val ctx = LocalContext.current
    val localizedResources = androidx.compose.ui.platform.LocalResources.current
    val scope = rememberCoroutineScope()

    val snackbarHostState = remember { SnackbarHostState() }

    var loaded by remember { mutableStateOf<Loaded?>(null) }
    var history by remember { mutableStateOf<List<WorkflowRun>>(emptyList()) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(workflowId) {
        loaded = vm.get(workflowId)
        history = vm.history(workflowId)
    }

    val currentLoaded = loaded
    if (currentLoaded == null) {
        Scaffold(
            topBar = {
                MochiTitleBar(
                    title = stringResource(R.string.setting_page_workflows),
                    backdrop = LocalMochiBackdrop.current,
                    navigationIcon = { BackButton() },
                )
            },
            containerColor = CustomColors.topBarColors.containerColor,
        ) { padding ->
            Column(modifier = Modifier.padding(padding).fillMaxSize()) {
                Text(
                    text = stringResource(R.string.setting_page_workflows_empty),
                    modifier = Modifier.padding(16.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        return
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(stringResource(R.string.setting_page_workflow_detail_delete_confirm_title)) },
            text = { Text(stringResource(R.string.setting_page_workflow_detail_delete_confirm_body)) },
            confirmButton = {
                MochiButton(
                    onClick = {
                    showDeleteConfirm = false
                    vm.delete(currentLoaded.entity.id) {
                        nav.popBackStack()
                    }
                },
                    style = MochiButtonStyle.Tonal,
                    minHeight = MochiButtonDefaults.IconSizeSmall,
                    contentPadding = MochiButtonDefaults.BarContentPadding,
                ) {
                    Text(
                        stringResource(R.string.setting_page_workflow_detail_delete_confirm_yes),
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
                    Text(stringResource(R.string.setting_page_workflow_detail_delete_confirm_no))
                }
            },
        )
    }

    Scaffold(
        topBar = {
            MochiTitleBar(
                title = currentLoaded.entity.name,
                backdrop = LocalMochiBackdrop.current,
                navigationIcon = { BackButton() },
            )
        },
        // Sticky bottom bar — keeps Run-now / Edit / Delete reachable as history grows.
        bottomBar = {
            me.rerere.zeroagent.ui.mochi.ActionDock {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                ) {
                    MochiButton(
                        style = MochiButtonStyle.Filled,
                        onClick = {
                        scope.launch {
                            val outcome = vm.runNow(currentLoaded.entity.id)
                            history = vm.history(currentLoaded.entity.id)
                            loaded = vm.get(currentLoaded.entity.id)
                            snackbarHostState.showSnackbar(
                                localizedResources.getString(R.string.setting_page_workflow_detail_run_now_done, outcome.status.name)
                            )
                        }
                    },
                    ) {
                        Text(stringResource(R.string.setting_page_workflow_detail_run_now))
                    }
                    MochiButton(
                        onClick = {
                        nav.navigate(Screen.Chat(
                            id = kotlin.uuid.Uuid.random().toString(),
                            text = localizedResources.getString(
                                R.string.setting_page_workflow_detail_edit_prefill,
                                currentLoaded.entity.name,
                            ).base64Encode(),
                        ))
                    },
                        style = MochiButtonStyle.Tonal,
                        minHeight = MochiButtonDefaults.IconSizeSmall,
                        contentPadding = MochiButtonDefaults.BarContentPadding,
                    ) {
                        Text(stringResource(R.string.setting_page_workflow_detail_edit))
                    }
                    MochiButton(
                        onClick = { showDeleteConfirm = true },
                        style = MochiButtonStyle.Tonal,
                        minHeight = MochiButtonDefaults.IconSizeSmall,
                        contentPadding = MochiButtonDefaults.BarContentPadding,
                    ) {
                        Text(
                            stringResource(R.string.setting_page_workflow_detail_delete),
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
            // Description
            currentLoaded.definition.description?.takeIf { it.isNotBlank() }?.let { desc ->
                item {
                    SectionHeader(stringResource(R.string.setting_page_workflow_detail_section_description))
                    Text(desc, style = MaterialTheme.typography.bodyMedium)
                }
            }
            // Trigger
            item {
                SectionHeader(stringResource(R.string.setting_page_workflow_detail_section_trigger))
                Text(oneLineTriggerSummary(currentLoaded.definition))
            }
            // Conditions
            item {
                SectionHeader(stringResource(R.string.setting_page_workflow_detail_section_conditions))
                if (currentLoaded.definition.conditions.isEmpty()) {
                    Text(stringResource(R.string.setting_page_workflow_detail_no_conditions))
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        for (c in currentLoaded.definition.conditions) {
                            Text("• ${conditionLine(c)}", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            // Actions
            item {
                SectionHeader(stringResource(R.string.setting_page_workflow_detail_section_actions))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    for ((idx, a) in currentLoaded.definition.actions.withIndex()) {
                        ActionRow(idx + 1, a)
                    }
                }
            }
            // Dynamic arguments (T-07) — when on, an action's string args may reference an
            // earlier action's output. Off by default.
            item {
                SectionHeader(stringResource(R.string.setting_page_workflow_detail_section_dynamic_args))
                WorkflowDynamicArgsRow(
                    enabled = currentLoaded.definition.useActionTemplates,
                    onToggle = { enabled ->
                        scope.launch {
                            vm.setUseActionTemplates(currentLoaded.entity.id, enabled)
                            loaded = vm.get(currentLoaded.entity.id)
                        }
                    },
                )
            }
            // API secrets (T-07) — keystore-backed values a web_fetch header can reference as
            // {{secret:NAME}} without the token ever entering the workflow JSON.
            item {
                SectionHeader(stringResource(R.string.setting_page_workflow_detail_section_secrets))
                WorkflowSecretsCard(vm)
            }
            // Stats
            item {
                SectionHeader(stringResource(R.string.setting_page_workflow_detail_section_stats))
                StatsBlock(currentLoaded)
            }
            // History
            item {
                SectionHeader(stringResource(R.string.setting_page_workflow_detail_section_history))
                if (history.isEmpty()) {
                    Text(stringResource(R.string.setting_page_workflow_detail_history_empty))
                } else {
                    val rel = relativeStrings()
                    val nowMs by rememberTickingNowMs()
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        for (r in history) {
                            val ago = formatRelativeAgo(r.firedAtMs, nowMs, rel)
                            val line = "$ago — ${r.status.name}" +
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

@Composable
private fun ActionRow(index: Int, action: WorkflowAction) {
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
            Text(" (${action.timeoutSeconds}s)", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp))
        }
        if (action.args.isNotEmpty()) {
            MochiButton(
                onClick = { expanded = !expanded },
                style = MochiButtonStyle.Tonal,
                minHeight = MochiButtonDefaults.IconSizeSmall,
                contentPadding = MochiButtonDefaults.BarContentPadding,
            ) {
                Text(if (expanded) "hide args" else "show args",
                    style = MaterialTheme.typography.bodySmall)
            }
            if (expanded) {
                Text(
                    action.args.toString(),
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun StatsBlock(loaded: Loaded) {
    val rel = relativeStrings()
    val nowMs by rememberTickingNowMs()
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        val lastRunText = loaded.entity.lastRunAtMs?.let {
            stringResource(R.string.setting_page_workflow_detail_stat_last_run, formatRelativeAgo(it, nowMs, rel))
        } ?: stringResource(R.string.setting_page_workflow_detail_stat_last_run_never)
        Text(lastRunText, style = MaterialTheme.typography.bodySmall)
        Text(
            stringResource(R.string.setting_page_workflow_detail_stat_runs_today, loaded.entity.runsTodayCount),
            style = MaterialTheme.typography.bodySmall,
        )
        Text(
            if (loaded.definition.cooldownSeconds == 0)
                stringResource(R.string.setting_page_workflow_detail_stat_cooldown_none)
            else
                stringResource(R.string.setting_page_workflow_detail_stat_cooldown, loaded.definition.cooldownSeconds),
            style = MaterialTheme.typography.bodySmall,
        )
        Text(
            loaded.definition.maxRunsPerDay?.let {
                stringResource(R.string.setting_page_workflow_detail_stat_daily_cap, it)
            } ?: stringResource(R.string.setting_page_workflow_detail_stat_daily_cap_unlimited),
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

private fun conditionLine(c: me.rerere.zeroagent.workflow.model.ConditionSpec): String {
    val base = when (c) {
        is me.rerere.zeroagent.workflow.model.ConditionSpec.TimeBetween -> "between ${c.start} and ${c.end}"
        is me.rerere.zeroagent.workflow.model.ConditionSpec.TimeAfterSunset -> "after sunset" +
            if (c.offsetMinutes != 0) " (${c.offsetMinutes}m offset)" else ""
        is me.rerere.zeroagent.workflow.model.ConditionSpec.TimeBeforeSunrise -> "before sunrise" +
            if (c.offsetMinutes != 0) " (${c.offsetMinutes}m offset)" else ""
        is me.rerere.zeroagent.workflow.model.ConditionSpec.DayOfWeekIn -> "day(s) ${c.days.joinToString(",")}"
        is me.rerere.zeroagent.workflow.model.ConditionSpec.WifiSsidIs -> "WiFi is ${c.ssid}"
        is me.rerere.zeroagent.workflow.model.ConditionSpec.WifiSsidIn -> "WiFi in ${c.ssids.joinToString(",")}"
        is me.rerere.zeroagent.workflow.model.ConditionSpec.BatteryAbove -> "battery > ${c.percent}%"
        is me.rerere.zeroagent.workflow.model.ConditionSpec.BatteryBelow -> "battery < ${c.percent}%"
        is me.rerere.zeroagent.workflow.model.ConditionSpec.IsCharging -> "charging"
        is me.rerere.zeroagent.workflow.model.ConditionSpec.IsNotCharging -> "not charging"
        is me.rerere.zeroagent.workflow.model.ConditionSpec.ForegroundAppIs -> "foreground app = ${c.packageName}"
        is me.rerere.zeroagent.workflow.model.ConditionSpec.ForegroundAppIn -> "foreground in ${c.packageNames.size} pkgs"
        is me.rerere.zeroagent.workflow.model.ConditionSpec.ScreenIsOn -> "screen on"
        is me.rerere.zeroagent.workflow.model.ConditionSpec.ScreenIsOff -> "screen off"
    }
    return if (c.invert) "NOT ($base)" else base
}
