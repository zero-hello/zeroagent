package me.rerere.zeroagent.ui.designsystem.glass

import android.os.Build
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Velocity
import kotlin.math.abs
import kotlin.math.roundToInt
import me.rerere.zeroagent.R
import me.rerere.zeroagent.ui.designsystem.normalizeColorSpace
import me.rerere.zeroagent.ui.designsystem.ZeroAccentBlue
import me.rerere.zeroagent.ui.designsystem.ZeroTheme
import me.rerere.zeroagent.ui.display.ZeroHaptic
import me.rerere.zeroagent.ui.display.zeroHaptic

private val PreviewShape = RoundedCornerShape(26.dp)
private val PreviewBlue = Color(0xFF425EAB)
private val PreviewTeal = Color(0xFF266B72)
private val PreviewLilac = Color(0xFF7C5AA0)
private val PreviewRust = Color(0xFFA24B42)
private val PreviewGold = Color(0xFF91612C)
private val PreviewPink = Color(0xFF924568)
private val PreviewPalette = listOf(PreviewBlue, PreviewTeal, PreviewLilac, PreviewRust, PreviewGold, PreviewPink)
private val PreviewInk = Color(0xFFF4F7FB)
private val SliderThumbWidth = 26.dp
private val SliderThumbHeight = 24.dp
// Half of the largest lifted thumb, rounded up to leave the endpoint texels on the track.
private val SliderEndpoint = 18.dp
internal const val GlassDensitySliderTag = "zero-glass-density-slider"
internal const val GlassPreviewScrollTag = "zero-glass-preview-scroll"

@Composable
fun ZeroGlassCustomizer(value: Float, onValueChange: (Float) -> Unit, onValueChangeFinished: (Float) -> Unit) {
    var activeAction by remember { mutableIntStateOf(0) }
    var expanded by remember { mutableStateOf(false) }
    val view = LocalView.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val expansion = animateFloatAsState(if (expanded) 1f else 0f, if (expanded) spring(.72f, 600f) else spring(.62f, 360f), label = "Glass slider lens")
    val displayValue = if (value.isFinite()) value.coerceIn(0f, 1f) else 1f
    val displayed = rememberUpdatedState(displayValue)
    val preview = rememberUpdatedState(onValueChange)
    val save = rememberUpdatedState(onValueChangeFinished)
    fun commit(value: Float) {
        val strength = value.coerceIn(0f, 1f)
        preview.value(strength)
        save.value(strength)
    }
    // Consume only the leftover vertical motion after the preview's own scrollable.
    val previewScrollBoundary = remember {
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource) = Offset(0f, available.y)
            override suspend fun onPostFling(consumed: Velocity, available: Velocity) = Velocity(0f, available.y)
        }
    }
    val previewList = rememberLazyListState()
    val previewSettings = LocalZeroGlassSettings.current.copy(amount = displayValue)
    val frostLabel = stringResource(R.string.zero_glass_strength, (displayValue * 100).roundToInt())
    CompositionLocalProvider(LocalZeroGlassSettings provides previewSettings) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            ZeroGlassHost(
                modifier = Modifier.fillMaxWidth().height(400.dp).clip(PreviewShape)
                    .testTag(GlassPreviewScrollTag).nestedScroll(previewScrollBoundary)
                    .scrollable(previewList, Orientation.Vertical, reverseDirection = true),
                sampledContent = {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().background(ZeroTheme.colors.background),
                        state = previewList,
                        userScrollEnabled = false, // one gesture owner above both the list and the floating buttons
                    ) {
                        items(previewLabels.size) { index ->
                            val pageIndex = (index + activeAction) % previewLabels.size
                            GlassPreviewBlock(pageIndex, first = index == 0)
                        }
                    }
                },
                overlayContent = {
                    Row(Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(horizontal = 12.dp, vertical = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        previewActions.forEachIndexed { index, label ->
                            ZeroGlassSurface(
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                    .testTag("zero-glass-preview-lens-$index")
                                    .clickable(interactionSource = null, indication = null, role = Role.Button) {
                                        view.zeroHaptic(ZeroHaptic.SoftImpact)
                                        activeAction = (activeAction + index + 1) % previewLabels.size
                                    },
                                role = GlassRole.Preview,
                            ) {
                                Text(
                                    stringResource(label), modifier = Modifier.padding(vertical = 10.dp),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (previewSettings.enabled && view.isHardwareAccelerated) PreviewInk else ZeroTheme.colors.textPrimary,
                                )
                            }
                        }
                    }
                },
            )
            Column(Modifier.fillMaxWidth().background(ZeroTheme.colors.surface, PreviewShape).padding(14.dp)) {
                Text(frostLabel, style = MaterialTheme.typography.titleMedium, color = ZeroTheme.colors.textPrimary)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    val track = ZeroTheme.colors.surfacePressed
                    ZeroControlLayer(
                        modifier = Modifier.weight(1f).height(48.dp),
                        sampledContent = {
                            Box(Modifier.matchParentSize().background(ZeroTheme.colors.surface).drawWithCache {
                                val edge = SliderEndpoint.toPx()
                                val length = (size.width - 2 * edge).coerceAtLeast(0f)
                                val mid = size.height / 2f
                                val halfHeight = 3.dp.toPx()
                                val rtl = layoutDirection == LayoutDirection.Rtl
                                onDrawBehind {
                                    drawRoundRect(track, Offset(edge, mid - halfHeight), Size(length, 2 * halfHeight), CornerRadius(halfHeight))
                                    val progress = length * displayed.value
                                    if (progress > 0f) {
                                        drawRoundRect(ZeroAccentBlue.copy(alpha = .62f),
                                            Offset(if (rtl) edge + length - progress else edge, mid - halfHeight),
                                            Size(progress, 2 * halfHeight), CornerRadius(halfHeight))
                                    }
                                }
                            })
                        },
                        overlayContent = {
                            BoxWithConstraints(
                                Modifier.matchParentSize().testTag(GlassDensitySliderTag)
                                    .semantics {
                                        contentDescription = frostLabel
                                        progressBarRangeInfo = ProgressBarRangeInfo(displayValue, 0f..1f)
                                        setProgress { commit(it); true }
                                    }
                                    .onKeyEvent {
                                        if (it.type != KeyEventType.KeyDown) return@onKeyEvent false
                                        val delta = when (it.key) {
                                            Key.DirectionLeft -> if (rtl) 1 else -1
                                            Key.DirectionRight -> if (rtl) -1 else 1
                                            else -> return@onKeyEvent false
                                        }
                                        commit(displayed.value + delta * .01f)
                                        true
                                    }.focusable()
                                    .pointerInput(rtl, view) {
                                        awaitEachGesture {
                                            val down = awaitFirstDown(requireUnconsumed = false)
                                            val initial = displayed.value
                                            val inset = SliderEndpoint.toPx()
                                            val length = (size.width - 2f * inset).coerceAtLeast(1f)
                                            fun fraction(x: Float): Float {
                                                val physical = ((x - inset) / length).coerceIn(0f, 1f)
                                                return if (rtl) 1f - physical else physical
                                            }
                                            var dragging = false
                                            var completed = false
                                            expanded = true
                                            try {
                                                while (true) {
                                                    val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                                                    if (change.isConsumed) break
                                                    if (!change.pressed) {
                                                        change.consume()
                                                        commit(fraction(change.position.x))
                                                        completed = true
                                                        break
                                                    }
                                                    val delta = change.position - down.position
                                                    if (!dragging) {
                                                        if (abs(delta.y) > viewConfiguration.touchSlop && abs(delta.y) > abs(delta.x)) break
                                                        if (abs(delta.x) < viewConfiguration.touchSlop) continue
                                                        dragging = true
                                                    }
                                                    change.consume()
                                                    val next = fraction(change.position.x)
                                                    preview.value(next)
                                                }
                                            } finally {
                                                expanded = false
                                                if (dragging && !completed) preview.value(initial)
                                            }
                                        }
                                    },
                            ) {
                                fun left(width: Float, inset: Float, thumb: Float): Float =
                                    inset + (width - 2f * inset).coerceAtLeast(0f) * displayed.value - thumb * .5f
                                val trackWidth = constraints.maxWidth.toFloat()
                                GlassDensityThumb(
                                    expansion = expansion,
                                    modifier = Modifier.align(Alignment.CenterStart).offset {
                                        val x = left(trackWidth, SliderEndpoint.toPx(), SliderThumbWidth.roundToPx().toFloat())
                                        androidx.compose.ui.unit.IntOffset(x.roundToInt(), 0)
                                    }.graphicsLayer {
                                        val x = left(trackWidth, SliderEndpoint.toPx(), size.width)
                                        translationX = (if (rtl) -1f else 1f) * (x - x.roundToInt())
                                    },
                                )
                            }
                        },
                    )
                }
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
private fun GlassDensityThumb(expansion: State<Float>, modifier: Modifier) {
    val lift = expansion.value.coerceIn(0f, 1.08f)
    val nativeThumb = LocalZeroGlassSettings.current.enabled &&
        Build.VERSION.SDK_INT >= 33 && LocalView.current.isHardwareAccelerated
    // Keep the slider measurement stable while the lens uses its expanded local bounds for sampling.
    Box(modifier.size(SliderThumbWidth, SliderThumbHeight), contentAlignment = Alignment.Center) {
        ZeroGlassSurface(
            modifier = Modifier.requiredSize(
                width = SliderThumbWidth * (1f + .32f * lift),
                height = SliderThumbHeight * (1f + .22f * lift),
            ),
            lensScale = lift,
            role = GlassRole.Thumb,
        ) {
            if (!nativeThumb) {
                val ink = ZeroTheme.colors.textPrimary
                Box(Modifier.matchParentSize().background(ink.copy(
                    alpha = .58f * (1f - .62f * lift.coerceAtMost(1f))), CircleShape))
            }
        }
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
