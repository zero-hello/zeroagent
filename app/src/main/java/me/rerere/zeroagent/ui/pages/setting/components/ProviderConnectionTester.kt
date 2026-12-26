package me.rerere.zeroagent.ui.pages.setting.components
import ui.feice.mochi.basic.MochiProgressBar
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiButtonDefaults



import me.rerere.zeroagent.utils.localizedErrorMessage
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import me.rerere.zeroagent.ui.mochi.ActionDialog as AlertDialog
import androidx.compose.material3.Icon
import ui.feice.mochi.basic.MochiIconButton as IconButton
import androidx.compose.material3.MaterialTheme
import me.rerere.zeroagent.ui.mochi.ContentSheet as ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import me.rerere.ai.core.Tool
import me.rerere.ai.provider.Model
import me.rerere.ai.provider.ModelType
import me.rerere.ai.provider.ProviderManager
import me.rerere.ai.provider.ProviderSetting
import me.rerere.ai.provider.TextGenerationParams
import me.rerere.ai.ui.StreamChunk
import me.rerere.ai.ui.UIMessage
import me.rerere.ai.ui.UIMessagePart
import me.rerere.zeroagent.ui.mochi.ZeroIcons
import me.rerere.zeroagent.R
import me.rerere.zeroagent.ui.components.ai.ModelSelector
import me.rerere.zeroagent.ui.theme.extendColors
import me.rerere.zeroagent.utils.UiState
import org.koin.compose.koinInject

@Composable
fun ProviderConnectionTester(
    internalProvider: ProviderSetting,
) {
    var showTestDialog by remember { mutableStateOf(false) }
    val providerManager = koinInject<ProviderManager>()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val localizedResources = androidx.compose.ui.platform.LocalResources.current

    IconButton(onClick = { showTestDialog = true }) {
        Icon(ZeroIcons.Link, null)
    }

    if (showTestDialog) {
        var model by remember(internalProvider) {
            mutableStateOf(internalProvider.models.firstOrNull { it.type == ModelType.CHAT })
        }
        var nonStreamingState: UiState<String> by remember { mutableStateOf(UiState.Idle) }
        var streamingState: UiState<String> by remember { mutableStateOf(UiState.Idle) }
        var toolsState: UiState<String> by remember { mutableStateOf(UiState.Idle) }
        var streamingText by remember { mutableStateOf("") }

        fun resetStates() {
            nonStreamingState = UiState.Idle
            streamingState = UiState.Idle
            toolsState = UiState.Idle
            streamingText = ""
        }

        AlertDialog(
            onDismissRequest = { showTestDialog = false },
            title = {
                Text(stringResource(R.string.setting_provider_page_test_connection))
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    ModelSelector(
                        modelId = model?.id,
                        providers = listOf(internalProvider),
                        type = ModelType.CHAT,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        model = it
                    }

                    TestResultItem(
                        label = stringResource(R.string.setting_provider_page_test_non_streaming),
                        state = nonStreamingState,
                        resultText = (nonStreamingState as? UiState.Success)?.data ?: ""
                    )

                    TestResultItem(
                        label = stringResource(R.string.setting_provider_page_test_streaming),
                        state = streamingState,
                        resultText = streamingText
                    )

                    TestResultItem(
                        label = stringResource(R.string.setting_provider_page_test_tool_call),
                        state = toolsState,
                        resultText = (toolsState as? UiState.Success)?.data ?: ""
                    )
                }
            },
            dismissButton = {
                MochiButton(
                    onClick = { showTestDialog = false },
                    style = MochiButtonStyle.Tonal,
                    minHeight = MochiButtonDefaults.IconSizeSmall,
                    contentPadding = MochiButtonDefaults.BarContentPadding,
                ) {
                    Text(stringResource(R.string.cancel))
                }
            },
            confirmButton = {
                MochiButton(
                    onClick = {
                        if (model == null) return@MochiButton
                        val provider = providerManager.getProviderByType(internalProvider)
                        resetStates()
                        scope.launch {
                            launch {
                                runCatching {
                                    nonStreamingState = UiState.Loading
                                    val text = probeProviderConnection(providerManager, internalProvider, checkNotNull(model))
                                    nonStreamingState = UiState.Success(text)
                                }.onFailure { nonStreamingState = UiState.Error(it) }
                            }
                            launch {
                                runCatching {
                                    streamingState = UiState.Loading
                                    val flow = provider.streamText(
                                        providerSetting = internalProvider,
                                        messages = listOf(
                                            UIMessage.system("You are a helpful assistant"),
                                            UIMessage.user("hello"),
                                        ),
                                        params = TextGenerationParams(
                                            model = model!!,
                                            customHeaders = model!!.customHeaders,
                                            customBody = model!!.customBodies
                                        )
                                    )
                                    flow.collect { chunk ->
                                        if (chunk is StreamChunk.TextDelta) {
                                            streamingText += chunk.text
                                        }
                                    }
                                    streamingState = UiState.Success("")
                                }.onFailure { streamingState = UiState.Error(it) }
                            }
                            launch {
                                if (me.rerere.ai.provider.ModelAbility.TOOL !in model!!.abilities) {
                                    toolsState = UiState.Success(localizedResources.getString(R.string.provider_tools_not_supported))
                                    return@launch
                                }
                                runCatching {
                                    toolsState = UiState.Loading
                                    val testTool = Tool(
                                        name = "get_current_time",
                                        description = "Get the current date and time.",
                                        execute = { emptyList() }
                                    )
                                    val result = provider.generateText(
                                        providerSetting = internalProvider,
                                        messages = listOf(
                                            UIMessage.system("You are a helpful assistant"),
                                            UIMessage.user("Use the get_current_time tool."),
                                        ),
                                        params = TextGenerationParams(
                                            model = model!!,
                                            tools = listOf(testTool),
                                            customHeaders = model!!.customHeaders,
                                            customBody = model!!.customBodies
                                        )
                                    )
                                    val message = result.message
                                    val toolCall = message.parts
                                        .filterIsInstance<UIMessagePart.Tool>()
                                        .firstOrNull()
                                    val resultText = if (toolCall != null) {
                                        localizedResources.getString(
                                            R.string.setting_provider_page_test_tool_called,
                                            toolCall.toolName,
                                            toolCall.input
                                        )
                                    } else {
                                        val text = message.parts
                                            .filterIsInstance<UIMessagePart.Text>()
                                            .joinToString("") { it.text }
                                        localizedResources.getString(
                                            R.string.setting_provider_page_test_tool_not_called,
                                            text
                                        )
                                    }
                                    toolsState = UiState.Success(resultText)
                                }.onFailure { toolsState = UiState.Error(it) }
                            }
                        }
                    },
                    style = MochiButtonStyle.Tonal,
                    minHeight = MochiButtonDefaults.IconSizeSmall,
                    contentPadding = MochiButtonDefaults.BarContentPadding,
                ) {
                    Text(stringResource(R.string.setting_provider_page_test))
                }
            }
        )
    }
}

internal suspend fun probeProviderConnection(
    manager: ProviderManager,
    provider: ProviderSetting,
    model: Model,
): String {
    val result = manager.getProviderByType(provider).generateText(
        providerSetting = provider,
        messages = listOf(UIMessage.system("You are a helpful assistant"), UIMessage.user("hello")),
        params = TextGenerationParams(model = model, customHeaders = model.customHeaders, customBody = model.customBodies),
    )
    return result.message.parts.filterIsInstance<UIMessagePart.Text>().joinToString("") { it.text }
}

@Composable
private fun TestResultItem(
    label: String,
    state: UiState<String>,
    resultText: String
) {
    var showErrorSheet by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.width(120.dp),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        when (state) {
            is UiState.Idle -> Text(
                text = "—",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            is UiState.Loading -> MochiProgressBar(modifier = Modifier.weight(1f))
            is UiState.Success -> Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "✓",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.extendColors.green6
                )
                if (resultText.isNotBlank()) {
                    Text(
                        text = resultText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            is UiState.Error -> Text(
                text = androidx.compose.ui.platform.LocalContext.current.localizedErrorMessage(state.error),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.extendColors.red6,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .clickable { showErrorSheet = true }
            )
        }
    }

    if (showErrorSheet && state is UiState.Error) {
        val sheetState = ui.feice.mochi.basic.rememberMochiSheetState(detents = listOf(ui.feice.mochi.basic.MochiSheetDetent.Large))
        val stackTrace = remember(state.error) {
            state.error.stackTraceToString()
        }
        ModalBottomSheet(
            onDismissRequest = { showErrorSheet = false },
            sheetState = sheetState,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.8f)
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = androidx.compose.ui.platform.LocalContext.current.localizedErrorMessage(state.error),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.extendColors.red6
                )
                Text(
                    text = stackTrace,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
