package io.github.neoruaa.glasmio.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.util.lerp
import io.github.neoruaa.glasmio.glass.InteractiveHighlight
import io.github.neoruaa.glasmio.glass.LiquidMenuSpring
import io.github.neoruaa.glasmio.glass.LiquidMenuSpringSpec
import io.github.neoruaa.glasmio.glass.awaitHorizontalControlGesture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs

/** Advances the tab capsule, lens lift and flex on the same clock with independent springs. */
internal class NavigationTabMotion(
    private val animationScope: CoroutineScope,
    private val isTopBar: Boolean,
    private val density: Float,
    initialCenterPx: Float,
    initialWidthPx: Float,
    private val heightPx: Float,
    private val dragCoordinateSpace: () -> LayoutCoordinates?,
    private val onDragStarted: NavigationTabMotion.(position: Offset) -> Unit,
    private val onDragStopped: NavigationTabMotion.(position: Offset, isTap: Boolean) -> Unit,
    private val onDragCancelled: NavigationTabMotion.() -> Unit,
    private val onDrag: NavigationTabMotion.(position: Offset, amount: Offset) -> Unit,
) {
    private val center = LiquidMenuSpring(if (isTopBar) .05f * density else .195f * density, .5f * density).apply { reset(initialCenterPx) }
    private val width = LiquidMenuSpring(.05f * density, .5f * density).apply { reset(initialWidthPx) }
    private val lift = LiquidMenuSpring(.001f, .015f)
    private val horizontalFlex = LiquidMenuSpring(.001f, .015f).apply { reset(1f) }
    private val verticalFlex = LiquidMenuSpring(.001f, .015f).apply { reset(1f) }
    private val flexDrift = LiquidMenuSpring(.05f * density, .5f * density)
    // Delay the *visual* tracking sample only. The up event always carries the true
    // position, and retargets the current oscillator without resetting its velocity.
    // Track elapsed frame time too. A paused platform clock (e.g. when a
    // Compose frame clock is advanced explicitly) must not pin a pending sample.
    private var trackingClockNanos = 0L
    private val sampleTimes = LongArray(16)
    private val sampleCenters = FloatArray(sampleTimes.size)
    private var readIndex = 0
    private var writeIndex = 0
    private var targetCenter = initialCenterPx
    private var targetWidth = initialWidthPx
    private var tracking = false
    private var liftRequested = false
    private var releasePending = false
    private var liftedFor = 0f
    private var renderJob: Job? = null

    private var filteredPosition = initialCenterPx / density
    private var filteredVelocity = 0f
    private var filteredAcceleration = 0f
    private var movementPending = false
    private var flexSizeFraction = -1f
    private var flexSpec = GlasmioLoupeFlexMotion()
    private var trackingFlexSpring = LiquidMenuSpringSpec(.90f, .50f)
    private var restingFlexSpring = LiquidMenuSpringSpec(1f, .50f)

    var centerPx by mutableFloatStateOf(initialCenterPx)
        private set
    var widthPx by mutableFloatStateOf(initialWidthPx)
        private set
    private val liftProgress = mutableFloatStateOf(0f)
    val pressProgressState: State<Float> get() = liftProgress
    val pressProgress: Float get() = liftProgress.floatValue
    private var flexScale by mutableStateOf(Offset(1f, 1f))
    val scaleX: Float get() = flexScale.x.coerceIn(.955f, 1.18f)
    val scaleY: Float get() = flexScale.y.coerceIn(.912f, 1.035f)
    var flexOffsetPx by mutableFloatStateOf(0f)
        private set
    var isDragging = false
        private set
    val isMoving: Boolean get() = !center.isSettled || !width.isSettled

    private var inputCoordinates: LayoutCoordinates? = null
    fun gestureModifier(highlight: InteractiveHighlight): Modifier = Modifier
        .onGloballyPositioned { inputCoordinates = it }
        .pointerInput(this, highlight) {
            awaitEachGesture {
                val down = awaitFirstDown()
                val downPosition = inTabCoordinates(down.position)
                isDragging = true
                try {
                    highlight.startPress(down.position)
                    press()
                    onDragStarted(downPosition)
                    awaitHorizontalControlGesture(
                        down = down,
                        allowPointerHandoff = false, capture = true,
                        onTap = { up ->
                            finishDrag(up.position, up.uptimeMillis - down.uptimeMillis < viewConfiguration.longPressTimeoutMillis)
                        },
                        onDrag = { _, position, _ ->
                            if (isDragging) {
                                val current = inTabCoordinates(position)
                                onDrag(current, current - downPosition)
                            }
                        },
                        onDragEnd = { _, position -> finishDrag(position, isTap = false) },
                    )
                } finally {
                    highlight.endPress()
                    cancelDrag()
                }
            }
        }

    private fun inTabCoordinates(position: Offset): Offset {
        val source = inputCoordinates
        val destination = dragCoordinateSpace()
        return if (source?.isAttached == true && destination?.isAttached == true) {
            destination.localPositionOf(source, position)
        } else position
    }

    private fun finishDrag(position: Offset, isTap: Boolean) {
        if (!isDragging) return
        isDragging = false
        onDragStopped(inTabCoordinates(position), isTap)
        release()
    }

    private fun cancelDrag() {
        if (!isDragging) return
        isDragging = false
        onDragCancelled()
        release()
    }

    fun moveTo(centerPx: Float, widthPx: Float, tracking: Boolean = false) {
        if (!tracking) readIndex = writeIndex
        if (targetCenter == centerPx && targetWidth == widthPx && this.tracking == tracking) return
        targetCenter = centerPx
        targetWidth = widthPx
        this.tracking = tracking
        // Retarget the same oscillators so the release and reversals inherit their momentum.
        if (tracking && !isTopBar) {
            val slot = writeIndex % sampleTimes.size
            sampleTimes[slot] = maxOf(trackingClockNanos, System.nanoTime()) + 20_000_000L
            sampleCenters[slot] = centerPx
            writeIndex++
            readIndex = maxOf(readIndex, writeIndex - sampleTimes.size)
        } else {
            center.target(centerPx, when {
                tracking -> TopTrackingCenter
                isTopBar -> TopRestingCenter
                else -> BottomRestingCenter
            })
        }
        width.target(widthPx, when {
            !tracking -> RestingWidth
            isTopBar -> TopTrackingWidth
            else -> BottomTrackingWidth
        })
        requestFrames()
    }

    fun snapTo(centerPx: Float, widthPx: Float) {
        readIndex = writeIndex
        targetCenter = centerPx
        targetWidth = widthPx
        tracking = false
        center.reset(centerPx)
        width.reset(widthPx)
        resetFlex()
        publish()
    }

    fun press() {
        releasePending = false
        if (!liftRequested) liftedFor = 0f
        liftRequested = true
        lift.target(1f, LensLift)
        requestFrames()
    }

    fun release() {
        if (!liftRequested) return
        releasePending = true
        requestFrames()
    }

    fun cancelPress() {
        readIndex = writeIndex
        isDragging = false
        liftRequested = false
        releasePending = false
        liftedFor = 0f
        lift.reset(0f)
        resetFlex()
        publish()
    }

    private val needsFrame: Boolean
        get() = readIndex != writeIndex || isMoving || !lift.isSettled || releasePending ||
            (liftRequested && liftedFor < MinimumLiftSeconds) ||
            movementPending || !horizontalFlex.isSettled || !verticalFlex.isSettled || !flexDrift.isSettled

    private fun requestFrames() {
        if (renderJob?.isActive == true || !needsFrame) return
        renderJob = animationScope.launch {
            var previousFrame = 0L
            val motion = coroutineContext[MotionDurationScale]
            while (needsFrame) withFrameNanos { now ->
                val scale = motion?.scaleFactor ?: 1f
                val elapsed = if (previousFrame == 0L) 0L else (now - previousFrame).coerceAtLeast(0L)
                trackingClockNanos = maxOf(System.nanoTime(), trackingClockNanos + elapsed)
                if (readIndex != writeIndex) {
                    val cutoff = if (scale <= 0f) Long.MAX_VALUE else trackingClockNanos
                    while (readIndex < writeIndex && sampleTimes[readIndex % sampleTimes.size] <= cutoff) {
                        center.target(sampleCenters[readIndex % sampleTimes.size], TrackingCenter)
                        readIndex++
                    }
                }
                if (scale <= 0f) {
                    center.finish()
                    width.finish()
                    if (releasePending) liftRequested = false
                    releasePending = false
                    liftedFor = MinimumLiftSeconds
                    lift.reset(if (liftRequested) 1f else 0f)
                    resetFlex()
                    publish()
                } else if (previousFrame != 0L) {
                    advance((now - previousFrame) / 1_000_000_000f / scale)
                }
                previousFrame = now
            }
        }
    }

    internal fun advance(seconds: Float) {
        if (seconds <= 0f) return
        val dt = seconds.coerceAtMost(.1f)
        val positionWasMoving = !center.isSettled
        center.advance(dt)
        width.advance(dt)
        lift.advance(dt)
        if (liftRequested) liftedFor = (liftedFor + dt).coerceAtMost(MinimumLiftSeconds)
        if (releasePending && liftedFor >= MinimumLiftSeconds &&
            abs(center.value - targetCenter) <= 8f * density
        ) {
            releasePending = false
            liftRequested = false
            lift.target(0f, LensLift)
        }
        if (positionWasMoving || movementPending) updateFlex(dt)
        horizontalFlex.advance(dt)
        verticalFlex.advance(dt)
        flexDrift.advance(dt)
        publish()
    }

    private fun updateFlex(dt: Float) {
        val position = center.value / density
        val alpha = loupeLowPassAlpha(.3f, dt)
        val nextPosition = lerp(filteredPosition, position, alpha)
        val nextVelocity = lerp(filteredVelocity, (nextPosition - filteredPosition) / dt, alpha)
        val acceleration = (abs(nextVelocity) - abs(filteredVelocity)) / dt
        filteredAcceleration = lerp(filteredAcceleration, acceleration, alpha)
        filteredPosition = nextPosition
        filteredVelocity = nextVelocity
        movementPending = !center.isSettled || abs(filteredPosition - position) > .01f ||
            abs(filteredVelocity) > .1f || abs(filteredAcceleration) > 2f
        val liveWidth = (width.value / density + 6f * lift.value).coerceAtLeast(1f)
        val liveHeight = heightPx / density + 2f * lift.value
        val sizeFraction = ((minOf(liveWidth, liveHeight) - 37f) / 33f).coerceIn(0f, 1f)
        if (sizeFraction != flexSizeFraction) {
            flexSizeFraction = sizeFraction
            flexSpec = GlasmioLoupeFlexMotion(
                minScale = lerp(.90f, .75f, sizeFraction),
                maxScale = lerp(1.10f, 1.15f, sizeFraction),
                scalePoints = lerp(10f, 100f, sizeFraction),
                normalization = lerp(2000f, 2500f, sizeFraction),
            )
            val response = lerp(.22f, .285f, sizeFraction)
            trackingFlexSpring = LiquidMenuSpringSpec(lerp(.62f, .71f, sizeFraction), response)
            restingFlexSpring = LiquidMenuSpringSpec(lerp(.56f, .62f, sizeFraction), .315f)
        }
        val spring = if (tracking) trackingFlexSpring else restingFlexSpring
        val flex = if (movementPending) loupeFlex(
            Offset(filteredAcceleration, 0f), Offset(filteredVelocity, 0f),
            liveWidth, liveHeight, flexSpec,
        ) else GlasmioLoupeFlex()
        // Sample in dp/s, not pixels/frame. A quick flick stretches only the optical
        // layer. Preserve both spring velocities when the finger is released.
        val speed = (abs(filteredVelocity) / 920f).coerceIn(0f, 1f)
        val stretch = if (isTopBar) 0f else speed * .155f
        horizontalFlex.target(1f + (flex.scale.x - 1f) * .32f + stretch, spring)
        verticalFlex.target(1f + (flex.scale.y - 1f) * .22f - stretch * .47f, spring)
        flexDrift.target(flex.drift.x * density, spring)
    }

    private fun resetFlex() {
        filteredPosition = center.value / density
        filteredVelocity = 0f
        filteredAcceleration = 0f
        movementPending = false
        horizontalFlex.reset(1f)
        verticalFlex.reset(1f)
        flexDrift.reset(0f)
    }

    private fun publish() {
        centerPx = center.value
        widthPx = width.value
        liftProgress.floatValue = lift.value
        flexScale = Offset(horizontalFlex.value, verticalFlex.value)
        flexOffsetPx = flexDrift.value
    }

    private companion object {
        const val MinimumLiftSeconds = .22f
        val TopTrackingCenter = LiquidMenuSpringSpec(.85f, .20f)
        val TrackingCenter = LiquidMenuSpringSpec(.90f, (2.0 * kotlin.math.PI / 32.0).toFloat())
        val TopRestingCenter = LiquidMenuSpringSpec(.90f, .40f)
        val BottomRestingCenter = LiquidMenuSpringSpec(.61f, .322f)
        val TopTrackingWidth = LiquidMenuSpringSpec(.90f, .30f)
        val BottomTrackingWidth = LiquidMenuSpringSpec(.85f, .30f)
        val RestingWidth = LiquidMenuSpringSpec(.73f, .31f)
        val LensLift = LiquidMenuSpringSpec(.63f, .31f)
    }
}
