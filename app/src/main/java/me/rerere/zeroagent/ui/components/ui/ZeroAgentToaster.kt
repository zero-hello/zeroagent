package me.rerere.zeroagent.ui.components.ui

import androidx.compose.runtime.*
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.repeatOnLifecycle
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import me.rerere.zeroagent.ui.mochi.ZeroIcons
import ui.feice.mochi.basic.MochiToastHost
import ui.feice.mochi.basic.MochiToastState
import ui.feice.mochi.basic.rememberMochiToastState

internal val LocalSetupNotices = staticCompositionLocalOf<SnapshotStateMap<Any, Int>?> { null }

enum class ToastType { Info, Error, Warning, Success }

/** Receives messages from existing ViewModels and the activity notice channel. */
class ToasterState internal constructor(internal val host: MochiToastState, private val scope: CoroutineScope) {
    internal var queued by mutableIntStateOf(0)
        private set
    fun show(message: String, type: ToastType = ToastType.Info, duration: Duration = 2200.milliseconds) {
        if (message.isBlank()) return
        scope.launch {
            queued++
            try {
                val symbol = when (type) {
                    ToastType.Error, ToastType.Warning -> ZeroIcons.Alert
                    ToastType.Success -> ZeroIcons.CheckCircle
                    ToastType.Info -> null
                }
                host.enqueue(title = message, durationMillis = duration.inWholeMilliseconds.coerceAtLeast(1L),
                    icon = symbol?.let { icon -> { tint -> Icon(icon, contentDescription = null, tint = tint) } })
            } finally { queued-- }
        }
    }
}

@Composable
fun rememberToasterState(): ToasterState {
    val state = rememberMochiToastState()
    val scope = rememberCoroutineScope()
    return remember(state, scope) { ToasterState(state, scope) }
}

@Composable
internal fun ZeroAgentToaster(state: ToasterState, darkTheme: Boolean) {
    val notices = LocalSetupNotices.current
    val active = state.queued > 0
    val clearance = with(LocalDensity.current) { (72.dp * fontScale.coerceAtLeast(1f)).roundToPx() }
    DisposableEffect(notices, active, clearance, state) {
        if (active && notices != null) notices[state] = clearance
        onDispose { notices?.remove(state) }
    }
    val owner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    androidx.compose.runtime.LaunchedEffect(state, owner) {
        owner.lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
            TopNotice.attachHost()
            try {
                for (notice in TopNotice.queue) state.show(notice.first, duration = notice.second)
            } finally { TopNotice.detachHost() }
        }
    }
    MochiToastHost(state.host, Modifier.padding(top = if (notices == null) 72.dp else 0.dp))
}
