package me.rerere.zeroagent.ui.pages.backup.components

import androidx.compose.material3.ButtonDefaults

import me.rerere.zeroagent.ui.mochi.ActionDialog as AlertDialog
import ui.feice.mochi.basic.MochiButton as Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import me.rerere.zeroagent.R
import kotlin.system.exitProcess

@Composable
fun BackupDialog() {
    AlertDialog(
        onDismissRequest = {},
        title = { Text(stringResource(R.string.backup_page_restart_app)) },
        text = { Text(stringResource(R.string.backup_page_restart_desc)) },
        confirmButton = {
            Button(
                onClick = {
                    exitProcess(0)
                }
            ) {
                Text(stringResource(R.string.backup_page_restart_app))
            }
        },
    )
}
