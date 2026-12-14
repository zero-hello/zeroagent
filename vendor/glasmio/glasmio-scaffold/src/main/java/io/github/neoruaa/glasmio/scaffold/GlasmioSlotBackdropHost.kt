// Adapted from Glasmio v0.1.6 GlassBackdrop.kt (Apache-2.0).
package io.github.neoruaa.glasmio.scaffold

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.neoruaa.glasmio.glass.GlasmioBackdropProvider
import io.github.neoruaa.glasmio.glass.render.backdrops.LayerBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.layerBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberLayerBackdrop
import io.github.neoruaa.glasmio.glass.trackBackdropPosition

/**
 * Variant for slot layouts that measure their bars before subcomposing the body.
 * Only the body is recorded. The caller places it once in the body slot and keeps
 * every bar, FAB and transient control in sibling slots of the same layout.
 */
@Composable
fun <T> GlasmioBackdropHost(
    sampledContent: @Composable (T) -> Unit,
    overlayContent: @Composable (LayerBackdrop, @Composable (T) -> Unit) -> Unit,
) {
    val source = rememberLayerBackdrop()
    GlasmioBackdropProvider(source) {
        overlayContent(source) { padding ->
            Box(Modifier.fillMaxSize().layerBackdrop(source, reuseContent = true).trackBackdropPosition(source)) {
                sampledContent(padding)
            }
        }
    }
}
