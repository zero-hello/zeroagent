package me.rerere.zeroagent.ui.designsystem.glass

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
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

@Composable
fun ZeroGlassCustomizer(value: Float, onValueChange: (Float) -> Unit, onValueChangeFinished: (Float) -> Unit) {
    var activeAction by remember { mutableIntStateOf(0) }
    val interactions = remember { MutableInteractionSource() }
    val dragging by interactions.collectIsDraggedAsState()
    val pressing by interactions.collectIsPressedAsState()
    val view = LocalView.current
    val expanded = dragging || pressing
    val expansion by animateFloatAsState(if (expanded) 1f else 0f, spring(.76f, 410f), label = "Glass slider lens")
    val selectedStop = zeroGlassStop(value)
    val previewSettings = LocalZeroGlassSettings.current.copy(amount = value)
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
                                    .background(Brush.horizontalGradient(listOf(PreviewBlue, secondary)), PreviewShape)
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
                Text(stringResource(stopLabels[zeroGlassStop(value)]), style = MaterialTheme.typography.titleMedium)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GlassDensityMarker(tinted = false)
                    val track = ZeroTheme.colors.surfacePressed
                    val dot = ZeroTheme.colors.textSecondary
                    ZeroGlassHost(
                        modifier = Modifier.weight(1f).height(48.dp),
                        sampledContent = {
                            Box(Modifier.matchParentSize().drawWithCache {
                                val edge = 13.dp.toPx()
                                val length = (size.width - 2 * edge).coerceAtLeast(0f)
                                val mid = size.height / 2f
                                val radius = 2.dp.toPx()
                                onDrawBehind {
                                    drawRoundRect(track, Offset(edge, mid - 3.dp.toPx()), Size(length, 6.dp.toPx()), CornerRadius(3.dp.toPx()))
                                    for (stop in ZeroGlassStops) {
                                        drawCircle(if (stop <= value) ZeroAccentBlue else dot, radius, Offset(edge + length * stop, mid))
                                    }
                                }
                            })
                        },
                        overlayContent = {
                            Slider(
                                value = value.coerceIn(0f, 1f),
                                onValueChange = {
                                    if (zeroGlassStop(it) != selectedStop) view.zeroHaptic(ZeroHaptic.SelectionTick)
                                    onValueChange(it)
                                },
                                onValueChangeFinished = {
                                    val snapped = ZeroGlassStops[zeroGlassStop(value)]
                                    onValueChange(snapped)
                                    onValueChangeFinished(snapped)
                                },
                                modifier = Modifier.matchParentSize(),
                                interactionSource = interactions,
                                track = { Spacer(Modifier.fillMaxWidth().height(6.dp)) },
                                thumb = {
                                    val shape = RoundedCornerShape(50)
                                    ZeroGlassSurface(
                                        modifier = Modifier.testTag("zero-glass-thumb").size(26.dp, 24.dp).graphicsLayer {
                                            scaleX = 1f + .48f * expansion
                                            scaleY = 1f + .12f * expansion
                                        },
                                        shape = shape,
                                        amountOverride = if (expanded) 0f else .65f,
                                    ) {}
                                },
                            )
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
