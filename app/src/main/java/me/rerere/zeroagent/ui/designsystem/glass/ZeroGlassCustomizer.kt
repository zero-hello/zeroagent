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
private val PreviewBlue = Color(0xFF425EAB)
private val PreviewTeal = Color(0xFF266B72)
private val PreviewLilac = Color(0xFF7C5AA0)
private val PreviewRust = Color(0xFFA24B42)
private val PreviewGold = Color(0xFF91612C)
private val PreviewPink = Color(0xFF924568)
private val PreviewPalette = listOf(PreviewBlue, PreviewTeal, PreviewLilac, PreviewRust, PreviewGold, PreviewPink)
private val PreviewInk = Color(0xFFF4F7FB)
// The Clear face lifts the palette into midtones. Use deep ink for the three
// controls so the brightest stripe stays legible while the press glow peaks.
internal val PreviewControlInk = Color(0xFF0C121C)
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
    var activeAction by remember { mutableIntStateOf(0) }
    val view = LocalView.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val displayValue = if (value.isFinite()) value.coerceIn(0f, 1f) else 0f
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
    val frostLabel = stringResource(R.string.zero_glass_strength, (displayValue * 100).roundToInt())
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
                            val pageIndex = (index + activeAction) % previewLabels.size
                            GlassPreviewBlock(pageIndex, first = index == 0)
                        }
                    }
                },
                overlayContent = {
                    if (!showActions) return@PreviewWindow
                    val glassEnabled = previewSettings.enabled && view.isHardwareAccelerated
                    val labelStyle = MaterialTheme.typography.labelLarge.copy(
                        shadow = if (glassEnabled) Shadow(
                            color = Color(0x66F2F4F8), offset = Offset.Zero,
                            blurRadius = with(density) { 0.9.dp.toPx() },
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
                                        activeAction = (activeAction + index + 1) % previewLabels.size
                                    },
                                ) {
                                    Text(
                                        stringResource(label), modifier = Modifier.padding(vertical = 10.dp),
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
                Text(frostLabel, style = MaterialTheme.typography.titleMedium, color = ZeroTheme.colors.textPrimary)
                GlasmioSlider(
                    value = displayValue,
                    backdrop = rememberCanvasBackdrop(ZeroTheme.colors.surface),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        .testTag(GlassDensitySliderTag)
                        .semantics { contentDescription = frostLabel }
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
                        pending = next
                        preview(next)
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
private fun GlassPreviewBlock(index: Int, first: Boolean) {
    val start = PreviewPalette[index % PreviewPalette.size]
    val end = PreviewPalette[(index + 2) % PreviewPalette.size]
    val accent = PreviewInk.copy(alpha = .37f)
    val variant = index % 4
    val brush = remember(start, end) { Brush.horizontalGradient(listOf(start, end).normalizeColorSpace()) }
    val height = when (variant) {
        0 -> 154.dp
        1 -> 92.dp
        2 -> 140.dp
        else -> 84.dp
    }
    Box(Modifier.fillMaxWidth().background(brush)) {
        val alignment = if (variant == 3) Alignment.CenterEnd else Alignment.CenterStart
        Column(
            Modifier.align(alignment)
                .fillMaxWidth(if (variant == 3) .8f else 1f)
                .heightIn(min = if (first) maxOf(height, 154.dp) else height).clipToBounds()
                .drawWithCache {
                    val hairline = Stroke(1.4.dp.toPx())
                    val corner = CornerRadius(16.dp.toPx())
                    val margin = 16.dp.toPx()
                    onDrawBehind {
                        // Keep edges behind the toolbar even when a section boundary passes it.
                        val pitch = 26.dp.toPx()
                        for (i in -1..((size.width + size.height * .57f) / pitch).toInt() + 1) {
                            val x = i * pitch
                            val ink = if (i % 2 == 0) Color(0xFF55E1D4) else Color(0xFFFFAC89)
                            drawLine(ink.copy(alpha = if (first) .45f else .22f), Offset(x, 0f),
                                Offset(x - size.height * .57f, size.height), pitch * .37f)
                        }
                        when (variant) {
                            0 -> {
                                val center = Offset(size.width - margin * 1.4f, margin * .8f)
                                repeat(4) { ring -> drawCircle(accent, margin * (1.3f + ring), center, style = hairline) }
                            }
                            1 -> {
                                val step = 10.dp.toPx()
                                repeat(11) { stripe ->
                                    val x = size.width * .73f + stripe * step
                                    drawLine(accent, Offset(x, 0f), Offset(x - size.height * .35f, size.height), hairline.width)
                                }
                            }
                            2 -> {
                                drawRoundRect(accent, Offset(size.width * .67f, margin),
                                    Size(size.width * .26f, size.height * .59f), corner)
                                drawRoundRect(accent, Offset(size.width * .75f, margin * 2f),
                                    Size(size.width * .26f, size.height * .62f), corner, style = hairline)
                            }
                        }
                    }
                }.padding(horizontal = 16.dp).padding(top = if (first) 76.dp else 12.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
        ) {
            Text(stringResource(previewLabels[index]), color = PreviewInk,
                style = if (variant == 1) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium)
            val detail = if (variant == 3) R.string.zero_glass_preview_chat else R.string.zero_glass_preview_description
            Text(stringResource(detail), style = MaterialTheme.typography.bodySmall, color = PreviewInk)
        }
    }
}

private val previewLabels = listOf(
    R.string.zero_glass_preview_calendar, R.string.zero_glass_preview_photos, R.string.zero_glass_preview_city,
    R.string.zero_glass_preview_messages, R.string.zero_glass_preview_garden, R.string.zero_glass_preview_reading,
    R.string.zero_glass_preview_ocean, R.string.zero_glass_preview_weekend, R.string.zero_glass_preview_notes,
    R.string.zero_glass_preview_stars, R.string.zero_glass_preview_collection, R.string.zero_glass_preview_travel,
)
private val previewActions = listOf(R.string.zero_glass_preview_share, R.string.zero_glass_preview_next, R.string.zero_glass_preview_search)
