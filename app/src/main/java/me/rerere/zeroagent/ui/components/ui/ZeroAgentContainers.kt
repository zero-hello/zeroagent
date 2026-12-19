package me.rerere.zeroagent.ui.components.ui

import com.kyant.capsule.ContinuousRoundedRectangle
import io.github.neoruaa.glasmio.scaffold.GlasmioBackdropHost
import me.rerere.zeroagent.ui.designsystem.glass.LocalZeroToastSources
import me.rerere.zeroagent.ui.designsystem.glass.ZeroGlassSurface
import me.rerere.zeroagent.ui.designsystem.glass.GlassRole
import io.github.neoruaa.glasmio.glass.rememberCrossWindowBackdrop
import me.rerere.zeroagent.ui.designsystem.glass.LocalZeroStripHost
import me.rerere.zeroagent.ui.designsystem.glass.ZeroStripHost
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.graphicsLayer
import me.rerere.zeroagent.ui.designsystem.glass.LocalZeroGlassBackdrop
import me.rerere.zeroagent.ui.designsystem.glass.LocalZeroGlassSettings
import me.rerere.zeroagent.ui.designsystem.glass.LocalZeroMenuHost
import me.rerere.zeroagent.ui.designsystem.glass.ZeroMenuHost
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalView
import me.rerere.zeroagent.ui.designsystem.glass.InsideGlassSurface
import me.rerere.zeroagent.ui.designsystem.ZeroTheme
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.*
import androidx.compose.material3.Card as MaterialCard
import androidx.compose.material3.ModalBottomSheet as MaterialBottomSheet
import androidx.compose.material3.Scaffold as MaterialScaffold
import me.rerere.zeroagent.ui.motion.*
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private val EmptyScaffoldSlot: @Composable () -> Unit = {}

/** Shared Material surfaces preserve official layout, motion, gestures and accessibility. */
@Composable
fun ZeroAgentScaffold(
    modifier: Modifier = Modifier,
    topBar: @Composable () -> Unit = EmptyScaffoldSlot,
    bottomBar: @Composable () -> Unit = EmptyScaffoldSlot,
    snackbarHost: @Composable () -> Unit = EmptyScaffoldSlot,
    floatingActionButton: @Composable () -> Unit = EmptyScaffoldSlot,
    floatingActionButtonPosition: FabPosition = FabPosition.End,
    containerColor: Color = MaterialTheme.colorScheme.background,
    contentColor: Color = if (containerColor == Color.Transparent) MaterialTheme.colorScheme.onSurface else contentColorFor(containerColor),
    contentWindowInsets: WindowInsets = ScaffoldDefaults.contentWindowInsets,
    content: @Composable (PaddingValues) -> Unit,
) {

    val route = if (LocalMotionContainerClaimed.current) null else LocalMotionRoute.current
    // The route transform is shared by the source and all Scaffold overlay slots. Screens
    // with their own full-page host (including chat) do not need an extra capture here.
    val hasChrome = topBar !== EmptyScaffoldSlot || bottomBar !== EmptyScaffoldSlot ||
        snackbarHost !== EmptyScaffoldSlot || floatingActionButton !== EmptyScaffoldSlot
    val ownsChrome = hasChrome && LocalZeroMenuHost.current == null
    val chromeActions = remember { ZeroStripHost() }
    val shell: @Composable (@Composable (PaddingValues) -> Unit) -> Unit = { body ->
        MaterialScaffold(
            topBar = {
                if (!ownsChrome || topBar === EmptyScaffoldSlot) topBar() else {
                    val scheme = MaterialTheme.colorScheme
                    MaterialTheme(colorScheme = remember(scheme) {
                        scheme.copy(surface = Color.Transparent, surfaceContainer = Color.Transparent,
                            surfaceContainerLow = Color.Transparent)
                    }) {
                        // Material clips its collapsing title row. Keep the hit targets there,
                        // but render their glass faces in the page foreground.
                        CompositionLocalProvider(LocalZeroGlassBackdrop provides null, LocalZeroStripHost provides chromeActions) {
                            topBar()
                        }
                    }
                }
            },
            bottomBar = bottomBar,
            snackbarHost = snackbarHost,
            floatingActionButton = floatingActionButton,
            floatingActionButtonPosition = floatingActionButtonPosition,
            containerColor = containerColor, contentColor = contentColor,
            contentWindowInsets = contentWindowInsets, content = body,
        )
    }
    CompositionLocalProvider(LocalMotionContainerClaimed provides true) {
        Box(modifier.motionBounds(route).graphicsLayer { clip = false }) {
            if (!ownsChrome) {
                shell(content)
            } else {
                val menus = remember { ZeroMenuHost() }
                val strips = remember { ZeroStripHost() }
                CompositionLocalProvider(LocalZeroMenuHost provides menus) {
                    GlasmioBackdropHost<PaddingValues>(
                        sampledContent = { insets ->
                            CompositionLocalProvider(LocalZeroGlassBackdrop provides null, LocalZeroStripHost provides strips) {
                                Box(Modifier.fillMaxSize().background(containerColor)) { content(insets) }
                            }
                        },
                        overlayContent = { source, body ->
                            val active = if (LocalZeroGlassSettings.current.enabled) source else null
                            CompositionLocalProvider(LocalZeroGlassBackdrop provides active, LocalZeroStripHost provides null) {
                                shell(body)
                                LocalZeroToastSources.current?.Register()
                                strips.Overlay()
                                chromeActions.Overlay()
                                menus.Overlay()
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
fun ZeroAgentCard(
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.extraLarge,
    colors: CardColors = CardDefaults.cardColors(containerColor = me.rerere.zeroagent.ui.designsystem.ZeroTheme.colors.surface),
    elevation: CardElevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    border: BorderStroke? = BorderStroke(1.dp, me.rerere.zeroagent.ui.designsystem.ZeroTheme.colors.borderSubtle),
    content: @Composable ColumnScope.() -> Unit,
) = MaterialCard(
    modifier = modifier,
    shape = shape, colors = colors, elevation = elevation, border = border, content = content,
)

@Composable
fun ZeroAgentCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = MaterialTheme.shapes.extraLarge,
    colors: CardColors = CardDefaults.cardColors(containerColor = me.rerere.zeroagent.ui.designsystem.ZeroTheme.colors.surface),
    elevation: CardElevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    border: BorderStroke? = BorderStroke(1.dp, me.rerere.zeroagent.ui.designsystem.ZeroTheme.colors.borderSubtle),
    interactionSource: MutableInteractionSource? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val interactions = interactionSource ?: remember { MutableInteractionSource() }
    MaterialCard(onClick = onClick, modifier = modifier.pressScale(interactions, enabled),
        enabled = enabled, shape = shape, colors = colors, elevation = elevation,
        border = border, interactionSource = interactions, content = content)
}

@Composable
fun ZeroAgentOutlinedCard(
    modifier: Modifier = Modifier, shape: Shape = MaterialTheme.shapes.extraLarge,
    colors: CardColors = CardDefaults.outlinedCardColors(containerColor = me.rerere.zeroagent.ui.designsystem.ZeroTheme.colors.surface), elevation: CardElevation = CardDefaults.outlinedCardElevation(),
    border: BorderStroke = CardDefaults.outlinedCardBorder(), content: @Composable ColumnScope.() -> Unit,
) = ZeroAgentCard(modifier, shape, colors, elevation, border, content)

@Composable
fun ZeroAgentOutlinedCard(
    onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    shape: Shape = MaterialTheme.shapes.extraLarge, colors: CardColors = CardDefaults.outlinedCardColors(containerColor = me.rerere.zeroagent.ui.designsystem.ZeroTheme.colors.surface),
    elevation: CardElevation = CardDefaults.outlinedCardElevation(), border: BorderStroke = CardDefaults.outlinedCardBorder(enabled),
    interactionSource: MutableInteractionSource? = null, content: @Composable ColumnScope.() -> Unit,
) = ZeroAgentCard(onClick, modifier, enabled, shape, colors, elevation, border, interactionSource, content)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ZeroAgentModalBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden),
    sheetMaxWidth: Dp = BottomSheetDefaults.SheetMaxWidth,
    sheetGesturesEnabled: Boolean = true,
    shape: Shape = MaterialTheme.shapes.large,
    containerColor: Color = ZeroTheme.colors.surface,
    contentColor: Color = if (containerColor == Color.Transparent) MaterialTheme.colorScheme.onSurface else contentColorFor(containerColor),
    tonalElevation: Dp = 0.dp,
    scrimColor: Color = BottomSheetDefaults.ScrimColor,
    dragHandle: @Composable (() -> Unit)? = { BottomSheetDefaults.DragHandle() },
    contentWindowInsets: @Composable () -> WindowInsets = { WindowInsets.safeDrawing },
    properties: ModalBottomSheetProperties = ModalBottomSheetProperties(),
    content: @Composable ColumnScope.() -> Unit,
) {
    val popup = rememberPopupGlassSource()
    val glass = popup != null && containerColor == ZeroTheme.colors.surface
    MaterialBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        sheetState = sheetState, sheetMaxWidth = sheetMaxWidth, sheetGesturesEnabled = sheetGesturesEnabled,
        shape = shape, containerColor = if (glass) Color.Transparent else containerColor,
        contentColor = if (contentColor == Color.Unspecified) MaterialTheme.colorScheme.onSurface else contentColor,
        tonalElevation = tonalElevation, scrimColor = scrimColor,
        dragHandle = if (glass) null else dragHandle, contentWindowInsets = contentWindowInsets, properties = properties,
    ) {
        ZeroWindowMotion(sheet = true)
        // Material applies offsets, insets and predictive-back transforms to the sheet.
        // A border on its caller modifier stays at the old bounds and crosses the last row.
        PopupGlassScope(popup) {
            if (glass) {
                PopupGlassBody(shape, containerColor) {
                    Column(Modifier.fillMaxWidth()) {
                        if (dragHandle != null) Box(Modifier.align(Alignment.CenterHorizontally)) { dragHandle() }
                        content()
                    }
                }
            } else content()
        }
    }
}

/** A popup owns its hit targets. Only the originating page's recorded content crosses windows. */
@Composable
internal fun rememberPopupGlassSource(): io.github.neoruaa.glasmio.glass.render.Backdrop? {
    if (!LocalZeroGlassSettings.current.enabled || !LocalView.current.isHardwareAccelerated) return null
    val source = LocalZeroToastSources.current?.current ?: LocalZeroGlassBackdrop.current ?: return null
    return rememberCrossWindowBackdrop(source)
}

@Composable
internal fun PopupGlassScope(
    source: io.github.neoruaa.glasmio.glass.render.Backdrop?,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalZeroStripHost provides null, LocalZeroMenuHost provides null,
        InsideGlassSurface provides false, LocalZeroGlassBackdrop provides source,
        content = content,
    )
}

@Composable
internal fun PopupGlassBody(shape: Shape, color: Color, content: @Composable () -> Unit) {
    val strength = LocalZeroGlassSettings.current.resolvedIntensity
    ZeroGlassSurface(shape = shape, role = GlassRole.Menu) {
        // Keep text legible over the source page without covering the refracting surface.
        Box(Modifier.background(color.copy(alpha = .88f - .12f * strength), shape)) { content() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ZeroAgentFloatingToolSheet(
    onDismissRequest: () -> Unit,
    sheetState: SheetState,
    content: @Composable ColumnScope.() -> Unit,
) {
    ZeroAgentModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 12.dp, vertical = 8.dp),
        shape = ContinuousRoundedRectangle(24.dp),
        dragHandle = null,
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
        containerColor = Color.Transparent,
        scrimColor = Color.Transparent,
        content = {
            ZeroGlassSurface(Modifier.fillMaxWidth(), shape = ContinuousRoundedRectangle(24.dp), role = GlassRole.Menu) {
                Column(Modifier.fillMaxWidth(), content = content)
            }
        },
    )
}
