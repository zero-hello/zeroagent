package me.rerere.zeroagent.ui.components.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.AlertDialog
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
    SideEffect { if (window.attributes.windowAnimations != style) window.setWindowAnimations(style) }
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

    AlertDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = { ZeroWindowMotion(); confirmButton() },
        modifier = modifier.border(1.dp, me.rerere.zeroagent.ui.designsystem.ZeroTheme.colors.borderSubtle, shape),
        dismissButton = dismissButton,
        icon = icon,
        title = title,
        text = text,
        shape = shape,
        containerColor = containerColor,
        iconContentColor = iconContentColor,
        titleContentColor = titleContentColor,
        textContentColor = textContentColor,
        tonalElevation = tonalElevation,
        properties = properties,
    )
}

/** Custom-content dialogs retain the same shared shape and backdrop as standard confirmations. */
@Composable
fun ZeroAgentAlertDialog(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    properties: DialogProperties = DialogProperties(),
    content: @Composable () -> Unit,
) {
    androidx.compose.material3.BasicAlertDialog(onDismissRequest, modifier, properties) {
        ZeroWindowMotion()
        androidx.compose.material3.Surface(
            modifier = Modifier,
            shape = androidx.compose.material3.MaterialTheme.shapes.extraLarge,
            color = me.rerere.zeroagent.ui.designsystem.ZeroTheme.colors.surface,
            border = BorderStroke(1.dp, me.rerere.zeroagent.ui.designsystem.ZeroTheme.colors.borderSubtle),
            content = content,
        )
    }
}
