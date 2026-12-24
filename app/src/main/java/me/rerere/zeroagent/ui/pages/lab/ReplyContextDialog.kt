package me.rerere.zeroagent.ui.pages.lab

import io.github.neoruaa.glasmio.ui.GlasmioButton
import io.github.neoruaa.glasmio.ui.GlasmioButtonSize

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import me.rerere.zeroagent.ui.components.ui.ZeroAgentAlertDialog as AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import me.rerere.zeroagent.data.lab.ReplyContextSnapshot

@Composable
internal fun ReplyContextDialog(
    snapshot: ReplyContextSnapshot,
    onRetry: ((Set<String>) -> Unit)?,
    onDismiss: () -> Unit,
) {
    var excluded by remember(snapshot) { mutableStateOf(emptySet<String>()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_what_did_you_bring_this_time)) },
        text = {
            Column(Modifier.heightIn(max = 500.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_this_data_comes_from_the_model_request), style = MaterialTheme.typography.bodyMedium)
                if (snapshot.entries.isEmpty()) Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_this_time_there_is_no_background_information))
                if (onRetry != null && snapshot.entries.isNotEmpty()) Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_select_the_items_to_be_skipped_re), style = MaterialTheme.typography.bodyMedium)
                snapshot.entries.forEach { entry ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (onRetry != null) Checkbox(entry.key in excluded, { checked ->
                            excluded = if (checked) excluded + entry.key else excluded - entry.key
                        })
                        Column {
                            Text(entry.title, style = MaterialTheme.typography.titleSmall)
                            Text(entry.text, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (onRetry != null && snapshot.entries.isNotEmpty()) GlasmioButton(size = GlasmioButtonSize.Small, enabled = excluded.isNotEmpty(), onClick = { onRetry(excluded) }) { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_skip_and_regenerate)) }
            else GlasmioButton(size = GlasmioButtonSize.Small, onClick = onDismiss) { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_close)) }
        },
        dismissButton = { if (onRetry != null && snapshot.entries.isNotEmpty()) GlasmioButton(size = GlasmioButtonSize.Small, onClick = onDismiss) { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_cancel)) } },
    )
}
