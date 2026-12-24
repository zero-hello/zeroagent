package me.rerere.zeroagent.ui.components.ui

import io.github.neoruaa.glasmio.ui.GlasmioButton
import io.github.neoruaa.glasmio.ui.GlasmioButtonSize


import me.rerere.zeroagent.ui.components.ui.ZeroAgentAlertDialog as AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable

@Composable
fun RikkaConfirmDialog(
    show: Boolean,
    title: String,
    confirmText: String,
    dismissText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    text: @Composable () -> Unit,
) {
    if (!show) {
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = text,
        confirmButton = {
            GlasmioButton(size = GlasmioButtonSize.Small, onClick = onConfirm) {
                Text(confirmText)
            }
        },
        dismissButton = {
            GlasmioButton(size = GlasmioButtonSize.Small, onClick = onDismiss) {
                Text(dismissText)
            }
        }
    )
}
