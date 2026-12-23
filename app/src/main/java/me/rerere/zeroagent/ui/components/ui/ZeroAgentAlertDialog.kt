package me.rerere.zeroagent.ui.components.ui

import androidx.compose.runtime.remember

import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.*
import me.rerere.zeroagent.ui.designsystem.glass.*
import me.rerere.zeroagent.ui.designsystem.ZeroTheme
import io.github.neoruaa.glasmio.glass.rememberCrossWindowBackdrop
import androidx.compose.ui.Alignment

import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import me.rerere.zeroagent.R

/** WindowManager owns the exit, even if the caller removes the whole composable in one frame. */
@Composable
internal fun ZeroWindowMotion(sheet: Boolean = false) {
    val window = (LocalView.current.parent as? DialogWindowProvider)?.window ?: return
    val style = if (sheet) R.style.ZeroGlassSheetMotion else R.style.ZeroGlassDialogMotion
    SideEffect {
        if (window.attributes.windowAnimations != style) window.setWindowAnimations(style)
        // Material sheets supply their own in-window dim layer. Dialog dim covers the entire activity.
        if (!sheet) {
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            if (window.attributes.dimAmount != ModalDim.alpha) window.setDimAmount(ModalDim.alpha)
        }
    }
}

/** Material's dialog layout and accessibility with the application's Material surface. */
@Composable
fun ZeroAgentAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    icon: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
    shape: Shape = androidx.compose.material3.MaterialTheme.shapes.large,
    containerColor: Color = me.rerere.zeroagent.ui.designsystem.ZeroTheme.colors.surface,
    iconContentColor: Color = AlertDialogDefaults.iconContentColor,
    titleContentColor: Color = AlertDialogDefaults.titleContentColor,
    textContentColor: Color = AlertDialogDefaults.textContentColor,
    tonalElevation: Dp = 0.dp,
    properties: DialogProperties = DialogProperties(),
) {

    GlassDialogFrame(onDismissRequest, modifier, properties, shape) {
        Column(Modifier.padding(horizontal = 22.dp, vertical = 20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (icon != null) CompositionLocalProvider(LocalContentColor provides iconContentColor, content = icon)
            if (title != null) CompositionLocalProvider(LocalContentColor provides titleContentColor) {
                ProvideTextStyle(MaterialTheme.typography.titleLarge, title)
            }
            if (text != null) Box(Modifier.weight(1f, fill = false)) {
                CompositionLocalProvider(LocalContentColor provides textContentColor) {
                    ProvideTextStyle(MaterialTheme.typography.bodyMedium, text)
                }
            }
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                dismissButton?.let { DialogAction(primary = false, it) }
                DialogAction(primary = true, confirmButton)
            }
        }
    }
}

/** Custom-content dialogs retain the same shared shape and backdrop as standard confirmations. */
@Composable
fun ZeroAgentAlertDialog(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    properties: DialogProperties = DialogProperties(),
    content: @Composable () -> Unit,
) {
    GlassDialogFrame(onDismissRequest, modifier, properties, MaterialTheme.shapes.extraLarge, content)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GlassDialogFrame(
    dismiss: () -> Unit, modifier: Modifier, properties: DialogProperties, shape: Shape,
    content: @Composable () -> Unit,
) {
    val capture = LocalZeroGlassBackdrop.current ?: LocalZeroToastSources.current?.current
    BasicAlertDialog(onDismissRequest = dismiss, modifier = modifier, properties = properties) {
        ZeroWindowMotion()
        val backdrop = capture?.let { rememberCrossWindowBackdrop(it) }
        CompositionLocalProvider(LocalZeroGlassBackdrop provides backdrop, LocalZeroStripHost provides null,
            LocalContentColor provides ZeroTheme.colors.textPrimary, InsideGlassSurface provides false) {
            FrostedDialogPanel(shape) {
                Box(Modifier.fillMaxWidth()) { content() }
            }
        }
    }
}

@Composable
private fun DialogAction(primary: Boolean, action: @Composable () -> Unit) {
    val color = if (primary) MaterialTheme.colorScheme.primary else ZeroTheme.colors.textPrimary
    ZeroGlassSurface(role = GlassRole.Button) {
        Box(Modifier.background(color.copy(alpha = if (primary) .16f else .08f), CircleShape),
            contentAlignment = Alignment.Center) { action() }
    }
}
