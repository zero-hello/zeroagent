package me.rerere.zeroagent.ui.mochi

import androidx.compose.runtime.*
import androidx.compose.foundation.layout.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import ui.feice.mochi.theme.MochiTheme
import android.os.Build
import androidx.compose.foundation.combinedClickable
import ui.feice.mochi.effect.mask.mochiScrollEdgeBlur
import ui.feice.mochi.navigation.mochiScrollEdgeFade
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalView
import ui.feice.mochi.effect.glass.*
import ui.feice.mochi.shape.MochiCapsule
import ui.feice.mochi.basic.MochiSurface
import ui.feice.mochi.basic.MochiFloatingToolbar
import me.rerere.zeroagent.ui.display.supportsWaterHdr
import me.rerere.zeroagent.ui.display.supportsZeroHdr

internal val LocalLeavingRoute = staticCompositionLocalOf { false }
internal val ModalDim = Color(0x9914161B)
internal fun displayTier(sdk: Int): Int = when { sdk < 31 -> 0; sdk < 33 -> 1; sdk < 35 -> 2; sdk < 36 -> 3; else -> 4 }
internal val LocalHdrPreference = staticCompositionLocalOf { false }
@Composable
internal fun zeroGlassHdrActive() = LocalHdrPreference.current &&
    supportsZeroHdr(Build.VERSION.SDK_INT, LocalView.current.display.supportsWaterHdr())

/** The sampled subtree never inherits its own recorder. No source crosses a route or a window. */
@Composable
fun RouteLayers(
    modifier: Modifier = Modifier, sampledContentClipped: Boolean = false, hasDock: Boolean = false,
    topEdge: Dp = 0.dp,
    sampledContent: @Composable BoxScope.() -> Unit, overlayContent: @Composable BoxScope.() -> Unit,
) {
    val menus = remember { RouteMenus() }
    val source = rememberMochiBarBackdrop()
    val leaving = LocalLeavingRoute.current
    DockSource(hasDock) { dock ->
        CompositionLocalProvider(LocalMenuHost provides menus) {
            Box(modifier) {
                val scope = this
                CompositionLocalProvider(LocalMochiBackdrop provides null) {
                    val bounds = if (sampledContentClipped) Modifier.clipToBounds() else Modifier
                    Box(Modifier.matchParentSize().then(bounds).then(dock).mochiBackdropSource(source)
                        .frostedContentEdge(topEdge), content = sampledContent)
                }
                CompositionLocalProvider(LocalMochiBackdrop provides source.takeUnless { leaving }) { scope.overlayContent() }
                if (!leaving) menus.Overlay()
            }
        }
    }
}

enum class PanelKind { Header, Button, Composer, Menu, Card }

@Composable
fun RoutePanel(
    modifier: Modifier = Modifier, shape: Shape = MochiCapsule, contentAlignment: Alignment = Alignment.Center,
    role: PanelKind = PanelKind.Header, enabled: Boolean = true, onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null, content: @Composable BoxScope.() -> Unit,
) {
    val clickable = if (onClick == null && onLongClick == null) modifier else modifier.combinedClickable(
        enabled = enabled, onLongClick = onLongClick, onClick = { onClick?.invoke() },
    )
    if (role == PanelKind.Card || !MochiTheme.materials.anyGlass) {
        MochiSurface(modifier = clickable, shape = shape) { Box(contentAlignment = contentAlignment, content = content) }
    } else {
        MochiGlassSurface(modifier = clickable, contentAlignment = contentAlignment,
            cornerRadius = if (shape == MochiCapsule && role != PanelKind.Menu) null else 24.dp,
            material = if (role == PanelKind.Menu) MochiTheme.materials.menuGlass else MochiTheme.materials.controlGlass,
            content = content)
    }
}

@Composable
internal fun ActionDock(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Box(modifier.fillMaxWidth().imePadding(), contentAlignment = Alignment.BottomCenter) {
        MochiFloatingToolbar(content = content)
    }
}

@Composable
internal fun Modifier.frostedTopEdge(): Modifier = mochiScrollEdgeFade(MochiTheme.colorScheme.background)

@Composable
internal fun Modifier.frostedContentEdge(top: Dp): Modifier =
    if (top > 0.dp && MochiTheme.materials.anyGlass) mochiScrollEdgeBlur(top) else this
