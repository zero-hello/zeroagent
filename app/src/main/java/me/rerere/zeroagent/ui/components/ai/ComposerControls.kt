package me.rerere.zeroagent.ui.components.ai

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import me.rerere.zeroagent.R
import me.rerere.zeroagent.ui.designsystem.ZeroAccentBlue
import me.rerere.zeroagent.ui.designsystem.ZeroIconButton
import me.rerere.zeroagent.ui.designsystem.ZeroIcons
import me.rerere.zeroagent.ui.designsystem.ZeroMotion
import me.rerere.zeroagent.ui.designsystem.ZeroStatusRed
import me.rerere.zeroagent.ui.designsystem.ZeroTheme
import me.rerere.zeroagent.ui.designsystem.glass.GlassRole
import me.rerere.zeroagent.ui.designsystem.glass.ZeroGlassSurface
import me.rerere.zeroagent.ui.designsystem.glass.ZeroLiquidActionMenu
import me.rerere.zeroagent.ui.designsystem.glass.ZeroLiquidMenuAction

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
    modelControls: (@Composable (choose: (() -> Unit) -> Unit) -> Unit)? = null,
    input: @Composable (Modifier) -> Unit = { Spacer(it) },
) {
    Column(modifier.fillMaxWidth().testTag("composer_actions")) {
        if (onModelOptions != null || onReasoning != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                onModelOptions?.let { action ->
                    ZeroIconButton(onClick = action, modifier = Modifier.testTag("composer_model")) {
                        Icon(ZeroIcons.Brain, stringResource(R.string.model_list_select_model))
                    }
                }
                onReasoning?.let { action ->
                    ZeroIconButton(onClick = action, modifier = Modifier.testTag("composer_reasoning").semantics {
                        selected = reasoningSelected
                        reasoningLabel?.let { stateDescription = it }
                    }) { Icon(ZeroIcons.Sparkle, stringResource(R.string.reasoning_picker_title)) }
                }
            }
        }
        val composerHeight = remember { mutableIntStateOf(0) }
        Row(
            modifier = Modifier.onSizeChanged { composerHeight.intValue = it.height },
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ZeroLiquidActionMenu(
                icon = ZeroIcons.Add,
                description = stringResource(R.string.quick_chat_segment_attachment),
                modifier = Modifier.zIndex(10f),
                buttonRole = GlassRole.Button,
                anchorModifier = Modifier.testTag("composer_attach"),
                // The plus button stays vertically centred as a draft grows to multiple lines.
                aboveAnchorGap = with(LocalDensity.current) {
                    12.dp + (composerHeight.intValue.toDp() - 48.dp).coerceAtLeast(0.dp) / 2
                },
                modelControls = modelControls,
                actions = listOf(
                    ZeroLiquidMenuAction(stringResource(R.string.zero_chat_attach_photos), ZeroIcons.Image, onClick = onPickPhotos),
                    ZeroLiquidMenuAction(stringResource(R.string.zero_chat_attach_files), ZeroIcons.File, onClick = onPickFiles),
                ),
            )
            input(Modifier.weight(1f))
            // Send interrupts the active turn. Stop remains available without sending.
            if (loading && hasDraft) {
                GlassComposerAction(ComposerPrimary.Send, true, Modifier, null, onStop, onSend, onLongSend)
            }
            val mode = when {
                loading -> ComposerPrimary.Stop
                hasDraft -> ComposerPrimary.Send
                onVoiceCall != null -> ComposerPrimary.Voice
                else -> ComposerPrimary.Send
            }
            GlassComposerAction(mode, hasDraft, voiceModifier, onVoiceCall, onStop, onSend, onLongSend)
        }
    }
}

@Composable
private fun GlassComposerAction(
    mode: ComposerPrimary,
    hasDraft: Boolean,
    voiceModifier: Modifier,
    onVoiceCall: (() -> Unit)?,
    onStop: () -> Unit,
    onSend: () -> Unit,
    onLongSend: (() -> Unit)?,
) {
    val description = stringResource(mode.label)
    val gesture = if (mode == ComposerPrimary.Voice) voiceModifier else Modifier
    val onClick: () -> Unit = when (mode) {
        ComposerPrimary.Voice -> { { onVoiceCall?.invoke() } }
        ComposerPrimary.Stop -> onStop
        ComposerPrimary.Send -> onSend
    }
    ZeroGlassSurface(
        modifier = Modifier.zIndex(10f).then(gesture).size(48.dp).testTag(mode.tag)
            .semantics { contentDescription = description },
        enabled = mode != ComposerPrimary.Send || hasDraft,
        onClick = onClick,
        onLongClick = onLongSend.takeIf { mode == ComposerPrimary.Send },
        role = GlassRole.Button,
    ) {
        AnimatedContent(
            targetState = mode,
            label = "Composer action icon",
            transitionSpec = { fadeIn(ZeroMotion.snappy()) togetherWith fadeOut(ZeroMotion.fluid()) },
        ) { current ->
            val icon = when (current) {
                ComposerPrimary.Voice -> ZeroIcons.Mic
                ComposerPrimary.Stop -> ZeroIcons.Stop
                ComposerPrimary.Send -> ZeroIcons.Send
            }
            val tint = when (current) {
                ComposerPrimary.Voice -> ZeroTheme.colors.textPrimary
                ComposerPrimary.Stop -> ZeroStatusRed
                ComposerPrimary.Send -> if (hasDraft) ZeroAccentBlue else ZeroTheme.colors.textSecondary
            }
            Icon(icon, null, Modifier.size(20.dp), tint = tint)
        }
    }
}

private enum class ComposerPrimary(val label: Int, val tag: String) {
    Voice(R.string.zeroagent_voice_title, "composer_voice"),
    Send(R.string.send, "composer_send"),
    Stop(R.string.stop, "composer_stop"),
}
