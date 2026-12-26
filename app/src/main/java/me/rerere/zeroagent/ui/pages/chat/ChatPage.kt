package me.rerere.zeroagent.ui.pages.chat

import ui.feice.mochi.basic.MochiSurface
import app.zeroagent.mochi.mochiRoundedShape
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiButtonDefaults


import me.rerere.zeroagent.ui.components.ai.ModelListSheet
import me.rerere.zeroagent.ui.components.ai.rememberModelListState
import me.rerere.ai.provider.ModelType

import me.rerere.zeroagent.ui.mochi.frostedTopEdge

import ui.feice.mochi.basic.MochiIconButton
import ui.feice.mochi.basic.MochiButton
import me.rerere.zeroagent.ui.mochi.RoutePanel
import me.rerere.zeroagent.ui.mochi.PanelKind

import me.rerere.zeroagent.ui.motion.*

import me.rerere.zeroagent.data.datastore.getCompactionContextLength
import me.rerere.zeroagent.data.datastore.getContextCompactionTargetTokens
import me.rerere.zeroagent.ui.mochi.ActionDialog as AlertDialog
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.graphics.Brush
import me.rerere.zeroagent.ui.mochi.normalizeColorSpace
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import me.rerere.zeroagent.ui.mochi.ContentSheet as ModalBottomSheet
import me.rerere.zeroagent.ui.mochi.RouteScaffold as Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import me.rerere.zeroagent.data.lab.LabPreferences
import me.rerere.zeroagent.ui.pages.lab.DraftRedactionDialog
import me.rerere.zeroagent.ui.motion.LocalConversationReplyMotion
import me.rerere.zeroagent.ui.motion.ReplyMotion
import me.rerere.zeroagent.ui.components.ui.rememberMotionEnabled
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.rerere.zeroagent.ui.components.ui.ToastType
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import me.rerere.ai.provider.Model
import me.rerere.ai.core.MessageRole
import me.rerere.ai.ui.UIMessagePart
import me.rerere.ai.ui.UIMessage
import me.rerere.zeroagent.ui.mochi.ZeroIcons
import me.rerere.ai.provider.ProviderSetting
import me.rerere.zeroagent.R
import me.rerere.zeroagent.ui.components.message.LocalPendingMessageReview
import me.rerere.zeroagent.ui.components.message.PendingMessageReview
import me.rerere.zeroagent.ui.components.message.PendingMessageReviewButton
import me.rerere.zeroagent.data.chat.ChatCommandEffect
import me.rerere.zeroagent.data.chat.ChatSlashCommand
import me.rerere.zeroagent.data.datastore.Settings
import me.rerere.zeroagent.data.datastore.findModelById
import me.rerere.zeroagent.data.datastore.findProvider
import me.rerere.zeroagent.data.datastore.getCurrentAssistant
import me.rerere.zeroagent.data.datastore.assistantForModel
import me.rerere.zeroagent.data.ai.AssistantResolver
import me.rerere.zeroagent.ui.components.ui.AgentAvatarContent
import me.rerere.zeroagent.ui.mochi.AppPalette
import me.rerere.zeroagent.ui.mochi.RouteLayers
import androidx.compose.ui.semantics.Role
import me.rerere.zeroagent.data.files.FilesManager
import me.rerere.zeroagent.data.files.importComposerAttachment
import me.rerere.zeroagent.data.chat.ChatExtras
import me.rerere.zeroagent.ui.theme.LocalDarkMode
import me.rerere.zeroagent.data.model.Assistant
import me.rerere.zeroagent.data.model.Conversation
import me.rerere.zeroagent.data.groups.AgentGroupStore
import me.rerere.zeroagent.data.repository.ConversationRepository
import me.rerere.zeroagent.data.repository.WorkspaceRepository
import me.rerere.zeroagent.service.ChatService
import me.rerere.zeroagent.service.ChatError
import me.rerere.zeroagent.ui.components.ai.ChatAttachmentPickerActions
import me.rerere.zeroagent.ui.components.ai.completion.*
import me.rerere.zeroagent.Screen
import me.rerere.zeroagent.ui.components.ai.ChatInput
import me.rerere.zeroagent.ui.components.ai.completion.WorkspaceCompletionProvider
import me.rerere.zeroagent.ui.components.ai.rememberChatAttachmentPickerActions
import me.rerere.zeroagent.ui.context.LocalNavController
import me.rerere.zeroagent.ui.context.LocalToaster
import me.rerere.zeroagent.ui.context.Navigator
import me.rerere.zeroagent.ui.hooks.ChatInputState
import me.rerere.zeroagent.subagent.SubAgentRegistry
import me.rerere.zeroagent.subagent.SubAgentRun
import me.rerere.zeroagent.subagent.SubAgentStatus
import me.rerere.zeroagent.utils.base64Decode
import me.rerere.zeroagent.utils.navigateToChatPage
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject
import org.koin.core.parameter.parametersOf
import kotlin.uuid.Uuid

@Composable
internal fun ChatPage(
    id: Uuid,
    text: String?,
    files: List<Uri>,
    nodeId: Uuid? = null,
    importId: String? = null,
    onImportConsumed: () -> Unit = {},
    askDraft: me.rerere.zeroagent.ui.mochi.ZeroAskDraft? = null,
    onAskDraftConsumed: () -> Unit = {},
) {
    val vm: ChatVM = koinViewModel(
        parameters = {
            parametersOf(id.toString())
        }
    )
    val filesManager: FilesManager = koinInject()
    val attachmentToaster = LocalToaster.current
    val navController = LocalNavController.current

    val setting by vm.settings.collectAsStateWithLifecycle()
    val conversation by vm.conversation.collectAsStateWithLifecycle()
    val displayConversation by vm.displayConversation.collectAsStateWithLifecycle()
    val loadingJob by vm.conversationJob.collectAsStateWithLifecycle()
    val processingStatus by vm.processingStatus.collectAsStateWithLifecycle()
    val currentChatModel by vm.currentChatModel.collectAsStateWithLifecycle()
    val warmingModel = WarmChatModel(id, currentChatModel, setting.providers, loadingJob != null)
    val errors by vm.errors.collectAsStateWithLifecycle()
    // U4 — the sub-agent registry is not collected anywhere in the UI today, so a parent turn that
    // dispatched background work had no live signal at all. Fold it into the status line the chat
    // already shows instead of adding a second surface.
    val subAgentRegistry: SubAgentRegistry = koinInject()
    val subAgentRuns by subAgentRegistry.runs.collectAsStateWithLifecycle()
    val activeSubAgents = remember(id, subAgentRuns) {
        subAgentRuns.values.filter {
            it.parentChatId == id.toString() &&
                (it.status == SubAgentStatus.RUNNING || it.status == SubAgentStatus.PENDING)
        }
    }
    val subAgentStatus = subAgentStatusLine(activeSubAgents)
    var showSubAgentMonitor by remember(id) { mutableStateOf(false) }



    val startVoiceMode = rememberVoiceModeStarter(vm, setting)

    val inputState = vm.inputState

    var importedRouteContent by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(files, text, importId) {
        if ((importId == null && importedRouteContent) || (files.isEmpty() && text.isNullOrBlank())) {
            return@LaunchedEffect
        }
        val (parts, rejected) = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val rejected = mutableListOf<String>()
            files.mapNotNull { source -> filesManager.importComposerAttachment(source, onRejected = { rejected.add(it) }) } to rejected
        }
        rejected.forEach { attachmentToaster.show(it, type = ToastType.Error) }
        inputState.messageContent += parts
        text?.base64Decode()?.takeIf(String::isNotEmpty)?.let { decoded ->
            if (inputState.textContent.text.isNotEmpty()) inputState.appendText("\n\n")
            inputState.appendText(decoded)
        }
        if (importId == null) importedRouteContent = true
        onImportConsumed()
    }

    val chatListState = rememberSaveable(id.toString(), saver = LazyListState.Saver) { LazyListState() }
    val latestNodes by rememberUpdatedState(displayConversation.messageNodes)
    var consumedSearch by rememberSaveable(id.toString()) { mutableStateOf<String?>(null) }
    var initializedList by rememberSaveable(id.toString()) { mutableStateOf(false) }
    var searchHighlight by remember(id) { mutableStateOf<Uuid?>(null) }
    LaunchedEffect(id, nodeId, chatListState) {
        if (nodeId != null && consumedSearch != nodeId.toString()) {
            val index = snapshotFlow { latestNodes.displayIndexOf(nodeId) }.first { it >= 0 }
            searchHighlight = nodeId
            chatListState.requestScrollToItem(index)
            consumedSearch = nodeId.toString()
            initializedList = true
            delay(2_000)
            searchHighlight = null
        } else if (nodeId == null && !initializedList) {
            val nodes = snapshotFlow { latestNodes }.first { it.isNotEmpty() }
            chatListState.requestScrollToItem(nodes.groupAutomaticCompactionMessages().size)
            initializedList = true
        }
    }

    run {
        ChatPageContent(
            onStartVoiceMode = startVoiceMode,
            inputState = inputState,
            loadingJob = loadingJob,
            processingStatus = processingStatus,
            subAgentStatus = subAgentStatus,
            onOpenSubAgentMonitor = { showSubAgentMonitor = true },
            setting = setting,
            conversation = conversation,
            navController = navController,
            vm = vm,
            chatListState = chatListState,
            searchHighlight = searchHighlight,

            currentChatModel = currentChatModel,
            warmingModel = warmingModel,
            askDraft = askDraft,
            onAskDraftConsumed = onAskDraftConsumed,
            errors = errors,
            onDismissError = { vm.dismissError(it) },
            onClearAllErrors = { vm.clearAllErrors() },
        )
        if (showSubAgentMonitor) {
            SubAgentMonitorSheet(activeSubAgents, { showSubAgentMonitor = false }, { subAgentRegistry.requestCancel(it) })
        }
    }
}

/**
 * U4 — a one-line live summary of the sub-agent runs in flight, folded into the chat's existing
 * status line. Shows how many are running and how long the oldest has been going, and re-composes
 * once a second so the elapsed time keeps moving — the moving clock is the "still alive" signal
 * that was missing while a parent turn waited on background work. Returns null when none are
 * active, so the status line is exactly as before on an install that never dispatches.
 */
@Composable
private fun subAgentStatusLine(active: List<SubAgentRun>): String? {
    if (active.isEmpty()) return null
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(active.size) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(1_000)
        }
    }
    val oldestStartMs = active.minOf { it.startedAtMs }
    val elapsedSeconds = ((nowMs - oldestStartMs) / 1_000L).coerceAtLeast(0L)
    return stringResource(
        R.string.chat_page_subagents_running,
        active.size,
        formatElapsed(elapsedSeconds),
    )
}

private fun formatElapsed(seconds: Long): String {
    val minutes = seconds / 60
    val remaining = seconds % 60
    return "%d:%02d".format(minutes, remaining)
}

@Composable
private fun ChatPageContent(
    onStartVoiceMode: () -> Unit,
    inputState: ChatInputState,
    loadingJob: Job?,
    processingStatus: String? = null,
    subAgentStatus: String? = null,
    onOpenSubAgentMonitor: () -> Unit = {},
    setting: Settings,
    conversation: Conversation,

    navController: Navigator,
    vm: ChatVM,
    chatListState: LazyListState,
    searchHighlight: Uuid?,
    currentChatModel: Model?,
    warmingModel: Boolean,
    askDraft: me.rerere.zeroagent.ui.mochi.ZeroAskDraft?,
    onAskDraftConsumed: () -> Unit,
    errors: List<ChatError>,
    onDismissError: (Uuid) -> Unit,
    onClearAllErrors: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val toaster = LocalToaster.current
    val context = LocalContext.current
    val localizedResources = androidx.compose.ui.platform.LocalResources.current
    val reviewStore = remember(context, conversation.id) { PendingMessageReview(context, conversation.id) }
    val workspaceRepository: WorkspaceRepository = koinInject()
    val turnFooters by vm.turnFooters.collectAsStateWithLifecycle()
    val groupStore = remember(context) { AgentGroupStore.get(context) }
    val groups by groupStore.groups.collectAsStateWithLifecycle()
    val group = groups.firstOrNull { it.id == conversation.id }
    val members = group?.memberIds.orEmpty().mapNotNull { id -> setting.assistants.find { it.id == id } }
    val conversationRepository: ConversationRepository = koinInject()
    val chatService: ChatService = koinInject()
    var showGroupInfo by rememberSaveable(conversation.id.toString()) { mutableStateOf(false) }
    var showSharedFiles by rememberSaveable(conversation.id.toString()) { mutableStateOf(false) }
    var showDeleteGroup by rememberSaveable(conversation.id.toString()) { mutableStateOf(false) }
    var savingGroup by remember(conversation.id) { mutableStateOf(false) }
    val exitRoom: () -> Unit = {
        if (navController.canPopBackStack()) navController.popBackStack()
        else navController.navigate(Screen.AgentHub) { launchSingleTop = true }
    }
    fun changeGroup(action: suspend () -> Unit) {
        if (savingGroup) return
        savingGroup = true
        scope.launch {
            try {
                action()
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                toaster.show(error.message ?: "無法更新群組", type = me.rerere.zeroagent.ui.components.ui.ToastType.Error)
            } finally {
                savingGroup = false
            }
        }
    }
    var previewMode by rememberSaveable { mutableStateOf(false) }
    val assistant = AssistantResolver.forConversation(setting, conversation.assistantId).assistant
    var activeQuote by remember(conversation.id) { mutableStateOf<String?>(null) }
    var quoteFocusRequest by remember(conversation.id) { mutableIntStateOf(0) }
    LaunchedEffect(askDraft, inputState.editingMessage) {
        val draft = askDraft ?: return@LaunchedEffect
        if (inputState.isEditing()) return@LaunchedEffect
        activeQuote = draft.quote
        if (draft.question.isNotBlank()) {
            if (inputState.textContent.text.isNotEmpty()) inputState.appendText("\n\n")
            inputState.appendText(draft.question)
        }
        quoteFocusRequest++
        onAskDraftConsumed()
    }
    fun currentDraftWithQuote(): List<UIMessagePart> {
        val draft = inputState.getContents()
        val query = activeQuote ?: return draft
        if (inputState.isEditing()) return draft
        val quote = me.rerere.zeroagent.ui.mochi.quotedChatText(query)
        val firstText = draft.firstOrNull() as? UIMessagePart.Text
        return if (firstText == null) listOf(UIMessagePart.Text(quote)) + draft
        else listOf(UIMessagePart.Text("$quote\n\n${firstText.text}")) + draft.drop(1)
    }
    val attachmentPickerActions = rememberChatAttachmentPickerActions(
        inputState = inputState,
        setting = setting,
    )

    var slashCompress by remember { mutableStateOf(false) }
    var slashHelp by remember { mutableStateOf(false) }
    fun handleSlash(draft: String): Boolean = vm.handleSlashCommand(draft) { effect ->
        when (effect) {
            ChatCommandEffect.COMPACT -> slashCompress = true
            ChatCommandEffect.IMAGE -> navController.navigate(Screen.ImageGen)
            ChatCommandEffect.VOICE -> onStartVoiceMode()
            ChatCommandEffect.ACCESS, ChatCommandEffect.DELEGATE_ACCESS ->
                navController.navigate(Screen.ChatAgentProfile(assistant.id.toString())) { launchSingleTop = true }
            ChatCommandEffect.HELP -> slashHelp = true
            ChatCommandEffect.DIRECTIVE_SAVED ->
                toaster.show(localizedResources.getString(R.string.zeroagent8_directive_saved))
            ChatCommandEffect.DIRECTIVE_REMOVED ->
                toaster.show(localizedResources.getString(R.string.zeroagent8_directive_off))
            ChatCommandEffect.GOAL_USAGE ->
                toaster.show(localizedResources.getString(R.string.zeroagent8_goal_usage))
        }
    }
    if (slashCompress) me.rerere.zeroagent.ui.components.ai.CompressContextDialog(
        defaultTargetTokens = setting.getContextCompactionTargetTokens(setting.getCompactionContextLength(currentChatModel)),
        onDismiss = { slashCompress = false }, onConfirm = vm::handleCompressContext)
    if (slashHelp) AlertDialog(onDismissRequest = { slashHelp = false },
        title = { Text(stringResource(R.string.zeroagent8_commands)) },
        text = { Column { ChatSlashCommand.entries.forEach { Text("/" + it.command + " — " + stringResource(it.description)) } } },
        confirmButton = { MochiButton(
            onClick = { slashHelp = false },
            style = MochiButtonStyle.Tonal,
            minHeight = MochiButtonDefaults.IconSizeSmall,
            contentPadding = MochiButtonDefaults.BarContentPadding,
        ) { Text(stringResource(R.string.zeroagent_voice_ok)) } })
    val completionProviders = remember(context, assistant.workspaceId, conversation.workspaceCwd, workspaceRepository) {
        listOf(SlashCommandCompletionProvider(context)) + (assistant.workspaceId?.let { workspaceId ->
            listOf(
                WorkspaceCompletionProvider(
                    workspaceId = workspaceId.toString(),
                    repository = workspaceRepository,
                    currentCwd = conversation.workspaceCwd,
                )
            )
        }.orEmpty())
    }

    val onUpdateChatModel: (Model) -> Unit = { model -> vm.setChatModel(model = model) }
    val modelPicker = rememberModelListState(currentChatModel?.id, setting.providers, ModelType.CHAT)
    val boundAgent = setting.assistants.firstOrNull { it.primaryConversationId == conversation.id }
    val requestedModel = conversation.chatModelId ?: boundAgent?.chatModelId ?: setting.chatModelId
    val usableModel = remember(setting.providers, requestedModel) {
        setting.providers.any { it.enabled && it.models.any { model -> model.id == requestedModel && model.type == ModelType.CHAT } }
    }
    var prompted by rememberSaveable(conversation.id.toString()) { mutableStateOf(false) }
    LaunchedEffect(boundAgent?.id, usableModel, group?.id, setting.init) {
        if (!setting.init && !prompted && group == null && boundAgent?.isChatAgent == true && !usableModel) {
            prompted = true
            modelPicker.open()
        }
    }
    ModelListSheet(modelPicker, onSelect = onUpdateChatModel)

    var composerAnchor by remember(conversation.id) { mutableStateOf<Offset?>(null) }
    var pendingOrigin by remember(conversation.id) { mutableStateOf<Offset?>(null) }
    var sendMotion by remember(conversation.id) { mutableStateOf<me.rerere.zeroagent.ui.mochi.ZeroSendMotion?>(null) }
    fun markOutgoingMessage() {
        pendingOrigin = composerAnchor
    }
    val maskEnabled by remember(context) { LabPreferences.flow(context, "redaction", "false") }
        .collectAsStateWithLifecycle(LabPreferences.get(context, "redaction", "false"))
    var draftToMask by remember(conversation.id) { mutableStateOf<List<UIMessagePart>?>(null) }
    draftToMask?.takeIf { maskEnabled == "true" }?.let { outgoing ->
        DraftRedactionDialog(outgoing, onSend = { selected ->
            draftToMask = null
            markOutgoingMessage()
            vm.handleMessageSend(selected)
            inputState.clearInput()
            activeQuote = null
        }, onDismiss = { draftToMask = null })
    }
    val visibleConversation by vm.displayConversation.collectAsStateWithLifecycle()
    val lastSavedUserId = visibleConversation.currentMessages.lastOrNull { it.role == me.rerere.ai.core.MessageRole.USER }?.id
    var observedUserId by remember(conversation.id) { mutableStateOf(lastSavedUserId) }
    LaunchedEffect(lastSavedUserId) {
        if (pendingOrigin != null && lastSavedUserId != null && lastSavedUserId != observedUserId) {
            sendMotion = pendingOrigin?.let { me.rerere.zeroagent.ui.mochi.ZeroSendMotion(lastSavedUserId, it) }
            pendingOrigin = null
            delay(1300)
            sendMotion = null
        }
        observedUserId = lastSavedUserId
    }
    TTSAutoPlay(vm = vm, setting = setting, conversation = conversation)
    val pawsFlow = remember(context) { LabPreferences.flow(context, "cat_paws", "false") }
    val paws by pawsFlow.collectAsStateWithLifecycle(initialValue = "false")
    val motionEnabled = rememberMotionEnabled()
    val liveReplyMotion = if (motionEnabled) ReplyMotion("soft", paws == "true") else null
    val forkFlow = remember(context) { LabPreferences.flow(context, "chat_fork", "false") }
    val forkEnabled by forkFlow.collectAsStateWithLifecycle(initialValue = LabPreferences.get(context, "chat_fork", "false"))
    var regenerateInBranch by remember(conversation.id) { mutableStateOf<UIMessage?>(null) }
    regenerateInBranch?.let { original ->
        AlertDialog(
            onDismissRequest = { regenerateInBranch = null },
            title = { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_regenerate_from_this_message)) },
            text = { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_zeroagent_will_start_a_new_branch_here)) },
            confirmButton = {
                MochiButton(
                    onClick = {
                    regenerateInBranch = null
                    scope.launch {
                        try {
                            val branch = vm.regenerateInFork(original)
                            navigateToChatPage(navController, chatId = branch.id)
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            toaster.show("無法從這則訊息建立分支，請稍後再試。", type = ToastType.Error)
                        }
                    }
                },
                    style = MochiButtonStyle.Tonal,
                    minHeight = MochiButtonDefaults.IconSizeSmall,
                    contentPadding = MochiButtonDefaults.BarContentPadding,
                ) { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_create_branch_and_generate)) }
            },
            dismissButton = {
                MochiButton(
                    onClick = { regenerateInBranch = null },
                    style = MochiButtonStyle.Tonal,
                    minHeight = MochiButtonDefaults.IconSizeSmall,
                    contentPadding = MochiButtonDefaults.BarContentPadding,
                ) { Text(stringResource(R.string.cancel)) }
            },
        )
    }

    MochiSurface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier.fillMaxSize(), shape = androidx.compose.ui.graphics.RectangleShape) {
        Scaffold(containerColor = Color.Transparent) { innerPadding ->
            // Pad the transcript for resting position while allowing it to move under the controls.
            var composerHeightPx by remember { mutableIntStateOf(0) }
            val composerHeight = with(LocalDensity.current) { composerHeightPx.toDp() }
            var topBarHeightPx by remember { mutableStateOf(0) }
            val topBarHeight = with(LocalDensity.current) { topBarHeightPx.toDp() }
            val layoutDirection = LocalLayoutDirection.current
            val listInset = PaddingValues(
                start = innerPadding.calculateLeftPadding(layoutDirection),
                // Reserve the stacked avatar + title even on the first layout pass.
                top = maxOf(topBarHeight, innerPadding.calculateTopPadding() + 96.dp) + 12.dp,
                end = innerPadding.calculateRightPadding(layoutDirection),
                bottom = maxOf(innerPadding.calculateBottomPadding(), composerHeight),
            )
            RouteLayers(
                modifier = Modifier.fillMaxSize().imePadding(),
                topEdge = listInset.calculateTopPadding(),
                sampledContent = {
                    Box(Modifier.matchParentSize().background(MaterialTheme.colorScheme.background))
                    AssistantBackground(setting = setting, modifier = Modifier)
                    CompositionLocalProvider(
                        me.rerere.zeroagent.ui.mochi.LocalSelectedTextAsk provides { selected ->
                            if (!inputState.isEditing()) {
                                activeQuote = selected.take(4_000)
                                quoteFocusRequest += 1
                            }
                        },
                        me.rerere.zeroagent.ui.mochi.LocalZeroSendMotion provides sendMotion.takeIf { motionEnabled },
                        LocalConversationReplyMotion provides liveReplyMotion,
                        LocalPendingMessageReview provides reviewStore,
                    ) {
                    val currentPhoneTool = if (loadingJob != null) {
                        conversation.currentMessages.asReversed().firstOrNull { message ->
                            message.role == me.rerere.ai.core.MessageRole.ASSISTANT
                        }?.parts?.filterIsInstance<me.rerere.ai.ui.UIMessagePart.Tool>()?.lastOrNull { tool ->
                            me.rerere.zeroagent.data.ai.PhoneAgentGuidance.isPhoneTool(tool.toolName) &&
                                tool.executionStartedAt != null && !tool.isExecuted
                        }
                    } else null
                    if (visibleConversation.currentMessages.isNotEmpty() || loadingJob != null || errors.isNotEmpty()) ChatList(
                        innerPadding = listInset,
                        conversation = visibleConversation,
                        turnFooters = turnFooters,
                        state = chatListState,
                        searchHighlight = searchHighlight,
                        loading = loadingJob != null,
                        processingStatus = processingStatus,
                        phoneOperationActive = currentPhoneTool != null,
                        onStopPhoneOperation = vm::stopGeneration,
                        onAppInstruction = { vm.handleMessageSend(listOf(UIMessagePart.Text(it))) },
                        previewMode = previewMode,
                        settings = setting,

                        errors = errors,
                        onDismissError = onDismissError,
                        onClearAllErrors = onClearAllErrors,
                        onRegenerate = {
                            if (conversation.messageNodes.lastOrNull()?.messages?.any { version -> version.id == it.id } == true) {
                                vm.regenerateAtMessage(it)
                            } else {
                                regenerateInBranch = it
                            }
                        },
                        onQuote = { message ->
                            val quote = message.toText().trim().take(4000).lineSequence().joinToString("\n") { "> $it" }
                            if (quote.isNotBlank()) {
                                val previous = inputState.textContent.text.toString()
                                if (inputState.isEditing()) inputState.clearInput()
                                inputState.setMessageText(quote + "\n\n" + previous)
                            }
                        },
                        onEdit = {
                            inputState.editingMessage = it.id
                            inputState.setContents(it.parts)
                        },
                        onRetryWithoutContext = { reply, excluded -> vm.regenerateAtMessage(reply, excludedContext = excluded) },
                        onForkMessage = if (forkEnabled == "true") ({ message ->
                            scope.launch {
                                val fork = vm.forkMessage(message = message)
                                navigateToChatPage(navController, chatId = fork.id)
                            }
                        }) else null,
                        onDelete = {
                            if (loadingJob != null) {
                                vm.showDeleteBlockedWhileGeneratingError()
                            } else {
                                vm.deleteMessage(it)
                            }
                        },
                        onUpdateMessage = vm::updateMessageVersion,
                        onClickSuggestion = { suggestion ->
                            if (inputState.isEditing()) inputState.clearInput()
                            inputState.setMessageText(suggestion)
                        },
                        onTranslate = { message, locale ->
                            vm.translateMessage(message, locale)
                        },
                        onClearTranslation = { message ->
                            vm.clearTranslationField(message.id)
                        },
                        onJumpToMessage = { messageNodeId ->
                            val index = conversation.messageNodes.displayIndexOf(messageNodeId)
                            if (index >= 0) {
                                previewMode = false
                                chatListState.requestScrollToItem(index)
                            }
                        },
                        onToolAnswer = { toolCallId, answer ->
                            vm.handleToolAnswer(toolCallId, answer)
                        },
                        onRerunTool = { toolCallId ->
                            vm.rerunTool(toolCallId)
                        },
                        onToggleFavorite = { node ->
                            vm.toggleMessageFavorite(node)
                        },
                        onConversationSystemPromptChange = { newPrompt ->
                            vm.updateConversation(conversation.copy(customSystemPrompt = newPrompt))
                            vm.saveConversationAsync()
                        },
                    )
                    }
                },
                overlayContent = {
                    ChatHeaderFade(Modifier.align(Alignment.TopCenter).fillMaxWidth())
                    if (visibleConversation.currentMessages.isEmpty() && loadingJob == null && errors.isEmpty() &&
                        setting.providers.none { it.isReadyForOnboarding() }
                    ) {
                            val cloudProviders = setting.providers.filter { it.acceptsOnboardingApiKey() }
                            ChatModelSetupCard(
                                providers = cloudProviders,
                                onProviderClick = { navController.navigate(Screen.SettingProviderDetail(it.id.toString())) },
                                onAllProvidersClick = { navController.navigate(Screen.SettingProvider) },
                                canOfferLocal = setting.providers.any { it is ProviderSetting.LlamaCppLocal },
                                modifier = Modifier.fillMaxSize().padding(listInset),
                            )
                    }
                    // Keep transient status, controls and title out of the recorded message source.
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .onSizeChanged { topBarHeightPx = it.height },
                    ) {

                        if (group == null) {
                            ChatRoomHeader(agent = assistant, onBack = exitRoom, onSettings = {
                                navController.navigate(Screen.ChatAgentProfile(assistant.id.toString())) { launchSingleTop = true }
                            })
                        } else {
                            GroupRoomHeader(
                                group, members, exitRoom,
                                onInfo = { showGroupInfo = true },
                                onPin = { changeGroup { groupStore.save(group.copy(pinned = !group.pinned)) } },
                                onDelete = { showDeleteGroup = true },
                            )
                        }
                    }

                    Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().onSizeChanged { composerHeightPx = it.height }) {
                        if (subAgentStatus != null) {
                            MochiButton(onClick = onOpenSubAgentMonitor) {
                                Text(subAgentStatus)
                            }
                        }
                        CompositionLocalProvider(LocalPendingMessageReview provides reviewStore) {
                            PendingMessageReviewButton(conversation.messageNodes) { nodeId ->
                                val index = conversation.messageNodes.displayIndexOf(nodeId)
                                if (index >= 0) {
                                    previewMode = false
                                    chatListState.requestScrollToItem(index)
                                }
                            }
                        }
                        val last = conversation.currentMessages.lastOrNull()
                        val interrupted = me.rerere.zeroagent.data.ai.hasResumeState(
                            conversation.chatSuggestions, stringResource(R.string.chat_suggestion_continue),
                        ) ||
                            (last?.role == MessageRole.USER && errors.any { canSuggestFallback(it.error) })
                        if (loadingJob == null && currentChatModel != null && interrupted && last != null) {
                            val canContinue = me.rerere.zeroagent.data.ai.canContinueFromPartial(last)
                            val originalModel = last.modelId?.let { setting.findModelById(it) } ?: currentChatModel.takeIf { last.modelId == null }
                            if (canContinue && originalModel?.findProvider(setting.providers)?.enabled == true) {
                                MochiButton(
                                    onClick = { vm.continueInterruptedReply(last.id) },
                                    style = MochiButtonStyle.Tonal,
                                    minHeight = MochiButtonDefaults.IconSizeSmall,
                                    contentPadding = MochiButtonDefaults.BarContentPadding,
                                ) {
                                    Text(stringResource(R.string.chat_resume_interrupted_reply))
                                }
                            }
                            if (canContinue || last.role == MessageRole.USER) {
                                FallbackModelButton(
                                    current = originalModel ?: currentChatModel,
                                    settings = setting,
                                    hasAttachments = conversation.files.isNotEmpty(),
                                    onSwitch = { model, resume ->
                                        if (resume && canContinue) vm.continueInterruptedReply(last.id, model)
                                        else {
                                            vm.setChatModel(model, updateDefault = false)
                                            if (resume && last.role == MessageRole.USER) vm.regenerateAtMessage(last)
                                        }
                                    },
                                )
                            }
                        }
                        ChatContextMeter(
                            conversation = conversation,
                            contextLength = currentChatModel?.contextLength,
                            canCompact = loadingJob == null && conversation.messageNodes.size > 1,
                            onCompact = { handleSlash("/compact") },
                        )
                        ChatInput(
                            modifier = Modifier.onGloballyPositioned { composerAnchor = it.boundsInRoot().bottomRight },
                            onStartVoiceMode = onStartVoiceMode,
                            onUpdateChatModel = onUpdateChatModel,
                            state = inputState,
                            loading = loadingJob != null,
                            settings = setting,
                            assistant = assistant,
                            model = currentChatModel,

                            completionProviders = completionProviders,
                            onCancelClick = {
                                vm.stopGeneration()
                            },
                            onSendClick = {
                                if (!inputState.isEditing() && inputState.messageContent.isEmpty() && handleSlash(inputState.textContent.text.toString())) return@ChatInput
                                if (currentChatModel == null || (group == null && boundAgent != null && !usableModel)) {
                                    toaster.show(
                                        localizedResources.getString(R.string.chat_select_model_first),
                                        type = ToastType.Error,
                                    )
                                    modelPicker.open()
                                    return@ChatInput
                                }
                                if (inputState.isEditing()) {
                                    vm.handleMessageEdit(
                                        parts = inputState.getContents(),
                                        messageId = inputState.editingMessage!!,
                                    )
                                } else {
                                    val outgoing = currentDraftWithQuote()
                                    if (maskEnabled == "true" && outgoing.isNotEmpty()) {
                                        draftToMask = outgoing
                                        return@ChatInput
                                    }
                                    markOutgoingMessage()
                                    vm.handleMessageSend(outgoing)
                                }
                                inputState.clearInput()
                                activeQuote = null
                            },
                            onLongSendClick = {
                                if (inputState.isEditing()) {
                                    vm.handleMessageEdit(
                                        parts = inputState.getContents(),
                                        messageId = inputState.editingMessage!!,
                                    )
                                } else {
                                    vm.handleMessageSend(content = currentDraftWithQuote(), answer = false)
                                }
                                inputState.clearInput()
                                activeQuote = null
                            },
                            selectedQuote = activeQuote,
                            onRemoveQuote = { activeQuote = null },
                            quoteFocusRequest = quoteFocusRequest,
                            onPickPhotos = attachmentPickerActions.onPickImage,
                            onPickFiles = attachmentPickerActions.onPickFile,
                        )
                    }
                    if (vm.pendingDelete != null) {
                        me.rerere.zeroagent.ui.mochi.Notice(
                            modifier = Modifier.align(Alignment.TopCenter).padding(top = listInset.calculateTopPadding() + 8.dp)
                                .padding(horizontal = 12.dp).zIndex(3f),
                            action = { MochiButton(
                                onClick = vm::undoDeleteMessage,
                                style = MochiButtonStyle.Tonal,
                                minHeight = MochiButtonDefaults.IconSizeSmall,
                                contentPadding = MochiButtonDefaults.BarContentPadding,
                            ) { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_undo)) } },
                        ) { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_this_message_will_be_deleted)) }
                    }
                },
            )
        }

        if (group != null && showGroupInfo) {
            GroupEditorSheet(
                agents = setting.assistants.filter(Assistant::isChatAgent), group = group, saving = savingGroup,
                onDismiss = { showGroupInfo = false },
                onSave = { name, memberIds -> changeGroup {
                    conversationRepository.renameConversation(group.id, name)
                    groupStore.save(group.copy(name = name, memberIds = memberIds))
                    showGroupInfo = false
                } },
                onSharedFiles = { showGroupInfo = false; showSharedFiles = true },
            )
        }
        if (group != null && showDeleteGroup) {
            AlertDialog(
                onDismissRequest = { if (!savingGroup) showDeleteGroup = false },
                title = { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_delete_group)) },
                text = { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_this_group_and_its_conversation_will_be)) },
                confirmButton = {
                    MochiButton(
                        enabled = !savingGroup,
                        onClick = { changeGroup {
                        chatService.stopGeneration(group.id)
                        conversationRepository.deleteConversation(conversation)
                        groupStore.remove(group.id)
                        showDeleteGroup = false
                        exitRoom()
                    } },
                        style = MochiButtonStyle.Tonal,
                        minHeight = MochiButtonDefaults.IconSizeSmall,
                        contentPadding = MochiButtonDefaults.BarContentPadding,
                    ) { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_delete), color = MaterialTheme.colorScheme.error) }
                },
                dismissButton = { MochiButton(
                    enabled = !savingGroup,
                    onClick = { showDeleteGroup = false },
                    style = MochiButtonStyle.Tonal,
                    minHeight = MochiButtonDefaults.IconSizeSmall,
                    contentPadding = MochiButtonDefaults.BarContentPadding,
                ) { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_cancel)) } },
            )
        }
        if (showSharedFiles) ChatSharedFilesSheet(conversation) { showSharedFiles = false }
    }
}

// Older scene fixtures still supply these slots. No ink is painted over the live transcript.
@Composable
internal fun ChatComposerFade(modifier: Modifier) = androidx.compose.foundation.layout.Spacer(modifier)

@Composable
internal fun ChatHeaderFade(modifier: Modifier) {
    val inset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    Spacer(modifier.height(inset + 112.dp).frostedTopEdge())
}

@Composable
internal fun ChatRoomHeader(agent: Assistant, onBack: () -> Unit, onSettings: () -> Unit) {
    ChatRoomHeader(agent.name, onBack, onSettings) {
        AgentAvatarContent(agent.name, agent.avatar, Modifier.size(44.dp).clip(mochiRoundedShape(12.dp)))
    }
}

@Composable
internal fun ChatRoomHeader(
    agentName: String,
    onBack: () -> Unit,
    onSettings: () -> Unit,
    avatar: @Composable () -> Unit,
) {
    val colors = AppPalette.colors
    val interactions = remember { MutableInteractionSource() }
    Box(
        Modifier.fillMaxWidth().statusBarsPadding()
            .padding(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 18.dp),
    ) {
        MochiIconButton(onClick = onBack, modifier = Modifier.align(Alignment.TopStart)) {
            Icon(ZeroIcons.Back, stringResource(R.string.back), Modifier.size(22.dp))
        }
        Column(
            Modifier.align(Alignment.TopCenter).padding(horizontal = 56.dp).widthIn(max = 240.dp)
                .clickable(interactions, indication = null, role = Role.Button, onClick = onSettings),
            verticalArrangement = Arrangement.spacedBy(5.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            avatar()
            RoutePanel(role = PanelKind.Header, onClick = onSettings) {
                Row(
                    Modifier.heightIn(min = 28.dp).padding(horizontal = 12.dp, vertical = 3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        agentName,
                        color = colors.textPrimary,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Icon(ZeroIcons.Next, null, Modifier.size(11.dp), tint = colors.textSecondary)
                }
            }
        }
    }
}
