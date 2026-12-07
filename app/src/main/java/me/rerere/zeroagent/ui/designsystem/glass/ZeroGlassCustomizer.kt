package me.rerere.zeroagent.ui.designsystem.glass

import me.rerere.zeroagent.ui.designsystem.normalizeColorSpace
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import kotlin.math.abs
import kotlin.math.roundToInt
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import me.rerere.zeroagent.R
import me.rerere.zeroagent.ui.designsystem.ZeroAccentBlue
import me.rerere.zeroagent.ui.designsystem.ZeroTheme
import me.rerere.zeroagent.ui.display.ZeroHaptic
import me.rerere.zeroagent.ui.display.zeroHaptic

private val PreviewShape = RoundedCornerShape(26.dp)
private val PreviewBlue = Color(0xFF425EAB)
private val PreviewTeal = Color(0xFF266B72)
private val PreviewLilac = Color(0xFF7C5AA0)
private val PreviewInk = Color(0xFFF4F7FB)
private val SliderThumbWidth = 26.dp
private val SliderThumbHeight = 24.dp
internal const val GlassDensitySliderTag = "zero-glass-density-slider"

@Composable
fun ZeroGlassCustomizer(value: Float, onValueChange: (Float) -> Unit, onValueChangeFinished: (Float) -> Unit) {
    var activeAction by remember { mutableIntStateOf(0) }
    var expanded by remember { mutableStateOf(false) }
    val view = LocalView.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val expansion = animateFloatAsState(if (expanded) 1f else 0f, spring(.76f, 410f), label = "Glass slider lens")
    val displayValue = if (value.isFinite()) value.coerceIn(0f, 1f) else ZeroGlassStops[1]
    val displayed = rememberUpdatedState(displayValue)
    val preview = rememberUpdatedState(onValueChange)
    val save = rememberUpdatedState(onValueChangeFinished)
    fun commit(value: Float) {
        val snapped = ZeroGlassStops[zeroGlassStop(value)]
        preview.value(snapped)
        save.value(snapped)
    }
    val previewSettings = LocalZeroGlassSettings.current.copy(amount = displayValue)
    CompositionLocalProvider(LocalZeroGlassSettings provides previewSettings) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            ZeroGlassHost(
                modifier = Modifier.fillMaxWidth().height(270.dp).clip(PreviewShape),
                sampledContent = {
                    Column(
                        Modifier.fillMaxSize().background(ZeroTheme.colors.background)
                            .verticalScroll(rememberScrollState()).padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Spacer(Modifier.height(56.dp))
                        repeat(3) { index ->
                            val secondary = if (index % 2 == 0) PreviewTeal else PreviewLilac
                            Column(
                                Modifier.fillMaxWidth().height(112.dp)
                                    .background(Brush.horizontalGradient(listOf(PreviewBlue, secondary).normalizeColorSpace()), PreviewShape)
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
                            ) {
                                Text(stringResource(previewLabels[(index + activeAction) % previewLabels.size]),
                                    style = MaterialTheme.typography.titleLarge, color = PreviewInk)
                                Text(stringResource(R.string.zero_glass_preview_description),
                                    style = MaterialTheme.typography.bodySmall, color = PreviewInk)
                            }
                        }
                    }
                },
                overlayContent = {
                    Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        previewActions.forEachIndexed { index, label ->
                            ZeroGlassSurface(Modifier.weight(1f)) {
                                IconButton(onClick = {
                                    view.zeroHaptic(ZeroHaptic.SoftImpact)
                                    activeAction = (activeAction + index + 1) % previewLabels.size
                                }, modifier = Modifier.fillMaxWidth()) {
                                    Text(stringResource(label), style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }
                },
            )
            Column(Modifier.fillMaxWidth().background(ZeroTheme.colors.surface, PreviewShape).padding(14.dp)) {
                Text(stringResource(stopLabels[zeroGlassStop(displayValue)]), style = MaterialTheme.typography.titleMedium)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GlassDensityMarker(tinted = false)
                    val track = ZeroTheme.colors.surfacePressed
                    val dot = ZeroTheme.colors.textSecondary
                    ZeroGlassHost(
                        modifier = Modifier.weight(1f).height(48.dp),
                        sampledContent = {
                            Box(Modifier.matchParentSize().drawWithCache {
                                val edge = SliderThumbWidth.toPx() / 2f
                                val length = (size.width - 2 * edge).coerceAtLeast(0f)
                                val mid = size.height / 2f
                                val halfHeight = 3.dp.toPx()
                                val radius = 2.dp.toPx()
                                val rtl = layoutDirection == LayoutDirection.Rtl
                                val ticks = FloatArray(ZeroGlassStops.size) { index ->
                                    val stop = ZeroGlassStops[index]
                                    edge + length * (if (rtl) 1f - stop else stop)
                                }
                                onDrawBehind {
                                    drawRoundRect(track, Offset(edge, mid - halfHeight), Size(length, 2 * halfHeight), CornerRadius(halfHeight))
                                    val level = displayed.value
                                    for (index in ticks.indices) {
                                        val color = if (ZeroGlassStops[index] <= level) ZeroAccentBlue else dot
                                        drawCircle(color, radius, Offset(ticks[index], mid))
                                    }
                                }
                            })
                        },
                        overlayContent = {
                            BoxWithConstraints(
                                Modifier.matchParentSize().testTag(GlassDensitySliderTag)
                                    .semantics {
                                        progressBarRangeInfo = ProgressBarRangeInfo(displayValue, 0f..1f, 2)
                                        setProgress { commit(it); true }
                                    }
                                    .onKeyEvent {
                                        if (it.type != KeyEventType.KeyDown) return@onKeyEvent false
                                        val delta = when (it.key) {
                                            Key.DirectionLeft -> if (rtl) 1 else -1
                                            Key.DirectionRight -> if (rtl) -1 else 1
                                            else -> return@onKeyEvent false
                                        }
                                        commit(ZeroGlassStops[(zeroGlassStop(displayed.value) + delta).coerceIn(0, 3)])
                                        true
                                    }.focusable()
                                    .pointerInput(rtl, view) {
                                        awaitEachGesture {
                                            val down = awaitFirstDown(requireUnconsumed = false)
                                            val initial = displayed.value
                                            val inset = SliderThumbWidth.toPx() / 2f
                                            val length = (size.width - 2f * inset).coerceAtLeast(1f)
                                            fun fraction(x: Float): Float {
                                                val physical = ((x - inset) / length).coerceIn(0f, 1f)
                                                return if (rtl) 1f - physical else physical
                                            }
                                            var position = initial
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
                                                    if (zeroGlassStop(position) != zeroGlassStop(next)) view.zeroHaptic(ZeroHaptic.SelectionTick)
                                                    position = next
                                                    preview.value(next)
                                                }
                                            } finally {
                                                expanded = false
                                                if (dragging && !completed) preview.value(initial)
                                            }
                                        }
                                    },
                            ) {
                                val trackWidth = maxWidth
                                GlassDensityThumb(
                                    expansion = expansion,
                                    modifier = Modifier.align(Alignment.CenterStart).offset {
                                        val fraction = displayed.value
                                        val travel = (trackWidth.toPx() - SliderThumbWidth.toPx()).coerceAtLeast(0f)
                                        androidx.compose.ui.unit.IntOffset((travel * fraction).roundToInt(), 0)
                                    },
                                )
                            }
                        },
                    )
                    GlassDensityMarker(tinted = true)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    stopLabels.forEach { label -> Text(stringResource(label), style = MaterialTheme.typography.labelSmall) }
                }
            }
        }
    }
}

@Composable
private fun GlassDensityThumb(expansion: State<Float>, modifier: Modifier) {
    val lift = expansion.value.coerceIn(0f, 1.08f)
    // Keep the slider measurement stable while the lens uses its expanded local bounds for sampling.
    Box(modifier.size(SliderThumbWidth, SliderThumbHeight), contentAlignment = Alignment.Center) {
        ZeroGlassSurface(
            modifier = Modifier.requiredSize(
                width = SliderThumbWidth * (1f + .48f * lift),
                height = SliderThumbHeight * (1f + .22f * lift),
            ),
            amountOverride = .65f * (1f - lift.coerceAtMost(1f)),
            lensScale = lift,
        ) {}
    }
}

@Composable
private fun GlassDensityMarker(tinted: Boolean) {
    val shape = RoundedCornerShape(5.dp)
    val outline = ZeroTheme.colors.textSecondary
    val fill = ZeroTheme.colors.surfacePressed
    Box(Modifier.size(24.dp)) {
        Box(Modifier.align(Alignment.BottomEnd).size(17.dp).border(1.dp, outline, shape))
        Box(Modifier.align(Alignment.TopStart).size(17.dp)
            .then(if (tinted) Modifier.background(fill, shape) else Modifier)
            .border(1.dp, outline, shape))
    }
}

private val stopLabels = listOf(R.string.zero_glass_clear, R.string.zero_glass_regular, R.string.zero_glass_frosted, R.string.zero_glass_tinted)
private val previewLabels = listOf(R.string.zero_glass_preview_calendar, R.string.zero_glass_preview_photos, R.string.zero_glass_preview_messages)
private val previewActions = listOf(R.string.zero_glass_preview_share, R.string.zero_glass_preview_next, R.string.zero_glass_preview_search)
