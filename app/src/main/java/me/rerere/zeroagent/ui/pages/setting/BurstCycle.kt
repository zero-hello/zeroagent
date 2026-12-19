package me.rerere.zeroagent.ui.pages.setting

internal class BurstTapWindow {
    private val taps = ArrayDeque<Long>()
    fun tap(at: Long): Int {
        while (taps.isNotEmpty() && at - taps.first() > 2_000L) taps.removeFirst()
        taps.addLast(at)
        val n = taps.size
        if (n == 6) taps.clear()
        return n
    }
}

internal enum class BurstPhase { Ready, Charging, Cooling, Burst, Rebuild }

/** Monotonic clock, independent of device refresh rate. The same press cannot fire twice. */
internal class BurstCycle {
    var phase = BurstPhase.Ready
        private set
    var energy = 0f
        private set
    var elapsed = 0f
        private set
    var count = 0
        private set
    private var start = 0L
    private var initial = 0f
    private var held = false
    fun press(now: Long) {
        if (held) return
        held = true
        if (phase != BurstPhase.Ready && phase != BurstPhase.Cooling) return
        start = now
        initial = energy
        phase = BurstPhase.Charging
    }
    fun release(now: Long) {
        held = false
        update(now)
        if (phase != BurstPhase.Charging) return
        phase = BurstPhase.Cooling
        start = now
        initial = energy
    }
    fun update(now: Long) {
        val age = (now - start).coerceAtLeast(0L)
        when (phase) {
            BurstPhase.Ready -> Unit
            BurstPhase.Charging -> {
                val f = (age / 2000f).coerceAtMost(1f)
                energy = initial + (1f - initial) * f * (.44f + .56f * f)
                if (age >= 2000L) {
                    count++
                    phase = BurstPhase.Burst
                    start = now
                    elapsed = 0f
                    energy = 0f
                }
            }
            BurstPhase.Cooling -> {
                val f = 1f - (age / 420f).coerceAtMost(1f)
                energy = initial * f * f
                if (f == 0f) phase = BurstPhase.Ready
            }
            BurstPhase.Burst, BurstPhase.Rebuild -> {
                elapsed = age * .001f
                if (age >= 1550) phase = BurstPhase.Rebuild
                if (age >= 2330) { phase = BurstPhase.Ready; elapsed = 0f }
            }
        }
    }
}
