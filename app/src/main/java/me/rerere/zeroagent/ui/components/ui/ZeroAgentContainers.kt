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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.drawWithCache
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.*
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
                            val shade = if (containerColor.alpha > 0f) containerColor else scheme.background
                            Box(Modifier.drawWithCache {
                                val fade = Brush.verticalGradient(0f to shade, .76f to shade.copy(alpha = .97f),
                                    1f to shade.copy(alpha = 0f), endY = size.height + 10.dp.toPx())
                                onDrawBehind { drawRect(fade, size = size.copy(height = size.height + 10.dp.toPx())) }
                            }) { topBar() }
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
    // Material positions the sheet from the top of the available viewport using its own anchors.
    GlassModal(onDismissRequest, alignment = Alignment.TopCenter, sheet = true,
        outside = properties.shouldDismissOnClickOutside, back = properties.shouldDismissOnBackPress,
        scrim = .52f) {
        LaunchedEffect(sheetState) { if (!sheetState.isVisible) sheetState.show() }
        BottomSheet(
            state = sheetState, onDismissRequest = onDismissRequest, modifier = modifier,
            gesturesEnabled = sheetGesturesEnabled, backHandlerEnabled = false,
            maxWidth = sheetMaxWidth, containerColor = Color.Transparent,
            shape = androidx.compose.ui.graphics.RectangleShape, tonalElevation = 0.dp, shadowElevation = 0.dp,
            contentColor = if (contentColor == Color.Unspecified) MaterialTheme.colorScheme.onSurface else contentColor,
            dragHandle = null, contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
        ) {
            ZeroGlassSurface(Modifier.fillMaxWidth(), shape = shape, role = GlassRole.Panel) {
                Column(Modifier.fillMaxWidth().windowInsetsPadding(contentWindowInsets())) {
                    if (dragHandle != null) Box(Modifier.align(Alignment.CenterHorizontally)) { dragHandle() }
                    content()
                }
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
        shape = ContinuousRoundedRectangle(24.dp), dragHandle = null, content = content,
    )
}
