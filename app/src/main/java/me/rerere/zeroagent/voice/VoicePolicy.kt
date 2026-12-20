package me.rerere.zeroagent.voice

internal data class VoiceOptions(
    val standby: Boolean = false,
    val threshold: Int = 70,
    val vibrate: Boolean = true,
    val silenceMs: Int = 1000,
    val male: Boolean = false,
    val rate: Float = 1f,
) {
    fun normalized() = copy(threshold = threshold.coerceIn(65, 75),
        silenceMs = silenceMs.takeIf { it in pauses } ?: 1000,
        rate = if (rate.isFinite()) rate.coerceIn(.75f, 1.35f) else 1f)
    companion object { val pauses = listOf(800, 1000, 1500, 2000) }
}

// Sherpa compares the average token score, not a calibrated utterance probability.
// Use GigaSpeech's native 0.25 operating point at the default, in steps of 0.01.
internal fun wakeAcousticThreshold(percent: Int) = (percent.coerceIn(65, 75) - 45) / 100f

internal fun canMonitor(options: VoiceOptions, ready: Boolean, activeSession: Boolean,
    permission: Boolean, modelReady: Boolean, preview: Boolean) =
    options.standby && ready && !activeSession && !preview && permission && modelReady

/** Endpoint clock uses elapsedRealtime. Repeated partials and quiet frames do not delay a send. */
internal class VoiceEndpoint(private val pause: Int) {
    private var lastSpeech: Long? = null
    private var lastText = ""
    private var submitted = false
    fun speech(now: Long) { if (!submitted) lastSpeech = now }
    fun partial(now: Long, text: String) {
        if (text.isNotBlank() && lastText != text) {
            lastText = text
            speech(now)
        }
    }
    fun end(now: Long) { if (lastSpeech == null) speech(now) }
    fun remaining(now: Long): Long = lastSpeech?.let { (it + pause - now).coerceAtLeast(0) } ?: pause.toLong()
    fun claim(now: Long, text: String): Boolean {
        if (submitted || text.isBlank() || remaining(now) > 0) return false
        submitted = true
        return true
    }
}

internal fun sentenceEnd(text: String, offset: Int, final: Boolean): Int {
    if (offset >= text.length) return offset
    val stop = text.indexOfAny(charArrayOf('。','！','？','!','?','\n','；','.'), offset)
    var end = when {
        stop in offset until offset + 160 -> stop + 1
        text.length - offset >= 160 -> offset + 160
        final -> text.length
        else -> offset
    }
    if (end > offset && text[end - 1].isHighSurrogate()) end--
    return end
}
