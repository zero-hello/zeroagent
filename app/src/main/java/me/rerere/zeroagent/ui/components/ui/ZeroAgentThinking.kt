package me.rerere.zeroagent.ui.components.ui

import ui.feice.mochi.basic.MochiActivityIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import me.rerere.zeroagent.R

/** Keep the reply label accessible, including when system motion is disabled. */
@Composable
fun ZeroAgentThinkingIndicator(modifier: Modifier = Modifier) {
    val label = stringResource(R.string.zeroagent6_working)
    val semantics = modifier.semantics { contentDescription = label }
    MochiActivityIndicator(modifier = semantics)
}
