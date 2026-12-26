package me.rerere.zeroagent.ui.components.nav

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import me.rerere.zeroagent.R
import me.rerere.zeroagent.ui.context.LocalNavController
import ui.feice.mochi.basic.MochiIconButton
import me.rerere.zeroagent.ui.mochi.ZeroIcons

@Composable
fun BackButton(modifier: Modifier = Modifier, onBack: (() -> Unit)? = null) {
    val back = onBack ?: LocalNavController.current::popBackStack
    MochiIconButton(onClick = { back() }, modifier = modifier) {
        Icon(ZeroIcons.Back, stringResource(R.string.back), Modifier.size(22.dp))
    }
}
