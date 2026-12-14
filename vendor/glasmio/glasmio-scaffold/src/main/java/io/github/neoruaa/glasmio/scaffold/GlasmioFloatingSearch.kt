// Adapted by ZeroAgent: retain trailing navigation and floating search controls.
package io.github.neoruaa.glasmio.scaffold

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import io.github.neoruaa.glasmio.glass.render.Backdrop
import io.github.neoruaa.glasmio.core.LocalGlassColors
import io.github.neoruaa.glasmio.glass.GlassSurfaceStyle
import io.github.neoruaa.glasmio.glass.BottomNavigationContact
import io.github.neoruaa.glasmio.glass.LocalBottomControlContact
import io.github.neoruaa.glasmio.glass.LocalBottomControlContactMemberActive
import io.github.neoruaa.glasmio.glass.LocalGlassBackdrop
import io.github.neoruaa.glasmio.icons.SfIcon
import io.github.neoruaa.glasmio.icons.SfSymbol
import io.github.neoruaa.glasmio.ui.CompactBottomControlIconSize
import io.github.neoruaa.glasmio.ui.CompactBottomControlSize
import io.github.neoruaa.glasmio.ui.GlasmioIconButton
import io.github.neoruaa.glasmio.ui.GlasmioNavigationBar
import io.github.neoruaa.glasmio.ui.GlasmioTabItem
import io.github.neoruaa.glasmio.ui.NavigationBarSurfaceHeight
import kotlin.math.roundToInt

/**
 * A navigation item can share the main capsule or occupy its own trailing capsule.
 * Selection and actions keep the same keys in both presentations. The host owns routes,
 * search state and outer window insets; [onItemBoundsChanged] reports actual window pixels.
 */
@Composable
fun <T> GlasmioNavigationBarWithTrailingItem(
    items: List<GlasmioTabItem<T>>,
    trailingItem: GlasmioTabItem<T>,
    selectedKey: T,
    onSelected: (T) -> Unit,
    onExpand: () -> Unit,
    compactProgress: State<Float>,
    modifier: Modifier = Modifier,
    detachTrailingItem: Boolean = true,
    compactSize: Dp = CompactBottomControlSize,
    backdrop: Backdrop = LocalGlassBackdrop.current,
    onItemBoundsChanged: ((T, Rect) -> Unit)? = null,
) = GlasmioNavigationBarWithTrailingItem(
    items, trailingItem, selectedKey, onSelected, onReselect = null, onExpand, compactProgress,
    modifier, detachTrailingItem, compactSize, backdrop, onItemBoundsChanged,
)

/** [onReselect] observes a tap on the already selected navigation tab. */
@Composable
fun <T> GlasmioNavigationBarWithTrailingItem(
    items: List<GlasmioTabItem<T>>,
    trailingItem: GlasmioTabItem<T>,
    selectedKey: T,
    onSelected: (T) -> Unit,
    onReselect: ((T) -> Unit)?,
    onExpand: () -> Unit,
    compactProgress: State<Float>,
    modifier: Modifier = Modifier,
    detachTrailingItem: Boolean = true,
    compactSize: Dp = CompactBottomControlSize,
    backdrop: Backdrop = LocalGlassBackdrop.current,
    onItemBoundsChanged: ((T, Rect) -> Unit)? = null,
) {
    require(items.isNotEmpty()) { "At least one main navigation item is required." }
    require(items.none { it.key == trailingItem.key }) { "The trailing item key must be unique." }
    val mainItems = remember(items, trailingItem, detachTrailingItem) {
        if (detachTrailingItem) items else items + trailingItem
    }
    val auxiliaryActive = remember(compactProgress, detachTrailingItem) {
        derivedStateOf { detachTrailingItem || compactProgress.value > 0f }
    }
    val auxiliaryContactActive = remember(auxiliaryActive) { { auxiliaryActive.value } }
    val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
    var hostOrigin by remember { mutableStateOf(Offset.Zero) }
    var sourceIconBounds by remember { mutableStateOf<Rect?>(null) }
    val sourceIconCenter = remember { derivedStateOf { sourceIconBounds?.center?.minus(hostOrigin) } }
    BottomNavigationContact(
        backdrop = backdrop,
        modifier = modifier,
        mergedProgress = if (detachTrailingItem) null else compactProgress,
    ) {
        // UIKit retains the auxiliary identity in both targets. The expanded merged
        // target contributes only its main-row item; its auxiliary is an unplaced dummy.
        Layout(
            modifier = Modifier.weight(1f).onGloballyPositioned { hostOrigin = it.positionInWindow() },
            content = {
                GlasmioNavigationBar(
                    items = mainItems,
                    selectedKey = selectedKey,
                    onSelected = onSelected,
                    onReselect = onReselect,
                    onExpand = onExpand,
                    compactProgress = compactProgress,
                    compactSize = compactSize,
                    backdrop = backdrop,
                    modifier = Modifier.zIndex(1f),
                    compactItem = if (!detachTrailingItem && selectedKey == trailingItem.key) items.first() else null,
                    onItemBoundsChanged = { key, bounds ->
                        if (key != trailingItem.key || detachTrailingItem || compactProgress.value <= 0f) {
                            onItemBoundsChanged?.invoke(key, bounds)
                        }
                    },
                    onItemIconBoundsChanged = { key, bounds ->
                        if (key == trailingItem.key && compactProgress.value <= 0f) sourceIconBounds = bounds
                    },
                )
                CompositionLocalProvider(LocalBottomControlContactMemberActive provides auxiliaryContactActive) {
                    FloatingNavigationControl(
                        compactProgress = compactProgress,
                        onClick = { onSelected(trailingItem.key) },
                        backdrop = backdrop,
                        compactSize = compactSize,
                        modifier = Modifier.zIndex(2f).graphicsLayer {
                            alpha = if (detachTrailingItem) 1f else compactProgress.value.coerceIn(0f, 1f)
                        },
                        itemSelected = trailingItem.key == selectedKey,
                        itemActive = auxiliaryActive.value,
                        itemContentDescription = trailingItem.contentDescription,
                        onBoundsChanged = { bounds -> onItemBoundsChanged?.invoke(trailingItem.key, bounds) },
                    ) {
                        SfIcon(
                            trailingItem.symbol,
                            contentDescription = trailingItem.contentDescription,
                            tint = LocalGlassColors.current.let { if (trailingItem.key == selectedKey) it.accent else it.content },
                            size = CompactBottomControlIconSize,
                            fontSize = 16.sp,
                            weight = FontWeight.Medium,
                            fontFeatureSettings = "'ss16' 1",
                            fitGlyphToBounds = false,
                            modifier = Modifier.graphicsLayer {
                                if (!detachTrailingItem) {
                                    translationY = ((sourceIconCenter.value?.y ?: size.height / 2f) -
                                        NavigationBarSurfaceHeight.toPx() / 2f) * (1f - compactProgress.value)
                                }
                            },
                        )
                    }
                }
            },
        ) { measurables, constraints ->
            val width = constraints.maxWidth
            val height = NavigationBarSurfaceHeight.roundToPx()
            val auxiliaryWidth = height
            val gap = 8.dp.roundToPx()
            val mainWidth = if (detachTrailingItem) (width - auxiliaryWidth - gap).coerceAtLeast(1) else width
            val main = measurables[0].measure(Constraints.fixed(mainWidth, height))
            val auxiliary = measurables[1].measure(Constraints.fixed(auxiliaryWidth, height))
            layout(width, height) {
                main.place(if (isLtr) 0 else width - mainWidth, 0)
                // An alpha-zero selectable would still intercept input. Keep the node
                // alive, but do not place the merged expanded dummy in the hit tree.
                val targetX = if (isLtr) width - auxiliaryWidth else 0
                if (detachTrailingItem) {
                    auxiliary.place(targetX, 0)
                } else {
                    val progress = compactProgress.value.coerceIn(0f, 1f)
                    if (progress > 0f) {
                        val center = sourceIconCenter.value?.x ?: if (isLtr) {
                            width * (mainItems.lastIndex + .5f) / mainItems.size
                        } else width * .5f / mainItems.size
                        val sourceX = center - auxiliaryWidth / 2f
                        auxiliary.place((sourceX + (targetX - sourceX) * progress).roundToInt(), 0)
                    }
                }
            }
        }
    }
}

/** The navigation's adjacent search control, sharing the caller's compact progress. */
@Composable
fun GlasmioFloatingSearchButton(
    compactProgress: State<Float>,
    onClick: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    backdrop: Backdrop = LocalGlassBackdrop.current,
) {
    FloatingNavigationControl(compactProgress, onClick, modifier, backdrop) {
        SfIcon(
            SfSymbol.Search,
            contentDescription = contentDescription,
            tint = LocalGlassColors.current.content,
            size = CompactBottomControlIconSize,
            fontSize = 16.sp,
            weight = FontWeight.Medium,
            fontFeatureSettings = "'ss16' 1",
            fitGlyphToBounds = false,
        )
    }
}

@Composable
private fun FloatingNavigationControl(
    compactProgress: State<Float>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    backdrop: Backdrop,
    compactSize: Dp = CompactBottomControlSize,
    itemSelected: Boolean? = null,
    itemActive: Boolean = true,
    itemContentDescription: String? = null,
    onBoundsChanged: ((Rect) -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val contact = LocalBottomControlContact.current
    Box(
        modifier.size(NavigationBarSurfaceHeight)
            .then(contact?.takeIf { it.capturesLensSource.value }?.neighborRecordingModifier ?: Modifier)
            .then(if (!itemActive) Modifier.clearAndSetSemantics {} else if (itemSelected != null) Modifier.clearAndSetSemantics {
                role = Role.Tab
                selected = itemSelected
                itemContentDescription?.let { contentDescription = it }
                onClick { onClick(); true }
            } else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        GlasmioIconButton(
            onClick = onClick,
            enabled = itemActive,
            backdrop = backdrop,
            style = GlassSurfaceStyle.Navigation,
            nativeNavigationFlex = true,
            modifier = Modifier.layout { measurable, constraints ->
                val side = NavigationBarSurfaceHeight - (NavigationBarSurfaceHeight - compactSize) * compactProgress.value
                val pixels = if (side.isSpecified) side.roundToPx().coerceAtLeast(0) else Constraints.Infinity
                val childConstraints = if (pixels == Constraints.Infinity) constraints else Constraints.fixed(
                    constraints.constrainWidth(pixels), constraints.constrainHeight(pixels),
                )
                val child = measurable.measure(childConstraints)
                layout(child.width, child.height) { child.placeRelative(0, 0) }
            }
                .onGloballyPositioned { coordinates ->
                    if (itemActive) onBoundsChanged?.invoke(coordinates.boundsInWindow())
                },
            morphProgress = compactProgress,
            morphCaptureWidth = NavigationBarSurfaceHeight,
        ) {
            content()
        }
    }
}

private fun Context.findActivity(): Activity? {
    var context = this
    while (context is ContextWrapper) {
        if (context is Activity) return context
        val base = context.baseContext
        if (base === context) return null
        context = base
    }
    return context as? Activity
}
