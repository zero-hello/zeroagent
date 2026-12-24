package me.rerere.zeroagent.ui.designsystem.glass

import io.github.neoruaa.glasmio.core.normalizeGlassDiffusion

/** Diagnostic preferences are local to ZeroAgent and never patch the renderer. */
internal object GlassInspection {
    enum class Mode { Liquid, Standard, Legacy }
    private val selected = androidx.compose.runtime.mutableStateOf(Mode.Liquid)
    var mode: Mode
        get() = selected.value
        set(value) { selected.value = value }
    val bounds = androidx.compose.runtime.mutableStateOf(false)
    /** Transient comparison. Never persisted as the user’s intensity. */
    val intensityOverride = androidx.compose.runtime.mutableStateOf<Float?>(null)
}

internal fun glassIntensityPercent(value: Float) = kotlin.math.round(normalizeGlassDiffusion(value) * 100f).toInt()

internal fun effectiveDiffusion(saved: Float) = normalizeGlassDiffusion(GlassInspection.intensityOverride.value ?: saved)
