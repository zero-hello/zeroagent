package me.rerere.zeroagent.ui.components.message
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiButtonDefaults

import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics


import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import me.rerere.zeroagent.data.ai.tools.local.isShoppingPlatformChoice
import me.rerere.zeroagent.ui.mochi.ProgressIndicator as CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import me.rerere.zeroagent.ui.mochi.ContentSheet as ModalBottomSheet
import me.rerere.zeroagent.ui.mochi.PreferenceField as OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import me.rerere.zeroagent.ui.components.ui.ToastType
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import me.rerere.ai.ui.ToolApprovalState
import me.rerere.ai.ui.UIMessagePart
import me.rerere.common.http.jsonObjectOrNull
import me.rerere.zeroagent.ui.mochi.ZeroIcons
import me.rerere.zeroagent.R
import me.rerere.zeroagent.ui.components.message.tools.ToolUIContext
import me.rerere.zeroagent.ui.components.message.tools.ToolUIRegistry
import me.rerere.zeroagent.ui.components.message.tools.ToolResultImage
import me.rerere.zeroagent.ui.components.ui.ChainOfThoughtScope
import me.rerere.zeroagent.ui.components.ui.DotLoading
import me.rerere.zeroagent.ui.context.LocalToaster
import me.rerere.zeroagent.ui.modifier.shimmer
import me.rerere.zeroagent.utils.JsonInstant
import me.rerere.zeroagent.utils.jsonPrimitiveOrNull

// Per-tool icon/title/summary/preview rendering now lives in ToolUIRegistry
// (see message/tools/BuiltinToolUIs.kt). This file only keeps the cross-cutting
// approval-card UI and the interactive ask_user flow, plus the small JSON helper
// they rely on.
private fun JsonElement?.getStringContent(key: String): String? =
    this?.jsonObjectOrNull?.get(key)?.jsonPrimitiveOrNull?.contentOrNull

private const val ASK_USER_TOOL_NAME = "ask_user"

@Composable
fun ChainOfThoughtScope.ChatMessageServerToolStep(tool: UIMessagePart.ServerTool) {
    val loading = !tool.isFinished
    ChainOfThoughtStep(
        icon = {
            if (loading) {
                DotLoading(size = 10.dp)
            } else {
                Icon(
                    imageVector = ZeroIcons.Tools,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = LocalContentColor.current.copy(alpha = 0.7f),
                )
            }
        },
        label = {
            Text(
                text = stringResource(R.string.chat_message_tool_call_generic, tool.toolName),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.shimmer(isLoading = loading),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        },
    )
}

/**
 * Parses a tool's output text as JSON for [ToolUIContext.content]. Returns null both
 * when the tool hasn't executed yet and when the output isn't valid JSON (e.g. a
 * truncation notice - see `maybeTruncateToolOutput`), rather than collapsing a parse
 * failure into an empty [JsonObject]: that used to make bespoke card renderers (e.g.
 * search) read "no results" from a result that was never parsed, showing an empty
 * card instead of falling back to the raw-text preview (#93).
 */
internal fun parseToolOutputContent(tool: UIMessagePart.Tool): JsonElement? {
    if (!tool.isExecuted) return null
    return runCatching {
        JsonInstant.parseToJsonElement(
            tool.output.filterIsInstance<UIMessagePart.Text>().joinToString("\n") { it.text }
        )
    }.getOrNull()
}

@Composable
fun ChainOfThoughtScope.ChatMessageToolStep(
    tool: UIMessagePart.Tool,
    loading: Boolean = false,
    // Whether a generation is running anywhere in this conversation, independent of
    // `loading` (which is already narrowed to false for an executed tool and can't
    // answer that question - see the rerun-button gate below).
    generationActive: Boolean = loading,
    onToolAnswer: ((toolCallId: String, answer: String) -> Unit)? = null,
    onRerunTool: (suspend (toolCallId: String) -> me.rerere.zeroagent.service.ChatService.RerunToolResult)? = null,
) {
    // ask_user 是交互式问答流程, 不走注册式渲染框架
    if (tool.toolName == ASK_USER_TOOL_NAME) {
        AskUserToolStep(tool = tool, loading = loading, onToolAnswer = onToolAnswer)
        return
    }
    if (tool.isPending) return // The assistant asks for consent in ordinary chat text.

    val renderer = remember(tool.toolName) { ToolUIRegistry.resolve(tool.toolName) }
    val context = remember(tool, loading) {
        ToolUIContext(
            tool = tool,
            arguments = tool.inputAsJson(),
            content = parseToolOutputContent(tool),
            loading = loading,
        )
    }

    var showResult by remember { mutableStateOf(false) }
    var expanded by remember(tool.toolCallId) { mutableStateOf(false) }
    val feedback = me.rerere.zeroagent.ui.mochi.rememberZeroFeedback()
    var heardStart by remember(tool.toolCallId) { mutableStateOf(false) }
    val executing = loading && tool.executionStartedAt != null && !tool.isExecuted
    LaunchedEffect(executing, tool.isExecuted) {
        if (executing && !heardStart) {
            feedback(me.rerere.zeroagent.ui.mochi.ZeroFeedbackEvent.ToolStart)
            heardStart = true
        } else if (heardStart && tool.isExecuted) {
            feedback(me.rerere.zeroagent.ui.mochi.ZeroFeedbackEvent.ToolComplete)
            heardStart = false
        }
    }
    val isPending = tool.isPending
    val isDenied = tool.approvalState is ToolApprovalState.Denied
    val review = tool.metadata?.get(me.rerere.zeroagent.data.ai.tools.TOOL_REVIEW_METADATA) as? JsonObject
    val images = tool.output.filterIsInstance<UIMessagePart.Image>()
    // Text parts nested in tool.output (e.g. run_js's webview payload) that carry
    // zeroagent.webview metadata never reach the top-level Text rendering branch in
    // ChatMessage.kt, since tool output is always folded into this step. Surface them
    // here so skill webview cards (virtual-piano, interactive-map, text-spinner, …) render.
    val webviewParts = tool.output.filterIsInstance<UIMessagePart.Text>()
        .filter { it.hasSkillWebviewMeta() }

    // Summary detection is delegated to the registered renderer; image output, webview
    // cards, and denial reasons are common to all tools.
    val workspaceProposals = if (tool.toolName in setOf("workspace_write_file", "workspace_edit_file")) {
        tool.output.filterIsInstance<UIMessagePart.Text>().mapNotNull {
            it.metadata?.get(me.rerere.zeroagent.data.ai.tools.WORKSPACE_PROPOSAL_METADATA) as? JsonObject
        }
    } else emptyList()
    val hasExtraContent = workspaceProposals.isNotEmpty() || review != null || renderer.hasSummary(context) || isDenied || images.isNotEmpty() || webviewParts.isNotEmpty()

    ControlledChainOfThoughtStep(
        expanded = expanded,
        onExpandedChange = { expanded = it },
        icon = {
            if (loading) {
                DotLoading(
                    size = 10.dp
                )
            } else {
                Icon(
                    imageVector = renderer.icon(context),
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = LocalContentColor.current.copy(alpha = 0.7f)
                )
            }
        },
        label = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = renderer.title(context),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.shimmer(isLoading = loading),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val failure = (context.content as? JsonObject)?.get("error") != null
                val status = when {
                    isDenied -> R.string.tool_status_denied
                    isPending -> R.string.tool_status_waiting
                    loading && tool.executionStartedAt != null -> R.string.tool_status_running
                    tool.output.isNotEmpty() -> if (failure) R.string.tool_status_failed else R.string.tool_status_completed
                    else -> R.string.tool_status_preparing
                }
                val duration = (tool.metadata?.get("zeroagent.execution_ms") as? JsonPrimitive)?.content?.toLongOrNull()
                val state = stringResource(status)
                Text(if (duration != null) stringResource(R.string.tool_status_duration, state, duration / 1000.0) else state,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (failure || isDenied) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        extra = null,
        // Always clickable: upstream now lets the details sheet open before the tool
        // finishes, which also covers the #93 case (a parse failure leaves
        // context.content null even though the tool executed and has raw text worth
        // showing in the preview sheet).
        onClick = { showResult = true },
        content = if (hasExtraContent) {
            {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (!isPending) ToolReviewSummary(tool)
                    renderer.Summary(context)
                    workspaceProposals.forEach { WorkspaceProposalReview(it) }
                    webviewParts.forEach { webviewPart ->
                        SkillWebviewCardOrNull(part = webviewPart)
                    }
                    if (images.isNotEmpty()) {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.wrapContentWidth(),
                        ) {
                            items(images, key = { it.url }) { image ->
                                ToolResultImage(
                                    url = image.url,
                                    modifier = Modifier
                                        .height(64.dp)
                                        .wrapContentWidth(),
                                )
                            }
                        }
                    }
                    if (isDenied) {
                        val reason = (tool.approvalState as ToolApprovalState.Denied).reason
                        Text(
                            text = stringResource(R.string.chat_message_tool_denied) +
                                if (reason.isNotBlank()) ": $reason" else "",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        } else {
            null
        },
    )

    if (showResult) {
        ModalBottomSheet(
            sheetState = ui.feice.mochi.basic.rememberMochiSheetState(detents = listOf(ui.feice.mochi.basic.MochiSheetDetent.Large)),
            onDismissRequest = { showResult = false },
            content = {
                Column {
                    renderer.Preview(
                        context = context,
                        onDismissRequest = { showResult = false },
                    )
                    // Only offer a re-run once the first attempt has produced output, and
                    // never while a generation is in flight for this message - rerunTool
                    // itself refuses that case, but hiding the button keeps a click from
                    // spinning up just to be told no.
                    if (tool.isExecuted && !generationActive && onRerunTool != null &&
                        me.rerere.zeroagent.data.ai.tools.chatPermission(tool.toolName) == null &&
                        !me.rerere.zeroagent.data.ai.tools.requiresExplicitSideEffectConfirmation(tool.toolName) &&
                        tool.approvalState !is ToolApprovalState.Denied && tool.approvalState !is ToolApprovalState.Pending) {
                        val rerunScope = rememberCoroutineScope()
                        val toaster = LocalToaster.current
                        // "context" in this scope is the ToolUIContext passed to renderer.Preview
                        // above, not an android Context - resolve the failure toast's android
                        // Context separately.
                        val localizedResources = androidx.compose.ui.platform.LocalResources.current
                        var rerunInFlight by remember(tool.toolCallId) { mutableStateOf(false) }
                        // The activity toast host lives in the activity window, below the sheet's
                        // own dialog window, so a toast fired while this sheet is open is never
                        // seen. Surface the failure in-sheet too (toast still fires for the
                        // moment right after dismissal).
                        var rerunError by remember(tool.toolCallId) { mutableStateOf<String?>(null) }
                        var showRerunConfirmation by remember(tool.toolCallId) { mutableStateOf(false) }
                        fun rerun() {
                            if (rerunInFlight) return
                            rerunInFlight = true
                            rerunError = null
                            rerunScope.launch {
                                val result = onRerunTool(tool.toolCallId)
                                rerunInFlight = false
                                if (result is me.rerere.zeroagent.service.ChatService.RerunToolResult.Failure) {
                                    val message = localizedResources.getString(
                                        R.string.chat_message_tool_rerun_failed,
                                        result.message,
                                    )
                                    rerunError = message
                                    toaster.show(
                                        message = message,
                                        type = ToastType.Error,
                                    )
                                }
                            }
                        }
                        if (showRerunConfirmation) {
                            me.rerere.zeroagent.ui.mochi.ActionDialog(
                                onDismissRequest = { showRerunConfirmation = false },
                                title = { Text(stringResource(R.string.confirm_tool_rerun_title)) },
                                text = { Text(stringResource(R.string.confirm_tool_rerun_body, tool.toolName)) },
                                confirmButton = {
                                    MochiButton(
                                        onClick = {
                                        showRerunConfirmation = false
                                        rerun()
                                    },
                                        style = MochiButtonStyle.Tonal,
                                        minHeight = MochiButtonDefaults.IconSizeSmall,
                                        contentPadding = MochiButtonDefaults.BarContentPadding,
                                    ) { Text(stringResource(R.string.imggen_page_confirm)) }
                                },
                                dismissButton = {
                                    MochiButton(
                                        onClick = {
                                        showRerunConfirmation = false
                                    },
                                        style = MochiButtonStyle.Tonal,
                                        minHeight = MochiButtonDefaults.IconSizeSmall,
                                        contentPadding = MochiButtonDefaults.BarContentPadding,
                                    ) { Text(stringResource(R.string.imggen_page_cancel)) }
                                },
                            )
                        }
                        // navigationBarsPadding on this wrapper (not just the button) keeps the
                        // whole action row - button and error text - out of the gesture-nav inset
                        // band on edge-to-edge devices; without it the row rendered flush against
                        // the bottom edge and taps landing there never reached the button.
                        Column(modifier = Modifier.navigationBarsPadding()) {
                            rerunError?.let { message ->
                                Text(
                                    text = message,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 4.dp),
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                            ) {
                                MochiButton(
                                    onClick = {
                                        showRerunConfirmation = true
                                    },
                                    enabled = !rerunInFlight,
                                    style = MochiButtonStyle.Tonal,
                                    minHeight = MochiButtonDefaults.IconSizeSmall,
                                    contentPadding = MochiButtonDefaults.BarContentPadding,
                                ) {
                                    if (rerunInFlight) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp,
                                        )
                                    } else {
                                        Icon(
                                            imageVector = ZeroIcons.Refresh,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                    Text(
                                        text = stringResource(R.string.chat_message_tool_rerun),
                                        modifier = Modifier.padding(start = 6.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChainOfThoughtScope.AskUserToolStep(
    tool: UIMessagePart.Tool,
    loading: Boolean,
    onToolAnswer: ((toolCallId: String, answer: String) -> Unit)?,
) {
    val feedback = me.rerere.zeroagent.ui.mochi.rememberZeroFeedback()
    var heardStart by remember(tool.toolCallId) { mutableStateOf(false) }
    val executing = loading && tool.executionStartedAt != null && !tool.isExecuted
    LaunchedEffect(executing, tool.isExecuted) {
        if (executing && !heardStart) {
            feedback(me.rerere.zeroagent.ui.mochi.ZeroFeedbackEvent.ToolStart)
            heardStart = true
        } else if (heardStart && tool.isExecuted) {
            feedback(me.rerere.zeroagent.ui.mochi.ZeroFeedbackEvent.ToolComplete)
            heardStart = false
        }
    }
    val isPending = tool.isPending
    val isAnswered = tool.approvalState is ToolApprovalState.Answered
    val requiresListedOption = tool.isShoppingPlatformChoice()
    val arguments = tool.inputAsJson()

    // Parse questions from arguments
    val questions = remember(arguments) {
        runCatching {
            arguments.jsonObject["questions"]?.jsonArray?.map { q ->
                val obj = q.jsonObject
                AskUserQuestion(
                    id = obj["id"]?.jsonPrimitive?.contentOrNull ?: "",
                    question = obj["question"]?.jsonPrimitive?.contentOrNull ?: "",
                    options = obj["options"]?.jsonArray?.mapNotNull { it.jsonPrimitive.contentOrNull } ?: emptyList(),
                    selectionType = obj["selection_type"]?.jsonPrimitive?.contentOrNull ?: "text"
                )
            } ?: emptyList()
        }.getOrElse { emptyList() }
    }

    // Track answers for text/single questions
    val answers = remember { mutableStateMapOf<String, String>() }
    // Track selected options for multi questions
    val multiAnswers = remember { mutableStateMapOf<String, Set<String>>() }

    val firstQuestion = questions.firstOrNull()?.question ?: "..."

    var expanded by remember { mutableStateOf(true) }

    ControlledChainOfThoughtStep(
        expanded = expanded,
        onExpandedChange = { expanded = it },
        icon = {
            if (loading) {
                DotLoading(size = 10.dp)
            } else {
                Icon(
                    imageVector = ZeroIcons.Chat,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = LocalContentColor.current.copy(alpha = 0.7f)
                )
            }
        },
        label = {
            Text(
                text = if (questions.size <= 1) firstQuestion else stringResource(
                    R.string.chat_message_tool_ask_questions,
                    questions.size
                ),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.shimmer(isLoading = loading),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        },
        content = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                questions.forEach { q ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = q.question,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )

                        if (isPending && onToolAnswer != null) {
                            if (q.options.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    q.options.forEach { option ->
                                        val selectedOptions = multiAnswers[q.id] ?: emptySet()
                                        MochiButton(
                                            onClick = {
                                                if (q.selectionType == "multi") {
                                                    multiAnswers[q.id] = if (option in selectedOptions) {
                                                        selectedOptions - option
                                                    } else {
                                                        selectedOptions + option
                                                    }
                                                } else {
                                                    answers[q.id] = option
                                                }
                                            },
                                            modifier = Modifier.semantics { this.selected = if (q.selectionType == "multi") {
                                                option in selectedOptions
                                            } else {
                                                answers[q.id] == option
                                            } },
                                            style = if (if (q.selectionType == "multi") {
                                                option in selectedOptions
                                            } else {
                                                answers[q.id] == option
                                            }) MochiButtonStyle.Filled else MochiButtonStyle.Tonal,
                                            minHeight = MochiButtonDefaults.IconSizeSmall,
                                            contentPadding = MochiButtonDefaults.BarContentPadding,
                                        ) {
                                                Text(
                                                    text = option,
                                                    style = MaterialTheme.typography.labelSmall,
                                                )
                                            }
                                    }
                                }
                            }

                            if (!requiresListedOption) {
                                OutlinedTextField(
                                    value = answers[q.id] ?: "",
                                    onValueChange = { answers[q.id] = it },
                                    modifier = Modifier.fillMaxWidth(),
                                    textStyle = MaterialTheme.typography.bodySmall,
                                    singleLine = false,
                                    minLines = 1,
                                    maxLines = 3,
                                )
                            }
                        } else if (isAnswered) {
                            // Show the user's answer
                            val answeredState = tool.approvalState as ToolApprovalState.Answered
                            val answerJson = runCatching {
                                JsonInstant.parseToJsonElement(answeredState.answer)
                            }.getOrNull()
                            val answerText = answerJson?.jsonObject?.get("answers")
                                ?.jsonObject?.get(q.id)?.jsonPrimitive?.contentOrNull
                                ?: answeredState.answer
                            Text(
                                text = answerText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }

                // Submit button
                if (isPending && onToolAnswer != null) {
                    MochiButton(
                        style = MochiButtonStyle.Filled,
                        onClick = {
                            val answerPayload = buildJsonObject {
                                put("answers", buildJsonObject {
                                    questions.forEach { q ->
                                        when (q.selectionType) {
                                            "multi" -> put(q.id, JsonPrimitive(
                                                (multiAnswers[q.id].orEmpty().toList() +
                                                    listOfNotNull(answers[q.id]?.takeIf { it.isNotBlank() }))
                                                    .joinToString(", ")
                                            ))
                                            else -> put(q.id, JsonPrimitive(answers[q.id] ?: ""))
                                        }
                                    }
                                })
                            }
                            onToolAnswer(tool.toolCallId, answerPayload.toString())
                        },
                        enabled = questions.all { q ->
                            when (q.selectionType) {
                                "multi" -> !multiAnswers[q.id].isNullOrEmpty() || !answers[q.id].isNullOrBlank()
                                else -> if (requiresListedOption) answers[q.id]?.let(q.options::contains) == true
                                    else !answers[q.id].isNullOrBlank()
                            }
                        },
                        modifier = Modifier.align(Alignment.End),
                    ) {
                        Icon(
                            imageVector = ZeroIcons.Check,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = stringResource(R.string.chat_message_tool_submit),
                            modifier = Modifier.padding(start = 4.dp),
                        )
                    }
                }
            }
        },
    )
}

private data class AskUserQuestion(
    val id: String,
    val question: String,
    val options: List<String>,
    val selectionType: String = "text", // "text" | "single" | "multi"
)

/** Informational evidence only; persisted metadata is never an execution grant. */
@Composable
internal fun ToolReviewSummary(tool: UIMessagePart.Tool) {
    val review = tool.metadata?.get(me.rerere.zeroagent.data.ai.tools.TOOL_REVIEW_METADATA) as? JsonObject ?: return
    val status = review.getStringContent("status")
    val title = when (status) {
        "allow" -> R.string.access_review_allowed
        "ask" -> R.string.access_review_ask
        "unavailable" -> R.string.access_review_unavailable
        "changed" -> R.string.access_review_changed
        "manual" -> R.string.access_manual_required
        else -> return
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(title), style = MaterialTheme.typography.labelMedium,
            color = if (tool.isPending) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary)
        review.getStringContent("reason")?.takeIf { it.isNotBlank() }?.let { reason ->
            Text(reason.take(600), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
