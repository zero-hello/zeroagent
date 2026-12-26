package me.rerere.zeroagent.ui.mochi
import me.rerere.zeroagent.ui.mochi.RouteLayers

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity

/** Dialog windows have their own coordinate root. The controls and their source must share it. */
@Composable
internal fun WindowContent(
    background: Color,
    modifier: Modifier = Modifier,
    topBar: @Composable () -> Unit,
    bottomBar: @Composable () -> Unit,
    content: @Composable (PaddingValues) -> Unit,
) {
    me.rerere.zeroagent.ui.mochi.WindowDim()
    var top by remember { mutableIntStateOf(0) }
    var bottom by remember { mutableIntStateOf(0) }
    RouteLayers(
        modifier = modifier,
        topEdge = with(LocalDensity.current) { top.toDp() },
        sampledContent = {
            Box(Modifier.matchParentSize().background(background))
            content(with(LocalDensity.current) { PaddingValues(top = top.toDp(), bottom = bottom.toDp()) })
        },
        overlayContent = {
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.frostedTopEdge().onSizeChanged { top = it.height }) { topBar() }
                Spacer(Modifier.weight(1f))
                Box(Modifier.onSizeChanged { bottom = it.height }) { bottomBar() }
            }
        },
    )
}
