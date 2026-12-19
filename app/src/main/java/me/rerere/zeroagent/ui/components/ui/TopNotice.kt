package me.rerere.zeroagent.ui.components.ui

import android.content.Context
import androidx.compose.animation.*
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.unit.*
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import me.rerere.zeroagent.ui.designsystem.ZeroToast

internal object TopNotice {
    // Lifecycle callbacks and tool notifications both run on the main thread.
    private var activeHosts = 0
    fun attachHost() { activeHosts++ }
    fun detachHost() { activeHosts-- }
    fun postToolResult(context: Context, message: String, duration: Int) {
        if (activeHosts > 0) post(context, message, duration)
        else android.widget.Toast.makeText(context.applicationContext, message, duration).show()
    }
    val queue = Channel<Pair<String, Duration>>(8, BufferOverflow.DROP_OLDEST)
    fun post(message: String) { queue.trySend(message to 3.seconds) }
    fun post(context: Context, resource: Int, duration: Int) = post(context, context.getString(resource), duration)
    fun post(context: Context, message: CharSequence, duration: Int) {
        queue.trySend(message.toString() to if (duration == android.widget.Toast.LENGTH_LONG) 5.seconds else 3.seconds)
    }
}

@Composable
internal fun Modifier.dismissUp(dismiss: () -> Unit): Modifier {
    val current by rememberUpdatedState(dismiss)
    return pointerInput(Unit) {
        var distance = 0f
        detectVerticalDragGestures(onDragStart = { distance = 0f }, onDragEnd = {
            if (distance < -18.dp.toPx()) current()
        }) { pointer, dy -> pointer.consume(); distance += dy }
    }
}

@Composable
internal fun TopSnackbar(host: SnackbarHostState) {
    val current = host.currentSnackbarData
    val motion = remember { androidx.compose.animation.core.MutableTransitionState(false) }
    var data by remember { mutableStateOf(current) }
    val accessibility = androidx.compose.ui.platform.LocalAccessibilityManager.current
    LaunchedEffect(current) {
        if (current != null) data = current
        motion.targetState = current != null
        if (current != null) {
            val timeout = when (current.visuals.duration) {
                androidx.compose.material3.SnackbarDuration.Short -> 4000L
                androidx.compose.material3.SnackbarDuration.Long -> 10000L
                else -> return@LaunchedEffect
            }
            delay(accessibility?.calculateRecommendedTimeoutMillis(timeout, true, true, current.visuals.actionLabel != null) ?: timeout)
            current.dismiss()
        }
    }
    if (!motion.currentState && !motion.targetState) return
    val source = rememberPopupGlassSource()
    Popup(popupPositionProvider = remember { object : PopupPositionProvider {
        override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize) =
            IntOffset((windowSize.width - popupContentSize.width) / 2, 0)
    } }) {
        Box(Modifier.fillMaxWidth().statusBarsPadding().padding(12.dp), contentAlignment = Alignment.TopCenter) {
            AnimatedVisibility(motion, enter = slideInVertically { -it } + fadeIn(), exit = slideOutVertically { -it } + fadeOut()) {
                PopupGlassScope(source) {
                    data?.let { entry -> ZeroToast(entry, Modifier.dismissUp { entry.dismiss() }) }
                }
            }
        }
    }
}
