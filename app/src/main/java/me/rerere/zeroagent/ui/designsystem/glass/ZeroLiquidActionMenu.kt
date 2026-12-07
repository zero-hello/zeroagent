package me.rerere.zeroagent.ui.designsystem.glass

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.neoruaa.glasmio.core.GlassAppearance
import io.github.neoruaa.glasmio.core.GlassColors
import io.github.neoruaa.glasmio.core.LocalGlassAppearance
import io.github.neoruaa.glasmio.core.LocalGlassColors
import io.github.neoruaa.glasmio.glass.GlassSurface
import io.github.neoruaa.glasmio.glass.render.backdrops.emptyBackdrop
import io.github.neoruaa.glasmio.ui.GlasmioMenu
import io.github.neoruaa.glasmio.ui.GlasmioMenuItem
import me.rerere.zeroagent.ui.designsystem.ZeroTheme

internal class ZeroLiquidMenuAction(
    val title: String,
    val icon: ImageVector,
    val destructive: Boolean = false,
    val onClick: () -> Unit,
)

/** Keeps the live backdrop on the anchor and uses a readable surface for the popup morph. */
@Composable
internal fun ZeroLiquidActionMenu(
    icon: ImageVector,
    description: String,
    actions: List<ZeroLiquidMenuAction>,
    modifier: Modifier = Modifier,
    anchorModifier: Modifier = Modifier,
) {
    val settings = LocalZeroGlassSettings.current
    val backdrop = LocalZeroGlassBackdrop.current
    val colors = ZeroTheme.colors
    var expanded by remember { mutableStateOf(false) }
    if (backdrop == null || !settings.enabled || !LocalView.current.isHardwareAccelerated) {
        Box(modifier) {
            ZeroGlassSurface {
                IconButton(onClick = { expanded = true }, modifier = anchorModifier) { Icon(icon, description) }
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                actions.forEach { action ->
                    val tint = if (action.destructive) colors.destructive else colors.textPrimary
                    DropdownMenuItem(
                        text = { Text(action.title, color = tint) },
                        leadingIcon = { Icon(action.icon, null, tint = tint) },
                        onClick = {
                            expanded = false
                            action.onClick()
                        },
                    )
                }
            }
        }
        return
    }

    // The popup lives in a separate window. Keep the route capture in its own window
    // so the menu cannot draw an unmasked copy of the page behind its actions.
    val menuBackdrop = emptyBackdrop()
    var pendingAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    val glassColors = remember(colors) {
        GlassColors(
            isDark = colors.surface.luminance() < 0.5f,
            accent = colors.accentOlive,
            content = colors.textPrimary,
            secondaryContent = colors.textSecondary,
            container = colors.surfaceElevated,
            prominentContainer = colors.surfacePressed,
            subtleStroke = colors.borderSubtle,
            groupedBackground = colors.background,
            elevatedBackground = colors.surfaceElevated,
            separator = colors.borderSubtle,
            tertiaryContent = colors.textMuted,
            destructive = colors.destructive,
        )
    }
    CompositionLocalProvider(
        LocalGlassColors provides glassColors,
        LocalGlassAppearance provides GlassAppearance(
            reduceTransparency = true,
        ),
    ) {
        GlasmioMenu(
            expanded = expanded,
            onExpandedChange = { next -> if (!next || pendingAction == null) expanded = next },
            itemCount = actions.size,
            modifier = modifier,
            backdrop = menuBackdrop,
            exportChildBackdrop = false,
            onClosed = {
                val action = pendingAction
                pendingAction = null
                action?.invoke()
            },
            anchor = { open ->
                GlassSurface(
                    modifier = anchorModifier.size(48.dp).semantics {
                        contentDescription = description
                        role = Role.Button
                    },
                    backdrop = backdrop,
                    shape = CircleShape,
                    onClick = open,
                ) { Icon(icon, null, Modifier.size(22.dp), tint = colors.textPrimary) }
            },
        ) { childBackdrop, close ->
            actions.forEach { action ->
                GlasmioMenuItem(
                    title = action.title,
                    destructive = action.destructive,
                    backdrop = childBackdrop,
                    icon = {
                        Icon(
                            action.icon,
                            null,
                            Modifier.size(20.dp),
                            tint = if (action.destructive) colors.destructive else colors.textPrimary,
                        )
                    },
                    onClick = {
                        if (pendingAction == null) {
                            pendingAction = action.onClick
                            close()
                        }
                    },
                )
            }
        }
    }
}
