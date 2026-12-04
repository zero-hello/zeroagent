package me.rerere.zeroagent.ui.components.nav

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import me.rerere.zeroagent.R
import me.rerere.zeroagent.ui.context.LocalNavController
import me.rerere.zeroagent.ui.designsystem.ZeroIcons
import me.rerere.zeroagent.ui.designsystem.ZeroTheme
import me.rerere.zeroagent.ui.motion.pressScale
import me.rerere.zeroagent.ui.theme.LocalDarkMode

@Composable
fun BackButton(modifier: Modifier = Modifier, onBack: (() -> Unit)? = null) {
    val back = onBack ?: LocalNavController.current::popBackStack
    val interactions = remember { MutableInteractionSource() }
    val colors = ZeroTheme.colors
    val outline = if (LocalDarkMode.current) Color(0xFF2A2A2A) else colors.borderSubtle
    Box(
        modifier.size(48.dp).clickable(interactions, indication = null, role = Role.Button, onClick = back),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(42.dp).pressScale(interactions)
                .background(colors.surfaceElevated, CircleShape)
                .border(1.dp, outline, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(ZeroIcons.Back, stringResource(R.string.back), Modifier.size(22.dp), tint = colors.textPrimary)
        }
    }
}
