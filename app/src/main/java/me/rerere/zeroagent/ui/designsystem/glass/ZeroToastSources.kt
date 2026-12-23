package me.rerere.zeroagent.ui.designsystem.glass

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import io.github.neoruaa.glasmio.glass.render.backdrops.LayerBackdrop
import io.github.neoruaa.glasmio.glass.trackBackdropPosition

/** Sonner opens a popup in a different Compose owner. Share only the route's existing capture. */
internal class ZeroToastSources {
    private class Entry(val page: LayerBackdrop) {
        var area by mutableLongStateOf(0L)
    }

    private val pages = mutableStateListOf<Entry>()

    // A preview can have its own small host. Prefer the last full-page source during transitions.
    val current: LayerBackdrop?
        get() = pages.asReversed().maxByOrNull { it.area }?.page

    @Composable
    fun Register() {
        if (LocalLeavingRoute.current) return
        val page = LocalZeroGlassBackdrop.current as? LayerBackdrop ?: return
        val entry = remember(page) { Entry(page) }
        DisposableEffect(entry) {
            pages.add(entry)
            onDispose { pages.remove(entry) }
        }
        // This transparent sibling always shares the exact origin, size and transform of the
        // capture. Only the popup needs Glasmio's screen-space transform across owners.
        Spacer(Modifier.fillMaxSize().trackBackdropPosition(page).onSizeChanged {
            entry.area = it.width.toLong() * it.height
        })
    }
}

internal val LocalLeavingRoute = staticCompositionLocalOf { false }
internal val LocalZeroToastSources = staticCompositionLocalOf<ZeroToastSources?> { null }
