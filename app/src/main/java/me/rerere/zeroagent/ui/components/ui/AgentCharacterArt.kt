package me.rerere.zeroagent.ui.components.ui

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import me.rerere.zeroagent.ui.designsystem.normalizeColorSpace

private val softHighlight = Color(0xFFF9F4EC)
private val emojiTints = listOf(
    0xFFB2779A, 0xFFBD9560, 0xFF6C9EB9, 0xFFB98272, 0xFF69A487, 0xFF89A36F, 0xFFB3A07C, 0xFFC18264,
    0xFF9B86C1, 0xFF828FC2, 0xFFBF747C, 0xFF719EAE, 0xFF677E99, 0xFF74A7A4, 0xFF9F839E, 0xFFA49177,
)

internal fun agentEmojiBackground(index: Int): Brush {
    val base = Color(emojiTints[index.mod(emojiTints.size)])
    return Brush.verticalGradient(listOf(lerp(base, softHighlight, 0.46f), base).normalizeColorSpace())
}
