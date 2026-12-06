package me.rerere.zeroagent.ui.pages.chat

import androidx.compose.material3.IconButtonDefaults

import me.rerere.zeroagent.ui.motion.*
import androidx.compose.material3.ButtonDefaults

import me.rerere.zeroagent.data.datastore.getCompactionContextLength
import me.rerere.zeroagent.data.datastore.getContextCompactionTargetTokens
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.material3.TextButton
import me.rerere.zeroagent.ui.components.ui.ZeroAgentAlertDialog as AlertDialog
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import me.rerere.zeroagent.ui.components.ui.ZeroAgentModalBottomSheet as ModalBottomSheet
import me.rerere.zeroagent.ui.components.ui.ZeroAgentFloatingToolSheet
import me.rerere.zeroagent.ui.components.ui.ZeroAgentScaffold as Scaffold
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberBottomSheetState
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
import androidx.compose.ui.graphics.Brush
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
import com.dokar.sonner.ToastType
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import me.rerere.ai.provider.Model
import me.rerere.ai.core.MessageRole
import me.rerere.ai.ui.UIMessagePart
import me.rerere.ai.ui.UIMessage
import me.rerere.zeroagent.ui.designsystem.ZeroIcons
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
import me.rerere.zeroagent.ui.components.ai.ConversationAccessControl
import me.rerere.zeroagent.ui.components.ui.ZeroFlowAvatar
import me.rerere.zeroagent.ui.designsystem.ZeroTheme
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
import me.rerere.zeroagent.ui.components.ai.ComposerToolActions
import me.rerere.zeroagent.ui.components.ai.ComposerToolRow
import me.rerere.zeroagent.ui.components.ai.ChatAttachmentPickerActions
import me.rerere.zeroagent.ui.components.ai.completion.*
import me.rerere.zeroagent.Screen
import me.rerere.zeroagent.ui.components.ai.ChatInput
import me.rerere.zeroagent.ui.components.ai.FilesPicker
import me.rerere.zeroagent.ui.components.ai.SearchMode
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
    askDraft: me.rerere.zeroagent.ui.designsystem.ZeroAskDraft? = null,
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
    val latestNodes by rememberUpdatedState(conversation.messageNodes)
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
    askDraft: me.rerere.zeroagent.ui.designsystem.ZeroAskDraft?,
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
                toaster.show(error.message ?: "無法更新群組", type = com.dokar.sonner.ToastType.Error)
            } finally {
                savingGroup = false
            }
        }
    }
    var previewMode by rememberSaveable { mutableStateOf(false) }
    val assistant = AssistantResolver.forConversation(setting, conversation.assistantId).assistant
    var composerTools by remember(conversation.id) { mutableStateOf<ComposerToolActions?>(null) }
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
        val quote = me.rerere.zeroagent.ui.designsystem.quotedChatText(query)
        val firstText = draft.firstOrNull() as? UIMessagePart.Text
        return if (firstText == null) listOf(UIMessagePart.Text(quote)) + draft
        else listOf(UIMessagePart.Text("$quote\n\n${firstText.text}")) + draft.drop(1)
    }
    val attachmentPickerActions = rememberChatAttachmentPickerActions(
        inputState = inputState,
        setting = setting,
        onAttachmentAdded = { composerTools = null },
    )

    var slashCompress by remember { mutableStateOf(false) }
    var slashHelp by remember { mutableStateOf(false) }
    var accessRequest by remember { mutableIntStateOf(0) }
    fun handleSlash(draft: String): Boolean = vm.handleSlashCommand(draft) { effect ->
        when (effect) {
            ChatCommandEffect.COMPACT -> slashCompress = true
            ChatCommandEffect.IMAGE -> navController.navigate(Screen.ImageGen)
            ChatCommandEffect.VOICE -> onStartVoiceMode()
            ChatCommandEffect.ACCESS -> accessRequest++
            ChatCommandEffect.DELEGATE_ACCESS -> scope.launch {
                val ok = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    me.rerere.zeroagent.data.ai.tools.ConversationAccess.delegateCurrentChat(conversation.id)
                }
                toaster.show(localizedResources.getString(if (ok) R.string.access_delegated_current_chat else R.string.access_save_failed))
            }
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
        confirmButton = { TextButton(shapes = ButtonDefaults.shapes(), onClick = { slashHelp = false }) { Text(stringResource(R.string.zeroagent_voice_ok)) } })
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

    // Model / search-provider switching moved out of the input bar and into the attachments panel
    // (the bar's "+"), so the same handlers now feed that sheet instead.
    val onUpdateSearchMode: (SearchMode) -> Unit = { mode ->
        val modelId = currentChatModel?.id
        vm.updateSettings { current ->
            current.withChatModelSearchMode(modelId, mode)
        }
    }
    val onUpdateChatModel: (Model) -> Unit = { model ->
        vm.setChatModel(model = model)
    }
    val onUpdateSearchService: (Int) -> Unit = { index ->
        vm.updateSettings { it.copy(searchServiceSelected = index) }
    }

    var sentCheck by remember(conversation.id) { mutableStateOf(false) }
    var pendingSentCheck by remember(conversation.id) { mutableStateOf(false) }
    var composerAnchor by remember(conversation.id) { mutableStateOf<Offset?>(null) }
    var pendingOrigin by remember(conversation.id) { mutableStateOf<Offset?>(null) }
    var sendMotion by remember(conversation.id) { mutableStateOf<me.rerere.zeroagent.ui.designsystem.ZeroSendMotion?>(null) }
    fun markOutgoingMessage() {
        pendingSentCheck = true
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
    val lastSavedUserId = conversation.currentMessages.lastOrNull { it.role == me.rerere.ai.core.MessageRole.USER }?.id
    var observedUserId by remember(conversation.id) { mutableStateOf(lastSavedUserId) }
    LaunchedEffect(lastSavedUserId) {
        if (pendingSentCheck && lastSavedUserId != null && lastSavedUserId != observedUserId) {
            pendingSentCheck = false
            observedUserId = lastSavedUserId
            sentCheck = true
            sendMotion = pendingOrigin?.let { me.rerere.zeroagent.ui.designsystem.ZeroSendMotion(lastSavedUserId, it) }
            pendingOrigin = null
            delay(1300)
            sentCheck = false
            sendMotion = null
        }
        observedUserId = lastSavedUserId
    }
    TTSAutoPlay(vm = vm, setting = setting, conversation = conversation)
    val pawsFlow = remember(context) { LabPreferences.flow(context, "cat_paws", "false") }
    val paws by pawsFlow.collectAsStateWithLifecycle(initialValue = "false")
    val motionEnabled = rememberMotionEnabled()
    val liveReplyMotion = if (motionEnabled) ReplyMotion("soft", paws == "true") else null
    val privateChatFlow = remember(context) { LabPreferences.flow(context, "private_chat", "false") }
    val privateChatEnabled by privateChatFlow.collectAsStateWithLifecycle(initialValue = LabPreferences.get(context, "private_chat", "false"))
    val forkFlow = remember(context) { LabPreferences.flow(context, "chat_fork", "false") }
    val forkEnabled by forkFlow.collectAsStateWithLifecycle(initialValue = LabPreferences.get(context, "chat_fork", "false"))
    var regenerateInBranch by remember(conversation.id) { mutableStateOf<UIMessage?>(null) }
    regenerateInBranch?.let { original ->
        AlertDialog(
            onDismissRequest = { regenerateInBranch = null },
            title = { Text("從這則訊息重新生成？") },
            text = { Text("ZeroAgent 會從這裡建立新分支。原本的回覆和後續聊天會完整保留。") },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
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
                }) { Text("建立分支並生成") }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { regenerateInBranch = null }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
    var showTemporary by remember(conversation.id) { mutableStateOf(false) }
    if (showTemporary && privateChatEnabled == "true") TemporaryChatDialog(setting, currentChatModel, onDismiss = { showTemporary = false })

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier.fillMaxSize()
    ) {
        AssistantBackground(setting = setting, modifier = Modifier)
        Scaffold(
            containerColor = Color.Transparent,
            // The title bar is drawn inside the content instead (see the overlay below): Scaffold
            // places its content over the top bar, and the conversation has to scroll UNDER the
            // title and fade out behind it.
            topBar = {},
            bottomBar = {
                val messageQueue by vm.messageQueue.collectAsStateWithLifecycle()
                Column {
                    if (subAgentStatus != null) {
                        androidx.compose.material3.TextButton(onClick = onOpenSubAgentMonitor) {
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
                            androidx.compose.material3.TextButton(onClick = { vm.continueInterruptedReply(last.id) }) {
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
                        accessControl = {
                            Column {
                                if (conversation.customSystemPrompt?.contains("[zeroagent:plan]") == true) Text(stringResource(R.string.zeroagent8_plan_active), style = MaterialTheme.typography.labelSmall)
                                if (conversation.customSystemPrompt?.contains("[zeroagent:goal]") == true) Text(stringResource(R.string.zeroagent8_goal_active), style = MaterialTheme.typography.labelSmall)
                                me.rerere.zeroagent.ui.components.ai.ConversationAccessControl(
                                    conversation.id, accessRequest,
                                    modelName = currentChatModel?.let { it.displayName.ifBlank { it.modelId } }.orEmpty(),
                                )
                            }
                        },
                        state = inputState,
                        messageQueue = messageQueue,
                        onRemoveQueuedMessage = vm::removeQueuedMessage,
                        onBeginEditQueuedMessage = vm::beginEditQueuedMessage,
                        onFinishEditQueuedMessage = vm::finishEditQueuedMessage,
                        onResumeMessageQueue = vm::resumeMessageQueue,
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
                            if (currentChatModel == null) {
                                toaster.show(
                                    localizedResources.getString(R.string.chat_select_model_first),
                                    type = ToastType.Error,
                                )
                                // Dead-end fix: instead of only refusing, take the user to the
                                // first-run checklist so they can see everything that still needs
                                // setting up — and land on the "add a model" step.
                                navController.navigate(Screen.SettingProvider)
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
                        onUpdateReasoningLevel = { level ->
                            currentChatModel?.id?.let { modelId ->
                                vm.updateSettings { it.withChatModelReasoning(modelId, level) }
                            }
                        },
                        selectedQuote = activeQuote,
                        onRemoveQuote = { activeQuote = null },
                        quoteFocusRequest = quoteFocusRequest,
                        onMoreClick = { actions ->
                            composerTools = actions
                        },
                    )
                }
            },
        ) { innerPadding ->
            // The title bar rides above the message list, so its measured height is what the list
            // has to stay clear of at rest; the rest of the inset becomes content padding, which is
            // what lets messages scroll underneath the bar.
            var topBarHeightPx by remember { mutableStateOf(0) }
            val topBarHeight = with(LocalDensity.current) { topBarHeightPx.toDp() }
            val layoutDirection = LocalLayoutDirection.current
            val listInset = PaddingValues(
                start = innerPadding.calculateLeftPadding(layoutDirection),
                top = if (topBarHeightPx > 0) {
                    topBarHeight
                } else {
                    innerPadding.calculateTopPadding() + 64.dp
                },
                end = innerPadding.calculateRightPadding(layoutDirection),
                bottom = innerPadding.calculateBottomPadding(),
            )

            Box(modifier = Modifier.fillMaxSize()) {
                if (sentCheck) MotionIllustration(MotionArtwork.Success,
                    Modifier.align(Alignment.TopCenter).padding(top = listInset.calculateTopPadding()).size(32.dp),
                    description = "訊息已加入對話")
                if (conversation.currentMessages.isEmpty() && loadingJob == null && errors.isEmpty() &&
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
                if (vm.pendingDelete != null) {
                    me.rerere.zeroagent.ui.designsystem.ZeroToast(
                        modifier = Modifier.align(Alignment.TopCenter).padding(top = listInset.calculateTopPadding() + 8.dp)
                            .padding(horizontal = 12.dp).zIndex(3f),
                        action = { androidx.compose.material3.TextButton(onClick = vm::undoDeleteMessage) { Text("復原") } },
                    ) { Text("這則訊息即將刪除") }
                }
                CompositionLocalProvider(
                    me.rerere.zeroagent.ui.designsystem.LocalSelectedTextAsk provides { selected ->
                        if (!inputState.isEditing()) {
                            activeQuote = selected.take(4_000)
                            quoteFocusRequest += 1
                        }
                    },
                    me.rerere.zeroagent.ui.designsystem.LocalZeroSendMotion provides sendMotion.takeIf { motionEnabled },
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
                if (conversation.currentMessages.isNotEmpty() || loadingJob != null || errors.isNotEmpty()) ChatList(
                    innerPadding = listInset,
                    conversation = conversation,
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
                    onToolApproval = { toolCallId, approved, reason, scope, toolName ->
                        vm.handleToolApproval(toolCallId, approved, reason, scope, toolName)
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
                // Fade + title bar, drawn over the list: content dissolves as it slides under the
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .onSizeChanged { topBarHeightPx = it.height },
                ) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.verticalGradient(
                                    0f to MaterialTheme.colorScheme.background,
                                    0.66f to MaterialTheme.colorScheme.background.copy(alpha = 0.85f),
                                    1f to Color.Transparent,
                                )
                            )
                    )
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
            }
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
                title = { Text("刪除群組？") },
                text = { Text("將刪除這個群組與群組內的對話。") },
                confirmButton = {
                    androidx.compose.material3.TextButton(enabled = !savingGroup, onClick = { changeGroup {
                        chatService.stopGeneration(group.id)
                        conversationRepository.deleteConversation(conversation)
                        groupStore.remove(group.id)
                        showDeleteGroup = false
                        exitRoom()
                    } }) { Text("刪除", color = MaterialTheme.colorScheme.error) }
                },
                dismissButton = { androidx.compose.material3.TextButton(enabled = !savingGroup, onClick = { showDeleteGroup = false }) { Text("取消") } },
            )
        }
        if (showSharedFiles) ChatSharedFilesSheet(conversation) { showSharedFiles = false }
        composerTools?.let { actions ->
            ChatFilesPickerSheet(
                conversation = conversation,
                assistant = assistant,
                vm = vm,
                attachmentPickerActions = attachmentPickerActions,
                currentChatModel = currentChatModel,
                onUpdateSearchMode = onUpdateSearchMode,
                onUpdateChatModel = onUpdateChatModel,
                onUpdateSearchService = onUpdateSearchService,
                onStartVoiceMode = onStartVoiceMode,
                onDismiss = { composerTools = null },
                previewMode = previewMode,
                onPreview = { composerTools = null; previewMode = !previewMode },
                composerActions = actions,
                onTemporary = if (privateChatEnabled == "true") ({ composerTools = null; showTemporary = true }) else null,
            )
        }
    }
}

@Composable
private fun ChatFilesPickerSheet(
    composerActions: ComposerToolActions,
    conversation: Conversation,
    assistant: Assistant,
    vm: ChatVM,
    attachmentPickerActions: ChatAttachmentPickerActions,
    currentChatModel: Model?,
    onUpdateSearchMode: (SearchMode) -> Unit,
    onUpdateChatModel: (Model) -> Unit,
    onUpdateSearchService: (Int) -> Unit,
    onStartVoiceMode: () -> Unit,
    previewMode: Boolean,
    onPreview: () -> Unit,
    onTemporary: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    val navController = LocalNavController.current
    val feedback = me.rerere.zeroagent.ui.designsystem.rememberZeroFeedback()
    var showInjectionSheet by remember { mutableStateOf(false) }
    var showCompressDialog by remember { mutableStateOf(false) }

    fun dismissAll() {
        feedback(me.rerere.zeroagent.ui.designsystem.ZeroFeedbackEvent.ToolsClose)
        showInjectionSheet = false
        showCompressDialog = false
        onDismiss()
    }

    val filesSheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)
    )
    ZeroAgentFloatingToolSheet(
        sheetState = filesSheetState,
        onDismissRequest = { dismissAll() },
    ) {
        FilesPicker(
            conversation = conversation,
            assistant = assistant,
            currentModel = currentChatModel,
            mcpManager = vm.mcpManager,
            enableSearch = assistant.enableWebSearch,
            onUpdateSearchMode = onUpdateSearchMode,
            onUpdateChatModel = onUpdateChatModel,
            onUpdateSearchService = onUpdateSearchService,
            onCompressContext = { additionalPrompt, targetTokens, keepRecentMessages ->
                vm.handleCompressContext(additionalPrompt, targetTokens, keepRecentMessages)
            },
            onUpdateAssistant = { updated ->
                vm.updateSettings { current ->
                    current.copy(assistants = current.assistants.map { profile ->
                        if (profile.id != updated.id) profile else profile.copy(
                            mcpServers = if (updated.mcpServers != assistant.mcpServers) updated.mcpServers else profile.mcpServers,
                            workspaceId = if (updated.workspaceId != assistant.workspaceId) updated.workspaceId else profile.workspaceId,
                            quickMessageIds = if (updated.quickMessageIds != assistant.quickMessageIds) updated.quickMessageIds else profile.quickMessageIds,
                            modeInjectionIds = if (updated.modeInjectionIds != assistant.modeInjectionIds) updated.modeInjectionIds else profile.modeInjectionIds,
                            lorebookIds = if (updated.lorebookIds != assistant.lorebookIds) updated.lorebookIds else profile.lorebookIds,
                            enabledSkills = if (updated.enabledSkills != assistant.enabledSkills) updated.enabledSkills else profile.enabledSkills,
                        )
                    })
                }
            },
            onUpdateConversation = {
                vm.updateConversation(it)
                vm.saveConversationAsync()
            },
            showInjectionSheet = showInjectionSheet,
            onShowInjectionSheetChange = { showInjectionSheet = it },
            showCompressDialog = showCompressDialog,
            onShowCompressDialogChange = { showCompressDialog = it },
            onDismiss = { dismissAll() },
            onTakePic = attachmentPickerActions.onTakePicture,
            onPickImage = attachmentPickerActions.onPickImage,
            onPickVideo = attachmentPickerActions.onPickVideo,
            onPickAudio = attachmentPickerActions.onPickAudio,
            onPickFile = attachmentPickerActions.onPickFile,
            onStartVoiceMode = { dismissAll(); onStartVoiceMode() },
        ) {
            ComposerToolRow(
                icon = ZeroIcons.Edit,
                title = stringResource(R.string.text_area_fullscreen_edit),
                onClick = { dismissAll(); composerActions.openEditor() },
            )
            composerActions.openReasoning?.let { openReasoning ->
                ComposerToolRow(
                    icon = ZeroIcons.Brain,
                    title = stringResource(R.string.reasoning_picker_title),
                    onClick = { dismissAll(); openReasoning() },
                )
            }
            ComposerToolRow(
                icon = ZeroIcons.Box,
                title = stringResource(R.string.productivity_title),
                subtitle = stringResource(R.string.productivity_desc),
                onClick = {
                    dismissAll()
                    navController.navigate(Screen.Productivity(conversation.id.toString()))
                },
            )
            ConversationMenu(
                conversation = conversation,
                preview = previewMode,
                onPreview = onPreview,
                onTemporary = onTemporary,
                onClearDraft = vm::clearSavedDraft,
            ) { openMenu ->
                ComposerToolRow(
                    icon = ZeroIcons.List,
                    title = stringResource(R.string.accessibility_chat_options),
                    onClick = openMenu,
                )
            }
        }
    }
}

@Composable
internal fun ChatRoomHeader(agent: Assistant, onBack: () -> Unit, onSettings: () -> Unit) {
    ChatRoomHeader(agent.name, onBack, onSettings) {
        ZeroFlowAvatar(agent.name, agent.avatar, Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)))
    }
}

@Composable
internal fun ChatRoomHeader(
    agentName: String,
    onBack: () -> Unit,
    onSettings: () -> Unit,
    avatar: @Composable () -> Unit,
) {
    val colors = ZeroTheme.colors
    val interactions = remember { MutableInteractionSource() }
    Box(
        Modifier.fillMaxWidth().statusBarsPadding()
            .padding(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 18.dp),
    ) {
        me.rerere.zeroagent.ui.designsystem.ZeroIconButton(
            onClick = onBack,
            modifier = Modifier.align(Alignment.TopStart),
        ) {
            Icon(ZeroIcons.Back, stringResource(R.string.back), Modifier.size(20.dp))
        }
        Column(
            Modifier.align(Alignment.TopCenter).padding(horizontal = 56.dp).widthIn(max = 240.dp)
                .clip(RoundedCornerShape(18.dp)).pressScale(interactions)
                .clickable(interactions, indication = null, role = Role.Button, onClick = onSettings),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            avatar()
            Row(
                Modifier.offset(y = (-7).dp).heightIn(min = 28.dp)
                    .background(colors.surfaceElevated.copy(alpha = 0.94f), CircleShape)
                    .border(1.dp, colors.borderSubtle, CircleShape)
                    .padding(horizontal = 12.dp, vertical = 3.dp),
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
