package me.rerere.zeroagent.ui.designsystem.glass

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.kyant.capsule.ContinuousRoundedRectangle
import io.github.neoruaa.glasmio.glass.LocalClickGlowPeak
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberCanvasBackdrop
import io.github.neoruaa.glasmio.ui.GlasmioSlider
import kotlin.math.roundToInt
import me.rerere.zeroagent.R
import me.rerere.zeroagent.ui.designsystem.ZeroTheme
import me.rerere.zeroagent.ui.designsystem.normalizeColorSpace
import me.rerere.zeroagent.ui.display.ZeroHaptic
import me.rerere.zeroagent.ui.display.zeroHaptic

private val PreviewShape = ContinuousRoundedRectangle(26.dp)
private val previewLabels = listOf("光與影", "潮汐", "暮色", "晨霧")
private val skies = listOf(0xFF214783, 0xFF115663, 0xFF80374D, 0xFF413778)
private val horizons = listOf(0xFF101C45, 0xFF092D40, 0xFF401E40, 0xFF171A47)
internal val PreviewControlInk = Color(0xFFF6F8FD)
internal const val PreviewGlowPeak = .14f
internal const val GlassDensitySliderTag = "zero-glass-density-slider"
internal const val GlassPreviewScrollTag = "zero-glass-preview-scroll"

@Composable
fun ZeroGlassCustomizer(
    value: Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: (Float) -> Unit,
    outerList: LazyListState? = null,
) {
    val view = LocalView.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val displayValue = io.github.neoruaa.glasmio.core.normalizeGlassIntensity(value)
    // Track the last delivered sample. A tap can change and finish before recomposition.
    var pending by remember { mutableStateOf<Float?>(null) }
    val displayed by rememberUpdatedState(displayValue)
    val preview by rememberUpdatedState(onValueChange)
    val save by rememberUpdatedState(onValueChangeFinished)
    // Consume only the leftover vertical motion after the preview's own scrollable.
    val previewScrollBoundary = remember {
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource) = Offset(0f, available.y)
            override suspend fun onPostFling(consumed: Velocity, available: Velocity) = Velocity(0f, available.y)
        }
    }
    val previewList = rememberLazyListState()
    val density = LocalDensity.current
    val showActions by remember(outerList, density) {
        // Keep the entire row inside the rounded viewport, including its press margins.
        val limit = with(density) { (400.dp - 80.dp).roundToPx() }
        derivedStateOf { outerList == null || (outerList.firstVisibleItemIndex == 0 && outerList.firstVisibleItemScrollOffset <= limit) }
    }
    val previewSettings = LocalZeroGlassSettings.current.copy(amount = displayValue)
    val intensityLabel = stringResource(R.string.zero_glass_strength, io.github.neoruaa.glasmio.core.glassIntensityPercent(displayValue))
    CompositionLocalProvider(LocalZeroGlassSettings provides previewSettings) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            PreviewWindow(
                modifier = Modifier.fillMaxWidth().height(400.dp)
                    .layout { measurable, constraints ->
                        // The list item stays 400 dp tall. Only its visible window shrinks,
                        // keeping the rounded top and controls just below the compact title.
                        val height = constraints.maxHeight
                        val covered = when {
                            outerList == null -> 0
                            outerList.firstVisibleItemIndex != 0 -> height
                            else -> outerList.firstVisibleItemScrollOffset.coerceIn(0, height)
                        }
                        val window = height - covered
                        val child = measurable.measure(constraints.copy(minHeight = window, maxHeight = window))
                        layout(child.width, height) {
                            if (window >= 48.dp.roundToPx()) child.place(0, covered)
                        }
                    }
                    .clip(PreviewShape)
                    .testTag(GlassPreviewScrollTag).nestedScroll(previewScrollBoundary)
                    .scrollable(previewList, Orientation.Vertical, reverseDirection = true),
                sampledContent = {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().background(ZeroTheme.colors.background),
                        state = previewList,
                        userScrollEnabled = false, // one gesture owner above both the list and the floating buttons
                    ) {
                        items(previewLabels.size, key = { it }, contentType = { it % 4 }) { index ->
                            GlassPreviewBlock(index)
                        }
                    }
                },
                overlayContent = {
                    if (!showActions) return@PreviewWindow
                    val glassEnabled = previewSettings.enabled && view.isHardwareAccelerated
                    val labelStyle = MaterialTheme.typography.labelLarge.copy(
                        shadow = if (glassEnabled) Shadow(
                            color = Color(0xE0071228), offset = Offset(0f, 1f),
                            blurRadius = with(density) { 2.dp.toPx() },
                        ) else null,
                    )
                    // Compact Clear controls apply a 3.33× dodge. Preserve the stripe colours
                    // under the labels while keeping the full press lift and refraction.
                    CompositionLocalProvider(LocalClickGlowPeak provides PreviewGlowPeak) {
                        Row(
                            Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(horizontal = 12.dp, vertical = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            previewActions.forEachIndexed { index, label ->
                                ZeroGlassSurface(
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                        .testTag("zero-glass-preview-lens-$index"),
                                    role = GlassRole.Preview,
                                    onClick = {
                                        view.zeroHaptic(ZeroHaptic.SoftImpact)
                                    },
                                ) {
                                    Text(
                                        stringResource(label), modifier = Modifier
                                    .background(if (glassEnabled) Color(0x6508152E) else Color.Transparent,
                                        androidx.compose.foundation.shape.CircleShape)
                                    .padding(horizontal = 8.dp, vertical = 4.dp), maxLines = 1,
                                        style = labelStyle,
                                        color = if (glassEnabled) PreviewControlInk else ZeroTheme.colors.textPrimary,
                                    )
                                }
                            }
                        }
                    }
                },
            )
            Column(Modifier.fillMaxWidth().background(ZeroTheme.colors.surface, PreviewShape).padding(14.dp)) {
                Text(intensityLabel, style = MaterialTheme.typography.titleMedium, color = ZeroTheme.colors.textPrimary)
                GlasmioSlider(
                    value = displayValue,
                    backdrop = rememberCanvasBackdrop(ZeroTheme.colors.surface),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        .testTag(GlassDensitySliderTag)
                        .semantics { contentDescription = intensityLabel }
                        .onKeyEvent {
                            if (it.type != KeyEventType.KeyDown) return@onKeyEvent false
                            val step = when (it.key) {
                                Key.DirectionLeft -> if (rtl) 1 else -1
                                Key.DirectionRight -> if (rtl) -1 else 1
                                else -> return@onKeyEvent false
                            }
                            val next = (displayed + step * .01f).coerceIn(0f, 1f)
                            preview(next)
                            save(next)
                            true
                        }.focusable(),
                    onValueChange = { next ->
                        val step = io.github.neoruaa.glasmio.core.glassIntensityPercent(next) / 100f
                        pending = step
                        preview(step)
                    },
                    onValueChangeFinished = {
                        val next = pending ?: displayed
                        pending = null
                        save(next)
                    },
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(stringResource(R.string.zero_glass_clear), style = MaterialTheme.typography.labelMedium,
                        color = ZeroTheme.colors.textSecondary)
                    Text(stringResource(R.string.zero_glass_frosted), style = MaterialTheme.typography.labelMedium,
                        color = ZeroTheme.colors.textSecondary)
                }
            }
        }
    }
}

@Composable
private fun PreviewWindow(
    modifier: Modifier,
    sampledContent: @Composable BoxScope.() -> Unit,
    overlayContent: @Composable BoxScope.() -> Unit,
) {
    if (LocalZeroStripHost.current != null) {
        // The settings scaffold already owns the capture. ZeroGlassSurface promotes
        // these controls to its foreground while their touch targets stay in this Box.
        Box(modifier) {
            sampledContent()
            overlayContent()
        }
    } else {
        ZeroGlassHost(
            modifier = modifier,
            sampledContentClipped = true,
            sampledContent = sampledContent,
            overlayContent = overlayContent,
        )
    }
}

@Composable
private fun GlassPreviewBlock(index: Int) {
    val sky = Color(skies[index])
    val sea = Color(horizons[index])
    val ivory = Color(0xFFFFF5E4)
    Column(
        Modifier.fillMaxWidth().height(302.dp).clipToBounds().drawWithCache {
            val w = size.width
            val h = size.height
            val accent = Color(listOf(0xFF48B9DE, 0xFF42C5AC, 0xFFFF9761, 0xFFA792EC)[index])
            val horizon = Brush.verticalGradient(listOf(sky, sea).normalizeColorSpace())
            val wall = Brush.verticalGradient(listOf(accent, sky, sea).normalizeColorSpace(), endY = h * .82f)
            val planes = androidx.compose.ui.graphics.Path().apply {
                // Place each lit edge across a button at the initial scroll position.
                for (x in listOf(.18f, .5f, .82f)) {
                    val top = x * w + 32.dp.toPx()
                    moveTo(top, 0f)
                    lineTo(top + w * .13f, 0f)
                    lineTo(top - h * .56f, h)
                    lineTo(top - h * .78f, h)
                    close()
                }
            }
            onDrawBehind {
                drawRect(horizon)
                drawPath(planes, wall)
                drawPath(planes, ivory.copy(alpha = .38f), style = Stroke(.75.dp.toPx()))
            }
        }.padding(24.dp), verticalArrangement = Arrangement.Bottom,
    ) {
        Text("0${index + 1}   /   04", color = ivory, style = MaterialTheme.typography.labelLarge)
        Text(previewLabels[index], color = ivory, style = MaterialTheme.typography.displaySmall)
    }
}

private val previewActions = listOf(R.string.zero_glass_preview_share, R.string.zero_glass_preview_next, R.string.zero_glass_preview_search)
