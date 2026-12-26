package me.rerere.zeroagent.ui.pages.home

import androidx.compose.foundation.border
import ui.feice.mochi.basic.MochiSurface
import ui.feice.mochi.basic.MochiHorizontalDivider
import me.rerere.zeroagent.ui.mochi.PreferenceField

import ui.feice.mochi.navigation.MochiTitleBar
import ui.feice.mochi.effect.glass.LocalMochiBackdrop
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiButtonDefaults
import app.zeroagent.mochi.mochiRoundedShape
import ui.feice.mochi.list.MochiListRow
import me.rerere.zeroagent.ui.mochi.RichListRow


import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics

import io.github.neoruaa.glasmio.icons.SfSymbol

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import me.rerere.zeroagent.ui.components.ui.rememberMotionEnabled

import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import me.rerere.zeroagent.ui.mochi.ActionDialog
import ui.feice.mochi.basic.MochiIconButton as IconButton

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.ui.graphics.graphicsLayer
import me.rerere.zeroagent.ui.mochi.rememberZeroPredictiveDismiss
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import me.rerere.ai.provider.ModelType
import me.rerere.zeroagent.R
import me.rerere.zeroagent.Screen
import me.rerere.zeroagent.data.datastore.Settings
import me.rerere.zeroagent.data.datastore.SettingsStore
import me.rerere.zeroagent.data.datastore.getCurrentChatModel
import me.rerere.zeroagent.data.groups.AgentGroup
import me.rerere.zeroagent.data.groups.AgentGroupStore
import me.rerere.zeroagent.data.groups.GroupMode
import me.rerere.zeroagent.ui.pages.chat.title
import me.rerere.zeroagent.data.datastore.findModelById
import me.rerere.zeroagent.ui.components.ai.label
import me.rerere.zeroagent.data.ai.tools.LocalToolOption
import me.rerere.zeroagent.data.model.Assistant
import me.rerere.zeroagent.data.model.Avatar
import me.rerere.zeroagent.data.model.Conversation
import me.rerere.zeroagent.data.repository.ConversationRepository
import me.rerere.zeroagent.data.repository.ScheduledJobRepository
import me.rerere.zeroagent.data.repository.ensurePrimaryAgentChat
import me.rerere.zeroagent.service.ChatService
import me.rerere.zeroagent.ui.components.ai.ModelSelector
import me.rerere.zeroagent.ui.components.ui.ChatPrivacy
import me.rerere.zeroagent.ui.components.ui.AgentAvatarContent
import me.rerere.zeroagent.ui.components.ui.UserContactAvatar
import me.rerere.zeroagent.ui.context.LocalNavController
import me.rerere.zeroagent.ui.mochi.ZeroIcons
import me.rerere.zeroagent.ui.mochi.GlossyBadge
import me.rerere.zeroagent.ui.pages.setting.SettingsGlyph
import me.rerere.zeroagent.ui.mochi.RouteLayers
import me.rerere.zeroagent.ui.mochi.Notice
import ui.feice.mochi.basic.MochiIconButton
import me.rerere.zeroagent.ui.mochi.RouteScaffold
import me.rerere.zeroagent.ui.mochi.ActionMenu
import me.rerere.zeroagent.ui.mochi.MenuCommand
import me.rerere.zeroagent.ui.mochi.DestinationBar
import me.rerere.zeroagent.ui.mochi.DockDestination
import me.rerere.zeroagent.ui.pages.chat.GroupAvatar
import me.rerere.zeroagent.ui.pages.chat.GroupEditorSheet
import me.rerere.zeroagent.ui.theme.JetbrainsMono
import org.koin.compose.koinInject
import kotlinx.datetime.toJavaLocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.uuid.Uuid

private enum class HubTab { Chats, Team, Me }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AgentHubPage(selectedTab: MutableIntState = rememberSaveable { mutableIntStateOf(0) }) {
    val chatService: ChatService = koinInject()
    val store: SettingsStore = koinInject()
    val settings by store.settingsFlow.collectAsStateWithLifecycle(Settings.dummy())
    AgentHubContent(settings, remember(chatService) { chatService.getConversationJobs() }, selectedTab)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AgentHubContent(
    settings: Settings,
    conversationJobs: Flow<Map<Uuid, Job?>>,
    selectedTab: MutableIntState = rememberSaveable { mutableIntStateOf(0) },
) {
    val store: SettingsStore = koinInject()
    val repository: ConversationRepository = koinInject()
    val conversationService: ChatService = koinInject()
    val context = LocalContext.current
    val jobs by conversationJobs.collectAsStateWithLifecycle(emptyMap())
    val navigator = LocalNavController.current
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val failure = stringResource(R.string.agent_hub_save_error)
    val defaultAgentName = stringResource(R.string.agent_hub_default_name)
    val tab = HubTab.entries[selectedTab.intValue]
    fun selectPage(index: Int) {
        if (index in HubTab.entries.indices) selectedTab.intValue = index
    }
    var schedulePicker by rememberSaveable { mutableStateOf(false) }
    var groupMode by rememberSaveable { mutableStateOf(GroupMode.RELAY) }
    var modeEditorId by rememberSaveable { mutableStateOf<String?>(null) }
    var create by rememberSaveable { mutableStateOf(false) }
    var createGroup by rememberSaveable { mutableStateOf(false) }
    val groupStore = remember(context) { AgentGroupStore.get(context) }
    val groups by groupStore.groups.collectAsStateWithLifecycle()
    var editingProfile by rememberSaveable { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<HubDeletion?>(null) }
    var menu by remember(tab) { mutableStateOf<HubDeletion?>(null) }
    val haptics = LocalHapticFeedback.current
    fun openChatMenu(target: HubDeletion) {
        if (saving || ChatPrivacy.appLocked(context) || ChatPrivacy.chatLocked(context, target.room)) return
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        menu = target
    }
    val assistantChats = settings.assistants.map { it.id to it.primaryConversationId }
    val recentFlow = remember(repository, assistantChats) {
        if (assistantChats.isEmpty()) flowOf(emptyMap()) else combine(
            assistantChats.map { (id, preferred) -> repository.observePrimaryConversation(id, preferred) },
        ) { latest -> latest.filterNotNull().associateBy(Conversation::assistantId) }
    }
    val latest by recentFlow.collectAsStateWithLifecycle(emptyMap())
    fun launchChat(assistant: Assistant, isNewAgent: Boolean = false) {
        if (saving) return
        saving = true
        scope.launch {
            try {
                if (isNewAgent) store.update {
                    if (it.assistants.any { profile -> profile.id == assistant.id }) it else it.copy(
                        assistants = it.assistants + assistant.copy(icebreakerPending = true, isChatAgent = true),
                        primaryChatAgentId = it.primaryChatAgentId ?: assistant.id,
                    )
                }
                if (assistant.hiddenFromChats) store.update { current -> current.copy(
                    assistants = current.assistants.map { if (it.id == assistant.id) it.copy(hiddenFromChats = false) else it },
                ) }
                val available = settings.providers.any { provider -> provider.enabled && provider.models.any {
                    it.id == (assistant.chatModelId ?: settings.chatModelId) && it.type == ModelType.CHAT
                } }
                val conversation = repository.ensurePrimaryAgentChat(store, assistant.id, deferEmptyInsert = !available)

                conversationService.ensureHydrated(conversation.id)
                create = false
                navigator.navigate(Screen.Chat(conversation.id.toString())) { launchSingleTop = true }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                snackbar.showSnackbar(failure)
            } finally {
                saving = false
            }
        }
    }
    // Keep each tab’s list position independent of the fixed dock.
    val scheduleRepository: ScheduledJobRepository = koinInject()
    val schedules by remember(scheduleRepository) { scheduleRepository.observeAll() }.collectAsStateWithLifecycle(emptyList())
    val enabledSchedules = remember(schedules) { schedules.filter { it.enabled }.groupingBy { it.assistantId }.eachCount() }
    val tabState = androidx.compose.runtime.saveable.rememberSaveableStateHolder()
    val chatsScroll = rememberLazyListState()
    val teamScroll = rememberLazyListState()
    val settingsScroll = rememberLazyListState()
    // Only the current subtree exists. Changing tab cancels the previous arrival immediately.
    val motion = rememberMotionEnabled()
    var lastTab by remember { mutableStateOf(tab) }
    val arrival = remember(tab, motion) { Animatable(if (motion && lastTab != tab) 0f else 1f) }
    val direction = remember(tab) { if (tab.ordinal >= lastTab.ordinal) 1f else -1f }
    LaunchedEffect(tab, motion) {
        lastTab = tab
        if (arrival.value < 1f) arrival.animateTo(1f, tween(175))
    }
    val arrive = Modifier.graphicsLayer {
        val remaining = 1f - arrival.value
        translationX = direction * 22.dp.toPx() * remaining
        alpha = 1f - .22f * remaining
    }
    val title = when (tab) {
        HubTab.Chats -> R.string.agent_hub_chats
        HubTab.Team -> R.string.command_center_title
        HubTab.Me -> R.string.agent_hub_me
    }
    val colors = MaterialTheme.colorScheme
    val listState = when (tab) {
        HubTab.Chats -> chatsScroll
        HubTab.Team -> teamScroll
        HubTab.Me -> settingsScroll
    }
    Scaffold(
        containerColor = colors.background,
    ) { insets ->
        RouteLayers(
            hasDock = true,
            topEdge = insets.calculateTopPadding() + 64.dp,
            modifier = Modifier.fillMaxSize(),
            sampledContent = {
                Box(Modifier.matchParentSize().background(colors.background))
                tabState.SaveableStateProvider(tab.name) {
                    val visibleTab = tab
                    LazyColumn(
                        Modifier.align(Alignment.TopCenter).widthIn(max = 720.dp).fillMaxSize().then(arrive),
                        state = listState,
                        contentPadding = PaddingValues(
                            start = 20.dp, end = 20.dp,
                            top = insets.calculateTopPadding() + 76.dp,
                            bottom = insets.calculateBottomPadding() + 92.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        when (visibleTab) {
                            HubTab.Chats -> {
                                val agents = settings.assistants.distinctBy(Assistant::id).filter { assistant ->
                                    !assistant.hiddenFromChats && (assistant.isChatAgent || latest[assistant.id] != null)
                                }.sortedWith(compareByDescending<Assistant> { it.id == settings.primaryChatAgentId }
                                    .thenByDescending { latest[it.id]?.updateAt })
                                val visibleGroups = groups.sortedByDescending(AgentGroup::pinned)
                                if (agents.isEmpty() && visibleGroups.isEmpty() && !settings.init) item(key = "empty") {
                                    Text(stringResource(R.string.agent_hub_empty),
                                        Modifier.padding(vertical = 20.dp), color = colors.onSurfaceVariant)
                                }
                                // Stable partition across both types. Preserve groups, primary agent and recency within each tier.
                                for (pinned in listOf(true, false)) {
                                    items(visibleGroups.filter { it.pinned == pinned }, key = { "group-${it.id}" }) { group ->
                                        val members = group.memberIds.mapNotNull { id -> settings.assistants.find { it.id == id } }
                                        val locked = ChatPrivacy.appLocked(context) || ChatPrivacy.chatLocked(context, group.id)
                                        val summaryFlow = remember(repository, group.id, locked) {
                                            if (locked) flowOf(null) else repository.observeMessagePreview(group.id)
                                        }
                                        val summary by summaryFlow.collectAsStateWithLifecycle(null)
                                        Row(
                                            Modifier.fillMaxWidth().clip(mochiRoundedShape(18.dp)).combinedClickable(
                                                onLongClick = { openChatMenu(HubDeletion(group.id, null)) },
                                                onClick = { navigator.navigate(Screen.Chat(group.id.toString())) { launchSingleTop = true } },
                                            ).padding(horizontal = 10.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        ) {
                                            GroupAvatar(members)
                                            Column(Modifier.weight(1f)) {
                                                Text(group.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text(if (jobs[group.id]?.isActive == true) stringResource(R.string.chrome_working) else remember(summary) { summary?.text?.let(::hubPreviewText) } ?: "${members.size} 位成員", color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                            if (group.pinned) Icon(ZeroIcons.Pin, stringResource(R.string.chrome_pinned), Modifier.size(16.dp), tint = colors.onSurfaceVariant)
                                        }
                                    }
                                    items(agents.filter { it.isHubPinned(latest[it.id]) == pinned }, key = { it.id.toString() }) { assistant ->
                                        val recent = latest[assistant.id]
                                        val visible = recent?.takeUnless { ChatPrivacy.appLocked(context) || ChatPrivacy.chatLocked(context, it.id) }
                                        val previewFlow = remember(repository, visible?.id) {
                                            visible?.let { repository.observeMessagePreview(it.id) } ?: flowOf(null)
                                        }
                                        val preview by previewFlow.collectAsStateWithLifecycle(null)
                                        val working = visible?.id?.let { jobs[it]?.isActive } == true
                                        AgentContact(
                                            assistant, agentContactName(assistant, defaultAgentName), visible,
                                            preview.takeIf { visible != null }, working, pinned,
                                            onClick = { launchChat(assistant) },
                                            onLongClick = { openChatMenu(HubDeletion(recent?.id ?: assistant.primaryConversationId ?: assistant.id, assistant.id)) },
                                            modifier = Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null),
                                        )
                                    }
                                }
                            }
                            HubTab.Team -> {
                                val teamAgents = settings.assistants.filter(Assistant::isChatAgent)
                                    .sortedByDescending { it.id == settings.primaryChatAgentId }
                                item(key = "team-activity") {
                                    CommandSchedulePanel(schedules, teamAgents,
                                        onFailure = { scope.launch { snackbar.showSnackbar(failure) } })
                                }
                                item(key = "team-title") { Text(stringResource(R.string.ui_experts), style = MaterialTheme.typography.titleLarge) }
                                items((teamAgents + listOf<Assistant?>(null)).chunked(2), key = { row -> "team-agents-${row.first()?.id}" }) { row ->
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        row.forEach { assistant ->
                                            if (assistant == null) {
                                                TeamCreateCard(Modifier.weight(1f)) { create = true }
                                            } else {
                                                val model = settings.findModelById(assistant.chatModelId) ?: settings.getCurrentChatModel()
                                                TeamAgentCard(
                                                    assistant = assistant,
                                                    primary = assistant.id == settings.primaryChatAgentId,
                                                    modelName = model?.let { it.displayName.ifBlank { it.modelId } } ?: stringResource(R.string.agent_profile_default_model),
                                                    enabledCount = enabledSchedules[assistant.id.toString()] ?: 0,
                                                    modifier = Modifier.weight(1f),
                                                    onClick = { launchChat(assistant) },
                                                    onConfigure = { navigator.navigate(Screen.ChatAgentProfile(assistant.id.toString())) { launchSingleTop = true } },
                                                )
                                            }
                                        }
                                        if (row.size == 1) Spacer(Modifier.weight(1f))
                                    }
                                }
                                item(key = "team-groups-title") { Text(stringResource(R.string.ui_collaboration_room), style = MaterialTheme.typography.titleLarge) }
                                if (groups.isEmpty()) item(key = "team-groups-empty") {
                                    TeamJoinCard(teamAgents.size, onCreateAgent = { create = true }, onGroup = { createGroup = true })
                                }
                                items(groups.sortedByDescending(AgentGroup::pinned), key = { "team-group-${it.id}" }) { group ->
                                    val members = group.memberIds.mapNotNull { id -> settings.assistants.find { it.id == id } }
                                    CommandCard(Modifier.fillMaxWidth(), shape = mochiRoundedShape(22.dp),
                                        onClick = { navigator.navigate(Screen.Chat(group.id.toString())) { launchSingleTop = true } }) {
                                        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                            GroupAvatar(members)
                                            Column(Modifier.weight(1f)) {
                                                Text(group.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text(stringResource(R.string.ui_members, group.mode.title, members.size), style = MaterialTheme.typography.bodySmall,
                                                    color = colors.onSurfaceVariant)
                                            }
                                            IconButton(onClick = { modeEditorId = group.id.toString() }) {
                                                Icon(ZeroIcons.Settings, stringResource(R.string.chrome_change_mode), Modifier.size(18.dp))
                                            }
                                        }
                                    }
                                }
                                item(key = "team-extensions") { ExtensionStatus(settings) }
                            }
                            HubTab.Me -> {
                                item(key = "profile") {
                                    HubGroup {
                                        val profile = settings.displaySetting
                                        HubRow(ZeroIcons.User, R.string.agent_hub_profile, detail = profile.userNickname,
                                            leading = { UserContactAvatar(Modifier.size(38.dp)) }) {
                                            editingProfile = true
                                        }
                                    }
                                }
                                item(key = "model") {
                                    HubGroup {
                                        HubRow(ZeroIcons.Sparkle, R.string.setting_model_page_title) { navigator.navigate(Screen.SettingModels) }
                                    }
                                }
                                item(key = "options") {
                                    HubGroup {
                                        HubRow(ZeroIcons.Puzzle, R.string.agent_hub_skills) { navigator.navigate(Screen.Skills) }
                                        HubRow(ZeroIcons.Phone, R.string.agent_hub_app_automation) { navigator.navigate(Screen.SettingAccessibility) }
                                        HubRow(ZeroIcons.Clock, R.string.agent_hub_tasks) { navigator.navigate(Screen.TaskCenter) }
                                        HubRow(ZeroIcons.Link, R.string.agent_hub_workflows) { navigator.navigate(Screen.SettingWorkflows) }
                                        HubRow(ZeroIcons.Database, R.string.agent_hub_data) { navigator.navigate(Screen.Backup) }
                                        HubRow(ZeroIcons.Settings, R.string.settings) { navigator.navigate(Screen.Setting) }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            overlayContent = {
                me.rerere.zeroagent.ui.components.ui.TopSnackbar(snackbar)
                key(tab) { ZeroHubTitle(
                    title = stringResource(if (tab == HubTab.Chats) R.string.app_name else title),
                    scroll = listState,
                    modifier = Modifier.align(Alignment.TopCenter).then(arrive),
                ) {
                    if (tab != HubTab.Me) {
                        ActionMenu(
                            icon = ZeroIcons.Add,
                            description = stringResource(R.string.agent_hub_create),
                            modifier = Modifier.align(Alignment.CenterEnd),
                            actions = listOf(
                                MenuCommand(stringResource(R.string.chrome_new_agent), ZeroIcons.User) { create = true },
                                MenuCommand(stringResource(R.string.chrome_new_group), ZeroIcons.Puzzle) { createGroup = true },
                                MenuCommand(stringResource(R.string.chrome_new_schedule), ZeroIcons.Clock) { schedulePicker = true },
                            ),
                        )
                    }
                }
                }
                val chatLabel = stringResource(R.string.agent_hub_chats)
                val teamLabel = stringResource(R.string.zero_hub_team)
                val profileLabel = stringResource(R.string.agent_hub_me)
                val tabs = remember(chatLabel, teamLabel, profileLabel) {
                    listOf(
                        DockDestination(chatLabel, SfSymbol.House),
                        DockDestination(teamLabel, SfSymbol.Layers),
                        DockDestination(profileLabel, SfSymbol.PersonFilled),
                    )
                }
                DestinationBar(
                    items = tabs,
                    selectedIndex = tab.ordinal,
                    onSelect = remember(selectedTab) { { index -> selectPage(index) } },
                    modifier = Modifier.align(Alignment.BottomCenter).widthIn(max = 600.dp),
                )
            },
        )
    }
    menu?.let { target ->
        val pinned = if (target.agent == null) groups.any { it.id == target.room && it.pinned }
        else settings.assistants.any { it.id == target.agent && it.isHubPinned(latest[it.id]) }
        ActionDialog(onDismissRequest = { menu = null }, modifier = Modifier.widthIn(max = 320.dp)) {
            Column(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                MochiListRow(
                    title = stringResource(if (pinned) R.string.unpin_chat else R.string.pin_chat),
                    leading = { Icon(if (pinned) ZeroIcons.PinOff else ZeroIcons.Pin, null) },
                    onClick = {
                        menu = null
                        scope.launch {
                            try {
                                check(!ChatPrivacy.appLocked(context) && !ChatPrivacy.chatLocked(context, target.room))
                                if (target.agent == null) groupStore.setPinned(target.room, !pinned)
                                else {
                                    val row = repository.getConversationSummary(target.room)
                                    if (row != null) {
                                        check(row.assistantId == target.agent)
                                        repository.setHubPin(target.room, !pinned)
                                    }
                                    if (row == null || settings.assistants.any { it.id == target.agent && it.pendingHubPin }) {
                                        store.update { config -> config.copy(assistants = config.assistants.map { profile ->
                                            if (profile.id == target.agent) profile.copy(pendingHubPin = row == null && !pinned) else profile
                                        }) }
                                    }
                                }
                            } catch (cancel: CancellationException) { throw cancel }
                            catch (_: Exception) { snackbar.showSnackbar(failure) }
                        }
                    },
                )
                MochiListRow(
                    title = stringResource(R.string.delete),
                    destructive = true,
                    leading = { Icon(ZeroIcons.Trash, null, tint = colors.error) },
                    onClick = { menu = null; deleting = target },
                )
            }
        }
    }
    deleting?.let { target ->
        ActionDialog(
            onDismissRequest = { deleting = null },
            title = { Text(stringResource(R.string.hub_delete_chat_title)) },
            text = { Text(stringResource(if (target.agent == null) R.string.hub_delete_group_detail else R.string.hub_delete_chat_detail)) },
            dismissButton = { MochiButton(
                onClick = { deleting = null },
                style = MochiButtonStyle.Tonal,
                minHeight = MochiButtonDefaults.IconSizeSmall,
                contentPadding = MochiButtonDefaults.BarContentPadding,
            ) { Text(stringResource(R.string.cancel)) } },
            confirmButton = { MochiButton(
                onClick = {
                deleting = null
                if (!saving) {
                    saving = true
                    scope.launch {
                        try {
                            check(!ChatPrivacy.appLocked(context) && !ChatPrivacy.chatLocked(context, target.room))
                            val existing = repository.getConversationSummary(target.room)
                            check(existing == null || existing.assistantId == (target.agent ?: target.room))
                            if (existing != null) {
                                conversationService.stopGeneration(target.room)
                                conversationService.dropSession(target.room)
                                repository.deleteConversation(existing)
                            } else conversationService.dropSession(target.room)
                            if (target.agent == null) groupStore.remove(target.room)
                            else store.update { config -> config.copy(assistants = config.assistants.map { profile ->
                                if (profile.id == target.agent) profile.copy(primaryConversationId = null,
                                    hiddenFromChats = true, pendingHubPin = false, icebreakerPending = false) else profile
                            }) }
                        } catch (cancel: CancellationException) { throw cancel }
                        catch (_: Exception) { snackbar.showSnackbar(context.getString(R.string.hub_delete_chat_failure)) }
                        finally { saving = false }
                    }
                }
            },
                style = MochiButtonStyle.Tonal,
                minHeight = MochiButtonDefaults.IconSizeSmall,
                contentPadding = MochiButtonDefaults.BarContentPadding,
            ) { Text(stringResource(R.string.agent_profile_remove), color = colors.error) } },
        )
    }
    // Keep the underlying list composed throughout entry, cancellation and pop.
    AnimatedVisibility(
        visible = create,
        enter = slideInHorizontally(tween(300)) { it } + fadeIn(tween(120), initialAlpha = .88f),
        exit = slideOutHorizontally(tween(260)) { it } + fadeOut(tween(220), targetAlpha = .82f),
    ) {
        CreateAgentPage(
            settings = settings,
            saving = saving,
            snackbar = snackbar,
            onDismiss = { create = false },
            onCreate = { launchChat(it, isNewAgent = true) },
        )
    }
    if (schedulePicker) CommandSchedulePicker(
        agents = settings.assistants.filter(Assistant::isChatAgent).sortedByDescending { it.id == settings.primaryChatAgentId },
        onDismiss = { schedulePicker = false }, onCreateAgent = { schedulePicker = false; create = true },
        onFailure = { scope.launch { snackbar.showSnackbar(failure) } },
    )
    modeEditorId?.let { key -> groups.firstOrNull { it.id.toString() == key }?.let { group ->
        CommandGroupModePicker(group, saving, onDismiss = { modeEditorId = null }) { mode ->
            if (!saving) {
                saving = true
                scope.launch {
                    try {
                        groupStore.find(group.id)?.let { groupStore.save(it.copy(mode = mode)) }
                        modeEditorId = null
                    } catch (e: CancellationException) { throw e }
                    catch (_: Exception) { modeEditorId = null; snackbar.showSnackbar(failure) }
                    finally { saving = false }
                }
            }
        }
    } }
    if (createGroup) GroupEditorSheet(settings.assistants.filter(Assistant::isChatAgent), saving = saving,
        initialMode = groupMode, onModeChange = { groupMode = it },
        onDismiss = { createGroup = false }, onSave = { name, ids ->
            if (!saving) {
                saving = true
                scope.launch {
                    val group = AgentGroup(name = name, memberIds = ids, mode = groupMode)
                    try {
                        repository.insertConversation(Conversation(id = group.id, assistantId = group.id, title = name, messageNodes = emptyList()))
                        try {
                            groupStore.save(group)
                        } catch (error: Exception) {
                            kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) {
                                repository.getConversationById(group.id)?.let { repository.deleteConversation(it) }
                            }
                            throw error
                        }
                        createGroup = false
                        navigator.navigate(Screen.Chat(group.id.toString())) { launchSingleTop = true }
                    } catch (error: CancellationException) {
                        throw error
                    } catch (error: Exception) {
                        snackbar.showSnackbar(failure)
                    } finally {
                        saving = false
                    }
                }
            }
        },
    )
    if (editingProfile) EditAgentProfile(
        settings.displaySetting.userNickname,
        onDismiss = { editingProfile = false },
    ) { name ->
        scope.launch {
            try {
                store.update { current ->
                    current.copy(displaySetting = current.displaySetting.copy(userNickname = name))
                }
                editingProfile = false
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                snackbar.showSnackbar(failure)
            }
        }
    }
}

private val contactTimeFormat = DateTimeFormatter.ofPattern("HH:mm")

internal fun Assistant.isHubPinned(conversation: Conversation?): Boolean = pendingHubPin || conversation?.isPinned == true

private data class HubDeletion(val room: Uuid, val agent: Uuid?)

private fun agentContactName(assistant: Assistant, defaultName: String) = assistant.name.ifBlank { defaultName }

@Composable
private fun AgentContact(assistant: Assistant, name: String, recent: Conversation?, preview: ConversationRepository.ContactPreview?, working: Boolean, pinned: Boolean, onClick: () -> Unit, onLongClick: () -> Unit, modifier: Modifier = Modifier) {
    val timestamp = preview?.let { contactTimeFormat.format(it.sentAt.toJavaLocalDateTime()) } ?: recent?.let { contactTimeFormat.format(it.updateAt.atZone(ZoneId.systemDefault())) }
    Column(modifier) {
        Row(
            Modifier.fillMaxWidth().combinedClickable(onClick = onClick, onLongClick = onLongClick).heightIn(min = 66.dp).padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AgentAvatarContent(name, assistant.avatar, Modifier.size(48.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (pinned) Icon(ZeroIcons.Pin, stringResource(R.string.chrome_pinned), Modifier.size(16.dp))
                    if (timestamp != null) Text(timestamp, style = MaterialTheme.typography.labelSmall, fontFamily = JetbrainsMono,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                val subtitle = if (working) stringResource(R.string.agent_hub_working) else
                    preview?.text ?: recent?.title?.takeIf(String::isNotBlank) ?: stringResource(R.string.agent_hub_new_chat)
                Text(remember(subtitle) { hubPreviewText(subtitle) },
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        MochiHorizontalDivider(Modifier.padding(start = 60.dp), color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun HubGroup(content: @Composable ColumnScope.() -> Unit) {
    val colors = MaterialTheme.colorScheme
    MochiSurface(shape = mochiRoundedShape(22.dp), color = colors.surfaceContainer,
        modifier = Modifier.border(androidx.compose.foundation.BorderStroke(1.dp, colors.outlineVariant), mochiRoundedShape(22.dp)),) { Column(content = content) }
}

@Composable
private fun HubRow(
    icon: ImageVector,
    title: Int,
    detail: String? = null,
    leading: (@Composable () -> Unit)? = null,
    titleOverride: String? = null,
    onClick: () -> Unit,
) {
    RichListRow(
        titleContent = { Text(titleOverride ?: stringResource(title)) },
        leading = leading ?: { SettingsGlyph(icon) },
        subtitleContent = detail?.takeIf(String::isNotBlank)?.let { { Text(it, maxLines = 2, overflow = TextOverflow.Ellipsis) } },
        trailing = { Icon(ZeroIcons.Next, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant) },
        modifier = Modifier.clickable(onClick = onClick).heightIn(min = 56.dp),
    )
}

@Composable
private fun TeamAgentCard(
    assistant: Assistant,
    primary: Boolean,
    modelName: String,
    enabledCount: Int,
    modifier: Modifier,
    onClick: () -> Unit,
    onConfigure: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val name = agentContactName(assistant, stringResource(R.string.agent_hub_default_name))
    CommandCard(modifier.heightIn(min = 154.dp), shape = mochiRoundedShape(22.dp), onClick = onClick) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                AgentAvatarContent(name, assistant.avatar, Modifier.size(42.dp))
                IconButton(onClick = onConfigure) { Icon(ZeroIcons.Edit, stringResource(R.string.chrome_configure) + " " + name, Modifier.size(19.dp)) }
            }
            Text(if (primary) name + " · " + stringResource(R.string.chrome_primary) else name, style = MaterialTheme.typography.titleSmall,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(modelName, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(stringResource(R.string.ui_scheduled_tasks, assistant.reasoningLevel.label(), enabledCount), style = MaterialTheme.typography.labelSmall,
                maxLines = 2, color = colors.primary, overflow = TextOverflow.Ellipsis)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreateAgentPage(
    settings: Settings,
    saving: Boolean,
    snackbar: SnackbarHostState,
    onDismiss: () -> Unit,
    onCreate: (Assistant) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf("") }
    var prompt by rememberSaveable { mutableStateOf("") }
    var specialty by rememberSaveable { mutableStateOf<ExpertPreset?>(null) }
    val draftId = rememberSaveable { Uuid.random().toString() }
    var modelId by rememberSaveable { mutableStateOf<String?>(null) }
    var avatar by remember { mutableStateOf<Avatar>(Avatar.Dummy) }
    val colors = MaterialTheme.colorScheme
    val backProgress = rememberZeroPredictiveDismiss { if (!saving) onDismiss() }
    RouteScaffold(
        modifier = Modifier.fillMaxSize().imePadding().graphicsLayer {
            val progress = backProgress.value
            translationX = size.width * .56f * progress
            scaleX = 1f - .045f * progress
            scaleY = scaleX
        },
        containerColor = colors.background,
        snackbarHost = { me.rerere.zeroagent.ui.components.ui.TopSnackbar(snackbar) },
        topBar = {
            MochiTitleBar(
                title = stringResource(R.string.agent_hub_create),
                backdrop = LocalMochiBackdrop.current,
                navigationIcon = {
                    MochiIconButton(onClick = onDismiss, enabled = !saving) {
                        Icon(ZeroIcons.Close, stringResource(R.string.cancel))
                    }
                },
                actions = {
                    ui.feice.mochi.basic.MochiButton(
                        enabled = name.isNotBlank() && !saving,
                        onClick = {
                            onCreate(Assistant(
                                id = Uuid.parse(draftId),
                                name = name.trim(),
                                systemPrompt = prompt.trim(),
                                agentIdentity = specialty?.role.orEmpty(),
                                localTools = listOf(LocalToolOption.TimeInfo) + specialty?.tools.orEmpty(),
                                chatModelId = modelId?.let { Uuid.parse(it) },
                                avatar = avatar,
                                useAssistantAvatar = avatar != Avatar.Dummy,
                                useGradientBackground = false,
                            ))
                        },
                        modifier = Modifier.padding(end = 8.dp),
                    ) { Text(stringResource(R.string.skill_detail_page_create)) }
                },
            )
        },
    ) { insets ->
        Column(
            Modifier.fillMaxSize().padding(insets).consumeWindowInsets(insets)
                .verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            AgentAvatarContent(
                name.ifBlank { stringResource(R.string.agent_hub_default_name) },
                avatar,
                Modifier.size(80.dp),
                onUpdate = { avatar = it },
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val names = ExpertPreset.entries.associateWith { stringResource(it.titleResource) }
                ExpertPreset.entries.forEach { preset ->
                    MochiButton(
                        onClick = {
                        val next = preset.takeUnless { specialty == it }
                        if (name.isBlank() || name == specialty?.let(names::get)) name = next?.let(names::get).orEmpty()
                        specialty = next
                    },
                        modifier = Modifier.semantics { this.selected = specialty == preset },
                        style = if (specialty == preset) MochiButtonStyle.Filled else MochiButtonStyle.Tonal,
                        minHeight = MochiButtonDefaults.IconSizeSmall,
                        contentPadding = MochiButtonDefaults.BarContentPadding,
                    ) {
                        GlossyBadge(when (preset) {
                            ExpertPreset.Ops -> ZeroIcons.Terminal
                            ExpertPreset.Personal -> ZeroIcons.CheckCircle
                            ExpertPreset.Debug -> ZeroIcons.Code
                        }, 24.dp)
                      Text(names.getValue(preset)) }
                }
            }
            specialty?.let { Text(it.role, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall) }
            PreferenceField(
                name, { name = it.take(80) }, Modifier.fillMaxWidth(), singleLine = true,
                enabled = !saving,
                shape = mochiRoundedShape(16.dp),
                label = { Text(stringResource(R.string.zero_hub_required_name)) },
                supportingText = if (name.isBlank()) ({ Text(stringResource(R.string.zero_hub_name_hint)) }) else null,
            )
            PreferenceField(
                prompt, { prompt = it }, Modifier.fillMaxWidth(), minLines = 2, maxLines = 6,
                enabled = !saving,
                shape = mochiRoundedShape(16.dp),
                label = { Text(stringResource(R.string.agent_hub_personality)) },
                placeholder = { Text(stringResource(R.string.extra_prompt_placeholder)) },
            )
            Text(stringResource(R.string.agent_hub_model), Modifier.align(Alignment.Start), style = MaterialTheme.typography.labelLarge)
            ModelSelector(modelId?.let { Uuid.parse(it) }, settings.providers, ModelType.CHAT, Modifier.fillMaxWidth(), allowClear = modelId != null) {
                if (!saving) modelId = it.id.takeIf { id -> settings.providers.any { provider -> provider.models.any { model -> model.id == id } } }?.toString()
            }
        }
    }
}

@Composable
private fun EditAgentProfile(initialName: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var name by rememberSaveable(initialName) { mutableStateOf(initialName) }
    me.rerere.zeroagent.ui.mochi.ActionDialog(onDismissRequest = onDismiss, title = { Text(stringResource(R.string.agent_hub_profile)) },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                UserContactAvatar(Modifier.size(72.dp), editable = true)
                PreferenceField(name, { name = it.take(80) }, label = { Text(stringResource(R.string.agent_hub_name)) }, singleLine = true)
            }
        },
        dismissButton = { MochiButton(
            onClick = onDismiss,
            style = MochiButtonStyle.Tonal,
            minHeight = MochiButtonDefaults.IconSizeSmall,
            contentPadding = MochiButtonDefaults.BarContentPadding,
        ) { Text(stringResource(R.string.cancel)) } },
        confirmButton = { MochiButton(
            style = MochiButtonStyle.Filled,
            enabled = name.isNotBlank(),
            onClick = { onSave(name.trim()) },
        ) { Text(stringResource(R.string.agent_hub_save)) } })
}
