package me.rerere.zeroagent.ui.mochi

import androidx.compose.runtime.*
import androidx.compose.foundation.layout.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import ui.feice.mochi.theme.MochiTheme
import androidx.compose.material3.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.graphics.Shape
import ui.feice.mochi.basic.MochiSheet
import ui.feice.mochi.basic.MochiSheetDetent
import ui.feice.mochi.basic.MochiSheetState
import ui.feice.mochi.basic.rememberMochiSheetState
import ui.feice.mochi.basic.MochiSurface
import ui.feice.mochi.effect.glass.*
import ui.feice.mochi.theme.MochiMaterials
import ui.feice.mochi.theme.MochiMaterialsScope

private val EmptyScaffoldSlot: @Composable () -> Unit = {}
@Composable
fun RouteScaffold(
    modifier: Modifier = Modifier,
    topBar: @Composable () -> Unit = EmptyScaffoldSlot,
    bottomBar: @Composable () -> Unit = EmptyScaffoldSlot,
    snackbarHost: @Composable () -> Unit = EmptyScaffoldSlot,
    floatingActionButton: @Composable () -> Unit = EmptyScaffoldSlot,
    floatingActionButtonPosition: FabPosition = FabPosition.End,
    containerColor: Color = MaterialTheme.colorScheme.background,
    contentColor: Color = if (containerColor == Color.Transparent) MaterialTheme.colorScheme.onSurface else contentColorFor(containerColor),
    contentWindowInsets: WindowInsets = ScaffoldDefaults.contentWindowInsets,
    hasDock: Boolean = false,
    content: @Composable (PaddingValues) -> Unit,
) {
    val chrome = topBar !== EmptyScaffoldSlot || bottomBar !== EmptyScaffoldSlot || floatingActionButton !== EmptyScaffoldSlot
    val backdrop = if (chrome) rememberMochiBarBackdrop() else null
    val menus = remember { RouteMenus() }
    val exiting = LocalLeavingRoute.current
    DockSource(hasDock) { dock ->
        CompositionLocalProvider(LocalMenuHost provides menus, LocalMochiBackdrop provides backdrop.takeUnless { exiting }) {
            // AndroidX measures FAB, snackbar and safe-area slots in the same pass.
            androidx.compose.material3.Scaffold(
                modifier = modifier, topBar = topBar, bottomBar = bottomBar, snackbarHost = snackbarHost,
                floatingActionButton = floatingActionButton, floatingActionButtonPosition = floatingActionButtonPosition,
                containerColor = containerColor, contentColor = contentColor, contentWindowInsets = contentWindowInsets,
            ) { insets ->
                CompositionLocalProvider(LocalMochiBackdrop provides null) {
                    val top = if (topBar !== EmptyScaffoldSlot) insets.calculateTopPadding() else 0.dp
                    Box(Modifier.fillMaxSize().then(dock).mochiBackdropSource(backdrop).frostedContentEdge(top)) {
                        content(insets)
                    }
                }
            }
            if (!exiting) menus.Overlay()
        }
    }
}

@Composable
fun ContentCard(
    modifier: Modifier = Modifier,
    shape: Shape = MochiTheme.shapes.extraLarge,
    colors: CardColors = CardDefaults.cardColors(containerColor = me.rerere.zeroagent.ui.mochi.AppPalette.colors.surface),
    elevation: CardElevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    border: BorderStroke? = null,
    content: @Composable ColumnScope.() -> Unit,
) = ContentCard(onClick = null, modifier = modifier, shape = shape, colors = colors, elevation = elevation, border = border, content = content)

@Composable
fun ContentCard(
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = MochiTheme.shapes.extraLarge,
    colors: CardColors = CardDefaults.cardColors(containerColor = me.rerere.zeroagent.ui.mochi.AppPalette.colors.surface),
    elevation: CardElevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    border: BorderStroke? = null,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val framed = if (border == null) modifier else modifier.border(border, shape)
    MochiSurface(modifier = framed, enabled = enabled, shape = shape, color = colors.containerColor,
        contentColor = colors.contentColor, onClick = onClick?.takeIf { enabled }) {
        CompositionLocalProvider(LocalContentColor provides colors.contentColor) { Column(content = content) }
    }
}

@Composable
fun OutlinedContentCard(
    modifier: Modifier = Modifier, shape: Shape = MochiTheme.shapes.extraLarge,
    colors: CardColors = CardDefaults.outlinedCardColors(containerColor = me.rerere.zeroagent.ui.mochi.AppPalette.colors.surface), elevation: CardElevation = CardDefaults.outlinedCardElevation(),
    border: BorderStroke = CardDefaults.outlinedCardBorder(), content: @Composable ColumnScope.() -> Unit,
) = ContentCard(modifier, shape, colors, elevation, border, content)

@Composable
fun OutlinedContentCard(
    onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    shape: Shape = MochiTheme.shapes.extraLarge, colors: CardColors = CardDefaults.outlinedCardColors(containerColor = me.rerere.zeroagent.ui.mochi.AppPalette.colors.surface),
    elevation: CardElevation = CardDefaults.outlinedCardElevation(), border: BorderStroke = CardDefaults.outlinedCardBorder(enabled),
    interactionSource: MutableInteractionSource? = null, content: @Composable ColumnScope.() -> Unit,
) = ContentCard(onClick, modifier, enabled, shape, colors, elevation, border, interactionSource, content)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContentSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: ui.feice.mochi.basic.MochiSheetState = ui.feice.mochi.basic.rememberMochiSheetState(detents = listOf(ui.feice.mochi.basic.MochiSheetDetent.Large)),
    sheetMaxWidth: Dp = BottomSheetDefaults.SheetMaxWidth,
    shape: Shape = MochiTheme.shapes.large,
    containerColor: Color = AppPalette.colors.surface,
    contentColor: Color = if (containerColor == Color.Transparent) MaterialTheme.colorScheme.onSurface else contentColorFor(containerColor),
    tonalElevation: Dp = 0.dp,
    scrimColor: Color = BottomSheetDefaults.ScrimColor,
    dragHandle: @Composable (() -> Unit)? = { BottomSheetDefaults.DragHandle() },
    contentWindowInsets: @Composable () -> WindowInsets = { WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top) },
    properties: ModalBottomSheetProperties = ModalBottomSheetProperties(),
    borderOnContent: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    // Keep drag/back/outside dismissal disabled while the installer owns the request.
    if (!properties.shouldDismissOnBackPress || !properties.shouldDismissOnClickOutside) {
        ActionDialog(onDismissRequest = onDismissRequest, properties = androidx.compose.ui.window.DialogProperties(
            dismissOnBackPress = properties.shouldDismissOnBackPress, dismissOnClickOutside = properties.shouldDismissOnClickOutside,
        )) { Column(modifier.navigationBarsPadding(), content = content) }
        return
    }
    LaunchedEffect(sheetState) { sheetState.show() }
    // The sheet's surface is solid; controls inside inherit the application's frosted material.
    val materials = MochiTheme.materials
    MochiMaterialsScope(MochiMaterials()) {
        MochiSheet(state = sheetState, modifier = modifier, onDismiss = onDismissRequest,
            color = if (containerColor.alpha == 1f) containerColor else MochiTheme.colorScheme.surfaceContainer,
            grabber = dragHandle != null) {
            MochiMaterialsScope(materials) {
                CompositionLocalProvider(LocalContentColor provides contentColor, LocalMochiBackdrop provides null) {
                    Column(Modifier.fillMaxWidth().windowInsetsPadding(contentWindowInsets().only(WindowInsetsSides.Horizontal))
                        .navigationBarsPadding().imePadding().padding(bottom = 12.dp), content = content)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToolSheet(
    onDismissRequest: () -> Unit,
    sheetState: ui.feice.mochi.basic.MochiSheetState,
    content: @Composable ColumnScope.() -> Unit,
) {
    ContentSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        content = content,
    )
}
