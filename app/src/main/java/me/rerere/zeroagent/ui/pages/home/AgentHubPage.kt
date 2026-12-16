package me.rerere.zeroagent.ui.pages.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.ui.graphics.graphicsLayer
import me.rerere.zeroagent.ui.designsystem.rememberZeroPredictiveDismiss
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.input.nestedscroll.nestedScroll
import io.github.neoruaa.glasmio.scaffold.rememberGlasmioNavigationScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import me.rerere.zeroagent.data.model.Assistant
import me.rerere.zeroagent.data.model.Avatar
import me.rerere.zeroagent.data.model.Conversation
import me.rerere.zeroagent.data.repository.ConversationRepository
import me.rerere.zeroagent.data.repository.ScheduledJobRepository
import me.rerere.zeroagent.data.repository.ensurePrimaryAgentChat
import me.rerere.zeroagent.service.ChatService
import me.rerere.zeroagent.ui.components.ai.ModelSelector
import me.rerere.zeroagent.ui.components.ui.ChatPrivacy
import me.rerere.zeroagent.ui.components.ui.ZeroFlowAvatar
import me.rerere.zeroagent.ui.components.ui.UserContactAvatar
import me.rerere.zeroagent.ui.context.LocalNavController
import me.rerere.zeroagent.ui.designsystem.AutomationActivityChart
import me.rerere.zeroagent.ui.designsystem.ZeroIcons
import me.rerere.zeroagent.ui.pages.setting.SettingsGlyph
import me.rerere.zeroagent.ui.designsystem.glass.ZeroGlassHost
import me.rerere.zeroagent.ui.designsystem.ZeroToast
import me.rerere.zeroagent.ui.designsystem.ZeroGlassIconAction
import me.rerere.zeroagent.ui.components.ui.ZeroAgentScaffold
import me.rerere.zeroagent.ui.designsystem.glass.ZeroLiquidActionMenu
import me.rerere.zeroagent.ui.designsystem.glass.ZeroLiquidMenuAction
import me.rerere.zeroagent.ui.designsystem.glass.ZeroLiquidBottomBar
import me.rerere.zeroagent.ui.designsystem.glass.ZeroLiquidNavItem
import me.rerere.zeroagent.ui.pages.chat.GroupAvatar
import me.rerere.zeroagent.ui.pages.chat.GroupEditorSheet
import me.rerere.zeroagent.ui.theme.JetbrainsMono
import org.koin.compose.koinInject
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
    var search by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var showActivity by rememberSaveable { mutableStateOf(true) }
    var create by rememberSaveable { mutableStateOf(false) }
    var createGroup by rememberSaveable { mutableStateOf(false) }
    val groupStore = remember(context) { AgentGroupStore.get(context) }
    val groups by groupStore.groups.collectAsStateWithLifecycle()
    var editingProfile by rememberSaveable { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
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
                val conversation = repository.ensurePrimaryAgentChat(store, assistant.id)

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
    // Keep the list and scroll-away clocks alive while a detail or another tab is shown.
    val chatsScroll = rememberLazyListState()
    val teamScroll = rememberLazyListState()
    val settingsScroll = rememberLazyListState()
    val chatsDock = rememberGlasmioNavigationScrollState(chatsScroll, enabled = !search)
    val teamDock = rememberGlasmioNavigationScrollState(teamScroll)
    val settingsDock = rememberGlasmioNavigationScrollState(settingsScroll)
    fun dockFor(root: HubTab) = when (root) {
        HubTab.Chats -> chatsDock
        HubTab.Team -> teamDock
        HubTab.Me -> settingsDock
    }
    BackHandler(enabled = search && !create) {
        search = false
        query = ""
    }
    val title = when (tab) {
        HubTab.Chats -> R.string.agent_hub_chats
        HubTab.Team -> R.string.zero_hub_team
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
        ZeroGlassHost(
            modifier = Modifier.fillMaxSize(),
            sampledContent = {
                Box(Modifier.matchParentSize().background(colors.background))
                Crossfade(
                    targetState = tab,
                    modifier = Modifier.align(Alignment.TopCenter).widthIn(max = 720.dp).fillMaxSize(),
                    animationSpec = tween(180, easing = androidx.compose.animation.core.FastOutSlowInEasing),
                    label = "Hub section",
                ) { visibleTab ->
                    val enabledSchedules = if (visibleTab == HubTab.Team) {
                        val scheduleRepository: ScheduledJobRepository = koinInject()
                        val scheduleFlow = remember(scheduleRepository) { scheduleRepository.observeAll() }
                        val schedules by scheduleFlow.collectAsStateWithLifecycle(emptyList())
                        remember(schedules) { schedules.filter { it.enabled }.groupingBy { it.assistantId }.eachCount() }
                    } else emptyMap()
                    LazyColumn(
                        Modifier.fillMaxSize().nestedScroll(dockFor(visibleTab).nestedScrollConnection),
                        userScrollEnabled = visibleTab == tab,
                        state = when (visibleTab) {
                            HubTab.Chats -> chatsScroll
                            HubTab.Team -> teamScroll
                            HubTab.Me -> settingsScroll
                        },
                        contentPadding = PaddingValues(
                            start = 20.dp, end = 20.dp,
                            top = insets.calculateTopPadding() + 76.dp,
                            bottom = insets.calculateBottomPadding() + 92.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        when (visibleTab) {
                            HubTab.Chats -> {
                                val term = query.trim()
                                val agents = settings.assistants.distinctBy(Assistant::id).filter { assistant ->
                                    (assistant.isChatAgent || latest[assistant.id] != null) &&
                                        agentContactName(assistant, defaultAgentName).contains(term, ignoreCase = true)
                                }.sortedWith(compareByDescending<Assistant> { it.id == settings.primaryChatAgentId }
                                    .thenByDescending { latest[it.id]?.updateAt })
                                val visibleGroups = groups.filter { it.name.contains(term, ignoreCase = true) }.sortedByDescending(AgentGroup::pinned)
                                if (agents.isEmpty() && visibleGroups.isEmpty() && !settings.init) item(key = "empty") {
                                    Text(stringResource(if (query.isBlank()) R.string.agent_hub_empty else R.string.agent_hub_no_results),
                                        Modifier.padding(vertical = 20.dp), color = colors.onSurfaceVariant)
                                }
                                items(visibleGroups, key = { "group-${it.id}" }) { group ->
                                    val members = group.memberIds.mapNotNull { id -> settings.assistants.find { it.id == id } }
                                    val locked = ChatPrivacy.appLocked(context) || ChatPrivacy.chatLocked(context, group.id)
                                    val summaryFlow = remember(repository, group.id, locked) {
                                        if (locked) flowOf(null) else repository.observeMessagePreview(group.id)
                                    }
                                    val summary by summaryFlow.collectAsStateWithLifecycle(null)
                                    Row(
                                        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).clickable {
                                            navigator.navigate(Screen.Chat(group.id.toString())) { launchSingleTop = true }
                                        }.padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        GroupAvatar(members)
                                        Column(Modifier.weight(1f)) {
                                            Text(group.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(if (jobs[group.id]?.isActive == true) "工作中" else remember(summary) { summary?.let(::hubPreviewText) } ?: "${members.size} 位成員", color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                        if (group.pinned) Icon(ZeroIcons.Pin, "已置頂", Modifier.size(16.dp), tint = colors.onSurfaceVariant)
                                    }
                                }
                                items(agents, key = { it.id.toString() }) { assistant ->
                                    val recent = latest[assistant.id]
                                    val visible = recent?.takeUnless { ChatPrivacy.appLocked(context) || ChatPrivacy.chatLocked(context, it.id) }
                                    val previewFlow = remember(repository, visible?.id) {
                                        visible?.let { repository.observeMessagePreview(it.id) } ?: flowOf(null)
                                    }
                                    val preview by previewFlow.collectAsStateWithLifecycle(null)
                                    val working = visible?.id?.let { jobs[it]?.isActive } == true
                                    AgentContact(
                                        assistant, agentContactName(assistant, defaultAgentName), visible,
                                        preview.takeIf { visible != null }, working,
                                        onClick = { launchChat(assistant) },
                                        modifier = Modifier.animateItem(),
                                    )
                                }
                            }
                            HubTab.Team -> {
                                item(key = "team-activity") {
                                    OutlinedButton(
                                        onClick = { showActivity = !showActivity },
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text(stringResource(if (showActivity) R.string.zero_hub_hide_activity else R.string.zero_hub_show_activity))
                                        Icon(if (showActivity) ZeroIcons.Up else ZeroIcons.Down, null, Modifier.padding(start = 6.dp))
                                    }
                                }
                                if (showActivity) item(key = "team-chart") { Box(Modifier.animateItem()) { AutomationActivityChart() } }
                                item(key = "team-title") {
                                    Text(stringResource(R.string.zero_hub_agents), style = MaterialTheme.typography.titleLarge)
                                }
                                val teamAgents = settings.assistants.filter(Assistant::isChatAgent)
                                    .sortedByDescending { it.id == settings.primaryChatAgentId }
                                if (teamAgents.isEmpty()) item(key = "team-empty") {
                                    Text(stringResource(R.string.zero_hub_empty_agents), color = colors.onSurfaceVariant)
                                }
                                items(teamAgents.chunked(2), key = { row -> "team-agents-${row.first().id}" }) { row ->
                                    Row(Modifier.fillMaxWidth().animateItem(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        row.forEach { assistant ->
                                            TeamAgentCard(
                                                assistant = assistant,
                                                primary = assistant.id == settings.primaryChatAgentId,
                                                enabledCount = enabledSchedules[assistant.id.toString()] ?: 0,
                                                modifier = Modifier.weight(1f),
                                                onClick = { navigator.navigate(Screen.ChatAgentProfile(assistant.id.toString())) { launchSingleTop = true } },
                                            )
                                        }
                                        if (row.size == 1) Spacer(Modifier.weight(1f))
                                    }
                                }
                                item(key = "team-groups-title") {
                                    Text(stringResource(R.string.zero_hub_groups), style = MaterialTheme.typography.titleLarge)
                                }
                                if (groups.isEmpty()) item(key = "team-groups-empty") {
                                    Text(stringResource(R.string.zero_hub_empty_groups), color = colors.onSurfaceVariant)
                                }
                                items(groups.sortedByDescending(AgentGroup::pinned), key = { "team-group-${it.id}" }) { group ->
                                    val members = group.memberIds.mapNotNull { id -> settings.assistants.find { it.id == id } }
                                    HubGroup {
                                        HubRow(
                                            icon = ZeroIcons.Chat,
                                            title = R.string.zero_hub_groups,
                                            titleOverride = group.name,
                                            detail = pluralStringResource(R.plurals.zero_hub_member_count, members.size, members.size),
                                            leading = { GroupAvatar(members) },
                                        ) { navigator.navigate(Screen.Chat(group.id.toString())) { launchSingleTop = true } }
                                    }
                                }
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
                                        HubRow(ZeroIcons.Chip, R.string.agent_hub_local_models) { navigator.navigate(Screen.SettingModels) }
                                    }
                                }
                                item(key = "options") {
                                    HubGroup {
                                        HubRow(ZeroIcons.Puzzle, R.string.agent_hub_skills) { navigator.navigate(Screen.Skills) }
                                        HubRow(ZeroIcons.Phone, R.string.agent_hub_app_automation) { navigator.navigate(Screen.SettingAccessibility) }
                                        HubRow(ZeroIcons.Clock, R.string.agent_hub_tasks) { navigator.navigate(Screen.TaskCenter) }
                                        HubRow(ZeroIcons.Pointer, R.string.agent_hub_workflows) { navigator.navigate(Screen.SettingWorkflows) }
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
                ZeroHubTitle(
                    title = stringResource(if (tab == HubTab.Chats) R.string.app_name else title),
                    scroll = listState,
                    modifier = Modifier.align(Alignment.TopCenter),
                ) {
                    if (tab != HubTab.Me) {
                        ZeroLiquidActionMenu(
                            icon = ZeroIcons.Add,
                            description = stringResource(R.string.agent_hub_create),
                            modifier = Modifier.align(Alignment.CenterEnd),
                            actions = listOf(
                                ZeroLiquidMenuAction(stringResource(R.string.agent_hub_create), ZeroIcons.User) { create = true },
                                ZeroLiquidMenuAction(stringResource(R.string.zero_hub_create_group), ZeroIcons.Puzzle) { createGroup = true },
                            ),
                        )
                    }
                }
                ZeroLiquidBottomBar(
                    items = listOf(
                        ZeroLiquidNavItem(stringResource(R.string.agent_hub_chats), ZeroIcons.Chat),
                        ZeroLiquidNavItem(stringResource(R.string.zero_hub_team), ZeroIcons.Puzzle),
                        ZeroLiquidNavItem(stringResource(R.string.agent_hub_me), ZeroIcons.User),
                    ),
                    selectedIndex = tab.ordinal,
                    navigationScroll = dockFor(tab),
                    onSelect = ::selectPage,
                    searching = search,
                    query = query,
                    onQueryChange = { query = it },
                    onSearchToggle = {
                        search = !search
                        if (search) selectPage(HubTab.Chats.ordinal) else query = ""
                    },
                    modifier = Modifier.align(Alignment.BottomCenter).widthIn(max = 600.dp),
                )
            },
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
    if (createGroup) GroupEditorSheet(settings.assistants.filter(Assistant::isChatAgent), saving = saving,
        onDismiss = { createGroup = false }, onSave = { name, ids ->
            if (!saving) {
                saving = true
                scope.launch {
                    val group = AgentGroup(name = name, memberIds = ids)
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

private fun agentContactName(assistant: Assistant, defaultName: String) = assistant.name.ifBlank { defaultName }

@Composable
private fun AgentContact(assistant: Assistant, name: String, recent: Conversation?, preview: String?, working: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val timestamp = recent?.let { contactTimeFormat.format(it.updateAt.atZone(ZoneId.systemDefault())) }
    Column(modifier) {
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 66.dp).padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ZeroFlowAvatar(name, assistant.avatar, Modifier.size(48.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (timestamp != null) Text(timestamp, style = MaterialTheme.typography.labelSmall, fontFamily = JetbrainsMono,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                val subtitle = if (working) stringResource(R.string.agent_hub_working) else
                    preview ?: recent?.title?.takeIf(String::isNotBlank) ?: stringResource(R.string.agent_hub_new_chat)
                Text(remember(subtitle) { hubPreviewText(subtitle) },
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        HorizontalDivider(Modifier.padding(start = 60.dp), color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun HubGroup(content: @Composable ColumnScope.() -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(shape = RoundedCornerShape(22.dp), color = colors.surfaceContainer,
        border = androidx.compose.foundation.BorderStroke(1.dp, colors.outlineVariant)) { Column(content = content) }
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
    ListItem(
        headlineContent = { Text(titleOverride ?: stringResource(title)) },
        leadingContent = leading ?: { SettingsGlyph(icon) },
        supportingContent = detail?.takeIf(String::isNotBlank)?.let { { Text(it, maxLines = 2, overflow = TextOverflow.Ellipsis) } },
        trailingContent = { Icon(ZeroIcons.Next, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant) },
        colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
        modifier = Modifier.clickable(onClick = onClick).heightIn(min = 56.dp),
    )
}

@Composable
private fun TeamAgentCard(
    assistant: Assistant,
    primary: Boolean,
    enabledCount: Int,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val name = agentContactName(assistant, stringResource(R.string.agent_hub_default_name))
    val colors = MaterialTheme.colorScheme
    Card(onClick = onClick, modifier = modifier, shape = RoundedCornerShape(22.dp)) {
        Column(
            Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween) {
                ZeroFlowAvatar(name, assistant.avatar, Modifier.size(52.dp))
                if (primary) {
                    Text(
                        stringResource(R.string.zero_hub_primary),
                        Modifier.clip(CircleShape).background(colors.primaryContainer).padding(horizontal = 7.dp, vertical = 3.dp),
                        color = colors.onPrimaryContainer,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                    )
                }
            }
            Text(name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                stringResource(R.string.zero_hub_agent_role),
                color = colors.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
                minLines = 2,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                pluralStringResource(R.plurals.zero_hub_enabled_automations, enabledCount, enabledCount),
                color = colors.onSurfaceVariant,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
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
    val draftId = rememberSaveable { Uuid.random().toString() }
    var modelId by rememberSaveable { mutableStateOf<String?>(null) }
    var avatar by remember { mutableStateOf<Avatar>(Avatar.Dummy) }
    val colors = MaterialTheme.colorScheme
    val backProgress = rememberZeroPredictiveDismiss { if (!saving) onDismiss() }
    ZeroAgentScaffold(
        modifier = Modifier.fillMaxSize().imePadding().graphicsLayer {
            val progress = backProgress.value
            translationX = size.width * .56f * progress
            scaleX = 1f - .045f * progress
            scaleY = scaleX
        },
        containerColor = colors.background,
        snackbarHost = { me.rerere.zeroagent.ui.components.ui.TopSnackbar(snackbar) },
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(stringResource(R.string.agent_hub_create), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    ZeroGlassIconAction(onClick = onDismiss, enabled = !saving) {
                        Icon(ZeroIcons.Close, stringResource(R.string.cancel))
                    }
                },
                actions = {
                    me.rerere.zeroagent.ui.designsystem.ZeroCapsuleButton(
                        enabled = name.isNotBlank() && !saving,
                        onClick = {
                            onCreate(Assistant(
                                id = Uuid.parse(draftId),
                                name = name.trim(),
                                systemPrompt = prompt.trim(),
                                chatModelId = modelId?.let { Uuid.parse(it) },
                                avatar = avatar,
                                useAssistantAvatar = avatar != Avatar.Dummy,
                                useGradientBackground = false,
                            ))
                        },
                        modifier = Modifier.padding(end = 8.dp),
                    ) { Text(stringResource(R.string.skill_detail_page_create)) }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            )
        },
    ) { insets ->
        Column(
            Modifier.fillMaxSize().padding(insets).consumeWindowInsets(insets)
                .verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            ZeroFlowAvatar(
                name.ifBlank { stringResource(R.string.agent_hub_default_name) },
                avatar,
                Modifier.size(80.dp),
                onUpdate = { avatar = it },
            )
            OutlinedTextField(
                name, { name = it.take(80) }, Modifier.fillMaxWidth(), singleLine = true,
                enabled = !saving,
                shape = RoundedCornerShape(16.dp),
                label = { Text(stringResource(R.string.zero_hub_required_name)) },
                supportingText = if (name.isBlank()) ({ Text(stringResource(R.string.zero_hub_name_hint)) }) else null,
            )
            OutlinedTextField(
                prompt, { prompt = it }, Modifier.fillMaxWidth(), minLines = 2, maxLines = 6,
                enabled = !saving,
                shape = RoundedCornerShape(16.dp),
                label = { Text(stringResource(R.string.agent_hub_personality)) },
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
    me.rerere.zeroagent.ui.components.ui.ZeroAgentAlertDialog(onDismissRequest = onDismiss, title = { Text(stringResource(R.string.agent_hub_profile)) },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                UserContactAvatar(Modifier.size(72.dp), editable = true)
                OutlinedTextField(name, { name = it.take(80) }, label = { Text(stringResource(R.string.agent_hub_name)) }, singleLine = true)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
        confirmButton = { Button(enabled = name.isNotBlank(), onClick = { onSave(name.trim()) }) { Text(stringResource(R.string.agent_hub_save)) } })
}
