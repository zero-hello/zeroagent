package me.rerere.zeroagent.ui.pages.home

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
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
import me.rerere.zeroagent.data.repository.ensurePrimaryAgentChat
import me.rerere.zeroagent.service.ChatService
import me.rerere.zeroagent.ui.components.ai.ModelSelector
import me.rerere.zeroagent.ui.components.ui.ChatPrivacy
import me.rerere.zeroagent.ui.components.ui.ZeroFlowAvatar
import me.rerere.zeroagent.ui.context.LocalNavController
import me.rerere.zeroagent.ui.designsystem.ZeroIcons
import me.rerere.zeroagent.ui.pages.chat.GroupAvatar
import me.rerere.zeroagent.ui.pages.chat.GroupEditorSheet
import me.rerere.zeroagent.ui.theme.JetbrainsMono
import org.koin.compose.koinInject
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.uuid.Uuid

private enum class HubTab { Chats, Automation, Me }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AgentHubPage() {
    val chatService: ChatService = koinInject()
    val store: SettingsStore = koinInject()
    val settings by store.settingsFlow.collectAsStateWithLifecycle(Settings.dummy())
    AgentHubContent(settings, remember(chatService) { chatService.getConversationJobs() })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AgentHubContent(settings: Settings, conversationJobs: Flow<Map<Uuid, Job?>>) {
    val store: SettingsStore = koinInject()
    val repository: ConversationRepository = koinInject()
    val context = LocalContext.current
    val jobs by conversationJobs.collectAsStateWithLifecycle(emptyMap())
    val navigator = LocalNavController.current
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val failure = stringResource(R.string.agent_hub_save_error)
    val defaultAgentName = stringResource(R.string.agent_hub_default_name)
    var tab by rememberSaveable { mutableStateOf(HubTab.Chats) }
    var search by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var menu by remember { mutableStateOf(false) }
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
    val title = when (tab) {
        HubTab.Chats -> R.string.agent_hub_chats
        HubTab.Automation -> R.string.agent_hub_automation
        HubTab.Me -> R.string.agent_hub_me
    }
    val colors = MaterialTheme.colorScheme
    Scaffold(
        containerColor = colors.background,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            Box(Modifier.statusBarsPadding().fillMaxWidth().height(64.dp).padding(horizontal = 20.dp)) {
                Text(stringResource(title), Modifier.align(Alignment.Center), style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold)
                if (tab == HubTab.Chats) {
                    HubCircle(ZeroIcons.Search, stringResource(R.string.accessibility_search), Modifier.align(Alignment.CenterStart)) {
                        search = !search
                        if (!search) query = ""
                    }
                    Box(Modifier.align(Alignment.CenterEnd)) {
                        HubCircle(ZeroIcons.Add, stringResource(R.string.agent_hub_create)) { menu = true }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, shape = RoundedCornerShape(18.dp)) {
                            DropdownMenuItem(text = { Text(stringResource(R.string.agent_hub_create)) }, onClick = { menu = false; create = true })
                            DropdownMenuItem(text = { Text("建立群組聊天") }, onClick = { menu = false; createGroup = true })
                        }
                    }
                }
            }
        },
        bottomBar = {
            HubNavigation(tab, onSelect = { tab = it }, onCreate = { create = true })
        },
        modifier = Modifier.imePadding(),
    ) { insets ->
        LazyColumn(
            Modifier.fillMaxSize().padding(insets).widthIn(max = 720.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (tab) {
                HubTab.Chats -> {
                    if (search) item(key = "search") {
                        OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(),
                            label = { Text(stringResource(R.string.agent_hub_search)) }, singleLine = true,
                            shape = RoundedCornerShape(16.dp))
                    }
                    val term = query.trim()
                    val agents = settings.assistants.filter { assistant ->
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
                                Text(if (jobs[group.id]?.isActive == true) "工作中" else summary ?: "${members.size} 位成員", color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
                        )
                    }
                }
                HubTab.Automation -> item(key = "automation") {
                    HubGroup {
                        HubRow(ZeroIcons.Puzzle, R.string.agent_hub_skills) { navigator.navigate(Screen.Skills) }
                        HubRow(ZeroIcons.Phone, R.string.agent_hub_app_automation) { navigator.navigate(Screen.SettingAccessibility) }
                        HubRow(ZeroIcons.Clock, R.string.agent_hub_tasks) { navigator.navigate(Screen.TaskCenter) }
                        HubRow(ZeroIcons.Pointer, R.string.agent_hub_workflows) { navigator.navigate(Screen.SettingWorkflows) }
                    }
                }
                HubTab.Me -> {
                    item(key = "profile") {
                        HubGroup {
                            val profile = settings.displaySetting
                            HubRow(ZeroIcons.User, R.string.agent_hub_profile, detail = profile.userNickname,
                                leading = { ZeroFlowAvatar(profile.userNickname, profile.userAvatar, Modifier.size(38.dp)) }) {
                                editingProfile = true
                            }
                        }
                    }
                    item(key = "model") {
                        HubGroup {
                            HubRow(ZeroIcons.Brain, R.string.agent_hub_providers, detail = settings.getCurrentChatModel()?.displayName) {
                                navigator.navigate(Screen.SettingProvider)
                            }
                            HubRow(ZeroIcons.Chip, R.string.agent_hub_local_models) { navigator.navigate(Screen.SettingModels) }
                        }
                    }
                    item(key = "options") {
                        HubGroup {
                            HubRow(ZeroIcons.Puzzle, R.string.agent_hub_skills) { navigator.navigate(Screen.Skills) }
                            HubRow(ZeroIcons.Phone, R.string.agent_hub_app_automation) { navigator.navigate(Screen.SettingAccessibility) }
                            HubRow(ZeroIcons.Database, R.string.agent_hub_data) { navigator.navigate(Screen.Backup) }
                            HubRow(ZeroIcons.Link, R.string.google_connectors_apps) { navigator.navigate(Screen.Extensions) }
                            HubRow(ZeroIcons.Settings, R.string.settings) { navigator.navigate(Screen.Setting) }
                        }
                    }
                }
            }
        }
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
    if (create) CreateAgentSheet(settings, saving, onDismiss = { create = false }) { launchChat(it, isNewAgent = true) }
    if (editingProfile) EditAgentProfile(
        settings.displaySetting.userNickname,
        settings.displaySetting.userAvatar,
        onDismiss = { editingProfile = false },
    ) { name, avatar ->
        scope.launch {
            try {
                store.update { current ->
                    current.copy(displaySetting = current.displaySetting.copy(userNickname = name, userAvatar = avatar))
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
private fun AgentContact(assistant: Assistant, name: String, recent: Conversation?, preview: String?, working: Boolean, onClick: () -> Unit) {
    val timestamp = recent?.let { contactTimeFormat.format(it.updateAt.atZone(ZoneId.systemDefault())) }
    Column {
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
                Text(subtitle,
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        HorizontalDivider(Modifier.padding(start = 60.dp), color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun HubNavigation(tab: HubTab, onSelect: (HubTab) -> Unit, onCreate: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Box(Modifier.fillMaxWidth().navigationBarsPadding(), contentAlignment = Alignment.BottomCenter) {
        Row(Modifier.widthIn(max = 520.dp).fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(Modifier.weight(1f).height(60.dp), shape = CircleShape, color = colors.surfaceContainer,
                border = androidx.compose.foundation.BorderStroke(1.dp, colors.outlineVariant)) {
                BoxWithConstraints(Modifier.fillMaxSize().padding(5.dp)) {
                    val cell = maxWidth / HubTab.entries.size
                    val selection by animateDpAsState(cell * tab.ordinal, spring(stiffness = 420f), label = "hubTab")
                    Box(Modifier.offset(x = selection).width(cell).fillMaxHeight().background(colors.surfaceVariant, CircleShape))
                    Row(Modifier.fillMaxSize()) {
                        HubTab.entries.forEach { entry ->
                            val (icon, label) = when (entry) {
                                HubTab.Chats -> ZeroIcons.Chat to R.string.agent_hub_chats
                                HubTab.Automation -> ZeroIcons.Puzzle to R.string.agent_hub_automation
                                HubTab.Me -> ZeroIcons.User to R.string.agent_hub_me
                            }
                            IconButton(onClick = { onSelect(entry) }, Modifier.weight(1f).fillMaxHeight()) {
                                Icon(icon, stringResource(label), tint = if (tab == entry) colors.onSurface else colors.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
            HubCircle(ZeroIcons.Add, stringResource(R.string.agent_hub_create), diameter = 60.dp, onClick = onCreate)
        }
    }
}

@Composable
private fun HubCircle(icon: ImageVector, title: String, modifier: Modifier = Modifier,
    diameter: androidx.compose.ui.unit.Dp = 44.dp, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(onClick, modifier.size(diameter), shape = CircleShape, color = colors.surfaceContainer,
        border = androidx.compose.foundation.BorderStroke(1.dp, colors.outlineVariant)) {
        Box(contentAlignment = Alignment.Center) { Icon(icon, title, Modifier.size(22.dp)) }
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
    onClick: () -> Unit,
) {
    ListItem(
        headlineContent = { Text(stringResource(title)) },
        leadingContent = leading ?: { Icon(icon, null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant) },
        supportingContent = detail?.takeIf(String::isNotBlank)?.let { { Text(it, maxLines = 2, overflow = TextOverflow.Ellipsis) } },
        trailingContent = { Icon(ZeroIcons.Next, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant) },
        colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
        modifier = Modifier.clickable(onClick = onClick).heightIn(min = 56.dp),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreateAgentSheet(settings: Settings, saving: Boolean, onDismiss: () -> Unit, onCreate: (Assistant) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var prompt by rememberSaveable { mutableStateOf("") }
    var modelId by remember { mutableStateOf<Uuid?>(null) }
    var avatar by remember { mutableStateOf<Avatar>(Avatar.Dummy) }
    val colors = MaterialTheme.colorScheme
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp), containerColor = colors.surfaceContainer) {
        Column(Modifier.fillMaxSize().imePadding().padding(horizontal = 24.dp, vertical = 12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                IconButton(onClick = onDismiss) { Icon(ZeroIcons.Close, stringResource(R.string.cancel)) }
                Text(stringResource(R.string.agent_hub_create), style = MaterialTheme.typography.titleMedium)
                Button(enabled = name.isNotBlank() && !saving, onClick = {
                    onCreate(Assistant(name = name.trim(), systemPrompt = prompt.trim(), chatModelId = modelId, avatar = avatar,
                        useAssistantAvatar = avatar != Avatar.Dummy, useGradientBackground = false))
                }) { Text(stringResource(R.string.skill_detail_page_create)) }
            }
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(top = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                ZeroFlowAvatar(
                    name.ifBlank { stringResource(R.string.agent_hub_default_name) },
                    avatar,
                    Modifier.size(76.dp),
                    onUpdate = { avatar = it },
                )
                OutlinedTextField(name, { name = it.take(80) }, Modifier.fillMaxWidth(), singleLine = true,
                    shape = RoundedCornerShape(16.dp), label = { Text(stringResource(R.string.agent_hub_name)) })
                OutlinedTextField(prompt, { prompt = it }, Modifier.fillMaxWidth(), minLines = 2, maxLines = 6,
                    shape = RoundedCornerShape(16.dp), label = { Text(stringResource(R.string.agent_hub_personality)) })
                Text(stringResource(R.string.agent_hub_model), Modifier.align(Alignment.Start), style = MaterialTheme.typography.labelLarge)
                ModelSelector(modelId, settings.providers, ModelType.CHAT, Modifier.fillMaxWidth(), allowClear = modelId != null) {
                    modelId = it.id.takeIf { id -> settings.providers.any { provider -> provider.models.any { model -> model.id == id } } }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun EditAgentProfile(initialName: String, initialAvatar: Avatar, onDismiss: () -> Unit, onSave: (String, Avatar) -> Unit) {
    var name by rememberSaveable(initialName) { mutableStateOf(initialName) }
    var avatar by remember(initialAvatar) { mutableStateOf(initialAvatar) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text(stringResource(R.string.agent_hub_profile)) },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                ZeroFlowAvatar(name, avatar, Modifier.size(72.dp), onUpdate = { avatar = it })
                OutlinedTextField(name, { name = it.take(80) }, label = { Text(stringResource(R.string.agent_hub_name)) }, singleLine = true)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
        confirmButton = { Button(enabled = name.isNotBlank(), onClick = { onSave(name.trim(), avatar) }) { Text(stringResource(R.string.agent_hub_save)) } })
}
