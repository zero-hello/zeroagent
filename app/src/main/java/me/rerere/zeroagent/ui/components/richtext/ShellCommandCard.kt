package me.rerere.zeroagent.ui.components.richtext

import ui.feice.mochi.basic.MochiSurface
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiButtonDefaults


import android.content.ClipData
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import me.rerere.zeroagent.ui.mochi.ActionDialog as AlertDialog
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import me.rerere.zeroagent.ui.theme.JetbrainsMono

internal val LocalShellCards = staticCompositionLocalOf { false }

@Composable
internal fun ShellCommandCard(code: String, risk: ShellRisk, modifier: Modifier = Modifier) {
    val dark = MaterialTheme.colorScheme.surface.luminance() < .42f
    val accent = when (risk) {
        ShellRisk.READ -> if (dark) Color(0xFF69DA98) else Color(0xFF116635)
        ShellRisk.WRITE -> if (dark) Color(0xFFFFCC5C) else Color(0xFF835000)
        ShellRisk.DANGER -> if (dark) Color(0xFFFF8F89) else Color(0xFFA31624)
    }
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    var confirming by remember(code) { mutableStateOf(false) }
    fun copyCommand() {
        confirming = false
        scope.launch { clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("Shell", code))) }
    }
    MochiSurface(modifier.fillMaxWidth().padding(vertical = 4.dp), shape = MochiTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(risk.label, Modifier.weight(1f), color = accent, style = MaterialTheme.typography.labelLarge)
                MochiButton(
                    onClick = { if (risk == ShellRisk.READ) copyCommand() else confirming = true },
                    style = MochiButtonStyle.Tonal,
                    minHeight = MochiButtonDefaults.IconSizeSmall,
                    contentPadding = MochiButtonDefaults.BarContentPadding,
                ) {
                    Text(if (risk == ShellRisk.READ) "複製" else "確認複製", color = accent)
                }
            }
            Text(code, fontFamily = JetbrainsMono, style = MaterialTheme.typography.bodyMedium)
            Text(risk.description, style = MaterialTheme.typography.bodySmall,
                color = if (risk == ShellRisk.DANGER) accent else MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    if (confirming) AlertDialog(onDismissRequest = { confirming = false },
        title = { Text(risk.label, color = accent) },
        text = { Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(risk.description)
            Text(code, fontFamily = JetbrainsMono, style = MaterialTheme.typography.bodySmall)
            Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_copy_only_to_the_clipboard_and_will))
        } },
        confirmButton = { MochiButton(
            onClick = ::copyCommand,
            style = MochiButtonStyle.Tonal,
            minHeight = MochiButtonDefaults.IconSizeSmall,
            contentPadding = MochiButtonDefaults.BarContentPadding,
        ) { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_copy_409), color = accent) } },
        dismissButton = { MochiButton(
            onClick = { confirming = false },
            style = MochiButtonStyle.Tonal,
            minHeight = MochiButtonDefaults.IconSizeSmall,
            contentPadding = MochiButtonDefaults.BarContentPadding,
        ) { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_cancel)) } })
}
