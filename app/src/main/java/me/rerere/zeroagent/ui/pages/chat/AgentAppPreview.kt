package me.rerere.zeroagent.ui.pages.chat

import android.accessibilityservice.GestureDescription
import android.graphics.Bitmap
import android.graphics.Path
import androidx.compose.foundation.Image
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.launch
import me.rerere.zeroagent.ui.designsystem.ZeroIcons
import me.rerere.zeroagent.R
import me.rerere.zeroagent.service.AgentAppDisplay
import me.rerere.zeroagent.service.ZeroAgentAccessibilityService
import me.rerere.zeroagent.ui.components.ai.HoldToDictate
import me.rerere.zeroagent.ui.designsystem.ZeroCapsuleButton
import me.rerere.zeroagent.ui.designsystem.ZeroHairlineCard
import me.rerere.zeroagent.ui.designsystem.ZeroStatusDot
import me.rerere.zeroagent.ui.designsystem.ZeroTheme

@Composable
internal fun AgentAppPreviewCard(
    label: String,
    frame: Bitmap,
    manual: Boolean,
    active: Boolean,
    onExpand: () -> Unit,
    modifier: Modifier = Modifier,
    maxFrameHeight: Dp = 225.dp,
) {
    val colors = ZeroTheme.colors
    val aspect = frame.width.toFloat() / frame.height
    ZeroHairlineCard(modifier.width(168.dp)) {
        Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ZeroStatusDot(animated = active && !manual)
                Text(label, color = colors.textPrimary, style = MaterialTheme.typography.labelLarge,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (manual) Text(stringResource(R.string.zeroflow_browser_paused), color = colors.textSecondary,
                style = MaterialTheme.typography.labelSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Image(frame.asImageBitmap(), contentDescription = null,
                    modifier = Modifier.width(minOf(maxWidth, maxFrameHeight * aspect)).aspectRatio(aspect)
                        .clip(RoundedCornerShape(8.dp)),
                    contentScale = ContentScale.Fit)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Row(
                    Modifier.heightIn(min = 44.dp).clip(CircleShape)
                        .background(Color.Black.copy(alpha = .65f)).border(1.dp, colors.borderSubtle, CircleShape)
                        .clickable(onClick = onExpand).testTag("agent_app_preview_expand").padding(horizontal = 9.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(ZeroIcons.Expand, null, Modifier.size(13.dp), tint = colors.textPrimary)
                    Text(stringResource(R.string.zeroflow_browser_expand), color = colors.textPrimary,
                        style = MaterialTheme.typography.labelSmall, maxLines = 1)
                }
            }
        }
    }
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
internal fun AgentAppAccessibilityGuide(
    onSettings: () -> Unit,
    onBrowser: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val colors = ZeroTheme.colors
    ZeroHairlineCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.setting_page_accessibility), style = MaterialTheme.typography.titleSmall,
                color = colors.textPrimary)
            Text(stringResource(R.string.agent_app_accessibility_guide), style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ZeroCapsuleButton(onClick = onSettings, selected = true) {
                    Text(stringResource(R.string.setting_page_accessibility_open_settings))
                }
                if (onBrowser != null) ZeroCapsuleButton(onClick = onBrowser) {
                    Text(stringResource(R.string.shopping_platform_browser))
                }
            }
        }
    }
}

@Composable
internal fun AgentAppViewer(
    preview: AgentAppDisplay.Preview,
    onDismiss: () -> Unit,
    onInstruction: ((String) -> Unit)?,
) {
    val colors = ZeroTheme.colors
    val scope = rememberCoroutineScope()
    val owner = preview.owner
    val viewWidth = preview.frame.width
    val viewHeight = preview.frame.height
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(colors.background).windowInsetsPadding(WindowInsets.safeDrawing)) {
            Row(Modifier.fillMaxWidth().padding(end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onDismiss) {
                    Icon(ZeroIcons.Close, stringResource(R.string.zeroflow_browser_collapse_view))
                }
                Column(Modifier.weight(1f)) {
                    Text(preview.label, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(stringResource(if (preview.manual) R.string.zeroflow_browser_manual_control else R.string.zeroflow_browser_ai_control),
                        style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                }
            }
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                val width = minOf(maxWidth, maxHeight * (viewWidth.toFloat() / viewHeight))
                Image(preview.frame.asImageBitmap(), null, contentScale = ContentScale.FillBounds,
                    modifier = Modifier.width(width).aspectRatio(viewWidth.toFloat() / viewHeight)
                        .clip(RoundedCornerShape(10.dp)).then(if (preview.manual) Modifier.pointerInput(owner, viewWidth, viewHeight) {
                            awaitEachGesture {
                                val down = awaitFirstDown()
                                val points = Path()
                                fun x(px: Float) = (px * viewWidth / size.width).coerceIn(0f, viewWidth - 1f)
                                fun y(py: Float) = (py * viewHeight / size.height).coerceIn(0f, viewHeight - 1f)
                                points.moveTo(x(down.position.x), y(down.position.y))
                                var endTime = down.uptimeMillis
                                down.consume()
                                do {
                                    val event = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                                    if (event.position != event.previousPosition) points.lineTo(x(event.position.x), y(event.position.y))
                                    endTime = event.uptimeMillis
                                    event.consume()
                                } while (event.pressed)
                                val duration = (endTime - down.uptimeMillis).coerceIn(45L, 1_200L)
                                scope.launch {
                                    val display = AgentAppDisplay.virtualDisplayId(owner) ?: return@launch
                                    val current = AgentAppDisplay.preview.value
                                    if (current?.owner != owner || !current.manual) return@launch
                                    ZeroAgentAccessibilityService.instance?.dispatchGestureAsync(GestureDescription.Builder()
                                        .setDisplayId(display).addStroke(GestureDescription.StrokeDescription(points, 0, duration)).build())
                                }
                            }
                        } else Modifier),
                )
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), horizontalArrangement = Arrangement.End) {
                ZeroCapsuleButton(onClick = { AgentAppDisplay.manual(owner, !preview.manual) }, selected = preview.manual) {
                    Text(stringResource(if (preview.manual) R.string.zeroflow_browser_return_control else R.string.zeroflow_browser_take_control))
                }
            }
            if (onInstruction != null) AgentAppViewerInput(onInstruction) { HoldToDictate(onInstruction) }
        }
    }
}

@Composable
internal fun AgentAppViewerInput(onSend: (String) -> Unit, microphone: @Composable () -> Unit) {
    val colors = ZeroTheme.colors
    var text by remember { mutableStateOf("") }
    val style = MaterialTheme.typography.bodyMedium
    Row(
        Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicTextField(
            value = text,
            onValueChange = { text = it },
            modifier = Modifier.weight(1f),
            textStyle = style.copy(color = colors.textPrimary),
            cursorBrush = SolidColor(colors.textPrimary),
            maxLines = 3,
            decorationBox = { field ->
                Box(Modifier.fillMaxWidth().heightIn(min = 44.dp)
                    .clip(RoundedCornerShape(16.dp)).background(colors.surface)
                    .border(1.dp, colors.borderSubtle, RoundedCornerShape(16.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp), contentAlignment = Alignment.CenterStart) {
                    if (text.isEmpty()) Text(stringResource(R.string.chat_input_placeholder), style = style,
                        color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    field()
                }
            },
        )
        microphone()
        AgentAppViewerIconAction(stringResource(R.string.send), onClick = {
            val instruction = text.trim()
            if (instruction.isNotEmpty()) {
                text = ""
                onSend(instruction)
            }
        }, enabled = text.isNotBlank()) {
            Icon(ZeroIcons.Send, null, Modifier.size(20.dp))
        }
    }
}

@Composable
private fun AgentAppViewerIconAction(label: String, onClick: () -> Unit, enabled: Boolean = true, icon: @Composable () -> Unit) {
    Box(Modifier.size(48.dp).clip(CircleShape).semantics { contentDescription = label }
        .clickable(enabled = enabled, role = Role.Button, onClickLabel = label, onClick = onClick), contentAlignment = Alignment.Center) {
        androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides
            if (enabled) ZeroTheme.colors.textPrimary else ZeroTheme.colors.textMuted, content = icon)
    }
}

