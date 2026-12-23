package io.github.neoruaa.glasmio.glass

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/** Coating only. The lens still owns displacement, motion and its separate text plane. */
fun Modifier.glassRelief(shape: Shape, accent: Color, lift: () -> Float = { 0f }): Modifier = drawWithCache {
    val outline = shape.createOutline(size, layoutDirection, this)
    val ice = Color(0xFFF5FAFF)
    val rim = Brush.linearGradient(
        0f to ice.copy(alpha = .64f), .21f to ice.copy(alpha = .13f),
        .42f to Color.Transparent, .68f to Color.Black.copy(alpha = .08f),
        .86f to ice.copy(alpha = .09f), 1f to ice.copy(alpha = .46f),
        start = Offset.Zero, end = Offset(size.width, size.height),
    )
    val depth = Brush.verticalGradient(
        0f to ice.copy(alpha = .22f), .18f to accent.copy(alpha = .055f),
        .60f to Color.Transparent, 1f to Color.Black.copy(alpha = .15f),
    )
    val stroke = Stroke(1.dp.toPx())
    onDrawWithContent {
        val amount = lift().coerceIn(0f, 1f)
        if (amount > 0f) drawOutline(outline, depth, alpha = amount)
        drawContent()
        drawOutline(outline, rim, alpha = .65f + .35f * amount, style = stroke)
    }
}
