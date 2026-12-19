package me.rerere.zeroagent.ui.components.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import me.rerere.zeroagent.ui.designsystem.ZeroTheme
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties

/** Title and actions keep their measured height when the dialog body reaches the window limit. */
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

    MeasuredDialog(onDismissRequest, modifier, properties, shape, containerColor, tonalElevation) {
        Column(Modifier.fillMaxWidth().padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            if (icon != null) Box(Modifier.align(Alignment.CenterHorizontally)) {
                CompositionLocalProvider(LocalContentColor provides iconContentColor) { icon() }
            }
            if (title != null) Box(Modifier.align(if (icon != null) Alignment.CenterHorizontally else Alignment.Start)) {
                CompositionLocalProvider(LocalContentColor provides titleContentColor) {
                    ProvideTextStyle(MaterialTheme.typography.headlineSmall, title)
                }
            }
            if (text != null) Box(Modifier.weight(1f, fill = false)) {
                CompositionLocalProvider(LocalContentColor provides textContentColor) {
                    ProvideTextStyle(MaterialTheme.typography.bodyMedium, text)
                }
            }
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                dismissButton?.invoke()
                confirmButton()
            }
        }
    }
}

@Composable
private fun MeasuredDialog(
    onDismissRequest: () -> Unit,
    modifier: Modifier,
    properties: DialogProperties,
    shape: Shape,
    color: Color,
    elevation: Dp,
    content: @Composable () -> Unit,
) {
    GlassModal(onDismissRequest, outside = properties.dismissOnClickOutside, back = properties.dismissOnBackPress) {
        val bounds = if (properties.usePlatformDefaultWidth) Modifier.widthIn(min = 280.dp, max = 560.dp) else Modifier
        me.rerere.zeroagent.ui.designsystem.glass.ZeroGlassSurface(bounds.then(modifier), shape = shape,
            role = me.rerere.zeroagent.ui.designsystem.glass.GlassRole.Panel) {
            CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) { content() }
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
    MeasuredDialog(onDismissRequest, modifier, properties, MaterialTheme.shapes.extraLarge,
        ZeroTheme.colors.surface, 0.dp, content)
}
