package me.rerere.zeroagent.ui.mochi

import me.rerere.zeroagent.ui.mochi.frostedTopEdge

import me.rerere.zeroagent.ui.mochi.RoutePanel
import me.rerere.zeroagent.ui.mochi.PanelKind
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun TopActions(
    navigation: @Composable () -> Unit,
    title: @Composable () -> Unit,
    actions: @Composable RowScope.() -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier.fillMaxWidth().frostedTopEdge().statusBarsPadding().padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(48.dp), contentAlignment = Alignment.CenterStart) { navigation() }
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            RoutePanel(role = PanelKind.Header) {
                Box(Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) { title() }
            }
        }
        Row(Modifier.widthIn(min = 48.dp), horizontalArrangement = Arrangement.End, content = actions)
    }
}
