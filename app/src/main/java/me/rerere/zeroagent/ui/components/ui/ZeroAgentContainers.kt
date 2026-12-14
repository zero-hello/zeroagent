package me.rerere.zeroagent.ui.components.ui

import me.rerere.zeroagent.ui.designsystem.glass.LocalZeroToastSources
import me.rerere.zeroagent.ui.designsystem.glass.LocalGlassSourceFrame
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.runtime.mutableStateOf
import me.rerere.zeroagent.ui.designsystem.glass.ZeroGlassSurface
import me.rerere.zeroagent.ui.designsystem.glass.GlassRole
import io.github.neoruaa.glasmio.glass.rememberCrossWindowBackdrop
import me.rerere.zeroagent.ui.designsystem.glass.LocalZeroStripHost
import me.rerere.zeroagent.ui.designsystem.glass.ZeroStripHost
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.graphicsLayer
import io.github.neoruaa.glasmio.glass.render.backdrops.layerBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberLayerBackdrop
import me.rerere.zeroagent.ui.designsystem.glass.LocalZeroGlassBackdrop
import me.rerere.zeroagent.ui.designsystem.glass.LocalZeroGlassSettings
import me.rerere.zeroagent.ui.designsystem.glass.LocalZeroMenuHost
import me.rerere.zeroagent.ui.designsystem.glass.ZeroMenuHost
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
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
    val page = if (ownsChrome && LocalZeroGlassSettings.current.enabled) rememberLayerBackdrop() else null
    val sourceFrame = if (ownsChrome) remember { mutableStateOf<LayoutCoordinates?>(null) } else null
    val menus = if (ownsChrome) remember { ZeroMenuHost() } else LocalZeroMenuHost.current
    val source = if (ownsChrome) page else LocalZeroGlassBackdrop.current
    val strips = if (ownsChrome) remember { ZeroStripHost() } else null
    CompositionLocalProvider(
        LocalMotionContainerClaimed provides true,
        LocalZeroMenuHost provides menus,
        LocalZeroGlassBackdrop provides source,
        LocalGlassSourceFrame provides (sourceFrame ?: LocalGlassSourceFrame.current),
    ) {
        Box(modifier.motionBounds(route).graphicsLayer { clip = false }) {
            MaterialScaffold(
                topBar = {
                    if (!ownsChrome || topBar === EmptyScaffoldSlot) topBar() else {
                        // Limit transparent Material tokens to the bar. Content cards, popups
                        // and the captured page retain the route's original color scheme.
                        val scheme = MaterialTheme.colorScheme
                        MaterialTheme(colorScheme = remember(scheme) {
                            scheme.copy(surface = Color.Transparent, surfaceContainer = Color.Transparent,
                                surfaceContainerLow = Color.Transparent)
                        }, content = topBar)
                    }
                },
                bottomBar = bottomBar,
                snackbarHost = snackbarHost,
                floatingActionButton = floatingActionButton,
                floatingActionButtonPosition = floatingActionButtonPosition,
                containerColor = containerColor, contentColor = contentColor,
                contentWindowInsets = contentWindowInsets,
            ) { insets ->
                if (!ownsChrome) content(insets) else {
                    CompositionLocalProvider(LocalZeroGlassBackdrop provides null, LocalZeroStripHost provides strips) {
                        val capture = if (page == null) Modifier else Modifier.onPlaced { sourceFrame?.value = it }.layerBackdrop(page, reuseContent = true)
                        Box(Modifier.fillMaxSize().then(capture).background(containerColor)) {
                            content(insets)
                        }
                    }
                }
            }
            strips?.Overlay()
            if (ownsChrome) menus?.Overlay()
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
    borderOnContent: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val outline = if (containerColor == Color.Transparent) Modifier
        else Modifier.border(1.dp, ZeroTheme.colors.borderSubtle, shape)
    val source = LocalZeroToastSources.current?.current ?: LocalZeroGlassBackdrop.current
    val popup = source?.let { rememberCrossWindowBackdrop(it) }
    MaterialBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = if (borderOnContent) modifier else modifier.then(outline),
        sheetState = sheetState, sheetMaxWidth = sheetMaxWidth, sheetGesturesEnabled = sheetGesturesEnabled,
        shape = shape, containerColor = containerColor,
        contentColor = if (contentColor == Color.Unspecified) MaterialTheme.colorScheme.onSurface else contentColor,
        tonalElevation = tonalElevation, scrimColor = scrimColor,
        dragHandle = dragHandle, contentWindowInsets = contentWindowInsets, properties = properties,
    ) {
        CompositionLocalProvider(LocalZeroStripHost provides null, LocalZeroGlassBackdrop provides popup) {
            if (borderOnContent) {
                Column(Modifier.fillMaxWidth().then(outline), content = content)
            } else {
                content()
            }
        }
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
        shape = RoundedCornerShape(24.dp),
        dragHandle = null,
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
        containerColor = Color.Transparent,
        scrimColor = Color.Transparent,
        content = {
            ZeroGlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), role = GlassRole.Menu) {
                Column(Modifier.fillMaxWidth(), content = content)
            }
        },
    )
}
