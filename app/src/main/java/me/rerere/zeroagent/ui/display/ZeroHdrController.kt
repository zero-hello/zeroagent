package me.rerere.zeroagent.ui.display

import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.staticCompositionLocalOf

import android.content.pm.ActivityInfo
import android.os.Build
import android.view.Display
import android.view.Window
import androidx.annotation.RequiresApi
import java.util.function.Consumer

internal const val MinimumHdrHeadroom = 1.35f
internal const val MaximumHdrHeadroom = 1.65f

internal fun supportsZeroHdr(sdk: Int, hasHdrDisplay: Boolean) = sdk >= 34 && hasHdrDisplay

@Suppress("DEPRECATION")
internal fun Display?.supportsWaterHdr(): Boolean = this != null && Build.VERSION.SDK_INT >= 34 &&
    isHdr && (hdrCapabilities?.supportedHdrTypes?.isNotEmpty() == true) && isHdrSdrRatioAvailable

internal fun desiredZeroHdrHeadroom(ratio: Float): Float =
    if (ratio.isFinite()) ratio.coerceIn(MinimumHdrHeadroom, MaximumHdrHeadroom) else MinimumHdrHeadroom

internal val LocalHdrOutput = staticCompositionLocalOf<State<Float>> { mutableFloatStateOf(1f) }

internal class ZeroHdrController(private val window: Window) {
    private val output = mutableFloatStateOf(1f)
    val headroom: State<Float> get() = output
    private var observedDisplay: Display? = null
    private var enabled = true
    private val ratioListener = Consumer<Display> { display ->
        if (Build.VERSION.SDK_INT >= 34 && enabled && display == observedDisplay) applyOutput(display)
    }

    fun update(enabled: Boolean) {
        this.enabled = enabled
        val display = window.decorView.display
        val active = enabled && display.supportsWaterHdr()
        val mode = if (active) ActivityInfo.COLOR_MODE_HDR else ActivityInfo.COLOR_MODE_DEFAULT
        if (window.colorMode != mode) window.colorMode = mode
        if (Build.VERSION.SDK_INT >= 34) observe(if (active) display else null)
        if (active && display != null && Build.VERSION.SDK_INT >= 34) applyOutput(display)
        else {
            output.floatValue = 1f
            if (Build.VERSION.SDK_INT >= 35 && window.desiredHdrHeadroom != 1f) window.desiredHdrHeadroom = 1f
        }
    }

    fun stop() {
        if (Build.VERSION.SDK_INT >= 34) observe(null)
    }

    @RequiresApi(34)
    private fun observe(display: Display?) {
        val previous = observedDisplay
        if (previous == display) return
        previous?.unregisterHdrSdrRatioChangedListener(ratioListener)
        observedDisplay = display
        display?.registerHdrSdrRatioChangedListener(window.context.mainExecutor, ratioListener)
    }

    @RequiresApi(34)
    private fun applyOutput(display: Display) {
        val preferred = desiredZeroHdrHeadroom(display.hdrSdrRatio)
        output.floatValue = preferred
        if (Build.VERSION.SDK_INT >= 35 && window.desiredHdrHeadroom != preferred) window.desiredHdrHeadroom = preferred
    }
}
