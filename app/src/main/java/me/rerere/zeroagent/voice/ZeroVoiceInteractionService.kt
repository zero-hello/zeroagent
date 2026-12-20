package me.rerere.zeroagent.voice

import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.*
import android.service.voice.VoiceInteractionService
import android.service.voice.VoiceInteractionSession
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

/** The two bound Android services run in one application process. A session owns the mic until hide. */
internal object VoiceGate {
    val session = MutableStateFlow(false)
    val preview = MutableStateFlow(false)
    val monitor = MutableStateFlow("未待機")
    val released = MutableStateFlow(true)
    var owner: ZeroVoiceInteractionService? = null
    fun visible(show: Boolean) {
        if (show) owner?.interruptMic()
        session.value = show
    }
}

class ZeroVoiceInteractionService : VoiceInteractionService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val permission = MutableStateFlow(false)
    private var wake: WakeEngine? = null
    private var observer: Job? = null
    private var timeout: Job? = null
    internal fun refreshPermission() { permission.value = canRecord() }
    override fun onReady() {
        super.onReady()
        if (observer?.isActive == true) return
        VoiceGate.owner = this
        permission.value = canRecord()
        val settings = VoiceSettings.get(this)
        observer = scope.launch {
            WakeModelStore.reload(this@ZeroVoiceInteractionService)
            combine(settings.options, VoiceGate.session, VoiceGate.preview, permission, WakeModelStore.status) { options, session, preview, permitted, model ->
                val listen = canMonitor(options, true, session, permitted, model.ready && !model.busy, preview)
                if (listen) options.threshold to model.revision else null
            }.distinctUntilChanged().onEach { interruptMic() }.collectLatest { request ->
                if (request == null) { VoiceGate.monitor.value = "未待機"; return@collectLatest }
                while (currentCoroutineContext().isActive && !VoiceGate.session.value) {
                    val engine = SherpaWakeEngine(applicationContext)
                    wake = engine
                    VoiceGate.released.value = false
                    VoiceGate.monitor.value = "正在聆聽 Hey Zero"
                    val detected = try {
                        engine.awaitKeyword(request.first)
                    } catch (e: CancellationException) { throw e }
                    catch (_: LinkageError) { VoiceGate.monitor.value = "裝置無法載入語音引擎"; return@collectLatest }
                    catch (_: Exception) { false }
                    finally { wake = null; VoiceGate.released.value = true }
                    ensureActive()
                    if (detected && settings.options.value.standby && !VoiceGate.preview.value && !VoiceGate.session.value) {
                        present(true)
                        return@collectLatest
                    }
                    VoiceGate.monitor.value = "收音暫停，稍後重試"
                    delay(5000)
                }
            }
        }
    }
    internal fun interruptMic() { wake?.interrupt() }
    private fun present(heard: Boolean) {
        VoiceGate.visible(true)
        timeout?.cancel()
        timeout = scope.launch { delay(5000); VoiceGate.visible(false) }
        if (heard) {
            if (VoiceSettings.get(this).options.value.vibrate) runCatching {
                getSystemService(VibratorManager::class.java)?.defaultVibrator?.vibrate(
                    VibrationEffect.createWaveform(longArrayOf(0, 43, 42, 69), intArrayOf(0, 216, 0, 255), -1),
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION).build())
            }
            scope.launch {
                val tone = runCatching { ToneGenerator(AudioManager.STREAM_NOTIFICATION, 58) }.getOrNull() ?: return@launch
                try { tone.startTone(ToneGenerator.TONE_PROP_ACK, 100); delay(150) } finally { tone.release() }
            }
        }
        runCatching { showSession(Bundle().apply { putBoolean("heard", heard) }, VoiceInteractionSession.SHOW_WITH_ASSIST) }
            .onFailure { VoiceGate.visible(false) }
    }
    override fun onLaunchVoiceAssistFromKeyguard() = present(false)
    override fun onPrepareToShowSession(args: Bundle, flags: Int) {
        super.onPrepareToShowSession(args, flags)
        VoiceGate.visible(true)
    }
    internal fun sessionShown() { timeout?.cancel(); VoiceGate.visible(true) }
    override fun onShowSessionFailed(args: Bundle) {
        super.onShowSessionFailed(args)
        timeout?.cancel()
        VoiceGate.visible(false)
    }
    private fun shutdownMonitor() {
        interruptMic()
        scope.coroutineContext.cancelChildren()
        if (VoiceGate.owner === this) {
            VoiceGate.owner = null
            VoiceGate.session.value = false
            VoiceGate.monitor.value = "未待機"
        }
    }
    override fun onShutdown() { shutdownMonitor(); super.onShutdown() }
    override fun onDestroy() { shutdownMonitor(); scope.cancel(); super.onDestroy() }
}
