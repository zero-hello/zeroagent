package me.rerere.zeroagent.ui.pages.home

import me.rerere.zeroagent.ui.designsystem.glass.frostedTopEdge

import me.rerere.zeroagent.ui.designsystem.glass.ZeroGlassSurface
import me.rerere.zeroagent.ui.designsystem.glass.GlassRole
import me.rerere.zeroagent.ui.designsystem.ZeroTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

@Composable
internal fun ZeroHubTitle(
    title: String,
    scroll: LazyListState,
    modifier: Modifier = Modifier,
    actions: @Composable BoxScope.() -> Unit,
) {
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Box(modifier.fillMaxWidth().frostedTopEdge().statusBarsPadding().height(64.dp).padding(horizontal = 16.dp)) {
        // Keep the title and action as independent consumers of the same scrolling page.
        ZeroGlassSurface(
            modifier = Modifier.align(Alignment.CenterStart).padding(end = 56.dp).graphicsLayer {
                val progress = if (scroll.firstVisibleItemIndex > 0) 1f else
                    (scroll.firstVisibleItemScrollOffset / 64.dp.toPx()).coerceIn(0f, 1f)
                transformOrigin = TransformOrigin(if (isRtl) 1f else 0f, .5f)
                scaleX = 1f - .25f * progress
                scaleY = scaleX
            },
            role = GlassRole.Header,
        ) {
            Text(
                title,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                color = ZeroTheme.colors.textPrimary,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        actions()
    }
}
