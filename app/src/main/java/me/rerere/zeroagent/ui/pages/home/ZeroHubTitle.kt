package me.rerere.zeroagent.ui.pages.home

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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import me.rerere.zeroagent.ui.designsystem.glass.zeroGlassHdrActive
import me.rerere.zeroagent.ui.designsystem.glass.zeroGlassTopBlur
import me.rerere.zeroagent.ui.designsystem.normalizeColorSpace

@Composable
internal fun ZeroHubTitle(
    title: String,
    scroll: LazyListState,
    modifier: Modifier = Modifier,
    actions: @Composable BoxScope.() -> Unit,
) {
    val canvas = MaterialTheme.colorScheme.background
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val colorSpace = if (zeroGlassHdrActive()) ColorSpaces.ExtendedSrgb else ColorSpaces.Srgb
    Box(
        modifier.fillMaxWidth().zeroGlassTopBlur().drawWithCache {
            val scrim = Brush.verticalGradient(
                listOf(canvas, canvas.copy(alpha = .92f), canvas.copy(alpha = 0f)).normalizeColorSpace(colorSpace),
                endY = size.height,
            )
            onDrawBehind { drawRect(scrim) }
        }.statusBarsPadding().height(64.dp).padding(horizontal = 20.dp),
    ) {
        Text(
            title,
            modifier = Modifier.align(Alignment.CenterStart).padding(end = 52.dp).graphicsLayer {
                val progress = if (scroll.firstVisibleItemIndex > 0) 1f else
                    (scroll.firstVisibleItemScrollOffset / 64.dp.toPx()).coerceIn(0f, 1f)
                transformOrigin = TransformOrigin(if (isRtl) 1f else 0f, .5f)
                scaleX = 1f - .25f * progress
                scaleY = scaleX
            },
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        actions()
    }
}
