package me.rerere.zeroagent.ui.components.ui

import ui.feice.mochi.basic.MochiSurface
import ui.feice.mochi.shape.MochiCapsule

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp

@Composable
fun ToggleSurface(
    checked: Boolean,
    modifier: Modifier = Modifier,
    shape: Shape = MochiCapsule,
    onClick: () -> Unit = {},
    content: @Composable () -> Unit
) {
    val contentColor =
        if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
    MochiSurface(
        onClick = onClick,
        color = Color.Transparent,
        contentColor = contentColor,
        modifier = modifier.semantics {
            toggleableState = ToggleableState(checked)
        },
        shape = shape,
    ) {
        ProvideTextStyle(MaterialTheme.typography.labelLarge) {
            content()
        }
    }
}
