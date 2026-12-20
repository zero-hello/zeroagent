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
    Lagoon(listOf(Color(0xFF40D5C4), Color(0xFF0DA797), Color(0xFF087E73))),
    Lake(listOf(Color(0xFF52CFF4), Color(0xFF179DC4), Color(0xFF1173A0))),
    Amber(listOf(Color(0xFFFFBF68), Color(0xFFF18C30), Color(0xFFC45B12))),
    Coral(listOf(Color(0xFFFF8F82), Color(0xFFF3565D), Color(0xFFCA3543))),
    Violet(listOf(Color(0xFFA98AFF), Color(0xFF8051EC), Color(0xFF6133C3))),
    Sky(listOf(Color(0xFF64C7FF), Color(0xFF2F9BF2), Color(0xFF246ED8))),
    Rose(listOf(Color(0xFFFF89BE), Color(0xFFDF4785), Color(0xFFB52965))),
    Aurora(listOf(Color(0xFF56C6FF), Color(0xFF556BFF), Color(0xFF8839D7))),
    Pine(listOf(Color(0xFF39B78A), Color(0xFF078460), Color(0xFF04563D))),
    Marine(listOf(Color(0xFF4DB7EE), Color(0xFF1777C4), Color(0xFF174C8F))),
    Teal(listOf(Color(0xFF3CC3AD), Color(0xFF0E968A), Color(0xFF0C6668))),
    Scarlet(listOf(Color(0xFFFF725E), Color(0xFFE33D42), Color(0xFFAF1D31))),
    Graphite(listOf(Color(0xFF738196), Color(0xFF36455B), Color(0xFF172234))),
    Basalt(listOf(Color(0xFF686583), Color(0xFF342F48), Color(0xFF191727))),
    Navy(listOf(Color(0xFF50759C), Color(0xFF2B4364), Color(0xFF0F2037))),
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
