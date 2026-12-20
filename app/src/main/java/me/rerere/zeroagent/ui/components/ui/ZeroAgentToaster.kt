package me.rerere.zeroagent.ui.components.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.CompositingStrategy
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import io.github.neoruaa.glasmio.glass.GlassMotionClock
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.dokar.sonner.ToastType
import com.kyant.capsule.ContinuousRoundedRectangle
import kotlinx.coroutines.delay
import me.rerere.zeroagent.R
import me.rerere.zeroagent.ui.designsystem.ZeroIcons
import me.rerere.zeroagent.ui.designsystem.ZeroTheme
import me.rerere.zeroagent.ui.designsystem.glass.*
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

internal class Banner(val message: String, val duration: Duration, val type: ToastType = ToastType.Info,
    val snackbar: SnackbarData? = null)

class ToasterState {
    internal var bannerVisible by mutableStateOf(false)
    internal var active by mutableStateOf<Banner?>(null)
        private set
    internal fun offer(next: Banner) {
        val previous = active
        active = next
        if (previous?.snackbar !== next.snackbar) previous?.snackbar?.dismiss()
    }
    fun show(message: String, type: ToastType = ToastType.Info, duration: Duration = 3.seconds) =
        offer(Banner(message, duration, type))
    internal fun dismiss(expected: Banner? = active) {
        if (active !== expected) return
        active = null
        expected?.snackbar?.dismiss()
    }
}
internal val LocalNoticeState = staticCompositionLocalOf { ToasterState() }
@Composable fun rememberToasterState() = LocalNoticeState.current

@Composable
internal fun ZeroAgentToaster(state: ToasterState, darkTheme: Boolean) {
    if (!hasNoticeLayer()) NoticeLayer()
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(state, owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            TopNotice.attachHost()
            try { for ((message, duration) in TopNotice.queue) state.show(message, duration = duration) }
            finally { TopNotice.detachHost() }
        }
    }
}

@Composable
internal fun NoticeLayer() {
    val state = LocalNoticeState.current
    val active = state.active
    var rendered by remember { mutableStateOf<Banner?>(null) }
    val progress = remember { Animatable(0f) }
    var drag by remember { mutableFloatStateOf(0f) }
    val rebound = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    fun settleDrag() {
        val from = drag
        scope.launch {
            rebound.snapTo(from)
            drag = 0f
            rebound.animateTo(0f, spring(.82f, 620f))
        }
    }
    val access = LocalAccessibilityManager.current
    val view = androidx.compose.ui.platform.LocalView.current
    LaunchedEffect(active) {
        suspend fun move(target: Float) {
            if (progress.value == target) return
            val clock = coroutineContext[MonotonicFrameClock] ?: return progress.snapTo(target)
            val hz = view.display?.refreshRate ?: 60f
            val spec = if (target == 0f) spring<Float>(.96f, 760f) else spring(.83f, 520f)
            if (hz > 120.5f) withContext(GlassMotionClock(clock, hz)) { progress.animateTo(target, spec) }
            else progress.animateTo(target, spec)
        }
        if (active == null) {
            move(0f)
            rendered = null
        } else {
            drag = 0f
            rebound.snapTo(0f)
            rendered = active
            move(1f)
            val timeout = active.duration.inWholeMilliseconds
            delay(access?.calculateRecommendedTimeoutMillis(timeout, true, true, true) ?: timeout)
            state.dismiss(active)
        }
    }
    val item = rendered ?: return
    DisposableEffect(state) {
        state.bannerVisible = true
        onDispose { state.bannerVisible = false }
    }
    val displayed by rememberUpdatedState(item)
    val source = LocalZeroToastSources.current?.current
    val colors = ZeroTheme.colors
    CompositionLocalProvider(LocalZeroGlassBackdrop provides source) {
        Box(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp).padding(top = 98.dp).clipToBounds(), contentAlignment = Alignment.TopCenter) {
            ZeroGlassSurface(Modifier.widthIn(max = 500.dp).graphicsLayer {
                val p = progress.value
                compositingStrategy = CompositingStrategy.ModulateAlpha
                translationY = (p - 1f) * size.height + drag + rebound.value
                alpha = p.coerceIn(0f, 1f)
            }.graphicsLayer {
                // Cache just the composed lens and label at the resting size. The parent moves that layer.
                compositingStrategy = CompositingStrategy.Offscreen
            }.semantics { liveRegion = LiveRegionMode.Polite }.pointerInput(state, item.message, item.type) {
                detectVerticalDragGestures(onDragEnd = {
                    if (drag < -18.dp.toPx()) state.dismiss(displayed) else settleDrag()
                }, onDragCancel = ::settleDrag) { change, delta ->
                    change.consume(); drag = (drag + delta).coerceAtMost(0f)
                }
            }, role = GlassRole.Notice, shape = ContinuousRoundedRectangle(26.dp)) {
                Row(Modifier.padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(item.message, Modifier.weight(1f, fill = false), color = if (item.type == ToastType.Error) colors.destructive else colors.textPrimary,
                        style = MaterialTheme.typography.bodyMedium)
                    item.snackbar?.let { data -> data.visuals.actionLabel?.let { label ->
                        TextButton(onClick = data::performAction) { Text(label) }
                    } }
                    IconButton(onClick = { state.dismiss(item) }) {
                        Icon(ZeroIcons.Close, stringResource(R.string.quick_chat_close), Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}
