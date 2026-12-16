package me.rerere.zeroagent.ui.display

import android.hardware.display.DisplayManager
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.Display
import android.view.Window
import android.view.View
import android.os.Build

internal data class RefreshMode(val id: Int, val width: Int, val height: Int, val hz: Float)

internal fun highestRefreshMode(current: RefreshMode, modes: List<RefreshMode>): RefreshMode =
    modes.asSequence()
        .filter { it.width == current.width && it.height == current.height && it.hz.isFinite() }
        .maxWithOrNull(compareBy<RefreshMode> { it.hz }.thenBy { it.id == current.id })
        ?.takeIf { it.hz > current.hz } ?: current

/** Requests the fastest supported mode without changing the current resolution. */
internal class MaxRefreshRateController(
    private val window: Window,
    private val onDisplayUpdated: () -> Unit = {},
) : DisplayManager.DisplayListener {
    private val displayManager = window.context.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
    private var started = false

    fun start() {
        if (!started) {
            displayManager.registerDisplayListener(this, Handler(Looper.getMainLooper()))
            started = true
        }
        apply()
    }

    fun stop() {
        if (!started) return
        displayManager.unregisterDisplayListener(this)
        if (Build.VERSION.SDK_INT >= 35) window.decorView.requestedFrameRate = View.REQUESTED_FRAME_RATE_CATEGORY_DEFAULT
        started = false
    }

    fun apply() {
        val display = window.decorView.display ?: return
        val current = display.mode.toRefreshMode()
        val preferred = highestRefreshMode(current, display.supportedModes.map { it.toRefreshMode() })
        val attributes = window.attributes
        // A category vote applies to rendering frames, allowing an idle ARR panel to slow down.
        if (Build.VERSION.SDK_INT >= 35) {
            val view = window.decorView
            if (view.requestedFrameRate != View.REQUESTED_FRAME_RATE_CATEGORY_HIGH) {
                view.requestedFrameRate = View.REQUESTED_FRAME_RATE_CATEGORY_HIGH
            }
            if (Build.VERSION.SDK_INT == 35 || display.hasArrSupport()) {
                if (attributes.preferredDisplayModeId != 0 || attributes.preferredRefreshRate != 0f) {
                    attributes.preferredDisplayModeId = 0
                    attributes.preferredRefreshRate = 0f
                    window.attributes = attributes
                }
                return
            }
        }
        if (attributes.preferredDisplayModeId == preferred.id && attributes.preferredRefreshRate == preferred.hz) return
        attributes.preferredDisplayModeId = preferred.id
        attributes.preferredRefreshRate = preferred.hz
        window.attributes = attributes
    }

    override fun onDisplayChanged(displayId: Int) {
        if (window.decorView.display?.displayId != displayId) return
        apply()
        onDisplayUpdated()
    }

    override fun onDisplayAdded(displayId: Int) = Unit
    override fun onDisplayRemoved(displayId: Int) = Unit
}

private fun Display.Mode.toRefreshMode() = RefreshMode(modeId, physicalWidth, physicalHeight, refreshRate)
