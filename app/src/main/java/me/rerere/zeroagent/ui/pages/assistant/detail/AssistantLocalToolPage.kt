package me.rerere.zeroagent.ui.pages.assistant.detail

import ui.feice.mochi.shape.MochiCapsule

import ui.feice.mochi.navigation.MochiTitleBar
import ui.feice.mochi.effect.glass.LocalMochiBackdrop
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiButtonDefaults



import android.Manifest
import android.content.ActivityNotFoundException
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import me.rerere.zeroagent.data.ai.tools.local.PermissionHelper
import me.rerere.zeroagent.data.permissions.PermissionInventory
import me.rerere.zeroagent.utils.getActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import me.rerere.zeroagent.ui.mochi.PreferenceField as OutlinedTextField
import me.rerere.zeroagent.ui.mochi.RouteScaffold as Scaffold
import me.rerere.zeroagent.ui.components.ui.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.rerere.zeroagent.ui.mochi.ZeroIcons
import me.rerere.zeroagent.R
import me.rerere.zeroagent.data.agentdef.LocalToolGroups
import me.rerere.zeroagent.data.ai.tools.LocalToolOption
import me.rerere.zeroagent.data.ai.tools.LocalTools
import me.rerere.zeroagent.data.model.Assistant
import me.rerere.zeroagent.ui.components.nav.BackButton
import me.rerere.zeroagent.ui.components.ui.CardGroup
import me.rerere.zeroagent.ui.pages.setting.localToolTitleRes
import me.rerere.zeroagent.ui.theme.CustomColors
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject
import org.koin.core.parameter.parametersOf

@Composable
fun AssistantLocalToolPage(id: String) {
    val vm: AssistantDetailVM = koinViewModel(
        parameters = {
            parametersOf(id)
        }
    )
    val assistant by vm.assistant.collectAsStateWithLifecycle()


    Scaffold(
        topBar = {
            MochiTitleBar(
                title = stringResource(R.string.assistant_page_tab_local_tools),
                backdrop = LocalMochiBackdrop.current,
                navigationIcon = {
                    BackButton()
                },
            )
        },

        containerColor = CustomColors.topBarColors.containerColor,
    ) { innerPadding ->
        AssistantLocalToolContent(
            modifier = Modifier.padding(innerPadding).consumeWindowInsets(innerPadding),
            assistant = assistant,
            // Transform-based path for every control on this page. Each tap runs inside
            // SettingsStore.update's mutex against the genuinely-current Assistant, so rapid taps
            // all serialise against the actual current state instead of whatever stale snapshot
            // the recomposition was holding.
            onUpdateAssistant = { transform -> vm.updateAssistant(transform) },
        )
    }
}

/**
 * Two levels, joined: **groups**, and the tools inside a group.
 *
 * The group switch decides whether a group's schemas reach the model at all; opening an enabled
 * group reveals its tools, each with its own switch, so one tool inside a group you are keeping can
 * be dropped without losing the rest. The two levels used to be listed apart — a switch per group,
 * then a flat list of every tool name below them with no indication of which group a name came
 * from — which made the second list impossible to use for anything but a whole-surface sweep.
 *
 * Tool names come from the live [LocalTools] factory rather than a typed-in list, so a row here
 * cannot drift from the surface the model actually receives.
 */
@Composable
private fun AssistantLocalToolContent(
    modifier: Modifier = Modifier,
    assistant: Assistant,
    onUpdateAssistant: ((Assistant) -> Assistant) -> Unit,
) {
    val ctx = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var permissionRevision by remember { mutableIntStateOf(0) }
    val requestedPermissions = remember { mutableSetOf<String>() }
    val requestToolPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { permissionRevision++ }
    val missingToolPermissions = remember(ctx, permissionRevision) {
        buildSet {
            for (permission in listOf(
                Manifest.permission.READ_CONTACTS,
                Manifest.permission.READ_CALL_LOG,
                Manifest.permission.READ_SMS,
                Manifest.permission.SEND_SMS,
            )) {
                if (!PermissionHelper.hasRuntime(ctx, listOf(permission))) add(permission)
            }
            if (!PermissionHelper.hasAllFilesAccess(ctx)) add(Manifest.permission.MANAGE_EXTERNAL_STORAGE)
        }
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) permissionRevision++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val localizedResources = androidx.compose.ui.platform.LocalResources.current
    val localToolFactory = koinInject<LocalTools>()

    // Group titles resolved once, outside any non-composable predicate, so the search filter can
    // match a group by its human name (which is how a Chinese-language user looks for "电池").
    val configuration = LocalConfiguration.current
    val groupTitles: Map<LocalToolOption, String> = remember(ctx, configuration) {
        LocalToolGroups.all.associateWith { localizedResources.getString(localToolTitleRes(it)) }
    }

    // Computed once per page visit: the inventory does not depend on anything the user changes
    // here, and the factory is the only authority on what a group actually produces.
    val groupTools: Map<LocalToolOption, List<String>> = remember(localToolFactory) {
        // Global tools (for example root when separately authorized) are not group members.
        val globalNames = localToolFactory.getTools(emptyList()).map { it.name }.toSet()
        LocalToolGroups.all.associateWith { option ->
            localToolFactory.getTools(listOf(option))
                .map { it.name }
                .filterNot { it in LocalTools.HIDDEN_TOOL_NAMES || it in globalNames }
        }
    }

    val enabledGroups: Set<LocalToolOption> = remember(assistant.localTools) {
        assistant.localTools.toSet()
    }
    val disabledTools: Set<String> = assistant.disabledLocalTools

    // Hardware-availability gate for the NFC group: a device with no NFC chip can never run those
    // tools, so the switch is shown disabled rather than letting the user enable a group that would
    // only ever error.
    val hasNfc = remember {
        ctx.packageManager.hasSystemFeature(PackageManager.FEATURE_NFC)
    }

    var query by remember { mutableStateOf("") }
    var openedGroups by remember { mutableStateOf(emptySet<LocalToolOption>()) }

    fun setAllEnabled(enabled: Boolean) {
        val available = LocalToolGroups.all.filter { it != LocalToolOption.Nfc || hasNfc }
        onUpdateAssistant { current ->
            val selection = selectLocalTools(current.localTools, current.disabledLocalTools, groupTools, available, enabled)
            current.copy(localTools = selection.groups, disabledLocalTools = selection.disabledTools)
        }
    }

    fun setGroupEnabled(option: LocalToolOption, enabled: Boolean) {
        onUpdateAssistant { current ->
            current.copy(
                localTools = if (enabled) {
                    (current.localTools + option).distinct()
                } else {
                    current.localTools - option
                },
            )
        }
    }

    fun setToolEnabled(toolName: String, enabled: Boolean) {
        onUpdateAssistant { current ->
            current.copy(
                disabledLocalTools = if (enabled) {
                    current.disabledLocalTools - toolName
                } else {
                    current.disabledLocalTools + toolName
                },
            )
        }
    }

    val needle = query.trim()
    val searching = needle.isNotEmpty()
    var collapsedSearchGroups by remember(searching) { mutableStateOf(emptySet<LocalToolOption>()) }

    fun toggleOpen(option: LocalToolOption, opened: Boolean) {
        if (searching) {
            collapsedSearchGroups = if (opened) collapsedSearchGroups + option else collapsedSearchGroups - option
        } else {
            openedGroups = if (opened) openedGroups - option else openedGroups + option
        }
    }

    val visibleGroups: List<LocalToolOption> = remember(needle, groupTitles, groupTools) {
        if (!searching) {
            LocalToolGroups.all
        } else {
            LocalToolGroups.all.filter { option ->
                groupTitles[option].orEmpty().contains(needle, ignoreCase = true) ||
                    groupTools[option].orEmpty().any { it.contains(needle, ignoreCase = true) }
            }
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().imePadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "controls") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(R.string.assistant_page_local_tools_intro),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MochiButton(
                        onClick = { setAllEnabled(true) },
                        modifier = Modifier.weight(1f),
                        style = MochiButtonStyle.Tonal,
                        minHeight = MochiButtonDefaults.IconSizeSmall,
                        contentPadding = MochiButtonDefaults.BarContentPadding,
                    ) {
                        Text(stringResource(R.string.zeroagent6_select_all_tools))
                    }
                    MochiButton(
                        onClick = { setAllEnabled(false) },
                        modifier = Modifier.weight(1f),
                        style = MochiButtonStyle.Tonal,
                        minHeight = MochiButtonDefaults.IconSizeSmall,
                        contentPadding = MochiButtonDefaults.BarContentPadding,
                    ) {
                        Text(stringResource(R.string.zeroagent6_clear_all_tools))
                    }
                }
                Text(
                    stringResource(R.string.zeroagent6_tools_approval_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text(stringResource(R.string.assistant_page_local_tools_search_hint)) },
                    shape = MochiCapsule,
                    singleLine = true,
                )
            }
        }
        if (visibleGroups.isEmpty()) {
            item(key = "empty") {
                Text(
                    text = stringResource(R.string.assistant_page_local_tools_no_match),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp, top = 8.dp),
                )
            }
        }
        items(visibleGroups, key = { option -> LocalToolGroups.all.indexOf(option) }) { option ->
            CardGroup {
                val enabled = option in enabledGroups
                val available = option != LocalToolOption.Nfc || hasNfc
                val tools = groupTools[option].orEmpty()
                val offCount = tools.count { it in disabledTools }
                val opened = enabled && if (searching) option !in collapsedSearchGroups else option in openedGroups
                val toggleExpansion = { toggleOpen(option, opened) }

                item(
                    onClick = toggleExpansion.takeIf { enabled },
                    headlineContent = { Text(groupTitles[option].orEmpty()) },
                    supportingContent = {
                        Text(
                            text = if (!available) {
                                stringResource(R.string.assistant_page_local_tools_nfc_unavailable)
                            } else if (offCount > 0) {
                                stringResource(
                                    R.string.assistant_page_local_tools_group_count_off,
                                    tools.size,
                                    offCount,
                                )
                            } else {
                                stringResource(R.string.assistant_page_local_tools_group_count, tools.size)
                            }
                        )
                    },
                    trailingContent = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (enabled) {
                                Box(
                                    modifier = Modifier.size(48.dp).clickable(role = Role.Button, onClick = toggleExpansion),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = if (opened) ZeroIcons.Up else ZeroIcons.Down,
                                        modifier = Modifier.size(18.dp),
                                        contentDescription = stringResource(
                                            if (opened) {
                                                R.string.assistant_page_local_tools_collapse
                                            } else {
                                                R.string.assistant_page_local_tools_expand
                                            }
                                        ),
                                    )
                                }
                            }
                            Switch(
                                checked = enabled && available,
                                enabled = available,
                                onCheckedChange = { setGroupEnabled(option, it) },
                            )
                        }
                    },
                )

                if (opened) {
                    val requiredPermission = when (option) {
                        LocalToolOption.Contacts -> Manifest.permission.READ_CONTACTS
                        LocalToolOption.CallLog -> Manifest.permission.READ_CALL_LOG
                        LocalToolOption.SmsInbox -> Manifest.permission.READ_SMS
                        LocalToolOption.SmsSend -> Manifest.permission.SEND_SMS
                        LocalToolOption.Files -> Manifest.permission.MANAGE_EXTERNAL_STORAGE
                        else -> null
                    }
                    if (requiredPermission != null && requiredPermission in missingToolPermissions) {
                        item(
                            headlineContent = {
                                Text(stringResource(R.string.permission_tool_access_title), Modifier.padding(start = 12.dp))
                            },
                            supportingContent = {
                                Text(stringResource(R.string.permission_tool_access_detail), Modifier.padding(start = 12.dp))
                            },
                            trailingContent = {
                                MochiButton(
                                    onClick = {
                                    val settings = when {
                                        requiredPermission == Manifest.permission.MANAGE_EXTERNAL_STORAGE ->
                                            PermissionHelper.allFilesAccessIntent(ctx)
                                        requiredPermission in requestedPermissions &&
                                            ctx.getActivity()?.shouldShowRequestPermissionRationale(requiredPermission) == false ->
                                            PermissionInventory.appDetailsIntent(ctx)
                                        else -> null
                                    }
                                    if (settings == null) {
                                        requestedPermissions.add(requiredPermission)
                                        requestToolPermission.launch(requiredPermission)
                                    } else {
                                        try {
                                            ctx.startActivity(settings)
                                        } catch (_: ActivityNotFoundException) {
                                            me.rerere.zeroagent.ui.components.ui.TopNotice.post(ctx, R.string.zeroagent_permission_open_failed, Toast.LENGTH_LONG)
                                        } catch (_: SecurityException) {
                                            me.rerere.zeroagent.ui.components.ui.TopNotice.post(ctx, R.string.zeroagent_permission_open_failed, Toast.LENGTH_LONG)
                                        }
                                    }
                                },
                                    style = MochiButtonStyle.Tonal,
                                    minHeight = MochiButtonDefaults.IconSizeSmall,
                                    contentPadding = MochiButtonDefaults.BarContentPadding,
                                ) { Text(stringResource(R.string.permission_tool_access_action)) }
                            },
                        )
                    }
                    tools.forEach { toolName ->
                        item(
                            headlineContent = {
                                Text(
                                    text = toolName,
                                    modifier = Modifier.padding(start = 12.dp),
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            },
                            supportingContent = {
                                Text(
                                    text = stringResource(
                                        if (toolName in disabledTools) {
                                            R.string.assistant_page_local_tools_tool_off
                                        } else {
                                            R.string.assistant_page_local_tools_tool_on
                                        }
                                    ),
                                    modifier = Modifier.padding(start = 12.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            },
                            trailingContent = {
                                Switch(
                                    checked = toolName !in disabledTools,
                                    onCheckedChange = { setToolEnabled(toolName, it) },
                                )
                            },
                        )
                    }
                }
            }
        }
    }
}
