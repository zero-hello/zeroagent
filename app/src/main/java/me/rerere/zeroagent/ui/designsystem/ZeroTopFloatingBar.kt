package me.rerere.zeroagent.ui.designsystem

import me.rerere.zeroagent.ui.designsystem.glass.frostedTopEdge

import me.rerere.zeroagent.ui.designsystem.glass.ZeroGlassSurface
import me.rerere.zeroagent.ui.designsystem.glass.GlassRole
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun ZeroTopFloatingBar(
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
            ZeroGlassSurface(role = GlassRole.Header) {
                Box(Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) { title() }
            }
        }
        Row(Modifier.widthIn(min = 48.dp), horizontalArrangement = Arrangement.End, content = actions)
    }
}
