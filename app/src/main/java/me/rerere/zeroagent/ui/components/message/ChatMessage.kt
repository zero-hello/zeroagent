package me.rerere.zeroagent.ui.components.message

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.rerere.zeroagent.data.lab.LabPreferences
import me.rerere.zeroagent.data.lab.ReplyContextStore
import me.rerere.zeroagent.ui.pages.lab.ReplyContextDialog
import me.rerere.zeroagent.ui.pages.lab.ReplyRewriteDialog

import me.rerere.zeroagent.ui.motion.MotionVisibility as AnimatedVisibility

import me.rerere.zeroagent.ui.motion.contentReveal

import androidx.compose.material3.ButtonDefaults

import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import me.rerere.zeroagent.ui.designsystem.ZeroMessageSelection
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import me.rerere.zeroagent.ui.motion.rememberBufferedReply
import me.rerere.zeroagent.ui.motion.LocalReplyMotion
import me.rerere.zeroagent.ui.motion.LocalConversationReplyMotion
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastAll
import androidx.compose.ui.util.fastForEach
import androidx.compose.ui.util.fastForEachIndexed
import androidx.core.content.FileProvider
import androidx.core.net.toFile
import androidx.core.net.toUri
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import me.rerere.ai.core.MessageRole
import me.rerere.ai.provider.Model
import me.rerere.ai.ui.ToolApprovalState
import me.rerere.ai.ui.UIMessage
import me.rerere.ai.ui.UIMessageAnnotation
import me.rerere.ai.ui.UIMessagePart
import me.rerere.ai.ui.isEmptyUIMessage
import me.rerere.zeroagent.ui.designsystem.ZeroIcons
import me.rerere.zeroagent.ui.designsystem.glass.ZeroGlassSurface
import me.rerere.zeroagent.utils.copyMessageToClipboard
import me.rerere.zeroagent.R
import me.rerere.zeroagent.Screen
import me.rerere.zeroagent.data.ai.transformers.DocumentReadStatus
import me.rerere.zeroagent.data.ai.transformers.readStatus
import me.rerere.zeroagent.data.model.Assistant
import me.rerere.zeroagent.data.model.Avatar
import me.rerere.zeroagent.data.model.AssistantAffectScope
import me.rerere.zeroagent.data.model.MessageNode
import me.rerere.zeroagent.data.usage.TurnFooter
import me.rerere.zeroagent.data.model.replaceRegexes
import me.rerere.zeroagent.ui.components.richtext.MarkdownBlock
import me.rerere.zeroagent.ui.components.richtext.ZoomableAsyncImage
import me.rerere.zeroagent.ui.components.richtext.buildMarkdownPreviewHtml
import me.rerere.zeroagent.ui.components.webview.WebViewContentCache
import me.rerere.zeroagent.ui.components.ui.ChainOfThought
import me.rerere.zeroagent.ui.components.ui.Favicon
import me.rerere.zeroagent.ui.context.LocalNavController
import me.rerere.zeroagent.ui.modifier.shimmer
import me.rerere.zeroagent.ui.context.LocalSettings
import me.rerere.zeroagent.ui.theme.extendColors
import me.rerere.zeroagent.utils.JsonInstant
import me.rerere.zeroagent.utils.openUrl
import me.rerere.zeroagent.utils.urlDecode
import java.util.Locale
import kotlin.time.Duration.Companion.milliseconds

@Composable
fun ChatMessage(
    node: MessageNode,
    allowChatScope: Boolean = true,
    // Tolerant default: node.currentMessage throws when selectIndex is stale, and a default
    // argument is evaluated before the body runs, so the guard below could never catch it.
    displayMessage: UIMessage = node.messages.getOrNull(node.selectIndex)
        ?: node.messages.lastOrNull()
        ?: UIMessage.assistant(""),
    modifier: Modifier = Modifier,
    loading: Boolean = false,
    // Whether a generation is running anywhere in this conversation, independent of
    // `loading` (which the caller narrows to this node being the last message) - see the
    // rerun-button gate in ChatMessageToolStep, which must not show while any generation
    // is in flight, not just one on this exact message.
    generationActive: Boolean = loading,
    model: Model? = null,
    assistant: Assistant? = null,
    lastMessage: Boolean = false,
    onFork: (() -> Unit)?,
    onRetryWithoutContext: ((Set<String>) -> Unit)? = null,
    onRegenerate: () -> Unit,
    onEdit: () -> Unit,
    onQuote: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
    onUpdate: (MessageNode) -> Unit,
    isFavorite: Boolean = false,
    onToggleFavorite: (() -> Unit)? = null,
    onTranslate: ((UIMessage, Locale) -> Unit)? = null,
    onClearTranslation: (UIMessage) -> Unit = {},
    onToolApproval: ((toolCallId: String, approved: Boolean, reason: String, scope: me.rerere.zeroagent.service.ChatService.ApprovalScope, toolName: String) -> Unit)? = null,
    onToolAnswer: ((toolCallId: String, answer: String) -> Unit)? = null,
    onRerunTool: (suspend (toolCallId: String) -> me.rerere.zeroagent.service.ChatService.RerunToolResult)? = null,
    turnFooter: TurnFooter? = null,
    joinsPreviousBubble: Boolean = false,
    joinsNextBubble: Boolean = false,
) {
    // node.selectIndex can be stale (e.g. after a branch/message was removed) or the
    // node can be empty; degrade to the last message, or render nothing, instead of
    // crashing with an IndexOutOfBoundsException.
    if (node.messages.isEmpty()) return
    val message = displayMessage
    val actionMessage = node.messages.getOrNull(node.selectIndex) ?: node.messages.last()
    val allSettings = LocalSettings.current
    val settings = allSettings.displaySetting
    val textStyle = LocalTextStyle.current.copy(
        fontSize = LocalTextStyle.current.fontSize * settings.fontSizeRatio,
        lineHeight = LocalTextStyle.current.lineHeight * settings.fontSizeRatio * settings.chatLineSpacing.coerceIn(0.9f, 1.7f),
    )
    var showActionsSheet by remember { mutableStateOf(false) }
    var showSelectCopySheet by remember { mutableStateOf(false) }
    val navController = LocalNavController.current
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    var showTapback by remember(actionMessage.id) { mutableStateOf(false) }
    val tapbackPreferences = remember(context) { context.getSharedPreferences("zero_chat_reactions", android.content.Context.MODE_PRIVATE) }
    val reactionKey = actionMessage.id.toString()
    var reaction by remember(reactionKey) { mutableStateOf(tapbackPreferences.getString(reactionKey, null)) }
    val rewriteEnabled by remember(context) { LabPreferences.flow(context, "rewrite", "false") }
        .collectAsStateWithLifecycle(LabPreferences.get(context, "rewrite", "false"))
    val rewriteText = actionMessage.parts.filterIsInstance<UIMessagePart.Text>().singleOrNull()
    val canRewrite = allowChatScope && rewriteEnabled == "true" && !generationActive &&
        actionMessage.role == MessageRole.ASSISTANT && !rewriteText?.text.isNullOrBlank() &&
        actionMessage.parts.none { it is UIMessagePart.Tool } && actionMessage.annotations.isEmpty()
    var showRewrite by remember(actionMessage.id) { mutableStateOf(false) }
    val contextEnabled by remember(context) { LabPreferences.flow(context, "reply_context", "false") }
        .collectAsStateWithLifecycle(LabPreferences.get(context, "reply_context", "false"))
    var showReplyContext by remember(actionMessage.id) { mutableStateOf(false) }
    val replyContext = if (allowChatScope && contextEnabled == "true" && (showActionsSheet || showReplyContext)) {
        ReplyContextStore.get(actionMessage.id)
    } else null
    val colorScheme = MaterialTheme.colorScheme
    val sendMotion = if (message.role == MessageRole.USER) me.rerere.zeroagent.ui.designsystem.zeroSentBubbleMotion(message.id) else Modifier
    Column(
        modifier = modifier.fillMaxWidth().then(sendMotion).pointerInput(message.id) {
            detectTapGestures(onLongPress = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                showTapback = true
            })
        },
        horizontalAlignment = if (message.role == MessageRole.USER) Alignment.End else Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        val isUser = message.role == MessageRole.USER
        val isAssistant = message.role == MessageRole.ASSISTANT
        val participant = message.conversationParticipant(allSettings.assistants, assistant)
        val name = participant?.name?.takeIf(String::isNotBlank)
            ?: message.authorAgentName?.takeIf(String::isNotBlank)
            ?: stringResource(R.string.assistant_page_default_assistant)
        val userName = settings.userNickname.ifBlank { stringResource(R.string.user_default_name) }
        val showAvatar = !joinsNextBubble && !message.parts.isEmptyUIMessage()
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
            verticalAlignment = Alignment.Bottom,
        ) {
            if (isAssistant) {
                if (showAvatar) ConversationParticipantAvatar(name, participant?.avatar ?: Avatar.Dummy, Modifier.size(30.dp))
                else Spacer(Modifier.size(30.dp))
            }
            Column(
                modifier = Modifier.weight(1f, fill = false).padding(horizontal = if (isAssistant || isUser) 8.dp else 0.dp),
                horizontalAlignment = if (isUser) Alignment.End else Alignment.Start,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (isAssistant && message.authorAgentId != null && !joinsPreviousBubble) {
                    Text(name, style = MaterialTheme.typography.labelMedium, color = colorScheme.onSurfaceVariant,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                ProvideTextStyle(textStyle) {
                    MessagePartsBlock(
                        assistant = assistant,
                        role = message.role,
                        parts = message.parts,
                        joinsPreviousBubble = joinsPreviousBubble,
                        joinsNextBubble = joinsNextBubble,
                        annotations = message.annotations,
                        personalMemoryUpdated = message.personalMemoryUpdated,
                        loading = loading,
                        generationActive = generationActive,
                        model = model,
                        onToolApproval = onToolApproval,
                        onToolAnswer = onToolAnswer,
                        onRerunTool = onRerunTool,
                        onUserMessageClick = if (message.role == MessageRole.USER) onEdit else null,
                    )

                    message.translation?.let { translation ->
                        CollapsibleTranslationText(
                            content = translation,
                            onClickCitation = {}
                        )
                    }
                }
            }
            if (isUser) {
                if (showAvatar) ConversationParticipantAvatar(userName, settings.userAvatar, Modifier.size(30.dp))
                else Spacer(Modifier.size(30.dp))
            }
        }

        DropdownMenu(expanded = showTapback, onDismissRequest = { showTapback = false }) {
            ZeroGlassSurface(Modifier.padding(horizontal = 8.dp)) {
                Row(Modifier.padding(horizontal = 4.dp)) {
                    for (emoji in ChatTapbacks) {
                        Box(
                            modifier = Modifier.size(44.dp)
                                .semantics { selected = reaction == emoji }
                                .clickable(role = Role.Button) {
                                    reaction = emoji.takeUnless { emoji == reaction }
                                    tapbackPreferences.edit().putString(reactionKey, reaction).apply()
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    showTapback = false
                                },
                            contentAlignment = Alignment.Center,
                        ) { Text(emoji) }
                    }
                }
            }
            DropdownMenuItem(text = { Text(stringResource(R.string.chat_quote_reply)) }, onClick = { showTapback = false; onQuote() })
            DropdownMenuItem(text = { Text(stringResource(R.string.copy)) }, onClick = { showTapback = false; context.copyMessageToClipboard(actionMessage) })
            DropdownMenuItem(text = { Text(stringResource(R.string.select_and_copy)) }, onClick = { showTapback = false; showSelectCopySheet = true })
            DropdownMenuItem(text = { Text(stringResource(R.string.delete), color = colorScheme.error) }, onClick = { showTapback = false; onDelete() })
        }
        reaction?.let { emoji ->
            ZeroGlassSurface(modifier = Modifier.padding(start = 30.dp, end = 30.dp)) {
                Text(emoji, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp), style = MaterialTheme.typography.labelSmall)
            }
        }

        val showActions = if (lastMessage) {
            !loading
        } else {
            message.parts.isEmptyUIMessage().not()
        }

        AnimatedVisibility(
            visible = showActions,
            enter = slideInVertically { it / 2 } + fadeIn(),
            exit = slideOutVertically { it / 2 } + fadeOut()
        ) {
            Column(
                modifier = Modifier.contentReveal()
            ) {
                ChatMessageActionButtons(
                    message = actionMessage,
                    onRegenerate = onRegenerate,
                    node = node,
                    onUpdate = onUpdate,
                    onOpenActionSheet = {
                        showActionsSheet = true
                    },
                    onTranslate = onTranslate,
                    onClearTranslation = onClearTranslation
                )
            }
        }

        EditedFilesList(
            parts = message.parts,
            assistant = assistant,
        )

        ProvideTextStyle(textStyle) {
            ChatMessageNerdLine(message = message, turnFooter = turnFooter)
        }

    }
    if (showActionsSheet) {
        ChatMessageActionsSheet(
            message = actionMessage,
            onEdit = onEdit,
            onDelete = onDelete,
            onQuote = onQuote,
            onRegenerate = onRegenerate.takeUnless { generationActive },
            onShare = onShare,
            onFork = onFork,
            onRewrite = if (canRewrite) ({ showRewrite = true }) else null,
            onShowContext = if (replyContext != null) ({ showReplyContext = true }) else null,
            model = model,
            onSelectAndCopy = {
                showSelectCopySheet = true
            },
            isFavorite = isFavorite,
            onToggleFavorite = onToggleFavorite,
            reviewNodeId = node.id.takeUnless { generationActive },
            onWebViewPreview = {
                val textContent = message.parts
                    .filterIsInstance<UIMessagePart.Text>()
                    .joinToString("\n\n") { it.text }
                    .trim()
                if (textContent.isNotBlank()) {
                    val htmlContent = buildMarkdownPreviewHtml(
                        context = context,
                        markdown = textContent,
                        colorScheme = colorScheme
                    )
                    val contentId = WebViewContentCache.store(context.cacheDir, htmlContent)
                    navController.navigate(Screen.WebView(contentId = contentId))
                }
            },
            onDismissRequest = {
                showActionsSheet = false
            }
        )
    }

    if (showReplyContext && replyContext != null) {
        ReplyContextDialog(
            snapshot = replyContext,
            onRetry = onRetryWithoutContext?.takeIf { !generationActive }?.let { retry -> { exclusions ->
                showReplyContext = false
                retry(exclusions)
            } },
            onDismiss = { showReplyContext = false },
        )
    }
    if (showRewrite && canRewrite && rewriteText != null) {
        ReplyRewriteDialog(rewriteText.text, onApply = { revised ->
            onUpdate(node.copy(
                messages = node.messages + actionMessage.copy(
                    id = kotlin.uuid.Uuid.random(),
                    parts = actionMessage.parts.map { if (it === rewriteText) rewriteText.copy(text = revised) else it },
                    usage = null,
                    translation = null,
                ),
                selectIndex = node.messages.size,
            ))
            showRewrite = false
        }, onDismiss = { showRewrite = false })
    }

    if (showSelectCopySheet) {
        ChatMessageCopySheet(
            message = message,
            onDismissRequest = {
                showSelectCopySheet = false
            }
        )
    }
}

@OptIn(FlowPreview::class)
@Composable
private fun MessagePartsBlock(
    assistant: Assistant?,
    role: MessageRole,
    model: Model?,
    parts: List<UIMessagePart>,
    annotations: List<UIMessageAnnotation>,
    personalMemoryUpdated: Boolean,
    loading: Boolean,
    generationActive: Boolean = loading,
    onToolApproval: ((toolCallId: String, approved: Boolean, reason: String, scope: me.rerere.zeroagent.service.ChatService.ApprovalScope, toolName: String) -> Unit)? = null,
    onToolAnswer: ((toolCallId: String, answer: String) -> Unit)? = null,
    onRerunTool: (suspend (toolCallId: String) -> me.rerere.zeroagent.service.ChatService.RerunToolResult)? = null,
    onUserMessageClick: (() -> Unit)? = null,
    joinsPreviousBubble: Boolean = false,
    joinsNextBubble: Boolean = false,
) {
    val context = LocalContext.current
    val contentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)

    // 消息输出HapticFeedback
    val hapticFeedback = LocalHapticFeedback.current
    val settings = LocalSettings.current
    val partsState by rememberUpdatedState(parts)
    val lastTextPart = parts.indexOfLast { it is UIMessagePart.Text }
    val replyMotion = LocalConversationReplyMotion.current.takeIf { loading && role == MessageRole.ASSISTANT }

    val memoryChanged = remember(parts) {
        parts.filterIsInstance<UIMessagePart.Tool>().any { tool ->
            tool.toolName == "memory_tool" &&
                ((parseToolOutputContent(tool) as? kotlinx.serialization.json.JsonObject)
                    ?.get("zeroagent_memory_changed") as? kotlinx.serialization.json.JsonPrimitive)?.content == "true"
        }
    }
    if (memoryChanged || personalMemoryUpdated) {
        val nav = me.rerere.zeroagent.ui.context.LocalNavController.current
        me.rerere.zeroagent.ui.designsystem.ZeroCapsuleButton(
            onClick = { nav.navigate(me.rerere.zeroagent.Screen.ZeroAgentLab) }, selected = true,
        ) { Text(stringResource(R.string.zeroflow_memory_updated)) }
    }
    val handleClickCitation: (String) -> Unit = remember {
        handler@{ citationId ->
            partsState.forEach { part ->
                if (part is UIMessagePart.Tool && part.toolName == "search_web" && part.isExecuted) {
                    val outputText = part.output.filterIsInstance<UIMessagePart.Text>().joinToString("\n") { it.text }
                    val items =
                        runCatching { JsonInstant.parseToJsonElement(outputText).jsonObject["items"]?.jsonArray }.getOrNull()
                            ?: return@forEach
                    items.forEach { item ->
                        val id = item.jsonObject["id"]?.jsonPrimitive?.content ?: return@forEach
                        val url = item.jsonObject["url"]?.jsonPrimitive?.content ?: return@forEach
                        if (citationId == id) {
                            context.openUrl(url)
                            return@handler
                        }
                    }
                }
            }
        }
    }
    LaunchedEffect(settings.displaySetting) {
        snapshotFlow { partsState }
            .debounce(50.milliseconds)
            .collect { parts ->
                if (parts.isNotEmpty() && loading && settings.displaySetting.enableMessageGenerationHapticEffect) {
                    hapticFeedback.performHapticFeedback(HapticFeedbackType.KeyboardTap)
                }
            }
    }

    // Render parts in original order (group thinking/tool as chain-of-thought).
    //
    // The grouping is recomputed whenever ANY part changes, not only when the list grows or its
    // tail changes. Parts mutate in place at positions that are not the tail all the time: a tool
    // result or approval lands while another tool (or the next round's reasoning) already sits
    // after it, and a text/reasoning part can still be streaming with a later part appended. A key
    // built from `size + last.hashCode()` cannot see any of those, so the message kept rendering a
    // frozen snapshot - tools that never appeared, a reply that stopped mid-sentence, a reasoning
    // card stuck on "thinking" - until something else happened to change the tail, at which point
    // everything jumped forward at once.
    //
    // `remember(parts)` compares structurally, which is cheap here: these are data classes, and
    // the bulk of a streaming part is one string whose length differs on every delta, so the
    // comparison short-circuits without walking the text.
    val groupedParts = remember(parts) { parts.groupMessageParts() }
    groupedParts.fastForEach { block ->
        when (block) {
            is MessagePartBlock.ThinkingBlock -> {
                if (block.steps.isNotEmpty()) {
                    val isReasoningOnlyBlock = block.steps.fastAll { it is ThinkingStep.ReasoningStep }
                    // Force-expand whenever any tool step is awaiting approval. Without
                    // this, on 3+ pending tool calls only the last 2 rows are visible
                    // and the first sits hidden behind the "show more" arrow — easy to
                    // miss when the agent is asking for the user's go-ahead.
                    val hasPendingApproval = block.steps.any {
                        it is ThinkingStep.ToolStep &&
                            it.tool.approvalState is ToolApprovalState.Pending
                    }
                    val toolCount = block.steps.count { it is ThinkingStep.ToolStep || it is ThinkingStep.ServerToolStep }
                    val showSummary = toolCount >= 2 && block.steps.any { it is ThinkingStep.ReasoningStep }
                    val summary = if (showSummary) {
                        val durations = block.steps.mapNotNull { step ->
                            val metadata = when (step) {
                                is ThinkingStep.ToolStep -> step.tool.metadata
                                is ThinkingStep.ServerToolStep -> step.tool.metadata
                                is ThinkingStep.ReasoningStep -> null
                            }
                            (metadata?.get("zeroagent.execution_ms") as? kotlinx.serialization.json.JsonPrimitive)
                                ?.content?.toLongOrNull()?.takeIf { it >= 0 }
                        }
                        when {
                            durations.size == toolCount -> stringResource(R.string.chat_tool_timeline_duration, toolCount, durations.sumOf { it / 1000.0 })
                            durations.isNotEmpty() -> stringResource(R.string.chat_tool_timeline_partial, toolCount, durations.sumOf { it / 1000.0 })
                            else -> stringResource(R.string.chat_tool_timeline_count, toolCount)
                        }
                    } else null
                    ChainOfThought(
                        modifier = Modifier.contentReveal(),
                        steps = block.steps,
                        collapsedAdaptiveWidth = isReasoningOnlyBlock,
                        forceExpanded = hasPendingApproval,
                        collapsedVisibleCount = if (showSummary) 0 else 2,
                        collapsedSummary = summary,
                        cardColors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = settings.displaySetting.bubbleOpacity),
                        ),
                    ) { step ->
                        when (step) {
                            is ThinkingStep.ReasoningStep -> {
                                key(step.reasoning.createdAt) {
                                    ChatMessageReasoningStep(
                                        reasoning = step.reasoning,
                                        model = model,
                                        assistant = assistant,
                                        collapsedAdaptiveWidth = isReasoningOnlyBlock,
                                    )
                                }
                            }

                            is ThinkingStep.ToolStep -> {
                                key(step.tool.toolCallId.ifBlank { step.hashCode().toString() }) {
                                    ChatMessageToolStep(
                                        tool = step.tool,
                                        loading = loading && !step.tool.isExecuted,
                                        generationActive = generationActive,
                                        onToolApproval = onToolApproval,
                                        onToolAnswer = onToolAnswer,
                                        onRerunTool = onRerunTool,
                                    )
                                }
                            }

                            is ThinkingStep.ServerToolStep -> {
                                key(step.tool.toolCallId.ifBlank { step.hashCode().toString() }) {
                                    ChatMessageServerToolStep(tool = step.tool)
                                }
                            }
                        }
                    }
                }
            }

            is MessagePartBlock.ContentBlock -> key(block.index) {
                when (val part = block.part) {
                    is UIMessagePart.Text -> {
                        // A Text part may carry a `zeroagent.webview` metadata block
                        // emitted by a JS skill. When present we render a tap-to-open
                        // card that routes into BrowserActivity instead of the standard
                        // markdown ("browser as the viewer"). The card returns true on
                        // render so we skip the markdown branch. Only consider for
                        // non-user messages: user messages don't carry this metadata.
                        val renderedAsWebviewCard =
                            role != MessageRole.USER && SkillWebviewCardOrNull(part)
                        val visibleText = rememberBufferedReply(block.index, part.text, replyMotion != null && block.index == lastTextPart)
                        val textContent = @Composable {
                            if (role == MessageRole.USER) {
                                MessageBubbleSurface(
                                    user = true, opacity = 1f,
                                    joinsPrevious = joinsPreviousBubble && block.index == 0,
                                    joinsNext = joinsNextBubble && block.index == parts.lastIndex,
                                    showTail = !joinsNextBubble && block.index == parts.lastIndex,
                                    modifier = Modifier.contentReveal(),
                                    onClick = { onUserMessageClick?.invoke() },
                                ) {
                                    Column(modifier = Modifier.padding(8.dp)) {
                                        MarkdownBlock(
                                            content = visibleText.replaceRegexes(
                                                assistant = assistant,
                                                scope = AssistantAffectScope.USER,
                                                visual = true,
                                            ),
                                            onClickCitation = handleClickCitation
                                        )
                                    }
                                }
                            } else {
                                MessageBubbleSurface(
                                    user = false, opacity = 1f, generating = loading,
                                    joinsPrevious = joinsPreviousBubble && block.index == 0,
                                    joinsNext = joinsNextBubble && block.index == parts.lastIndex,
                                    showTail = !joinsNextBubble && block.index == parts.lastIndex,
                                    modifier = Modifier.contentReveal(),
                                ) {
                                    Column(modifier = Modifier.padding(8.dp)) {
                                        MarkdownBlock(
                                            content = visibleText.replaceRegexes(
                                                assistant = assistant,
                                                scope = AssistantAffectScope.ASSISTANT,
                                                visual = true,
                                            ),
                                            showOutline = !loading && role == MessageRole.ASSISTANT,
                                            onClickCitation = handleClickCitation,
                                        )
                                    }
                                }
                            }
                        }

                        // 流式生成期间不启用 SelectionContainer：Markdown 在不断重渲染，
                        // 内部可选择的 Text 会频繁注册/注销，与 Compose 选择工具栏在绘制阶段
                        // 对 selectable 列表的排序产生并发修改，导致 ConcurrentModificationException。
                        // 生成结束后内容稳定，再启用文本选择。
                        if (!renderedAsWebviewCard) {
                            if (loading) {
                                CompositionLocalProvider(LocalReplyMotion provides replyMotion.takeIf { block.index == lastTextPart }) {
                                    textContent()
                                }
                            } else {
                                ZeroMessageSelection {
                                    textContent()
                                }
                            }
                        }
                    }

                    is UIMessagePart.Video -> {
                        Surface(
                            tonalElevation = 0.dp,
                            onClick = {
                                val intent = Intent(Intent.ACTION_VIEW)
                                intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                intent.data = FileProvider.getUriForFile(
                                    context,
                                    "${context.packageName}.fileprovider",
                                    part.url.toUri().toFile()
                                )
                                val chooserIndent = Intent.createChooser(intent, null)
                                context.startActivity(chooserIndent)
                            },
                            modifier = Modifier,
                            shape = RoundedCornerShape(8.dp),
                        ) {
                            Box(modifier = Modifier.size(72.dp), contentAlignment = Alignment.Center) {
                                Icon(ZeroIcons.Video, null)
                            }
                        }
                    }

                    is UIMessagePart.Audio -> {
                        Surface(
                            tonalElevation = 0.dp,
                            onClick = {
                                val intent = Intent(Intent.ACTION_VIEW)
                                intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                intent.data = FileProvider.getUriForFile(
                                    context,
                                    "${context.packageName}.fileprovider",
                                    part.url.toUri().toFile()
                                )
                                val chooserIndent = Intent.createChooser(intent, null)
                                context.startActivity(chooserIndent)
                            },
                            modifier = Modifier,
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            ProvideTextStyle(MaterialTheme.typography.labelSmall) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = ZeroIcons.Wave,
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }

                    is UIMessagePart.Image -> {
                        val isImageLoading =
                            part.url.isBlank() || part.url.matches(Regex("^data:image/[^;]*;base64,\\s*$"))
                        if (isImageLoading) {
                            Box(
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(MaterialTheme.shapes.medium)
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .shimmer(isLoading = true)
                            )
                        } else {
                            ZoomableAsyncImage(
                                model = part.url,
                                contentDescription = null,
                                modifier = Modifier
                                    .clip(MaterialTheme.shapes.medium)
                                    .height(72.dp)
                            )
                        }
                    }

                    is UIMessagePart.Document -> {
                        if (part.mime == "application/pdf" && part.url.startsWith("file:")) {
                            ScannedPdfSearchButton(part)
                        }
                        val statusLabel = when (part.readStatus()) {
                            DocumentReadStatus.COMPLETE -> R.string.attachment_status_complete
                            DocumentReadStatus.EXCERPT -> R.string.attachment_status_excerpt
                            DocumentReadStatus.UNREADABLE -> R.string.attachment_status_unreadable
                            DocumentReadStatus.OVER_BUDGET -> R.string.attachment_status_over_budget
                            null -> null
                        }
                        Surface(
                            tonalElevation = 0.dp,
                            onClick = {
                                try {
                                    val file = part.url.toUri().toFile()
                                    check(file.isFile)
                                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                                    val intent = Intent(Intent.ACTION_VIEW).apply {
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        setDataAndType(uri, part.mime)
                                    }
                                    context.startActivity(Intent.createChooser(intent, null))
                                } catch (_: Exception) {
                                    Toast.makeText(context, R.string.attachment_open_failed, Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier,
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.tertiaryContainer
                        ) {
                            ProvideTextStyle(MaterialTheme.typography.labelSmall) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    when (part.mime) {
                                        "application/vnd.openxmlformats-officedocument.wordprocessingml.document" -> {
                                            Icon(
                                                painter = painterResource(R.drawable.docx),
                                                contentDescription = null,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }

                                        "application/pdf" -> {
                                            Icon(
                                                painter = painterResource(R.drawable.pdf),
                                                contentDescription = null,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }

                                        else -> {
                                            Icon(
                                                imageVector = ZeroIcons.File,
                                                contentDescription = null,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }

                                    Column(Modifier.widthIn(max = 220.dp)) {
                                        Text(part.fileName, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        if (statusLabel != null) {
                                            Text(stringResource(statusLabel), style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    else -> {
                        // Skip unknown part types (e.g., deprecated ToolCall, ToolResult, Search)
                    }
                }
            }
        }
    }

    // Annotations (always rendered at the end)
    if (annotations.isNotEmpty()) {
        Column(
            modifier = Modifier.contentReveal(),
        ) {
            var expand by remember { mutableStateOf(false) }
            AnimatedVisibility(expand) {
                ProvideTextStyle(
                    MaterialTheme.typography.labelMedium.copy(
                        color = MaterialTheme.extendColors.gray8.copy(alpha = 0.65f)
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .drawWithContent {
                                drawContent()
                                drawRoundRect(
                                    color = contentColor.copy(alpha = 0.2f),
                                    size = Size(width = 10f, height = size.height),
                                )
                            }
                            .padding(start = 16.dp)
                            .padding(4.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        annotations.fastForEachIndexed { index, annotation ->
                            when (annotation) {
                                is UIMessageAnnotation.UrlCitation -> {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Favicon(annotation.url, modifier = Modifier.size(20.dp))
                                        Text(
                                            text = buildAnnotatedString {
                                                append("${index + 1}. ")
                                                withLink(LinkAnnotation.Url(annotation.url)) {
                                                    append(annotation.title.urlDecode())
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            TextButton(
                shapes = ButtonDefaults.shapes(), onClick = {
                    expand = !expand
                }
            ) {
                Text(stringResource(R.string.citations_count, annotations.size))
            }
        }
    }
}

private val ChatTapbacks = listOf("👍", "❤️", "😂", "😮", "😢", "🙏")
