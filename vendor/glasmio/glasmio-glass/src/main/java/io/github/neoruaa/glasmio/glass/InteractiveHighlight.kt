package io.github.neoruaa.glasmio.glass

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

fun pressHighlightSpring() = spring(0.5f, 300f, 0.001f)

/** Limit the touch light over bright content independently of the native flex spring. */
val LocalClickGlowPeak = staticCompositionLocalOf { 1f }

class InteractiveHighlight(
    val animationScope: CoroutineScope,
    val position: (size: Size, offset: Offset) -> Offset = { _, offset -> offset }
) {

    internal var pressAnimationSpec: ((isPressed: Boolean) -> AnimationSpec<Float>)? = null
    private val pressProgressAnimationSpec = pressHighlightSpring()
    private val positionAnimationSpec =
        spring(0.5f, 300f, Offset.VisibilityThreshold)

    private val pressProgressAnimation =
        Animatable(0f, 0.001f)
    private val positionAnimation =
        Animatable(Offset.Zero, Offset.VectorConverter, Offset.VisibilityThreshold)

    // UIFlexInteraction uses separate critical springs for the light's appearance and dissipation.
    private val glowProgressAnimation = Animatable(0f, 0.001f)
    private val dissipationAnimation = Animatable(0f, 0.001f)
    internal var materialIsDark: Boolean = false
    internal var materialTint: Color? = null
    internal var materialClear: Boolean = false
    val glowProgress: Float get() = if (pressCancelled) 0f else glowProgressAnimation.value
    val dissipationProgress: Float get() = if (pressCancelled) 0f else dissipationAnimation.value

    private var startPosition = Offset.Zero
    private var pressCancelled by mutableStateOf(false)
    var isPressed by mutableStateOf(false)
        private set
    private var menuPress by mutableStateOf<Pair<Float, Offset>?>(null)
    internal val hasRetainedMenuPress: Boolean get() = menuPress != null
    val pressProgress: Float get() = menuPress?.first ?: if (pressCancelled) 0f else pressProgressAnimation.value
    val offset: Offset get() = menuPress?.second ?: if (pressCancelled) Offset.Zero else positionAnimation.value - startPosition

    internal fun retainMenuPress() {
        if (menuPress == null) menuPress = pressProgress to offset
    }

    internal fun releaseMenuPress() {
        menuPress = null
    }

    /** Share one press lifetime between the real click target and its separately painted face. */
    @Composable
    fun rememberClickSource(): MutableInteractionSource {
        val source = remember(this) { MutableInteractionSource() }
        val glowPeak = LocalClickGlowPeak.current.coerceIn(0f, 1f)
        LaunchedEffect(source, glowPeak) { followClickPress(source, glowPeak) }
        return source
    }

    // Clickable owns press, release and cancellation, including long holds in a scrollable.
    // The pointer observer below only moves the light. A delayed tap may arrive as a
    // press/release pair in one frame, so allow the flex spring to start before release.
    private suspend fun followClickPress(source: InteractionSource, glowPeak: Float) = coroutineScope {
        var active: PressInteraction.Press? = null
        var pressedAt = 0L
        var pendingRelease: Job? = null
        try {
            source.interactions.collect { event ->
                when (event) {
                    is PressInteraction.Press -> {
                        pendingRelease?.cancel()
                        active = event
                        pressedAt = System.nanoTime()
                        startPress(if (event.pressPosition.isSpecified) event.pressPosition else Offset.Zero, glowPeak)
                    }
                    is PressInteraction.Release -> if (active === event.press) {
                        val elapsed = (System.nanoTime() - pressedAt) / 1_000_000L
                        pendingRelease = launch(start = CoroutineStart.UNDISPATCHED) {
                            if (elapsed < 64L) delay(64L - elapsed)
                            if (active === event.press) {
                                active = null
                                endPress()
                            }
                        }
                    }
                    is PressInteraction.Cancel -> if (active === event.press) {
                        pendingRelease?.cancel()
                        active = null
                        cancelPress()
                    }
                    else -> Unit // Hover and focus must not end an active press.
                }
            }
        } finally {
            pendingRelease?.cancel()
            if (active != null) cancelPress()
        }
    }

    fun startPress(position: Offset) = startPress(position, 1f)

    private fun startPress(position: Offset, glowPeak: Float) {
        isPressed = true
        pressCancelled = false
        startPosition = position
        animationScope.launch(start = CoroutineStart.UNDISPATCHED) {
            positionAnimation.snapTo(position)
            dissipationAnimation.snapTo(0f)
            launch(start = CoroutineStart.UNDISPATCHED) {
                pressProgressAnimation.animateTo(1f, pressAnimationSpec?.invoke(true) ?: pressProgressAnimationSpec)
            }
            glowProgressAnimation.animateTo(glowPeak, spring(1f, 3947.8418f, 0.001f))
        }
    }

    fun endPress() {
        isPressed = false
        if (!pressCancelled) animationScope.launch(start = CoroutineStart.UNDISPATCHED) {
            launch(start = CoroutineStart.UNDISPATCHED) {
                pressProgressAnimation.animateTo(0f, pressAnimationSpec?.invoke(false) ?: pressProgressAnimationSpec)
            }
            launch(start = CoroutineStart.UNDISPATCHED) {
                glowProgressAnimation.animateTo(0f, spring(1f, 157.91367f, 0.001f))
            }
            launch(start = CoroutineStart.UNDISPATCHED) {
                dissipationAnimation.animateTo(1f, spring(1f, 157.91367f, 0.001f))
            }
            positionAnimation.animateTo(startPosition, positionAnimationSpec)
        }
    }

    /** A sheet has taken this gesture; only a new down may restore feedback. */
    fun cancelPress() {
        isPressed = false
        pressCancelled = true
        releaseMenuPress()
        animationScope.launch(start = CoroutineStart.UNDISPATCHED) {
            pressProgressAnimation.snapTo(0f)
            glowProgressAnimation.snapTo(0f)
            dissipationAnimation.snapTo(0f)
            positionAnimation.snapTo(startPosition)
        }
    }

    private val renderer = PressHighlightRenderer()

    fun highlightPosition(size: Size): Offset = position(size, positionAnimation.value)

    fun highlightModifier(
        progressProvider: () -> Float = { glowProgress },
        positionProvider: (Size) -> Offset = ::highlightPosition,
        horizontalRadiusProvider: ((Size) -> Float)? = null,
        dissipationProgressProvider: () -> Float = { dissipationProgress },
    ): Modifier = Modifier.drawWithContent {
        val progress = progressProvider()
        if (progress > 0f) renderer.draw(
            this, progress, positionProvider(size),
            horizontalRadius = horizontalRadiusProvider?.invoke(size),
            isDark = materialIsDark,
            tint = materialTint,
            clear = materialClear,
            dissipationProgress = dissipationProgressProvider(),
        )
        drawContent()
    }

    val modifier: Modifier = highlightModifier()

    // A drag consumed by a parent scroll ends position tracking only. Clickable will
    // issue its matching PressInteraction.Cancel when the gesture leaves the button.
    val positionModifier: Modifier = Modifier.pointerInput(this@InteractiveHighlight) {
        inspectDragGestures { change, delta ->
            if (delta != Offset.Zero && isPressed && !pressCancelled) {
                animationScope.launch(start = CoroutineStart.UNDISPATCHED) {
                    positionAnimation.snapTo(change.position)
                }
            }
        }
    }

    val gestureModifier: Modifier =
        // Geometry or layout-direction changes can replace this owner while retaining its scope.
        Modifier.pointerInput(this@InteractiveHighlight) {
            inspectDragGestures(
                onDragStart = { down ->
                    startPress(down.position)
                },
                onDragEnd = {
                    endPress()
                },
                onDragCancel = {
                    endPress()
                }
            ) { change, _ ->
                if (!pressCancelled) animationScope.launch { positionAnimation.snapTo(change.position) }
            }
        }
}
