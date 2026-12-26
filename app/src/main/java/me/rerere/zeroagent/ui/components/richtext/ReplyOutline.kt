package me.rerere.zeroagent.ui.components.richtext
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiButtonDefaults


import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import me.rerere.zeroagent.ui.mochi.ActionDialog

internal class OutlineEntry(val title: String) {
    val requester = BringIntoViewRequester()
}

internal fun Modifier.outlineAnchor(entry: OutlineEntry?): Modifier =
    if (entry == null) this else bringIntoViewRequester(entry.requester)

@Composable
internal fun ReplyOutline(entries: Collection<OutlineEntry>) {
    if (entries.size < 2) return
    val scope = rememberCoroutineScope()
    var open by remember { mutableStateOf(false) }
    MochiButton(
        onClick = { open = true },
        style = MochiButtonStyle.Tonal,
        minHeight = MochiButtonDefaults.IconSizeSmall,
        contentPadding = MochiButtonDefaults.BarContentPadding,
    ) { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_reply_outline)) }
    if (open) ActionDialog(
        onDismissRequest = { open = false },
        title = { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_reply_outline)) },
        text = {
            Column(Modifier.heightIn(max = 400.dp).verticalScroll(rememberScrollState())) {
                entries.forEach { entry ->
                    MochiButton(
                        onClick = {
                        open = false
                        scope.launch { entry.requester.bringIntoView() }
                    },
                        style = MochiButtonStyle.Tonal,
                        minHeight = MochiButtonDefaults.IconSizeSmall,
                        contentPadding = MochiButtonDefaults.BarContentPadding,
                    ) { Text(entry.title) }
                }
            }
        },
        confirmButton = { MochiButton(
            onClick = { open = false },
            style = MochiButtonStyle.Tonal,
            minHeight = MochiButtonDefaults.IconSizeSmall,
            contentPadding = MochiButtonDefaults.BarContentPadding,
        ) { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_close)) } },
    )
}