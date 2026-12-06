package me.rerere.zeroagent.ui.display

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View

internal enum class ZeroHaptic { SelectionTick, SoftImpact, Success, Warning }

internal fun View.zeroHaptic(event: ZeroHaptic) {
    val feedback = when (event) {
        ZeroHaptic.SelectionTick -> HapticFeedbackConstants.CLOCK_TICK
        ZeroHaptic.SoftImpact -> HapticFeedbackConstants.KEYBOARD_TAP
        ZeroHaptic.Success -> HapticFeedbackConstants.CONFIRM
        ZeroHaptic.Warning -> HapticFeedbackConstants.REJECT
    }
    if (Build.VERSION.SDK_INT >= 31) performHapticFeedback(feedback)
}
