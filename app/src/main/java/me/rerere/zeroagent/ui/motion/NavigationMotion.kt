package me.rerere.zeroagent.ui.motion

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntOffset
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import me.rerere.zeroagent.ui.components.ui.rememberMotionEnabled
import me.rerere.zeroagent.ui.context.LocalSharedTransitionScope

val LocalMotionRoute = staticCompositionLocalOf<Any?> { null }
val LocalMotionContainerClaimed = staticCompositionLocalOf { false }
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
    val alpha = tween<Float>(MotionTokens.RouteTravelMillis, easing = easing)
    fun frontOffset(width: Int) = width * direction
    fun backOffset(width: Int) = (-frontOffset(width) * MotionTokens.RouteParallaxFraction).toInt()

    if (forward) {
        val recede = slideOutHorizontally(slide, ::backOffset) + scaleOut(alpha, targetScale = .985f)
        return (slideInHorizontally(slide, ::frontOffset) + fadeIn(tween(120), initialAlpha = .88f)) togetherWith recede
    }

    val reveal = slideInHorizontally(slide, ::backOffset) + scaleIn(alpha, initialScale = .985f)
    val dismiss = slideOutHorizontally(slide, ::frontOffset)
    val exit = if (predictiveBack) {
        // NavDisplay seeks this transition directly from system gesture progress.
        dismiss + scaleOut(alpha, targetScale = MotionTokens.RoutePredictiveBackScale)
    } else dismiss + fadeOut(alpha, targetAlpha = .88f)
    return (reveal togetherWith exit).apply { targetContentZIndex = -1f }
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

/** ScaleToBounds 避免每一影格重新量測內容；返回時使用相同卡片鍵值精準回到來源。 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.motionBounds(key: Any?): Modifier {
    if (key == null || !rememberMotionEnabled()) return this
    val shared = LocalSharedTransitionScope.current
    val visibility = LocalNavAnimatedContentScope.current
    return with(shared) {
        this@motionBounds.sharedBounds(
            rememberSharedContentState("container:$key"), visibility,
            boundsTransform = { _, _ -> MotionTokens.effects() },
            resizeMode = SharedTransitionScope.ResizeMode.scaleToBounds(),
            enter = fadeIn(tween(MotionTokens.PageFadeMillis, easing = FastOutSlowInEasing)),
            exit = fadeOut(tween(MotionTokens.PageFadeMillis, easing = FastOutSlowInEasing)),
        )
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.motionElement(key: Any): Modifier {
    if (!rememberMotionEnabled()) return this
    val shared = LocalSharedTransitionScope.current
    val visibility = LocalNavAnimatedContentScope.current
    return with(shared) { this@motionElement.sharedElement(
        rememberSharedContentState("element:$key"), visibility,
        boundsTransform = { _, _ -> MotionTokens.effects() },
    ) }
}
