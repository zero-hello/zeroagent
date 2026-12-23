package me.rerere.zeroagent.voice

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import com.k2fsa.sherpa.onnx.*
import kotlinx.coroutines.*
import java.io.File
import java.util.concurrent.atomic.AtomicReference

private fun openSpotter(directory: File, threshold: Int): KeywordSpotter {
    fun file(name: String) = File(directory, name).absolutePath
    return KeywordSpotter(config = KeywordSpotterConfig(
        featConfig = FeatureConfig(sampleRate = 16000, featureDim = 80),
        modelConfig = OnlineModelConfig(
            transducer = OnlineTransducerModelConfig(
                encoder = file("encoder-epoch-12-avg-2-chunk-16-left-64.int8.onnx"),
                decoder = file("decoder-epoch-12-avg-2-chunk-16-left-64.onnx"),
                joiner = file("joiner-epoch-12-avg-2-chunk-16-left-64.int8.onnx")),
            tokens = file("tokens.txt"), modelType = "zipformer2", numThreads = 1, provider = "cpu"),
        keywordsFile = file("keywords.txt"), keywordsThreshold = wakeAcousticThreshold(threshold),
    ))
}

/** Validate the very same stream configuration without starting AudioRecord. */
internal fun verifyWakeStream(directory: File) {
    val spotter = openSpotter(directory, 70)
    try { spotter.createStream().release() } finally { spotter.release() }
}

internal interface WakeEngine {
    suspend fun awaitKeyword(threshold: Int): Boolean
    fun interrupt()
}

/** All JNI ownership stays on this IO job. stop() unblocks read before the next input opens. */
internal class SherpaWakeEngine(private val app: Context) : WakeEngine {
    private val recording = AtomicReference<AudioRecord?>(null)
    override fun interrupt() { recording.get()?.let { runCatching { it.stop() } } }

    @SuppressLint("MissingPermission")
    override suspend fun awaitKeyword(threshold: Int): Boolean = withContext(Dispatchers.IO) {
        if (!app.canRecord()) return@withContext false
        val directory = WakeModelStore.directory(app)
        val spotter = openSpotter(directory, threshold)
        try {
            val stream = spotter.createStream()
            try {
                ensureActive()
                val min = AudioRecord.getMinBufferSize(16000, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
                check(min > 0)
                val input = AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, 16000,
                    AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(min * 2, 3200))
                var echo: AcousticEchoCanceler? = null
                try {
                    check(input.state == AudioRecord.STATE_INITIALIZED)
                    if (AcousticEchoCanceler.isAvailable()) {
                        echo = runCatching { AcousticEchoCanceler.create(input.audioSessionId) }.getOrNull()
                        runCatching { echo?.enabled = true }
                    }
                    recording.set(input)
                    ensureActive()
                    input.startRecording()
                    check(input.recordingState == AudioRecord.RECORDSTATE_RECORDING)
                    val pcm = ShortArray(320)
                    val samples = FloatArray(pcm.size)
                    var used = 0
                    while (isActive) {
                        val n = input.read(pcm, used, pcm.size - used, AudioRecord.READ_BLOCKING)
                        if (n <= 0) break
                        used += n
                        if (used != pcm.size) continue
                        used = 0
                        for (i in pcm.indices) samples[i] = pcm[i] / 32768f
                        stream.acceptWaveform(samples, 16000)
                        while (spotter.isReady(stream)) {
                            ensureActive()
                            spotter.decode(stream)
                            if (spotter.getResult(stream).keyword.isNotBlank()) return@withContext true
                        }
                    }
                    false
                } finally {
                    recording.compareAndSet(input, null)
                    runCatching { input.stop() }
                    echo?.release()
                    input.release()
                }
            } finally { stream.release() }
        } finally { spotter.release() }
    }
}
