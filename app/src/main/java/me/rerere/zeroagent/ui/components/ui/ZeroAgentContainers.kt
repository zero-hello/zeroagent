package me.rerere.zeroagent.ui.components.ui

import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.WindowInsetsSides

import io.github.neoruaa.glasmio.glass.glassBackdropSource
import io.github.neoruaa.glasmio.glass.trackBackdropPosition

import me.rerere.zeroagent.ui.designsystem.glass.frostedTopEdge
import me.rerere.zeroagent.ui.designsystem.glass.ModalDim
import androidx.compose.foundation.shape.RoundedCornerShape

import com.kyant.capsule.ContinuousRoundedRectangle
import me.rerere.zeroagent.ui.designsystem.glass.LocalZeroToastSources
import me.rerere.zeroagent.ui.designsystem.glass.ZeroGlassSurface
import me.rerere.zeroagent.ui.designsystem.glass.GlassRole
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.graphicsLayer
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
import androidx.compose.material3.*
import io.github.neoruaa.glasmio.ui.GlasmioCard
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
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

/** Route chrome is hosted by Glasmio whenever its slots cover the route. */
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

    // The route transform is shared by the source and all Scaffold overlay slots. Screens
    // with their own full-page host (including chat) do not need an extra capture here.
    val hasChrome = topBar !== EmptyScaffoldSlot || bottomBar !== EmptyScaffoldSlot ||
        snackbarHost !== EmptyScaffoldSlot || floatingActionButton !== EmptyScaffoldSlot
    val ownsChrome = hasChrome && LocalZeroMenuHost.current == null
    // Prefer the native scaffold for regular routes. The extended Material slots are
    // required on routes whose FAB or snackbar has to participate in inset measurement.
    if (ownsChrome && floatingActionButton === EmptyScaffoldSlot && snackbarHost === EmptyScaffoldSlot) {
        val menus = remember { ZeroMenuHost() }
        val glass = LocalZeroGlassSettings.current.enabled
        val edge: @Composable (@Composable () -> Unit) -> Unit = { bar ->
            val source = io.github.neoruaa.glasmio.glass.LocalGlassBackdrop.current
            CompositionLocalProvider(LocalZeroGlassBackdrop provides source.takeIf { glass }) { bar() }
        }
        Box(modifier) {
            CompositionLocalProvider(LocalZeroMenuHost provides menus, LocalContentColor provides contentColor) {
                io.github.neoruaa.glasmio.scaffold.GlasmioScaffold(
                    topBar = { edge(topBar) }, bottomBar = { edge(bottomBar) },
                    containerColor = containerColor, contentWindowInsets = contentWindowInsets, edgeBlur = glass,
                ) { insets ->
                    val face = io.github.neoruaa.glasmio.glass.render.backdrops.rememberCanvasBackdrop(containerColor)
                    io.github.neoruaa.glasmio.glass.GlasmioBackdropProvider(face) {
                        CompositionLocalProvider(LocalZeroGlassBackdrop provides null) { content(insets) }
                    }
                }
                menus.Overlay()
            }
        }
        return
    }
    val shell: @Composable (@Composable (PaddingValues) -> Unit) -> Unit = { body ->
        MaterialScaffold(
            topBar = {
                if (topBar !== EmptyScaffoldSlot) {
                    val scheme = MaterialTheme.colorScheme
                    Box(Modifier.fillMaxWidth().frostedTopEdge()) {
                        MaterialTheme(colorScheme = remember(scheme) {
                            scheme.copy(surface = Color.Transparent, surfaceContainer = Color.Transparent,
                                surfaceContainerLow = Color.Transparent)
                        }) {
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
    Box(modifier) {
        if (!ownsChrome) {
            shell(content)
        } else {
            val menus = remember { ZeroMenuHost() }
            val source = io.github.neoruaa.glasmio.glass.render.backdrops.rememberLayerBackdrop()
            val active = source.takeIf { LocalZeroGlassSettings.current.enabled }
            CompositionLocalProvider(LocalZeroMenuHost provides menus, LocalZeroGlassBackdrop provides active) {
                io.github.neoruaa.glasmio.glass.GlasmioBackdropProvider(source) {
                    shell { insets ->
                        CompositionLocalProvider(LocalZeroGlassBackdrop provides null) {
                            val sample = if (active == null) Modifier else Modifier.glassBackdropSource(source).trackBackdropPosition(source)
                            Box(Modifier.fillMaxSize().then(sample).background(containerColor)) {
                                me.rerere.zeroagent.ui.designsystem.glass.ModalControlPlane(
                                    io.github.neoruaa.glasmio.glass.render.backdrops.rememberCanvasBackdrop(containerColor),
                                ) { CompositionLocalProvider(LocalZeroMenuHost provides menus) { content(insets) } }
                            }
                        }
                    }
                    LocalZeroToastSources.current?.Register()
                    menus.Overlay()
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
    border: BorderStroke? = null,
    content: @Composable ColumnScope.() -> Unit,
) = GlasmioCard(modifier = if (border == null) modifier else modifier.border(border, shape)) {
    Column(content = content)
}

@Composable
fun ZeroAgentCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = MaterialTheme.shapes.extraLarge,
    colors: CardColors = CardDefaults.cardColors(containerColor = me.rerere.zeroagent.ui.designsystem.ZeroTheme.colors.surface),
    elevation: CardElevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    border: BorderStroke? = null,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val framed = if (border == null) modifier else modifier.border(border, shape)
    GlasmioCard(
        modifier = if (enabled) framed else framed.semantics { disabled() },
        onClick = onClick.takeIf { enabled },
    ) { Column(content = content) }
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
    sheetState: io.github.neoruaa.glasmio.ui.GlasmioSheetState = io.github.neoruaa.glasmio.ui.rememberGlasmioSheetState(dragEnabled = true),
    sheetMaxWidth: Dp = BottomSheetDefaults.SheetMaxWidth,
    shape: Shape = MaterialTheme.shapes.large,
    containerColor: Color = ZeroTheme.colors.surface,
    contentColor: Color = if (containerColor == Color.Transparent) MaterialTheme.colorScheme.onSurface else contentColorFor(containerColor),
    tonalElevation: Dp = 0.dp,
    scrimColor: Color = BottomSheetDefaults.ScrimColor,
    dragHandle: @Composable (() -> Unit)? = { BottomSheetDefaults.DragHandle() },
    contentWindowInsets: @Composable () -> WindowInsets = { WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top) },
    properties: ModalBottomSheetProperties = ModalBottomSheetProperties(),
    borderOnContent: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val face = ZeroTheme.colors.surfaceElevated
    val source = LocalZeroGlassBackdrop.current ?: LocalZeroToastSources.current?.current
        ?: io.github.neoruaa.glasmio.glass.render.backdrops.rememberCanvasBackdrop(face)
    io.github.neoruaa.glasmio.ui.GlasmioBottomSheet(
        onDismissRequest = onDismissRequest, modifier = modifier, sheetState = sheetState,
        backdrop = source, title = "", fitContent = true,
        dismissOnBackPress = properties.shouldDismissOnBackPress,
        dismissOnClickOutside = properties.shouldDismissOnClickOutside,
        contentWindowInsets = contentWindowInsets,
        contentBackground = { Box(Modifier.matchParentSize().background(face)) },
    ) {
        val column = this
        me.rerere.zeroagent.ui.designsystem.glass.ModalControlPlane { column.content() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ZeroAgentFloatingToolSheet(
    onDismissRequest: () -> Unit,
    sheetState: io.github.neoruaa.glasmio.ui.GlasmioSheetState,
    content: @Composable ColumnScope.() -> Unit,
) {
    ZeroAgentModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        content = content,
    )
}
