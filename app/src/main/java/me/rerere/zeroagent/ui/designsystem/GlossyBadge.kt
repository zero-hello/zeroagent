package me.rerere.zeroagent.ui.designsystem

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.capsule.ContinuousRoundedRectangle

internal enum class BadgeTone(val stops: List<Color>) {
    Cobalt(listOf(Color(0xFF4F8BFF), Color(0xFF2563EB), Color(0xFF1D4ED8))),
    Indigo(listOf(Color(0xFF7C7BFF), Color(0xFF5B63F6), Color(0xFF4338CA))),
    Slate(listOf(Color(0xFF475569), Color(0xFF1E293B), Color(0xFF0F172A))),
    Jade(listOf(Color(0xFF34D399), Color(0xFF10B981), Color(0xFF059669))),
}

internal fun badgeTone(icon: ImageVector) = when (icon) {
    ZeroIcons.Terminal, ZeroIcons.Shield, ZeroIcons.Tools -> BadgeTone.Slate
    ZeroIcons.Database, ZeroIcons.CheckCircle, ZeroIcons.Link, ZeroIcons.Phone -> BadgeTone.Jade
    ZeroIcons.Code, ZeroIcons.Volume, ZeroIcons.Sparkle, ZeroIcons.Brain, ZeroIcons.Bolt,
    ZeroIcons.Puzzle, ZeroIcons.Chip -> BadgeTone.Indigo
    else -> BadgeTone.Cobalt
}

/** A single continuous vector face. The specular stroke is clipped inside its own outline. */
@Composable
internal fun GlossyBadge(icon: ImageVector, edge: Dp = 36.dp, tone: BadgeTone = badgeTone(icon)) {
    val dark = MaterialTheme.colorScheme.surface.luminance() < .45f
    val shape = remember(edge) { ContinuousRoundedRectangle(edge * .26f) }
    val shade = Color.Black.copy(alpha = if (dark) .24f else .16f)
    Box(Modifier.size(edge).shadow(2.dp, shape, clip = false, ambientColor = shade, spotColor = shade)
        .drawWithCache {
            val outline = shape.createOutline(size, layoutDirection, this)
            val mask = Path().apply { addOutline(outline) }
            val ground = Brush.linearGradient(tone.stops, Offset.Zero, Offset(size.width, size.height))
            val edgeLight = Brush.linearGradient(listOf(
                Color(0xFFF8FAFC).copy(alpha = if (dark) .48f else .37f),
                Color.White.copy(alpha = .05f), Color.Transparent, Color(0xFF081429).copy(alpha = .22f),
            ), Offset.Zero, Offset(size.width * .44f, size.height))
            val gloss = Brush.verticalGradient(listOf(Color.White.copy(alpha = .12f), Color.Transparent), endY = size.height * .46f)
            val rim = Stroke(2.dp.toPx())
            onDrawBehind {
                drawPath(mask, ground)
                drawPath(mask, gloss)
                clipPath(mask) { drawPath(mask, edgeLight, style = rim) }
            }
        }, contentAlignment = Alignment.Center) {
        // ZeroIcons uses a 24-unit viewport with a two-unit optical inset on each side.
        Icon(icon, null, Modifier.fillMaxSize(.68f), tint = Color(0xFFF8FAFC))
    }
}
