package me.rerere.zeroagent.ui.components.ui

import android.content.Context
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.*
import kotlinx.coroutines.channels.Channel
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

internal object TopNotice {
    // Lifecycle callbacks and tool notifications both run on the main thread.
    private var activeHosts = 0
    fun attachHost() { activeHosts++ }
    fun detachHost() { activeHosts-- }
    fun postToolResult(context: Context, message: String, duration: Int) {
        if (activeHosts > 0) post(context, message, duration)
        else android.widget.Toast.makeText(context.applicationContext, message, duration).show()
    }
    val queue = Channel<Pair<String, Duration>>(Channel.CONFLATED)
    fun post(message: String) { queue.trySend(message to 3.seconds) }
    fun post(context: Context, resource: Int, duration: Int) = post(context, context.getString(resource), duration)
    fun post(context: Context, message: CharSequence, duration: Int) {
        queue.trySend(message.toString() to if (duration == android.widget.Toast.LENGTH_LONG) 5.seconds else 3.seconds)
    }
}

@Composable
internal fun TopSnackbar(host: SnackbarHostState) {
    val notice = host.currentSnackbarData ?: return
    val state = LocalNoticeState.current
    DisposableEffect(notice, state) {
        val duration = when (notice.visuals.duration) {
            androidx.compose.material3.SnackbarDuration.Short -> 4.seconds
            androidx.compose.material3.SnackbarDuration.Long -> 10.seconds
            else -> Duration.INFINITE
        }
        state.offer(Banner(notice.visuals.message, duration, snackbar = notice))
        onDispose { if (state.active?.snackbar === notice) state.dismiss() }
    }
}
