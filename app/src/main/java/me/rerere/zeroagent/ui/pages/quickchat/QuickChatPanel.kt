package me.rerere.zeroagent.ui.pages.quickchat


import androidx.compose.material3.ButtonDefaults

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import me.rerere.zeroagent.ui.designsystem.ZeroProgressIndicator as CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import me.rerere.zeroagent.ui.designsystem.ZeroIconButton as IconButton
import androidx.compose.material3.MaterialTheme
import me.rerere.zeroagent.ui.designsystem.ZeroTextField as OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import kotlinx.coroutines.launch
import me.rerere.ai.core.MessageRole
import me.rerere.ai.ui.UIMessage
import me.rerere.ai.ui.UIMessagePart
import me.rerere.zeroagent.ui.designsystem.ZeroIcons
import me.rerere.zeroagent.utils.writeClipboardText
import me.rerere.zeroagent.R
import me.rerere.zeroagent.RouteActivity
import me.rerere.zeroagent.ui.designsystem.*
import me.rerere.zeroagent.data.datastore.SettingsStore
import me.rerere.zeroagent.data.datastore.getAssistantById
import me.rerere.zeroagent.service.ChatService
import me.rerere.zeroagent.service.FloatingBallService
import me.rerere.zeroagent.ui.components.message.MessagePartBlock
import me.rerere.zeroagent.ui.components.message.ThinkingStep
import me.rerere.zeroagent.ui.components.message.groupMessageParts
import me.rerere.zeroagent.ui.components.ui.AssistantAvatar
import me.rerere.zeroagent.ui.hooks.readStringPreference
import me.rerere.zeroagent.ui.hooks.rememberCustomTtsState
import org.koin.compose.koinInject
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf
import me.rerere.zeroagent.ui.pages.chat.ChatVM
import me.rerere.zeroagent.ui.pages.chat.ZeroChatModelSelector

private const val LAST_CONVERSATION_KEY = "lastConversationId"

/** Full panel height, as a fraction of the available screen height. */
private const val PANEL_HEIGHT_FRACTION = 0.62f

/** The ball sits this far down the panel — half-way, so the panel unfolds evenly around it. */
private const val BALL_ANCHOR_FRACTION = 0.50f

/**
 * The panel shrinks its message list when a low ball would push it off the bottom, but never
 * below this fraction of its full height — past that it just rests on the bottom edge instead.
 */
private const val PANEL_MIN_HEIGHT_FRACTION = 0.75f

/** How long the panel takes to unfold out of the ball / fold back into it. */
private const val PANEL_OPEN_MS = 260
private const val PANEL_CLOSE_MS = 200

/**
 * The panel scales up from this factor (towards 1) as it appears, with its transform origin pinned
 * to the ball, so it reads as growing out of the ball. Closing plays the same thing backwards.
 */
private const val PANEL_SCALE_FROM = 0.86f

/**
 * Reuse the conversation the user was last in; fall back to a fresh one on first use. The main
 * chat page writes `lastConversationId` (ChatVM) so this stays in sync with normal use.
 */
@OptIn(ExperimentalUuidApi::class)
internal fun initialConversationId(context: Context): Uuid {
    val saved = context.readStringPreference(LAST_CONVERSATION_KEY)
    return saved?.let { runCatching { Uuid.parse(it) }.getOrNull() } ?: Uuid.random()
}

/**
 * The panel itself: latest messages of the active conversation, a quick-action for screen
 * automation, and a text/voice composer.
 *
 * Sending posts straight through [ChatService.sendMessage] — the same path as the in-app chat,
 * so approvals, cost guards and token accounting apply unchanged. The screen-action button sends
 * and dismisses the panel (fold-back first, then finish) so the agent can see and drive the app
 * underneath; a plain send keeps the panel open so the reply streams in view.
 *
 * The panel is not pinned to the bottom: it is placed so the ball that opened it lands at
 * [BALL_ANCHOR_FRACTION] of the panel's height, mirrored horizontally when the ball is on the
 * left so the controls sit under the user's thumb. When the ball is too low for the full panel to
 * fit, the message area gives up space (at most 25%) before the panel rests on the bottom edge.
 *
 * The panel unfolds out of the ball and folds back into it: it scales up around a transform origin
 * pinned to the ball's own spot on its edge (so the animation reads as the ball becoming the
 * panel), and every dismiss — tap outside, close button, back, opening the full chat, the
 * screen-action shortcut — plays that fold first and only then calls [onClose] to finish.
 */
@OptIn(ExperimentalUuidApi::class)
@Composable
fun QuickChatPanel(
    holdToTalk: Boolean,
    mirror: Boolean,
    ballCenterY: Int,
    initialId: Uuid,
    onUnfoldStart: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    quickAsk: Boolean = false,
    systemAssist: Boolean = false,
    externalQuote: String? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // 0 = folded away into the ball, 1 = fully unfolded. The panel grows out of the ball on the
    // way in and folds back into it before the activity finishes, so the ball can pop back out of
    // the same spot (FloatingBallService plays that half of the morph).
    val unfold = remember { Animatable(0f) }
    var closing by remember { mutableStateOf(false) }
    var expanded by remember { mutableStateOf(false) }
    val handleOffset = remember { Animatable(0f) }
    val handleDrag = remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    var draggingHandle by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        // Only now is the panel really about to appear, so this is the moment the ball should be
        // told to fold itself away — timing the hand-over from the activity's onCreate instead
        // would have the ball vanish into an empty screen on a slow start.
        onUnfoldStart()
        unfold.animateTo(1f, tween(PANEL_OPEN_MS, easing = FastOutSlowInEasing))
    }

    /** Plays the fold-back, then finishes. Every dismiss path goes through here exactly once. */
    fun requestClose(after: () -> Unit = {}) {
        if (closing) return
        closing = true
        scope.launch {
            unfold.animateTo(0f, tween(PANEL_CLOSE_MS, easing = FastOutLinearInEasing))
            // Hand over only once we have folded away, so the switch is not stealing the show.
            after()
            onClose()
        }
    }
    val back = rememberZeroPredictiveDismiss { requestClose() }

    val chatService = koinInject<ChatService>()
    val settingsStore = koinInject<SettingsStore>()

    var conversationId by remember(initialId) { mutableStateOf(initialId) }
    val conversation by chatService
        .getConversationFlow(conversationId)
        .collectAsStateWithLifecycle()
    val processingStatus by chatService
        .getProcessingStatusFlow(conversationId)
        .collectAsStateWithLifecycle()
    val isGenerating = processingStatus != null

    LaunchedEffect(conversationId) {
        chatService.initializeConversation(conversationId)
    }

    val settings by settingsStore.settingsFlow.collectAsStateWithLifecycle()
    var input by remember { mutableStateOf("") }
    var quote by remember(externalQuote) { mutableStateOf(externalQuote) }
    val palette = ZeroTheme.colors
    val quickAskModelPicker: @Composable () -> Unit = {
        val chat: ChatVM = koinViewModel(key = "quick-ask-$conversationId") { parametersOf(conversationId.toString()) }
        val model by chat.currentChatModel.collectAsStateWithLifecycle()
        ZeroChatModelSelector(model, settings.providers) { chat.setChatModel(it, updateDefault = false) }
    }
    val voice = rememberPanelDictation { input = it }
    fun startVoice() = voice()
    LaunchedEffect(holdToTalk) { if (holdToTalk) startVoice() }

    val screenPrompt = stringResource(R.string.quick_chat_look_screen_prompt)
    val fallbackTitle = stringResource(R.string.quick_chat_title)

    var pendingVoice by remember(conversationId) { mutableStateOf(false) }
    var beforeAnswer by remember(conversationId) { mutableStateOf("") }
    fun submit(text: String, closeAfterSend: Boolean) {
        val trimmed = text.trim()
        if (trimmed.isEmpty() || (quickAsk && isGenerating)) return
        val question = quote?.let { selected ->
            val excerpt = quotedChatText(selected)
            "$excerpt\n\n$trimmed"
        } ?: trimmed
        if (systemAssist) {
            beforeAnswer = conversation.currentMessages.lastOrNull { it.role == MessageRole.ASSISTANT }?.id.toString()
            pendingVoice = true
        }
        chatService.sendMessage(conversationId, listOf(UIMessagePart.Text(question)))
        quote = null
        input = ""
        if (closeAfterSend && !systemAssist) requestClose()
    }

    // The interactive controls, split into individual buttons so mirroring is an explicit,
    // predictable re-order (no RTL layout direction, which would also right-align the text field).
    val newButton: @Composable () -> Unit = {
        IconButton(onClick = {
                input = ""
            quote = null
            conversationId = Uuid.random()
        }) {
            Icon(ZeroIcons.Add, stringResource(R.string.quick_chat_new))
        }
    }
    val openFullButton: @Composable () -> Unit = {
        IconButton(onClick = {
            val intent = Intent(context, RouteActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
                val id = conversationId.toString()
                putExtra("conversationId", id)
                if (quickAsk && (quote != null || input.isNotBlank())) {
                    putExtra(ZeroAskHandoff.EXTRA, ZeroAskHandoff.offer(id, ZeroAskDraft(quote, input)))
                }
            }
            // Fold away first: switching to the main task would otherwise cover the panel and
            // the fold would never be seen.
            requestClose { context.startActivity(intent) }
        }) {
            Icon(ZeroIcons.Next, stringResource(R.string.quick_chat_open_full))
        }
    }
    val closeButton: @Composable () -> Unit = {
        IconButton(onClick = { requestClose() }) {
            Icon(ZeroIcons.Close, stringResource(R.string.quick_chat_close))
        }
    }
    val micButton: @Composable () -> Unit = {
        IconButton(onClick = {
            startVoice()
        }) {
            Icon(ZeroIcons.Mic, stringResource(R.string.quick_chat_voice))
        }
    }
    val sendButton: @Composable () -> Unit = {
        if (isGenerating) {
            IconButton(onClick = {
                scope.launch { chatService.stopGeneration(conversationId) }
            }) {
                Icon(ZeroIcons.Stop, stringResource(R.string.quick_chat_stop))
            }
        } else {
            IconButton(onClick = { submit(input, false) },
                enabled = input.isNotBlank(),
            ) {
                Icon(ZeroIcons.Up, stringResource(R.string.quick_chat_send))
            }
        }
    }

    val messages = conversation.currentMessages.filter {
        it.role == MessageRole.USER || it.role == MessageRole.ASSISTANT
    }
    val listState = key(conversationId) { rememberLazyListState() }
    val readingHistory by remember(listState) { derivedStateOf { listState.canScrollBackward } }

    // Read the latest assistant reply aloud through the app's configured TTS provider.
    val tts = rememberCustomTtsState()
    val ttsSpeaking by tts.isSpeaking.collectAsStateWithLifecycle()
    val ttsAvailable by tts.isAvailable.collectAsStateWithLifecycle()
    val latestAssistantText = messages.lastOrNull { it.role == MessageRole.ASSISTANT }
        ?.toText()?.trim().orEmpty()
    LaunchedEffect(isGenerating, latestAssistantText, pendingVoice, ttsAvailable) {
        if (pendingVoice && !isGenerating && latestAssistantText.isNotBlank() && ttsAvailable &&
            messages.lastOrNull()?.role == MessageRole.ASSISTANT && messages.last().id.toString() != beforeAnswer) {
            pendingVoice = false
            tts.speak(latestAssistantText.take(480))
        }
    }
    fun toggleReadAloud() {
        // isSpeaking read straight off the StateFlow so a click always sees the live value.
        if (tts.isSpeaking.value) {
            tts.stop()
            return
        }
        if (!ttsAvailable) {
            me.rerere.zeroagent.ui.components.ui.TopNotice.post(context, R.string.quick_chat_no_tts, Toast.LENGTH_SHORT)
            return
        }
        if (latestAssistantText.isBlank()) {
            me.rerere.zeroagent.ui.components.ui.TopNotice.post(context, R.string.quick_chat_nothing_to_read, Toast.LENGTH_SHORT)
            return
        }
        tts.speak(latestAssistantText)
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        val density = LocalDensity.current
        val hasRoomForActions = maxHeight >= 360.dp
        val fullHeight = maxHeight * PANEL_HEIGHT_FRACTION
        val minHeight = fullHeight * PANEL_MIN_HEIGHT_FRACTION
        // Place the panel so the ball lands at BALL_ANCHOR_FRACTION of its height:
        // top = ballY - anchor * height, and we need top + height <= maxHeight.
        val ballY = with(density) { ballCenterY.toDp() }
        val heightForBall = (maxHeight - ballY) / (1f - BALL_ANCHOR_FRACTION)
        val quickHeight by androidx.compose.animation.core.animateDpAsState(
            maxHeight * if (expanded || maxHeight < 440.dp) .97f else .65f,
            ZeroMotion.fluid(), label = "Quick ask height",
        )
        val panelHeight = if (systemAssist) minOf(maxHeight, 338.dp) else if (quickAsk) quickHeight.coerceAtMost(maxHeight) else heightForBall.coerceIn(minHeight, fullHeight)
        val panelTop = if (systemAssist) 0.dp else if (quickAsk) maxHeight - panelHeight else (ballY - panelHeight * BALL_ANCHOR_FRACTION)
            .coerceAtMost(maxHeight - panelHeight)
            .coerceAtLeast(0.dp)

        // Reserve the status-bar height only when the panel's own top edge actually reaches up
        // under it. Anchored to a lower ball the panel sits well clear of the status bar, and
        // blindly applying the inset there left a dead band across the top of the panel.
        val statusBarHeight = with(density) { WindowInsets.statusBars.getTop(density).toDp() }
        val topInset = (statusBarHeight - panelTop).coerceAtLeast(0.dp)

        // Where the ball sits inside the panel, as a fraction of its height: the point the panel
        // unfolds out of. Normally BALL_ANCHOR_FRACTION; a ball low enough to push the panel onto
        // the bottom edge drags the origin down with it.
        val ballAnchorY = if (panelHeight > 0.dp) ((ballY - panelTop) / panelHeight).coerceIn(0f, 1f) else 1f
        val unfoldOrigin = if (quickAsk) TransformOrigin(.5f, 1f) else TransformOrigin(if (mirror) 0f else 1f, ballAnchorY)

        // Tap anywhere off the panel to dismiss it; the app behind shows through the gap.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(if (quickAsk) ZeroTheme.scrim.copy(alpha = .14f) else androidx.compose.ui.graphics.Color.Transparent)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) { requestClose() }
        )

        QuickPanelFrame(
            modifier = Modifier
                .align(Alignment.TopStart)
                .offset { IntOffset(0, with(density) { panelTop.roundToPx() }) }
                .fillMaxWidth()
                .height(panelHeight)
                // Unfold out of the ball: scale up from the ball's own spot while fading in.
                // Closing runs the same thing backwards (unfold animates back to 0).
                .graphicsLayer {
                    val scale = PANEL_SCALE_FROM + (1f - PANEL_SCALE_FROM) * unfold.value
                    if (quickAsk) {
                        val drag = if (draggingHandle) handleDrag.floatValue else handleOffset.value
                        translationY = 64.dp.toPx() * (1f - unfold.value + .65f * back.value) + drag
                    }
                    scaleX = if (quickAsk) 1f else scale
                    scaleY = if (quickAsk) 1f else scale
                    transformOrigin = unfoldOrigin
                    alpha = (unfold.value * (1f - .2f * back.value)).coerceIn(0f, 1f)
                }
                // Swallow taps on the panel's own surface (padding, empty history) so they do
                // not fall through to the dismiss layer behind it.
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                ),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        start = 16.dp,
                        end = 16.dp,
                        top = topInset + 12.dp,
                        bottom = 12.dp,
                    ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (quickAsk && hasRoomForActions) {
                    Box(Modifier.fillMaxWidth().height(26.dp).pointerInput(Unit) {
                        var movement = 0f
                        fun settleHandle() {
                            val start = handleDrag.floatValue
                            scope.launch {
                                handleOffset.snapTo(start)
                                draggingHandle = false
                                handleOffset.animateTo(0f, ZeroMotion.fluid())
                            }
                        }
                        detectVerticalDragGestures(
                            onDragStart = {
                                movement = 0f
                                handleDrag.floatValue = handleOffset.value
                                draggingHandle = true
                            },
                            onVerticalDrag = { change, amount ->
                                change.consume()
                                movement += amount
                                handleDrag.floatValue = (movement * .48f).coerceIn(-28.dp.toPx(), 96.dp.toPx())
                            },
                            onDragCancel = ::settleHandle,
                            onDragEnd = {
                                val threshold = 32.dp.toPx()
                                if (movement < -threshold) expanded = true
                                else if (movement > threshold) {
                                    if (expanded) expanded = false else requestClose()
                                }
                                settleHandle()
                            },
                        )
                    }, contentAlignment = Alignment.Center) {
                        Box(Modifier.size(30.dp, 2.dp).background(palette.borderStrong, RoundedCornerShape(1.dp)))
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (mirror) {
                        closeButton()
                        openFullButton()
                        newButton()
                    }
                    if (quickAsk) Box(Modifier.weight(1f)) { quickAskModelPicker() }
                    val assistant = settings.getAssistantById(conversation.assistantId)
                    if (assistant != null) {
                        AssistantAvatar(
                            assistant = assistant,
                            modifier = Modifier.size(32.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    if (!quickAsk) Column(modifier = Modifier.weight(1f)) {
                        Text(
                            // The assistant leads the header — never an uploaded avatar on its own
                            // (AssistantAvatar falls back to its model's brand icon) — with the
                            // conversation title dropping to a quieter second line, so a glance
                            // tells you who you are talking to.
                            text = assistant?.name?.ifBlank { null } ?: fallbackTitle,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val subtitle = conversation.title.ifBlank { null }
                        if (subtitle != null) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (!mirror) {
                        newButton()
                        openFullButton()
                        closeButton()
                    }
                }

                Box(Modifier.weight(1f).fillMaxWidth()) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        reverseLayout = messages.isNotEmpty(),
                        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.Top),
                    ) {
                        if (messages.isEmpty()) {
                            item {
                                Text(
                                    text = stringResource(R.string.quick_chat_empty),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        } else {
                            // Preserve the visible position while older replies are being read.
                            item(key = "quick-chat-latest") { Spacer(Modifier.height(1.dp)) }
                            items(messages.asReversed(), key = { it.id.toString() }) { message ->
                                MessageSegments(message, copyAnswer = quickAsk && (!isGenerating || message.id != messages.last().id))
                            }
                        }
                    }
                    if (readingHistory) {
                        IconButton(
                            onClick = { scope.launch { listState.animateScrollToItem(0) } },
                            modifier = Modifier.align(Alignment.BottomEnd),
                        ) {
                            Icon(ZeroIcons.Down, stringResource(R.string.chat_page_scroll_to_bottom))
                        }
                    }
                }

                if (isGenerating) {
                    StatusRow(text = processingStatus.orEmpty())
                }

                if (quickAsk) {
                    quote?.let { selection ->
                        ZeroQuotePreviewCard(selection, stringResource(R.string.quick_chat_close), { quote = null })
                        if (hasRoomForActions) Row(
                            Modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf(R.string.zero_v6_explain, R.string.zero_v6_translate, R.string.zero_v6_summarize).forEach { action ->
                                val label = stringResource(action)
                                ZeroCapsuleButton(onClick = { submit(label, false) }, enabled = !isGenerating) { Text(label) }
                            }
                        }
                    }
                } else Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (mirror) {
                        QuickActionButton(
                            text = stringResource(
                                if (ttsSpeaking) R.string.quick_chat_tts_stop
                                else R.string.quick_chat_tts_read
                            ),
                            icon = if (ttsSpeaking) ZeroIcons.Stop else ZeroIcons.Volume,
                            onClick = { toggleReadAloud() },
                            modifier = Modifier.weight(1f),
                        )
                        QuickActionButton(
                            text = stringResource(R.string.quick_chat_look_screen),
                            icon = ZeroIcons.Eye,
                            onClick = { submit(screenPrompt, closeAfterSend = true) },
                            modifier = Modifier.weight(1f),
                        )
                    } else {
                        QuickActionButton(
                            text = stringResource(R.string.quick_chat_look_screen),
                            icon = ZeroIcons.Eye,
                            onClick = { submit(screenPrompt, closeAfterSend = true) },
                            modifier = Modifier.weight(1f),
                        )
                        QuickActionButton(
                            text = stringResource(
                                if (ttsSpeaking) R.string.quick_chat_tts_stop
                                else R.string.quick_chat_tts_read
                            ),
                            icon = if (ttsSpeaking) ZeroIcons.Stop else ZeroIcons.Volume,
                            onClick = { toggleReadAloud() },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                Row(verticalAlignment = Alignment.Bottom) {
                    if (mirror) {
                        sendButton()
                        micButton()
                    }
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it },
                        modifier = Modifier.weight(1f),
                        placeholder = { Text(stringResource(R.string.quick_chat_input_hint)) },
                        maxLines = 4,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { submit(input, false) }),
                    )
                    if (!mirror) {
                        micButton()
                        sendButton()
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickPanelFrame(modifier: Modifier, content: @Composable () -> Unit) {
    Surface(modifier = modifier, shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface) {
        // The optical source stays inside this panel. No other app's pixels are captured.
        me.rerere.zeroagent.ui.designsystem.glass.ZeroGlassHost(
            modifier = Modifier.fillMaxSize(),
            sampledContent = {
                Box(Modifier.matchParentSize().background(MaterialTheme.colorScheme.surface))
                content()
            },
            overlayContent = {},
        )
    }
}


@Composable
private fun StatusRow(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 8.dp),
        )
    }
}

/**
 * One message, rendered the way the in-app chat renders it: the parts are split into ordered
 * blocks (see [groupMessageParts]), so each model call's text becomes its own segment instead of
 * one merged wall of text, and thinking/tool runs collapse into a single quiet chip.
 */
@Composable
private fun MessageSegments(message: UIMessage, copyAnswer: Boolean) {
    val isUser = message.role == MessageRole.USER
    // Key on the parts list itself: a key of `size + last-part hash` misses in-place edits to any
    // part that is not the tail (see ChatMessage), which renders a stale snapshot that only
    // catches up when the tail happens to change.
    val blocks = remember(message.parts) { message.parts.groupMessageParts() }
    val context = LocalContext.current
    val answer = if (copyAnswer && message.role == MessageRole.ASSISTANT) remember(message.parts) {
        message.parts.filterIsInstance<UIMessagePart.Text>().joinToString("\n\n") { it.text }.trim()
    } else ""
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start,
    ) {
        blocks.forEach { block ->
            when (block) {
                is MessagePartBlock.ThinkingBlock -> {
                    val label = thinkingLabel(block)
                    if (label != null) SegmentChip(label)
                }

                is MessagePartBlock.ContentBlock -> when (val part = block.part) {
                    is UIMessagePart.Text -> {
                        val text = part.text.trim()
                        if (text.isNotEmpty()) SegmentBubble(text, isUser)
                    }

                    else -> SegmentChip(stringResource(R.string.quick_chat_segment_attachment))
                }
            }
        }
        if (answer.isNotEmpty()) IconButton(onClick = { context.writeClipboardText(answer) }) {
            Icon(ZeroIcons.Copy, stringResource(R.string.copy_all))
        }
    }
}

@Composable
private fun thinkingLabel(block: MessagePartBlock.ThinkingBlock): String? {
    val tools = block.steps.count {
        it is ThinkingStep.ToolStep || it is ThinkingStep.ServerToolStep
    }
    return when {
        tools > 0 -> stringResource(R.string.quick_chat_segment_tools, tools)
        block.steps.any { it is ThinkingStep.ReasoningStep } ->
            stringResource(R.string.quick_chat_segment_thinking)

        else -> null
    }
}

@Composable
private fun SegmentBubble(text: String, isUser: Boolean) {
    Surface(
        modifier = Modifier.fillMaxWidth(0.92f),
        shape = RoundedCornerShape(16.dp),
        color = if (isUser) ZeroTheme.colors.textPrimary else ZeroTheme.colors.surface,
        contentColor = if (isUser) ZeroTheme.colors.background else ZeroTheme.colors.textPrimary,
        border = BorderStroke(1.dp, ZeroTheme.colors.borderSubtle),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
        )
    }
}

/** A quiet, non-bubble line standing in for thinking/tool steps or a non-text attachment. */
@Composable
private fun SegmentChip(label: String) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun QuickActionButton(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FilledTonalButton(shapes = ButtonDefaults.shapes(), onClick = onClick, modifier = modifier) {
        Icon(icon, null)
        Text(
            text = text,
            modifier = Modifier.padding(start = 8.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
