package me.rerere.zeroagent.ui.components.ai

import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Column

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.zIndex
import me.rerere.zeroagent.ui.designsystem.glass.ZeroGlassSurface
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import me.rerere.zeroagent.ui.designsystem.ZeroIconButton as IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import me.rerere.zeroagent.ui.designsystem.ZeroIcons
import me.rerere.zeroagent.ui.designsystem.ZeroAccentBlue
import me.rerere.zeroagent.ui.designsystem.ZeroOnAccentBlue
import me.rerere.zeroagent.ui.designsystem.ZeroStatusRed
import me.rerere.zeroagent.ui.designsystem.glass.ZeroLiquidActionMenu
import me.rerere.zeroagent.ui.designsystem.glass.ZeroLiquidMenuAction
import me.rerere.zeroagent.R

/** One row owns the attachment button, editable text and current primary action. */
@Composable
internal fun ComposerActionRow(
    loading: Boolean,
    hasDraft: Boolean,
    onPickPhotos: () -> Unit,
    onPickFiles: () -> Unit,
    onVoiceCall: (() -> Unit)?,
    onSend: () -> Unit,
    onStop: () -> Unit,
    onModelOptions: (() -> Unit)?,
    onReasoning: (() -> Unit)? = null,
    reasoningSelected: Boolean = false,
    reasoningLabel: String? = null,
    modifier: Modifier = Modifier,
    onLongSend: (() -> Unit)? = null,
    voiceModifier: Modifier = Modifier,
    input: @Composable (Modifier) -> Unit = { Spacer(it) },
) {
    Column(modifier.fillMaxWidth().testTag("composer_actions")) {
        if (onModelOptions != null || onReasoning != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                onModelOptions?.let { action ->
                    IconButton(onClick = action, modifier = Modifier.testTag("composer_model")) {
                        Icon(ZeroIcons.Brain, stringResource(R.string.model_list_select_model))
                    }
                }
                onReasoning?.let { action ->
                    IconButton(onClick = action, modifier = Modifier.testTag("composer_reasoning").semantics {
                        selected = reasoningSelected
                        reasoningLabel?.let { stateDescription = it }
                    }) { Icon(ZeroIcons.Sparkle, stringResource(R.string.reasoning_picker_title)) }
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            ZeroLiquidActionMenu(
                icon = ZeroIcons.Add,
                description = stringResource(R.string.quick_chat_segment_attachment),
                modifier = Modifier.zIndex(10f),
                anchorModifier = Modifier.testTag("composer_attach"),
                actions = listOf(
                    ZeroLiquidMenuAction(stringResource(R.string.zero_chat_attach_photos), ZeroIcons.Image, onClick = onPickPhotos),
                    ZeroLiquidMenuAction(stringResource(R.string.zero_chat_attach_files), ZeroIcons.File, onClick = onPickFiles),
                ),
            )
            input(Modifier.weight(1f))
            val mode = when {
                loading -> ComposerPrimary.Stop
                hasDraft -> ComposerPrimary.Send
                onVoiceCall != null -> ComposerPrimary.Voice
                else -> ComposerPrimary.Send
            }
            androidx.compose.animation.AnimatedContent(targetState = mode, label = "Composer action", modifier = Modifier.zIndex(10f),
                transitionSpec = {
                    androidx.compose.animation.fadeIn(me.rerere.zeroagent.ui.designsystem.ZeroMotion.snappy()) togetherWith
                        androidx.compose.animation.fadeOut(me.rerere.zeroagent.ui.designsystem.ZeroMotion.fluid())
                }) { current ->
                when (current) {
                    ComposerPrimary.Voice -> GlassComposerAction(
                        ZeroIcons.Mic, stringResource(R.string.zeroagent_voice_title), MaterialTheme.colorScheme.onSurface,
                        modifier = voiceModifier.testTag("composer_voice"), onClick = { onVoiceCall?.invoke() },
                    )
                    ComposerPrimary.Stop -> GlassComposerAction(
                        ZeroIcons.Stop, stringResource(R.string.stop), ZeroStatusRed,
                        modifier = Modifier.testTag("composer_stop"), onClick = onStop,
                    )
                    ComposerPrimary.Send -> GlassComposerAction(
                        ZeroIcons.Send, stringResource(R.string.send),
                        if (hasDraft) ZeroAccentBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("composer_send"), enabled = hasDraft, onClick = onSend, onLongClick = onLongSend,
                    )
                }
            }
        }
    }
}

@Composable
private fun GlassComposerAction(
    icon: ImageVector,
    label: String,
    tint: Color,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 1.09f else 1f,
        me.rerere.zeroagent.ui.designsystem.ZeroMotion.snappy(), label = "Composer button press")
    Box(modifier.size(48.dp).combinedClickable(
        enabled = enabled, role = Role.Button, interactionSource = interaction, indication = null,
        onClick = onClick, onLongClick = onLongClick,
    ), contentAlignment = Alignment.Center) {
        ZeroGlassSurface(Modifier.size(42.dp).graphicsLayer { scaleX = scale; scaleY = scale; clip = false },
            shape = CircleShape, overText = true, lensScale = if (pressed) .55f else 0f) {
            Icon(icon, label, Modifier.size(20.dp), tint = tint)
        }
    }
}

private enum class ComposerPrimary { Voice, Send, Stop }
