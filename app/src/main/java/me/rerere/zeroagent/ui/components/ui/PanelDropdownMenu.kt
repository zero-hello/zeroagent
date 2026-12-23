package me.rerere.zeroagent.ui.components.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.MenuDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import me.rerere.zeroagent.ui.designsystem.glass.ModalControlPlane

@Composable
internal fun PanelDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = MenuDefaults.containerColor,
    tonalElevation: Dp = 0.dp,
    shadowElevation: Dp = 4.dp,
    border: BorderStroke? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    DropdownMenu(expanded, onDismissRequest, modifier = modifier,
        containerColor = containerColor, tonalElevation = tonalElevation, shadowElevation = shadowElevation,
        border = border) {
        val column = this
        ModalControlPlane { column.content() }
    }
}
