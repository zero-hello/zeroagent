package me.rerere.zeroagent.workflow.ui

import ui.feice.mochi.basic.MochiHorizontalDivider
import ui.feice.mochi.navigation.MochiTitleBar
import ui.feice.mochi.effect.glass.LocalMochiBackdrop
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiButtonDefaults
import me.rerere.zeroagent.ui.mochi.RichListRow


import android.Manifest
import android.content.ActivityNotFoundException
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import me.rerere.zeroagent.data.ai.tools.local.PermissionHelper
import me.rerere.zeroagent.data.permissions.PermissionInventory

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import me.rerere.zeroagent.ui.mochi.ActionDialog as AlertDialog
import androidx.compose.material3.MaterialTheme
import me.rerere.zeroagent.ui.mochi.RouteScaffold as Scaffold
import me.rerere.zeroagent.ui.components.ui.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import me.rerere.zeroagent.R
import me.rerere.zeroagent.Screen
import me.rerere.zeroagent.ui.components.nav.BackButton
import me.rerere.zeroagent.ui.context.LocalNavController
import me.rerere.zeroagent.ui.theme.CustomColors
import me.rerere.zeroagent.utils.RelativeTimeStrings
import me.rerere.zeroagent.utils.formatRelativeAgo
import me.rerere.zeroagent.utils.plus
import me.rerere.zeroagent.workflow.model.TriggerSpec
import me.rerere.zeroagent.workflow.model.WorkflowDefinition
import me.rerere.zeroagent.workflow.model.WorkflowRunStatus
import me.rerere.zeroagent.workflow.repository.WorkflowRepository.Loaded
import org.koin.androidx.compose.koinViewModel

@Composable
fun WorkflowsScreen(vm: WorkflowsViewModel = koinViewModel()) {
    val nav = LocalNavController.current
    val workflows by vm.workflows.collectAsStateWithLifecycle()

    var showHowItWorks by remember { mutableStateOf(false) }

    val context = LocalContext.current
    var geofenceRequirement by remember { mutableStateOf<GeofenceRequirement?>(null) }
    val requestLocation = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        if (grants[Manifest.permission.ACCESS_FINE_LOCATION] == true) {
            geofenceRequirement = GeofenceRequirement.Background
        }
    }
    fun openAppPermissionSettings() {
        try {
            context.startActivity(PermissionInventory.appDetailsIntent(context))
        } catch (_: ActivityNotFoundException) {
            me.rerere.zeroagent.ui.components.ui.TopNotice.post(context, R.string.zeroagent_permission_open_failed, Toast.LENGTH_LONG)
        } catch (_: SecurityException) {
            me.rerere.zeroagent.ui.components.ui.TopNotice.post(context, R.string.zeroagent_permission_open_failed, Toast.LENGTH_LONG)
        }
    }
    geofenceRequirement?.let { requirement ->
        AlertDialog(
            onDismissRequest = { geofenceRequirement = null },
            title = { Text(stringResource(R.string.permission_geofence_title)) },
            text = {
                Text(stringResource(if (requirement == GeofenceRequirement.Foreground) {
                    R.string.permission_geofence_foreground
                } else {
                    R.string.zeroagent_permission_background_location_hint
                }))
            },
            confirmButton = {
                MochiButton(
                    onClick = {
                    geofenceRequirement = null
                    if (requirement == GeofenceRequirement.Foreground) {
                        requestLocation.launch(arrayOf(
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION,
                        ))
                    } else {
                        openAppPermissionSettings()
                    }
                },
                    style = MochiButtonStyle.Tonal,
                    minHeight = MochiButtonDefaults.IconSizeSmall,
                    contentPadding = MochiButtonDefaults.BarContentPadding,
                ) {
                    Text(stringResource(if (requirement == GeofenceRequirement.Foreground) {
                        R.string.permission_geofence_request
                    } else R.string.settings))
                }
            },
            dismissButton = {
                Row {
                    if (requirement == GeofenceRequirement.Foreground) {
                        MochiButton(
                            onClick = {
                            geofenceRequirement = null
                            openAppPermissionSettings()
                        },
                            style = MochiButtonStyle.Tonal,
                            minHeight = MochiButtonDefaults.IconSizeSmall,
                            contentPadding = MochiButtonDefaults.BarContentPadding,
                        ) { Text(stringResource(R.string.settings)) }
                    }
                    MochiButton(
                        onClick = { geofenceRequirement = null },
                        style = MochiButtonStyle.Tonal,
                        minHeight = MochiButtonDefaults.IconSizeSmall,
                        contentPadding = MochiButtonDefaults.BarContentPadding,
                    ) {
                        Text(stringResource(R.string.cancel))
                    }
                }
            },
        )
    }

    if (showHowItWorks) {
        AlertDialog(
            onDismissRequest = { showHowItWorks = false },
            title = { Text(stringResource(R.string.setting_page_workflows_how_it_works_dialog_title)) },
            text = { Text(stringResource(R.string.setting_page_workflows_how_it_works_dialog_body)) },
            confirmButton = {
                MochiButton(
                    onClick = { showHowItWorks = false },
                    style = MochiButtonStyle.Tonal,
                    minHeight = MochiButtonDefaults.IconSizeSmall,
                    contentPadding = MochiButtonDefaults.BarContentPadding,
                ) {
                    Text(stringResource(R.string.setting_page_workflows_how_it_works_dialog_dismiss))
                }
            },
        )
    }

    Scaffold(
        topBar = {
            MochiTitleBar(
                title = stringResource(R.string.setting_page_workflows),
                backdrop = LocalMochiBackdrop.current,
                navigationIcon = { BackButton() },
            )
        },

        containerColor = CustomColors.topBarColors.containerColor,
    ) { innerPadding ->
        if (workflows.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.setting_page_workflows_empty),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = innerPadding + PaddingValues(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                items(workflows, key = { it.entity.id }) { loaded ->
                    WorkflowRow(
                        loaded = loaded,
                        onToggle = { enabled ->
                            val trigger = loaded.definition.trigger
                            val geofence = trigger is TriggerSpec.GeofenceEnter || trigger is TriggerSpec.GeofenceExit
                            if (!enabled || !geofence) {
                                vm.setEnabled(loaded.entity.id, enabled)
                            } else if (!PermissionHelper.hasRuntime(context, listOf(Manifest.permission.ACCESS_FINE_LOCATION))) {
                                geofenceRequirement = GeofenceRequirement.Foreground
                            } else if (!PermissionHelper.hasRuntime(context, listOf(Manifest.permission.ACCESS_BACKGROUND_LOCATION))) {
                                geofenceRequirement = GeofenceRequirement.Background
                            } else {
                                vm.setEnabled(loaded.entity.id, true)
                            }
                        },
                        onTap = { nav.navigate(Screen.WorkflowDetail(loaded.entity.id)) },
                    )
                }
                item {
                    MochiButton(
                        onClick = { showHowItWorks = true },
                        modifier = Modifier.padding(8.dp),
                        style = MochiButtonStyle.Tonal,
                        minHeight = MochiButtonDefaults.IconSizeSmall,
                        contentPadding = MochiButtonDefaults.BarContentPadding,
                    ) {
                        Text(stringResource(R.string.setting_page_workflows_how_it_works))
                    }
                }
            }
        }
    }
}

private enum class GeofenceRequirement { Foreground, Background }

@Composable
private fun WorkflowRow(
    loaded: Loaded,
    onToggle: (Boolean) -> Unit,
    onTap: () -> Unit,
) {
    val rel = relativeStrings()
    val nowMs by rememberTickingNowMs()
    val triggerSummary = remember(loaded.definition) {
        oneLineTriggerSummary(loaded.definition)
    }
    val statusLine: String = when {
        loaded.entity.lastRunAtMs == null -> stringResource(R.string.setting_page_workflows_subtitle_never_run)
        else -> {
            val ago = formatRelativeAgo(loaded.entity.lastRunAtMs, nowMs, rel)
            when (loaded.entity.lastRunStatus) {
                WorkflowRunStatus.SUCCESS.name ->
                    stringResource(R.string.setting_page_workflows_subtitle_ran_success, ago)
                WorkflowRunStatus.FAILED.name ->
                    stringResource(R.string.setting_page_workflows_subtitle_ran_failed, ago)
                else ->
                    stringResource(R.string.setting_page_workflows_subtitle_ran_skipped, ago)
            }
        }
    }

    RichListRow(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onTap() }
            .padding(horizontal = 8.dp),
        titleContent = { Text(loaded.entity.name) },
        subtitleContent = {
            Text(
                text = "${stringResource(R.string.setting_page_workflows_subtitle_when, triggerSummary)}\n$statusLine",
                maxLines = 3,
                style = MaterialTheme.typography.bodySmall,
            )
        },
        trailing = {
            Switch(checked = loaded.entity.enabled, onCheckedChange = onToggle)
        },
    )
    MochiHorizontalDivider()
}

internal fun oneLineTriggerSummary(def: WorkflowDefinition): String = when (val t = def.trigger) {
    is TriggerSpec.TimeCron ->
        if (!t.timeOfDay.isNullOrBlank()) "every ${t.timeOfDay}" else "schedule"
    is TriggerSpec.WifiConnected -> "WiFi connects" + (t.ssid?.let { " to $it" }.orEmpty())
    is TriggerSpec.WifiDisconnected -> "WiFi disconnects" + (t.ssid?.let { " from $it" }.orEmpty())
    is TriggerSpec.BluetoothDeviceConnected -> "Bluetooth connects"
    is TriggerSpec.BluetoothDeviceDisconnected -> "Bluetooth disconnects"
    is TriggerSpec.HeadphonesPlugged -> "headphones plugged"
    is TriggerSpec.HeadphonesUnplugged -> "headphones unplugged"
    is TriggerSpec.PowerConnected -> "power connected"
    is TriggerSpec.PowerDisconnected -> "power disconnected"
    is TriggerSpec.BatteryBelow -> "battery < ${t.thresholdPercent}%"
    is TriggerSpec.BatteryAbove -> "battery > ${t.thresholdPercent}%"
    is TriggerSpec.GeofenceEnter -> "you arrive at ${t.label ?: "a place"}"
    is TriggerSpec.GeofenceExit -> "you leave ${t.label ?: "a place"}"
    is TriggerSpec.AppLaunched -> "${t.packageName} launches"
    is TriggerSpec.AppClosed -> "${t.packageName} closes"
    is TriggerSpec.NotificationReceived -> "notification${t.packageName?.let { " from $it" } ?: ""}"
    is TriggerSpec.BootCompleted -> "device boots"
    is TriggerSpec.ScreenOn -> "screen on"
    is TriggerSpec.ScreenOff -> "screen off"
    is TriggerSpec.Manual -> "manual run only"
}

@Composable
internal fun relativeStrings(): RelativeTimeStrings = RelativeTimeStrings(
    justNow = stringResource(R.string.relative_time_just_now),
    secondsAgo = stringResource(R.string.relative_time_seconds_ago),
    minutesAgo = stringResource(R.string.relative_time_minutes_ago),
    hoursAgo = stringResource(R.string.relative_time_hours_ago),
    daysAgo = stringResource(R.string.relative_time_days_ago),
)

/**
 * A [State<Long>] of the current wall-clock millis, refreshed every 30s while the calling
 * Composable is in the composition. Used to keep "ran 2m ago" subtitles fresh without
 * fully re-deriving every recomposition. The audit found the old `remember { now }` pattern
 * silently froze the relative-time at the moment the row first composed.
 */
@Composable
internal fun rememberTickingNowMs(): State<Long> {
    val state = remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            state.longValue = System.currentTimeMillis()
            delay(30_000L)
        }
    }
    return state
}
