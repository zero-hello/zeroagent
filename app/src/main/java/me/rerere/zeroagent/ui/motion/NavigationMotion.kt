package me.rerere.zeroagent.ui.motion

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.ui.unit.IntOffset

enum class MotionAxis { X, Y }

/** The foreground slides across the window while the page beneath it moves more slowly. */
fun routeTransition(
    forward: Boolean,
    enabled: Boolean,
    rightToLeft: Boolean = false,
    predictiveBack: Boolean = false,
): ContentTransform {
    if (!enabled) return EnterTransition.None togetherWith ExitTransition.None
    val direction = if (rightToLeft) -1 else 1
    val easing = if (predictiveBack) LinearEasing else CubicBezierEasing(.22f, .72f, .24f, 1f)
    val slide = tween<IntOffset>(MotionTokens.RouteTravelMillis, easing = easing)
    fun frontOffset(width: Int) = width * direction
    fun backOffset(width: Int) = (-frontOffset(width) * MotionTokens.RouteParallaxFraction).toInt()

    // The two opaque destinations travel on a single NavDisplay timeline. No overlay
    // or scaled background can survive a reversed transition or expose the page below.
    if (forward) return slideInHorizontally(slide, ::frontOffset) togetherWith slideOutHorizontally(slide, ::backOffset)
    return (slideInHorizontally(slide, ::backOffset) togetherWith
        slideOutHorizontally(slide, ::frontOffset)).apply { targetContentZIndex = -1f }
}

/** Local content transitions use the same relative movement on either axis. */
fun sharedAxisTransition(forward: Boolean, enabled: Boolean, axis: MotionAxis = MotionAxis.X): ContentTransform {
    if (!enabled) return fadeIn(snap()) togetherWith fadeOut(snap())
    val sign = if (forward) 1 else -1
    val enter = if (axis == MotionAxis.X)
        slideInHorizontally(MotionTokens.spatial()) { sign * it / 16 }
    else slideInVertically(MotionTokens.spatial()) { sign * it / 16 }
    val exit = if (axis == MotionAxis.X)
        slideOutHorizontally(MotionTokens.spatial()) { -sign * it / 16 }
    else slideOutVertically(MotionTokens.spatial()) { -sign * it / 16 }
    return (enter + scaleIn(MotionTokens.spatial(), initialScale = .98f) +
        fadeIn(tween(MotionTokens.PageFadeMillis, easing = FastOutSlowInEasing))) togetherWith
        (exit + scaleOut(MotionTokens.spatial(), targetScale = .98f) + fadeOut(tween(MotionTokens.PageFadeMillis, easing = FastOutSlowInEasing)))
}
