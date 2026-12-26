package me.rerere.zeroagent.voice

import app.zeroagent.mochi.mochiRoundedShape
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiIconButton
import ui.feice.mochi.basic.MochiButtonDefaults



import me.rerere.zeroagent.R
import androidx.compose.ui.res.stringResource
import android.graphics.Matrix
import android.graphics.SweepGradient
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import me.rerere.zeroagent.ui.mochi.ZeroIcons
import me.rerere.zeroagent.ui.mochi.AppPalette
import me.rerere.zeroagent.ui.mochi.*
import me.rerere.zeroagent.ui.theme.LocalDarkMode
import kotlin.math.*

@Composable
internal fun VoicePanel(turn: VoiceTurn?, onHide: () -> Unit, camera: () -> Unit) {
    val dark = LocalDarkMode.current
    val colors = AppPalette.colors
    val focus = LocalFocusManager.current
    val clock = rememberInfiniteTransition(label = "Aurora")
    val phase = clock.animateFloat(0f, 360f, infiniteRepeatable(tween(6800, easing = LinearEasing)), label = "Perimeter")
    var expanded by remember(turn) { mutableStateOf(false) }
    val visibility = remember(turn) { MutableTransitionState(false).apply { targetState = true } }
    val drag = remember(turn) { mutableFloatStateOf(0f) }
    val settle = animateFloatAsState(drag.floatValue, spring(.68f, 450f), label = "Voice handle")
    val shape = mochiRoundedShape(29.dp)
    RouteLayers(Modifier.fillMaxSize(), sampledContent = {
        Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = if (dark) .24f else .09f))
            .clickable(remember { MutableInteractionSource() }, indication = null, onClick = onHide))
        // A decoration only. All touch handling belongs to the dim area and the two cards.
        Box(Modifier.matchParentSize().aurora(dark, phase, turn))
    }, overlayContent = {
        AnimatedVisibility(visibility, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().imePadding()
            .padding(horizontal = 12.dp, vertical = 10.dp).widthIn(max = 640.dp).fillMaxWidth(),
            enter = slideInVertically(spring(.66f, 400f)) { it }, exit = slideOutVertically(spring(.72f, 440f)) { it }) {
            Column(Modifier.graphicsLayer { translationY = settle.value }, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (turn != null) {
                    var revealed by remember(turn) { mutableIntStateOf(0) }
                    val answer = turn.answer
                    LaunchedEffect(turn) {
                        snapshotFlow { turn.answer }.collect { next ->
                            if (next.isEmpty() || revealed > next.length) revealed = 0
                            while (revealed < next.length && turn.answer.startsWith(next)) {
                                val count = ((next.length - revealed) / 18).coerceIn(1, 10)
                                var end = minOf(revealed + count, next.length)
                                if (end < next.length && next[end - 1].isHighSurrogate()) end++
                                revealed = end
                                delay(24)
                            }
                        }
                    }
                    AnimatedVisibility(answer.isNotBlank() || turn.hint.isNotEmpty(), enter = slideInVertically(spring(.68f, 420f)) { it / 2 }) {
                        RoutePanel(Modifier.fillMaxWidth(), shape, role = PanelKind.Menu) {
                            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                                val scroll = rememberScrollState()
                                LaunchedEffect(scroll) { snapshotFlow { scroll.maxValue }.collect { if (!scroll.isScrollInProgress) scroll.scrollTo(it) } }
                                if (answer.isNotBlank()) Text(answer.take(revealed), Modifier.heightIn(max = 236.dp).verticalScroll(scroll), color = colors.textPrimary)
                                if (turn.hint.isNotBlank()) Text(turn.hint, color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                    if (turn.speaking || turn.busy) MochiButton(
                                        onClick = turn::mute,
                                        style = MochiButtonStyle.Tonal,
                                        minHeight = MochiButtonDefaults.IconSizeSmall,
                                        contentPadding = MochiButtonDefaults.BarContentPadding,
                                    ) { Text(stringResource(R.string.ui_stop_reading)) }
                                    MochiButton(
                                        onClick = { focus.clearFocus(); turn.listen() },
                                        enabled = !turn.busy,
                                        style = MochiButtonStyle.Tonal,
                                        minHeight = MochiButtonDefaults.IconSizeSmall,
                                        contentPadding = MochiButtonDefaults.BarContentPadding,
                                    ) { Text(stringResource(R.string.ui_ask_a_follow_up)) }
                                    MochiIconButton(onClick = onHide) { Icon(ZeroIcons.Down, stringResource(R.string.chrome_hide), tint = colors.textPrimary) }
                                }
                            }
                        }
                    }
                }
                RoutePanel(Modifier.fillMaxWidth(), shape, role = PanelKind.Menu) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp).padding(bottom = 10.dp)) {
                        Box(Modifier.fillMaxWidth().height(24.dp).pointerInput(turn) {
                            detectVerticalDragGestures(onDragCancel = { drag.floatValue = 0f }, onDragEnd = {
                                if (drag.floatValue > 48.dp.toPx()) onHide()
                                drag.floatValue = 0f
                            }) { change, dy -> change.consume(); drag.floatValue = (drag.floatValue + dy).coerceAtLeast(0f) }
                        }, contentAlignment = Alignment.Center) {
                            Box(Modifier.width(32.dp).height(3.dp).background(colors.textSecondary.copy(alpha = .46f), mochiRoundedShape(3.dp)))
                        }
                        if (turn == null) Text(stringResource(R.string.ui_unlock_your_device_and_zeroagent_first), Modifier.padding(16.dp), color = colors.textPrimary)
                        else Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            MochiIconButton(onClick = camera) { Icon(ZeroIcons.Camera, stringResource(R.string.chrome_visual), tint = colors.textPrimary) }
                            BasicTextField(turn.draft, { turn.edit(); turn.draft = it },
                                modifier = Modifier.weight(1f).onFocusChanged { if (it.isFocused) turn.edit() },
                                textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.textPrimary), maxLines = 4,
                                cursorBrush = SolidColor(colors.textPrimary), keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                keyboardActions = KeyboardActions(onSend = { focus.clearFocus(); turn.send() }),
                                decorationBox = { inner -> Box {
                                    if (turn.draft.isEmpty()) Text(if (turn.listening) stringResource(R.string.chrome_listening) else stringResource(R.string.chrome_type), color = colors.textSecondary)
                                    inner()
                                } })
                            Box(Modifier.size(44.dp).clickable { focus.clearFocus(); if (turn.listening) turn.edit() else turn.listen() }
                                .drawWithCache {
                                    val ink = Brush.horizontalGradient(listOf(Color(0xFF458DF5), Color(0xFF945DFF), Color(0xFFEB6892)))
                                    onDrawBehind {
                                        repeat(5) { i ->
                                            val half = 2.dp.toPx() + turn.level.floatValue * 12.dp.toPx() * abs(sin(phase.value * .14f + i))
                                            val x = center.x + (i - 2) * 5.dp.toPx()
                                            drawLine(ink, Offset(x, center.y - half), Offset(x, center.y + half), 3.dp.toPx(), StrokeCap.Round)
                                        }
                                    }
                                })
                            MochiIconButton(onClick = { expanded = !expanded }) { Icon(ZeroIcons.Add, "更多語音操作") }
                        }
                        if (turn != null) AnimatedVisibility(expanded || (turn.draft.isNotBlank() && !turn.listening)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                MochiButton(
                                    onClick = { expanded = false; focus.clearFocus(); turn.listen() },
                                    enabled = !turn.busy,
                                    style = MochiButtonStyle.Tonal,
                                    minHeight = MochiButtonDefaults.IconSizeSmall,
                                    contentPadding = MochiButtonDefaults.BarContentPadding,
                                ) { Text(stringResource(R.string.ui_listen_again)) }
                                MochiButton(
                                    onClick = { expanded = false; focus.clearFocus(); turn.send() },
                                    enabled = turn.draft.isNotBlank() && !turn.busy,
                                    style = MochiButtonStyle.Tonal,
                                    minHeight = MochiButtonDefaults.IconSizeSmall,
                                    contentPadding = MochiButtonDefaults.BarContentPadding,
                                ) { Text(stringResource(R.string.ui_send)) }
                                MochiButton(
                                    onClick = onHide,
                                    style = MochiButtonStyle.Tonal,
                                    minHeight = MochiButtonDefaults.IconSizeSmall,
                                    contentPadding = MochiButtonDefaults.BarContentPadding,
                                ) { Text(stringResource(R.string.ui_close)) }
                            }
                        }
                    }
                }
            }
        }
    })
}

private fun Modifier.aurora(dark: Boolean, phase: State<Float>, turn: VoiceTurn?) = drawWithCache {
    val stops = intArrayOf(0xFF408BFF.toInt(), 0xFFAB73FF.toInt(), 0xFFFE669A.toInt(), 0xFFFFAB5C.toInt(), 0xFF53DFDF.toInt(), 0xFF408BFF.toInt())
    val sweep = SweepGradient(size.width / 2f, size.height / 2f, stops, null)
    val matrix = Matrix()
    val pen = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        style = android.graphics.Paint.Style.STROKE
        shader = sweep
    }
    val radius = 34.dp.toPx()
    val scale = 1.dp.toPx()
    onDrawBehind {
        val p = phase.value
        val energy = max(turn?.level?.floatValue ?: 0f, if (turn?.busy == true) .6f else .1f)
        matrix.setRotate(p, center.x, center.y)
        sweep.setLocalMatrix(matrix)
        val amplitude = (.8f + .15f * sin(p * .05f) + .38f * energy) * if (dark) 1f else .82f
        for (i in 10 downTo 1) {
            pen.strokeWidth = scale * (2f + .42f * i * i) * (1f + energy * .35f)
            pen.alpha = ((if (i == 1) 168f else 56f / i) * amplitude).roundToInt().coerceIn(0,255)
            drawContext.canvas.nativeCanvas.drawRoundRect(0f,0f,size.width,size.height,radius,radius,pen)
        }
    }
}
