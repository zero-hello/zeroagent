package me.rerere.zeroagent.ui.pages.chat

import me.rerere.zeroagent.ui.motion.MotionContent as AnimatedContent

import me.rerere.zeroagent.ui.motion.MotionVisibility as AnimatedVisibility

import androidx.compose.material3.IconButtonDefaults

import me.rerere.hugeicons.HugeIcons
import me.rerere.hugeicons.stroke.Tick01
import me.rerere.hugeicons.stroke.ArrowDown01
import me.rerere.hugeicons.stroke.ArrowUp01
import me.rerere.hugeicons.stroke.ArrowDownDouble
import me.rerere.hugeicons.stroke.ArrowUpDouble
import me.rerere.hugeicons.stroke.CursorPointer01
import me.rerere.hugeicons.stroke.Search01
import me.rerere.hugeicons.stroke.Cancel01
import me.rerere.zeroagent.data.usage.TurnFooter
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import me.rerere.zeroagent.ui.theme.AppLayout
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import me.rerere.zeroagent.ui.designsystem.ZeroIconButton as IconButton
import androidx.compose.material3.MaterialTheme
import me.rerere.zeroagent.ui.designsystem.ZeroTextField as OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalScrollCaptureInProgress
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastCoerceAtLeast
import androidx.compose.ui.zIndex
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import me.rerere.ai.ui.UIMessage
import me.rerere.zeroagent.R
import me.rerere.zeroagent.browser.BrowserController
import me.rerere.zeroagent.data.datastore.Settings
import me.rerere.zeroagent.data.ai.AssistantResolver
import me.rerere.zeroagent.data.model.Conversation
import me.rerere.zeroagent.data.model.MessageNode
import me.rerere.zeroagent.service.ChatError
import me.rerere.zeroagent.ui.components.message.ChatMessage
import me.rerere.zeroagent.ui.components.ui.ErrorCardsDisplay
import me.rerere.zeroagent.ui.components.ui.ListSelectableItem
import me.rerere.zeroagent.ui.motion.ReplyWaitingDots
import me.rerere.zeroagent.ui.components.ui.rememberMotionEnabled
import me.rerere.ai.ui.UIMessagePart
import me.rerere.ai.core.MessageRole
import me.rerere.zeroagent.ui.components.ui.Tooltip
import me.rerere.zeroagent.utils.plus
import kotlin.math.roundToInt
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlin.uuid.Uuid
import androidx.lifecycle.compose.collectAsStateWithLifecycle

private const val TAG = "ChatList"
private const val LoadingIndicatorKey = "LoadingIndicator"
private const val ScrollBottomKey = "ScrollBottomKey"

@Composable
fun ChatList(
    innerPadding: PaddingValues,
    conversation: Conversation,
    state: LazyListState,
    loading: Boolean,
    processingStatus: String? = null,
    phoneOperationActive: Boolean = false,
    onStopPhoneOperation: () -> Unit = {},
    onBrowserInstruction: ((String) -> Unit)? = null,
    previewMode: Boolean,
    settings: Settings,

    errors: List<ChatError> = emptyList(),
    onDismissError: (Uuid) -> Unit = {},
    onClearAllErrors: () -> Unit = {},
    onRegenerate: (UIMessage) -> Unit = {},
    onEdit: (UIMessage) -> Unit = {},
    onQuote: (UIMessage) -> Unit = {},
    onForkMessage: ((UIMessage) -> Unit)? = null,
    onRetryWithoutContext: ((UIMessage, Set<String>) -> Unit)? = null,
    onDelete: (UIMessage) -> Unit = {},
    onUpdateMessage: (MessageNode, MessageNode) -> Unit = { _, _ -> },
    onClickSuggestion: (String) -> Unit = {},
    onTranslate: ((UIMessage, java.util.Locale) -> Unit)? = null,
    onClearTranslation: (UIMessage) -> Unit = {},
    onJumpToMessage: (Uuid) -> Unit = {},
    onToolApproval: ((toolCallId: String, approved: Boolean, reason: String, scope: me.rerere.zeroagent.service.ChatService.ApprovalScope, toolName: String) -> Unit)? = null,
    onToolAnswer: ((toolCallId: String, answer: String) -> Unit)? = null,
    onRerunTool: (suspend (toolCallId: String) -> me.rerere.zeroagent.service.ChatService.RerunToolResult)? = null,
    onToggleFavorite: ((MessageNode) -> Unit)? = null,
    onConversationSystemPromptChange: ((String?) -> Unit)? = null,
    turnFooters: Map<String, TurnFooter> = emptyMap(),
    searchHighlight: Uuid? = null,
) {
    AnimatedContent(
        targetState = previewMode,
        label = "ChatListMode",
        transitionSpec = {
            (fadeIn(tween(340, easing = FastOutSlowInEasing)) +
                scaleIn(initialScale = .96f, animationSpec = tween(380, easing = FastOutSlowInEasing))) togetherWith
                (fadeOut(tween(260, easing = FastOutSlowInEasing)) +
                    scaleOut(targetScale = .98f, animationSpec = tween(300, easing = FastOutSlowInEasing)))
        }
    ) { target ->
        if (target) {
            ChatListPreview(
                innerPadding = innerPadding,
                conversation = conversation,
                settings = settings,

                onJumpToMessage = onJumpToMessage,
                animatedVisibilityScope = this@AnimatedContent,
            )
        } else {
            ChatListNormal(
                innerPadding = innerPadding,
                conversation = conversation,
                state = state,
                loading = loading,
                processingStatus = processingStatus,
                phoneOperationActive = phoneOperationActive,
                onStopPhoneOperation = onStopPhoneOperation,
                onBrowserInstruction = onBrowserInstruction,
                settings = settings,

                errors = errors,
                onDismissError = onDismissError,
                onClearAllErrors = onClearAllErrors,
                onRegenerate = onRegenerate,
                onEdit = onEdit,
                onQuote = onQuote,
                onForkMessage = onForkMessage,
                onRetryWithoutContext = onRetryWithoutContext,
                onDelete = onDelete,
                onUpdateMessage = onUpdateMessage,
                onClickSuggestion = onClickSuggestion,
                onTranslate = onTranslate,
                onClearTranslation = onClearTranslation,
                turnFooters = turnFooters,
                searchHighlight = searchHighlight,
                animatedVisibilityScope = this@AnimatedContent,
                onToolApproval = onToolApproval,
                onToolAnswer = onToolAnswer,
                onRerunTool = onRerunTool,
                onToggleFavorite = onToggleFavorite,
                onConversationSystemPromptChange = onConversationSystemPromptChange,
            )
        }
    }
}

@Composable
private fun ChatListNormal(
    innerPadding: PaddingValues,
    conversation: Conversation,
    state: LazyListState,
    loading: Boolean,
    processingStatus: String? = null,
    phoneOperationActive: Boolean = false,
    onStopPhoneOperation: () -> Unit = {},
    onBrowserInstruction: ((String) -> Unit)? = null,
    settings: Settings,

    errors: List<ChatError>,
    onDismissError: (Uuid) -> Unit,
    onClearAllErrors: () -> Unit,
    onRegenerate: (UIMessage) -> Unit,
    onEdit: (UIMessage) -> Unit,
    onQuote: (UIMessage) -> Unit,
    onForkMessage: ((UIMessage) -> Unit)?,
    onRetryWithoutContext: ((UIMessage, Set<String>) -> Unit)?,
    onDelete: (UIMessage) -> Unit,
    onUpdateMessage: (MessageNode, MessageNode) -> Unit,
    onClickSuggestion: (String) -> Unit,
    onTranslate: ((UIMessage, java.util.Locale) -> Unit)?,
    onClearTranslation: (UIMessage) -> Unit,
    animatedVisibilityScope: AnimatedVisibilityScope,
    onToolApproval: ((toolCallId: String, approved: Boolean, reason: String, scope: me.rerere.zeroagent.service.ChatService.ApprovalScope, toolName: String) -> Unit)? = null,
    onToolAnswer: ((toolCallId: String, answer: String) -> Unit)? = null,
    onRerunTool: (suspend (toolCallId: String) -> me.rerere.zeroagent.service.ChatService.RerunToolResult)? = null,
    onToggleFavorite: ((MessageNode) -> Unit)? = null,
    onConversationSystemPromptChange: ((String?) -> Unit)? = null,
    turnFooters: Map<String, TurnFooter> = emptyMap(),
    searchHighlight: Uuid? = null,
) {
    val scope = rememberCoroutineScope()
    val loadingState by rememberUpdatedState(loading)
    var isRecentScroll by remember { mutableStateOf(false) }
    var followLatest by remember(state) { mutableStateOf(!state.canScrollForward) }
    val motionEnabled = rememberMotionEnabled()
    val accessModes by me.rerere.zeroagent.data.ai.tools.ConversationAccess.modes.collectAsStateWithLifecycle()
    val allowChatScope = accessModes[conversation.id] != me.rerere.zeroagent.data.ai.tools.ConversationAccessMode.ASSISTED
    val density = LocalDensity.current
    val activity = androidx.activity.compose.LocalActivity.current as? me.rerere.zeroagent.RouteActivity

    DisposableEffect(Unit) {
        val listener: (Boolean) -> Boolean = { isVolumeUp ->
            if (settings.displaySetting.enableVolumeKeyScroll) {
                val bottomPaddingPx = with(density) {
                    (32.dp + innerPadding.calculateBottomPadding()).toPx()
                }
                val scrollAmount = (state.layoutInfo.viewportSize.height - bottomPaddingPx) *
                    settings.displaySetting.volumeKeyScrollRatio
                scope.launch { state.scrollBy(if (isVolumeUp) -scrollAmount else scrollAmount) }
                true
            } else false
        }
        activity?.volumeKeyListeners?.add(listener)
        onDispose {
            activity?.volumeKeyListeners?.remove(listener)
        }
    }

    // 聊天选择
    val selectedItems = remember { mutableStateListOf<Uuid>() }
    var selecting by remember { mutableStateOf(false) }
    var showExportSheet by remember { mutableStateOf(false) }

    // 对话大小警告对话框
    val sizeInfo = rememberConversationSizeInfo(conversation)
    var showSizeWarningDialog by rememberSaveable(conversation.id) { mutableStateOf(true) }
    if (sizeInfo.showWarning && showSizeWarningDialog) {
        ConversationSizeWarningDialog(
            sizeInfo = sizeInfo,
            onDismiss = { showSizeWarningDialog = false }
        )
    }

    val assistant = remember(settings.assistants, conversation.assistantId) {
        AssistantResolver.byId(settings, conversation.assistantId)
    }
    val modelById = remember(settings.providers) {
        settings.providers
            .flatMap { it.models }
            .associateBy { it.id }
    }
    val displayGroups = remember(conversation.messageNodes) {
        conversation.messageNodes.groupAutomaticCompactionMessages()
    }
    val latest = conversation.messageNodes.lastOrNull()?.currentMessage
    val lastMessageNodeId = conversation.messageNodes.lastOrNull()?.id
    val accessibilityFallback = remember(displayGroups) {
        displayGroups.lastOrNull()?.displayMessage?.takeIf { it.role == MessageRole.ASSISTANT }?.parts
            ?.filterIsInstance<UIMessagePart.Tool>()?.asReversed()
            ?.firstNotNullOfOrNull { tool ->
                if (tool.toolName != "launch_app") return@firstNotNullOfOrNull null
                tool.output.filterIsInstance<UIMessagePart.Text>().firstNotNullOfOrNull { part ->
                    val result = runCatching { Json.parseToJsonElement(part.text) as? JsonObject }.getOrNull()
                    if ((result?.get("error") as? JsonPrimitive)?.contentOrNull == "accessibility_not_enabled") result else null
                }
            }
    }
    val context = LocalContext.current
    val hasVisibleReply = latest?.role == MessageRole.ASSISTANT && latest.parts.any {
        when (it) {
            is UIMessagePart.Text -> it.text.isNotBlank()
            is UIMessagePart.Image, is UIMessagePart.Audio, is UIMessagePart.Video -> true
            else -> false
        }
    }
    val showWaiting = loading && !hasVisibleReply
    val showActivity = loading && !processingStatus.isNullOrBlank()
    val currentAppPreview by me.rerere.zeroagent.service.AgentAppDisplay.preview.collectAsStateWithLifecycle()
    val appPreview = currentAppPreview?.takeIf { it.owner == conversation.id.toString() && !selecting }
    var appViewerVisible by remember(conversation.id) { mutableStateOf(false) }
    DisposableEffect(conversation.id) {
        onDispose { me.rerere.zeroagent.service.AgentAppDisplay.close(conversation.id.toString()) }
    }
    var browserViewerVisible by remember(conversation.id) { mutableStateOf(false) }
    val browserOwner by BrowserController.previewOwner.collectAsStateWithLifecycle()
    val browserActive by BrowserController.taskActiveFlow().collectAsStateWithLifecycle()
    val browserManualOwner by BrowserController.manualControlOwner.collectAsStateWithLifecycle()
    val browserDockVisible = !selecting && browserActive && browserOwner == conversation.id.toString() && browserManualOwner != browserOwner
    AgentBrowserPreviewObserver(conversation.id.toString(), browserViewerVisible)
    val browserGroup = remember(displayGroups, browserOwner, conversation.id) {
        if (browserOwner != conversation.id.toString()) null else displayGroups.lastOrNull { group ->
            group.displayMessage.role == MessageRole.ASSISTANT && group.displayMessage.parts.any { part ->
                part is UIMessagePart.Tool && part.toolName.startsWith("browser_") && part.executionStartedAt != null
            }
        }?.id
    }

    Box(
        modifier = Modifier
            .fillMaxSize(),
    ) {
        AgentBrowserRenderHost(conversation.id.toString())
        LaunchedEffect(state, conversation.id) {
            state.interactionSource.interactions.collect { interaction ->
                if (interaction is DragInteraction.Start) followLatest = false
            }
        }
        LaunchedEffect(state, conversation.id, settings.displaySetting.enableAutoScroll) {
            var wasScrolling = false
            snapshotFlow { state.layoutInfo to state.isScrollInProgress }.collect { (layout, scrolling) ->
                if (wasScrolling && !scrolling) followLatest = !state.canScrollForward
                wasScrolling = scrolling
                if (scrolling || layout.totalItemsCount == 0) return@collect
                if (!state.canScrollForward) followLatest = true
                if (followLatest && state.canScrollForward && loadingState && settings.displaySetting.enableAutoScroll) {
                    state.requestScrollToItem(layout.totalItemsCount - 1)
                }
            }
        }
        LaunchedEffect(searchHighlight) {
            if (searchHighlight != null) followLatest = false
        }

        // 判断最近是否滚动
        LaunchedEffect(state.isScrollInProgress) {
            if (state.isScrollInProgress) {
                isRecentScroll = true
                delay(1500)
                isRecentScroll = false
            } else {
                delay(1500)
                isRecentScroll = false
            }
        }

        Column(Modifier.fillMaxSize().padding(top = if (browserDockVisible) innerPadding.calculateTopPadding() else 0.dp)) {
            if (browserDockVisible) {
                AgentBrowserDock(
                    conversationId = conversation.id.toString(),
                    onExpand = { browserViewerVisible = true },
                )
            }
            LazyColumn(
                state = state,
                contentPadding = PaddingValues(16.dp) + PaddingValues(
                    top = if (browserDockVisible) 0.dp else innerPadding.calculateTopPadding(),
                    bottom = 32.dp + innerPadding.calculateBottomPadding(),
                ),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxSize()
                    ,
            ) {
                items(
                    items = displayGroups,
                    key = { it.id },
                ) { group ->
                    val node = group.terminalNode
                    val highlighted = searchHighlight != null && group.nodes.any { it.id == searchHighlight }
                    val highlightModifier = if (highlighted) Modifier.background(
                        MaterialTheme.colorScheme.secondaryContainer,
                        MaterialTheme.shapes.medium,
                    ) else Modifier
                    Column(Modifier.widthIn(max = AppLayout.chatWidth).fillMaxWidth().then(highlightModifier)) {
                        ListSelectableItem(
                            key = group.id,
                            onSelectChange = {
                                if (group.nodes.any { it.id !in selectedItems }) {
                                    selectedItems.addAll(group.nodes.map { it.id }.filterNot(selectedItems::contains))
                                } else {
                                    selectedItems.removeAll(group.nodes.map { it.id }.toSet())
                                }
                            },
                            selectedKeys = selectedItems,
                            enabled = selecting,
                        ) {
                            ChatMessage(
                                allowChatScope = allowChatScope,
                                node = node,
                                displayMessage = group.displayMessage,
                                turnFooter = turnFooters[group.displayMessage.id.toString()],
                                model = node.currentMessage.modelId?.let(modelById::get),
                                assistant = assistant,
                                loading = loading && node.id == lastMessageNodeId,
                                // Un-narrowed: whether ANY generation is running in this
                                // conversation, not just one targeting this message - the
                                // rerun button in an older message's tool-call sheet must stay
                                // hidden while a newer message is still streaming.
                                generationActive = loading,
                                onRegenerate = {
                                    onRegenerate(node.currentMessage)
                                },
                                onEdit = {
                                    onEdit(node.currentMessage)
                                },
                                onQuote = { onQuote(node.currentMessage) },
                                onFork = onForkMessage?.let { fork -> { fork(node.currentMessage) } },
                                onRetryWithoutContext = onRetryWithoutContext?.takeIf { node.id == lastMessageNodeId }
                                    ?.let { retry -> { excluded -> retry(node.currentMessage, excluded) } },
                                onDelete = {
                                    onDelete(node.currentMessage)
                                },
                                onShare = {
                                    selecting = true  // 使用 CoroutineScope 延迟状态更新
                                    selectedItems.clear()
                                    selectedItems.addAll(conversation.messageNodes.map { it.id }
                                        .subList(0, conversation.messageNodes.indexOf(node) + 1))
                                },
                                onUpdate = {
                                    onUpdateMessage(node, it)
                                },
                                isFavorite = node.isFavorite,
                                onToggleFavorite = {
                                    onToggleFavorite?.invoke(node)
                                },
                                onTranslate = onTranslate,
                                onClearTranslation = onClearTranslation,
                                onToolApproval = onToolApproval,
                                onToolAnswer = onToolAnswer,
                                onRerunTool = onRerunTool,
                                lastMessage = node.id == lastMessageNodeId,
                            )
                        }
                        if (group.id == browserGroup && !selecting) {
                            Spacer(Modifier.height(8.dp))
                            AgentBrowserPreview(
                                conversation.id.toString(), viewerVisible = browserViewerVisible,
                                onViewerVisibilityChange = { browserViewerVisible = it },
                            )
                        }
                    }
                }

                if (!loading && assistant?.allowConversationSystemPrompt == true && onConversationSystemPromptChange != null) {
                    item(key = "ConversationSystemPrompt") {
                        ConversationSystemPromptButton(
                            customSystemPrompt = conversation.customSystemPrompt,
                            onSystemPromptChange = onConversationSystemPromptChange,
                        )
                    }
                }

                if (showWaiting || showActivity) {
                    item(LoadingIndicatorKey) {
                        Row(
                            modifier = Modifier.padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (showWaiting) ReplyWaitingDots(
                                label = stringResource(R.string.notification_live_update_thinking),
                                motionEnabled = motionEnabled,
                            )
                            AnimatedVisibility(
                                visible = processingStatus != null,
                            ) {
                                Text(
                                    text = processingStatus ?: "",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                if (accessibilityFallback != null && !selecting) {
                    item(key = "agent-app-accessibility-guide") {
                        val packageName = (accessibilityFallback["package"] as? JsonPrimitive)?.contentOrNull
                        val browserUrl = (accessibilityFallback["app_link"] as? JsonPrimitive)?.contentOrNull
                            ?.takeIf { it.startsWith("https://", ignoreCase = true) } ?: when (packageName) {
                            "com.google.android.youtube" -> "https://www.youtube.com/"
                            "com.shopee.tw" -> "https://shopee.tw/"
                            "com.momo.mobile.shopping" -> "https://www.momoshop.com.tw/"
                            "com.pchome.androidonlineshopping" -> "https://24h.pchome.com.tw/"
                            else -> null
                        }
                        AgentAppAccessibilityGuide(
                            onSettings = { context.startActivity(android.content.Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)) },
                            onBrowser = if (onBrowserInstruction != null && browserUrl != null) {
                                { onBrowserInstruction(context.getString(R.string.agent_app_accessibility_browser_instruction, browserUrl)) }
                            } else null,
                            modifier = Modifier.widthIn(max = AppLayout.chatWidth),
                        )
                    }
                }
                if (phoneOperationActive) {
                    item(key = "agent-phone-operation") {
                        me.rerere.zeroagent.ui.designsystem.ZeroCapsuleButton(
                            onClick = onStopPhoneOperation, selected = true, pulse = true,
                        ) { Text(stringResource(R.string.zeroflow_phone_stop)) }
                    }
                }
                if (browserOwner == conversation.id.toString() && browserGroup == null && !selecting) {
                    item(key = "agent-browser-preview") {
                        AgentBrowserPreview(
                            conversation.id.toString(), Modifier.widthIn(max = AppLayout.chatWidth),
                            viewerVisible = browserViewerVisible, onViewerVisibilityChange = { browserViewerVisible = it },
                        )
                    }
                }

                // 为了能正确滚动到这
                item(ScrollBottomKey) {
                    Spacer(
                        Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                    )
                }
            }

        }
        if (appPreview != null) {
            AgentAppPreviewCard(appPreview.label, appPreview.frame, appPreview.manual, loading,
                onExpand = { appViewerVisible = true },
                modifier = Modifier.align(Alignment.TopEnd).padding(
                    top = innerPadding.calculateTopPadding() + 12.dp, end = 12.dp))
            if (appViewerVisible) AgentAppViewer(appPreview, { appViewerVisible = false }, onBrowserInstruction)
        }
        AgentBrowserPreview(
            conversation.id.toString(), viewerVisible = browserViewerVisible,
            onViewerVisibilityChange = { browserViewerVisible = it }, renderCard = false,
            onInstruction = onBrowserInstruction,
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            // 错误消息卡片
            ErrorCardsDisplay(
                errors = errors,
                onDismissError = onDismissError,
                onClearAllErrors = onClearAllErrors,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .zIndex(5f)
            )

            // 完成选择
            AnimatedVisibility(
                visible = selecting,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .offset(y = -(48).dp),
                enter = slideInVertically(
                    initialOffsetY = { it * 2 },
                ),
                exit = slideOutVertically(
                    targetOffsetY = { it * 2 },
                ),
            ) {
                HorizontalFloatingToolbar(
                    expanded = true,
                ) {
                    Tooltip(
                        tooltip = {
                            Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.zeroagent6s_clear_selection))
                        }
                    ) {
                        IconButton(
                            onClick = {
                                selecting = false
                                selectedItems.clear()
                            }
                        ) {
                            Icon(HugeIcons.Cancel01, null)
                        }
                    }
                    Tooltip(
                        tooltip = {
                            Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.zeroagent6s_select_all))
                        }
                    ) {
                        IconButton(
                            onClick = {
                                if (selectedItems.isNotEmpty()) {
                                    selectedItems.clear()
                                } else {
                                    selectedItems.addAll(conversation.messageNodes.map { it.id })
                                }
                            }
                        ) {
                            Icon(HugeIcons.CursorPointer01, null)
                        }
                    }
                    Tooltip(
                        tooltip = {
                            Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.zeroagent6s_confirm))
                        }
                    ) {
                        FilledIconButton(
                            shapes = IconButtonDefaults.shapes(), onClick = {
                                selecting = false
                                val messages = conversation.messageNodes.filter { it.id in selectedItems }
                                if (messages.isNotEmpty()) {
                                    showExportSheet = true
                                }
                            }
                        ) {
                            Icon(HugeIcons.Tick01, null)
                        }
                    }
                }
            }

            // 导出对话框
            ChatExportSheet(
                visible = showExportSheet,
                onDismissRequest = {
                    showExportSheet = false
                    selectedItems.clear()
                },
                conversation = conversation,
                selectedMessages = conversation.messageNodes.filter { it.id in selectedItems }
                    .map { it.currentMessage }
            )

            val captureProgress = LocalScrollCaptureInProgress.current

            // 消息快速跳转
            MessageJumper(
                show = isRecentScroll && !state.isScrollInProgress && settings.displaySetting.showMessageJumper && !captureProgress,
                onLeft = settings.displaySetting.messageJumperOnLeft,
                scope = scope,
                state = state
            )

            if (!captureProgress && !selecting && !followLatest && state.canScrollForward && (loading || !isRecentScroll)) {
                FilledTonalButton(
                    modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp),
                    onClick = {
                        scope.launch {
                            val lastItem = state.layoutInfo.totalItemsCount - 1
                            if (lastItem >= 0) {
                                if (motionEnabled) state.animateScrollToItem(lastItem) else state.scrollToItem(lastItem)
                                followLatest = true
                            }
                        }
                    },
                ) {
                    Icon(HugeIcons.ArrowDown01, contentDescription = null)
                    Text("回到最新回覆")
                }
            }

            // Suggestion
            if (conversation.chatSuggestions.isNotEmpty() && !captureProgress) {
                ChatSuggestionsRow(
                    conversation = conversation,
                    onClickSuggestion = onClickSuggestion,
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }
        }
    }
}

/**
 * 提取包含搜索词的文本片段，确保匹配词在开头可见
 */
private fun extractMatchingSnippet(
    text: String,
    query: String
): String {
    if (query.isBlank()) {
        return text
    }

    val matchIndex = text.indexOf(query, ignoreCase = true)
    if (matchIndex == -1) {
        return text
    }

    // 直接从匹配词开始显示，确保匹配词在最前面
    val snippet = text.substring(matchIndex)

    // 只在前面有内容时添加省略号
    return if (matchIndex > 0) {
        "...$snippet"
    } else {
        snippet
    }
}

private fun buildHighlightedText(
    text: String,
    query: String,
    highlightColor: Color,
    highlightInk: Color
): AnnotatedString {
    if (query.isBlank()) {
        return AnnotatedString(text)
    }

    return buildAnnotatedString {
        var startIndex = 0
        var index = text.indexOf(query, startIndex, ignoreCase = true)

        while (index >= 0) {
            // 添加高亮前的文本
            append(text.substring(startIndex, index))

            // 添加高亮文本
            withStyle(
                style = SpanStyle(
                    background = highlightColor,
                    color = highlightInk
                )
            ) {
                append(text.substring(index, index + query.length))
            }

            startIndex = index + query.length
            index = text.indexOf(query, startIndex, ignoreCase = true)
        }

        // 添加剩余文本
        if (startIndex < text.length) {
            append(text.substring(startIndex))
        }
    }
}

@Composable
private fun ChatListPreview(
    innerPadding: PaddingValues,
    conversation: Conversation,
    settings: Settings,

    animatedVisibilityScope: AnimatedVisibilityScope,
    onJumpToMessage: (Uuid) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedDate by remember { mutableStateOf<String?>(null) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val filteredMessages = remember(conversation.messageNodes, searchQuery, selectedDate) {
        conversation.messageNodes.filter { node ->
            val message = node.currentMessage
            (selectedDate == null || message.createdAt.date.toString() == selectedDate) &&
                (searchQuery.isBlank() || message.toText().contains(searchQuery, ignoreCase = true))
        }
    }

    Column(
        modifier = Modifier
            .padding(top = innerPadding.calculateTopPadding())
            .fillMaxSize()
            ,
    ) {
        // 搜索框
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            placeholder = { Text(stringResource(R.string.history_page_search)) },
            leadingIcon = {
                Icon(
                    imageVector = HugeIcons.Search01,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
            },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(
                            imageVector = HugeIcons.Cancel01,
                            contentDescription = stringResource(R.string.accessibility_clear_text),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            },
            singleLine = true,
            shape = CircleShape,
            maxLines = 1,
        )

        androidx.compose.material3.TextButton(onClick = {
            val date = selectedDate?.let { java.time.LocalDate.parse(it) } ?: java.time.LocalDate.now()
            android.app.DatePickerDialog(context, { _, year, month, day ->
                selectedDate = java.time.LocalDate.of(year, month + 1, day).toString()
            }, date.year, date.monthValue - 1, date.dayOfMonth).show()
        }, modifier = Modifier.padding(horizontal = 16.dp)) {
            Text(selectedDate ?: stringResource(R.string.chat_filter_date))
        }
        if (selectedDate != null) androidx.compose.material3.TextButton(onClick = { selectedDate = null },
            modifier = Modifier.padding(horizontal = 16.dp)) {
            Text(stringResource(R.string.chat_clear_date_filter))
        }
        // 消息Preview
        LazyColumn(
            contentPadding = PaddingValues(16.dp) + PaddingValues(bottom = 32.dp + innerPadding.calculateBottomPadding()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            items(
                items = filteredMessages,
                key = { it.id },
            ) { node ->
                val message = node.currentMessage
                val isUser = message.role == me.rerere.ai.core.MessageRole.USER
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (!isUser) Modifier.padding(end = 24.dp) else Modifier
                        ),
                    horizontalAlignment = if (isUser) Alignment.End else Alignment.Start,
                ) {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = if (isUser) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer,
                    ) {
                        Row(
                            modifier = Modifier
                                .clickable {
                                    onJumpToMessage(node.id)
                                }
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val highlightColor = me.rerere.zeroagent.ui.designsystem.ZeroTheme.colors.accentOliveSubtle
                            val highlightInk = me.rerere.zeroagent.ui.designsystem.ZeroTheme.colors.textPrimary
                            val highlightedText = remember(searchQuery, message, highlightColor, highlightInk) {
                                val fullText = message.toText().trim().ifBlank { "[...]" }
                                val messageText = extractMatchingSnippet(
                                    text = fullText,
                                    query = searchQuery
                                )
                                buildHighlightedText(
                                    text = messageText,
                                    query = searchQuery,
                                    highlightColor = highlightColor,
                                    highlightInk = highlightInk
                                )
                            }
                            Text(
                                text = highlightedText,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatSuggestionsRow(
    modifier: Modifier = Modifier,
    conversation: Conversation,
    onClickSuggestion: (String) -> Unit
) {
    LazyRow(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items(conversation.chatSuggestions.filterNot { me.rerere.zeroagent.data.ai.isResumeMetadata(it) }) { suggestion ->
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable {
                        onClickSuggestion(suggestion)
                    }
                    .background(MaterialTheme.colorScheme.surfaceColorAtElevation(2.dp))
                    .padding(vertical = 4.dp, horizontal = 8.dp),
            ) {
                Text(
                    text = suggestion,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

@Composable
private fun BoxScope.MessageJumper(
    show: Boolean,
    onLeft: Boolean,
    scope: CoroutineScope,
    state: LazyListState
) {
    AnimatedVisibility(
        visible = show,
        modifier = Modifier.align(if (onLeft) Alignment.CenterStart else Alignment.CenterEnd),
        enter = slideInHorizontally(
            initialOffsetX = { if (onLeft) -it * 2 else it * 2 },
        ),
        exit = slideOutHorizontally(
            targetOffsetX = { if (onLeft) -it * 2 else it * 2 },
        )
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                onClick = {
                    scope.launch {
                        state.scrollToItem(0)
                    }
                },
                shape = CircleShape,
                tonalElevation = 0.dp,
                color = MaterialTheme.colorScheme.surfaceColorAtElevation(
                    4.dp
                ).copy(alpha = 0.65f)
            ) {
                Icon(
                    imageVector = HugeIcons.ArrowUpDouble,
                    contentDescription = null,
                    modifier = Modifier
                        .padding(4.dp)
                )
            }
            Surface(
                onClick = {
                    scope.launch {
                        state.animateScrollToItem(
                            (state.firstVisibleItemIndex - 1).fastCoerceAtLeast(
                                0
                            )
                        )
                    }
                },
                shape = CircleShape,
                tonalElevation = 0.dp,
                color = MaterialTheme.colorScheme.surfaceColorAtElevation(
                    4.dp
                ).copy(alpha = 0.65f)
            ) {
                Icon(
                    imageVector = HugeIcons.ArrowUp01,
                    contentDescription = null,
                    modifier = Modifier
                        .padding(4.dp)
                )
            }
            Surface(
                onClick = {
                    scope.launch {
                        state.animateScrollToItem((state.firstVisibleItemIndex + 1).coerceAtMost((state.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)))
                    }
                },
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceColorAtElevation(
                    4.dp
                ).copy(alpha = 0.65f)
            ) {
                Icon(
                    imageVector = HugeIcons.ArrowDown01,
                    contentDescription = null,
                    modifier = Modifier
                        .padding(4.dp)
                )
            }
            Surface(
                onClick = {
                    scope.launch {
                        state.scrollToItem(state.layoutInfo.totalItemsCount - 1)
                    }
                },
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceColorAtElevation(
                    4.dp
                ).copy(alpha = 0.65f),
            ) {
                Icon(
                    imageVector = HugeIcons.ArrowDownDouble,
                    contentDescription = stringResource(R.string.chat_page_scroll_to_bottom),
                    modifier = Modifier
                        .padding(4.dp)
                )
            }
        }
    }
}
