package me.rerere.zeroagent.ui.components.message

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.material3.ButtonDefaults

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import me.rerere.zeroagent.ui.designsystem.ZeroIconButton as IconButton
import androidx.compose.material3.MaterialTheme
import me.rerere.zeroagent.ui.components.ui.ZeroAgentModalBottomSheet as ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastForEach
import io.github.neoruaa.glasmio.core.GlassColors
import io.github.neoruaa.glasmio.core.LocalGlassColors
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberLayerBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.layerBackdrop
import androidx.compose.foundation.layout.Box
import io.github.neoruaa.glasmio.ui.GlasmioEditableText
import io.github.neoruaa.glasmio.ui.GlasmioTextSelectionHost
import io.github.neoruaa.glasmio.ui.GlasmioTextSelectionLabels
import me.rerere.ai.ui.UIMessage
import me.rerere.ai.ui.UIMessagePart
import me.rerere.zeroagent.ui.designsystem.ZeroIcons
import me.rerere.zeroagent.ui.designsystem.LocalSelectedTextAsk
import me.rerere.zeroagent.ui.designsystem.ZeroCapsuleButton
import me.rerere.zeroagent.ui.designsystem.ZeroTextField
import me.rerere.zeroagent.ui.designsystem.ZeroTheme
import me.rerere.zeroagent.ui.designsystem.glass.LocalZeroGlassSettings
import me.rerere.zeroagent.R
import me.rerere.zeroagent.utils.copyMessageToClipboard

@Composable
fun ChatMessageCopySheet(
    message: UIMessage,
    onDismissRequest: () -> Unit
) {
    val context = LocalContext.current
    val ask = LocalSelectedTextAsk.current
    val useGlassSelection = usesGlassMessageSelection(
        sdk = Build.VERSION.SDK_INT,
        enabled = LocalZeroGlassSettings.current.enabled,
        hardwareAccelerated = LocalView.current.isHardwareAccelerated,
    )
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden, enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)),
        sheetGesturesEnabled = false,
        dragHandle = null,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = {
                        onDismissRequest()
                    }
                ) {
                    Icon(ZeroIcons.Close, null)
                }

                Text(
                    text = stringResource(R.string.select_and_copy),
                    style = MaterialTheme.typography.headlineSmall,
                )

                TextButton(
                    shapes = ButtonDefaults.shapes(), onClick = {
                        context.copyMessageToClipboard(message)
                        onDismissRequest()
                    }
                ) {
                    Icon(
                        imageVector = ZeroIcons.Copy,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.copy_all))
                }
            }

            // Content
            val textParts =
                message.parts.filterIsInstance<UIMessagePart.Text>().filter { it.text.isNotBlank() }

            if (textParts.isEmpty()) {
                // No text content available
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = stringResource(R.string.no_text_content_to_copy),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                        textAlign = TextAlign.Center
                    )
                }
            } else if (ask != null || useGlassSelection) {
                val body = remember(textParts) { textParts.joinToString("\n\n") { it.text } }
                var selection by remember(body) { mutableStateOf(TextFieldValue(body)) }
                val updateSelection: (TextFieldValue) -> Unit = { selection = selection.copy(selection = it.selection) }
                if (useGlassSelection) {
                    GlassMessageSelectionField(selection, updateSelection, Modifier.fillMaxWidth().weight(1f))
                } else {
                    ZeroTextField(
                        value = selection,
                        onValueChange = updateSelection,
                        readOnly = true,
                        modifier = Modifier.fillMaxWidth().weight(1f),
                    )
                }
                if (ask != null) {
                    val range = selection.selection
                    ZeroCapsuleButton(onClick = {
                        val excerpt = body.substring(range.min, range.max).trim()
                        if (excerpt.isNotEmpty()) {
                            onDismissRequest()
                            ask(excerpt)
                        }
                    }, enabled = !range.collapsed) { Text(stringResource(R.string.zero_v6_quick_ask)) }
                }
            } else {
                SelectionContainer {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                    ) {
                        textParts.fastForEach { textPart ->
                            Text(
                                text = textPart.text,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }
            }
        }
    }
}

internal fun usesGlassMessageSelection(sdk: Int, enabled: Boolean, hardwareAccelerated: Boolean): Boolean =
    sdk >= Build.VERSION_CODES.TIRAMISU && enabled && hardwareAccelerated

@Composable
private fun GlassMessageSelectionField(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    modifier: Modifier = Modifier,
) {
    val theme = ZeroTheme.colors
    val accent = MaterialTheme.colorScheme.primary
    val glassColors = GlassColors(
        isDark = theme.surface.luminance() < .5f,
        accent = accent,
        content = theme.textPrimary,
        secondaryContent = theme.textSecondary,
        container = theme.surfaceElevated,
        prominentContainer = accent,
        subtleStroke = theme.borderSubtle,
        groupedBackground = theme.surface,
        elevatedBackground = theme.surfaceElevated,
        separator = theme.borderSubtle,
        tertiaryContent = theme.textMuted,
        destructive = theme.negativeStatusInk,
    )
    CompositionLocalProvider(LocalGlassColors provides glassColors) {
        val selectionSource = rememberLayerBackdrop()
        Box(modifier) {
            Box(Modifier.matchParentSize().layerBackdrop(selectionSource, reuseContent = true).background(theme.surface))
            GlasmioTextSelectionHost(
                modifier = Modifier.fillMaxSize(),
                labels = GlasmioTextSelectionLabels(
                    copy = stringResource(android.R.string.copy),
                    selectAll = stringResource(android.R.string.selectAll),
                    more = stringResource(R.string.more_options),
                ),
                backdrop = selectionSource,
            ) {
                GlasmioEditableText(
                    value = value,
                    onValueChange = onValueChange,
                    modifier = Modifier.fillMaxSize().background(theme.surface).padding(horizontal = 8.dp),
                    readOnly = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = theme.textPrimary),
                    singleLine = false,
                )
            }
        }
    }
}
