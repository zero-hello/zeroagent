package me.rerere.zeroagent.ui.components.ai

import ui.feice.mochi.basic.MochiSurface
import ui.feice.mochi.shape.MochiCapsule

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.State
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import me.rerere.zeroagent.ui.components.ui.ToastType
import me.rerere.zeroagent.ui.mochi.ZeroIcons
import me.rerere.zeroagent.R
import me.rerere.zeroagent.ui.context.LocalToaster

@Composable
internal fun HoldToDictate(onText: (String) -> Unit) {
    val latestDictation = rememberUpdatedState(rememberDictation(onText))
    val dictation = latestDictation.value
    val label = stringResource(if (dictation.listening.value) R.string.dictate_recording else R.string.dictate_hold)
    MochiSurface(modifier = Modifier.size(48.dp).semantics {
        role = Role.Button
        contentDescription = label
        onClick {
            if (dictation.listening.value) dictation.release() else if (dictation.start()) dictation.releaseOnResult()
            true
        }
    }.pointerInput(latestDictation) {
        detectTapGestures(onPress = {
            val current = latestDictation.value
            if (current.start()) {
                if (tryAwaitRelease()) current.release() else current.cancel()
            }
        })
    }, shape = MochiCapsule, color = MaterialTheme.colorScheme.secondaryContainer) {
        Box(contentAlignment = Alignment.Center) { Icon(ZeroIcons.Mic, contentDescription = null) }
    }
}

internal class DictationControls(
    val listening: State<Boolean>,
    val level: State<Float>,
    val transcript: State<String>,
    val start: () -> Boolean,
    val release: () -> Unit,
    val releaseOnResult: () -> Unit,
    val cancel: () -> Unit,
)

@Composable
internal fun rememberDictation(onText: (String) -> Unit): DictationControls {
    val context = LocalContext.current
    val resources = LocalResources.current
    val textCallback by rememberUpdatedState(onText)
    val toaster = LocalToaster.current
    val listeningState = remember { mutableStateOf(false) }
    var listening by listeningState
    val level = remember { mutableStateOf(0f) }
    val transcript = remember { mutableStateOf("") }
    var released by remember { mutableStateOf(false) }
    var pendingText by remember { mutableStateOf<String?>(null) }
    var processing by remember { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) toaster.show(resources.getString(R.string.dictate_permission), type = ToastType.Warning)
    }
    val recognizer = remember(context) {
        if (SpeechRecognizer.isRecognitionAvailable(context)) SpeechRecognizer.createSpeechRecognizer(context) else null
    }
    DisposableEffect(recognizer) {
        recognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) = Unit
            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) { level.value = (rmsdB / 12f).coerceIn(0f, 1f) }
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEndOfSpeech() { level.value = 0f }
            override fun onError(error: Int) {
                if (!processing) return
                listening = false
                processing = false
                if (error != SpeechRecognizer.ERROR_CLIENT) {
                    toaster.show(resources.getString(R.string.dictate_no_result), type = ToastType.Warning)
                }
            }
            override fun onResults(results: Bundle?) {
                if (!processing) return
                val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                    ?.let { me.rerere.zeroagent.data.voice.Rambler.clean(context, it) }?.takeIf { it.isNotBlank() }
                if (released) {
                    listening = false
                    processing = false
                    text?.let(textCallback)
                } else {
                    pendingText = text.orEmpty()
                }
            }
            override fun onPartialResults(partialResults: Bundle?) {
                if (!processing || released) return
                val raw = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                transcript.value = me.rerere.zeroagent.data.voice.Rambler.clean(context, raw)
            }
            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })
        onDispose { recognizer?.cancel(); recognizer?.destroy() }
    }
    fun start(): Boolean {
        if (recognizer == null) {
            toaster.show(resources.getString(R.string.dictate_unavailable), type = ToastType.Warning)
            return false
        }
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            permission.launch(Manifest.permission.RECORD_AUDIO)
            return false
        }
        if (processing) return false
        return try {
            transcript.value = ""
            recognizer.startListening(me.rerere.zeroagent.data.voice.Rambler.configure(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)))
            level.value = 0f
            pendingText = null
            released = false
            listening = true
            processing = true
            true
        } catch (_: RuntimeException) {
            toaster.show(resources.getString(R.string.dictate_unavailable), type = ToastType.Warning)
            false
        }
    }
    return DictationControls(listeningState, level, transcript, ::start, release = {
        if (processing) {
            listening = false
            released = true
            val heldResult = pendingText
            pendingText = null
            if (heldResult == null) recognizer?.stopListening() else {
                processing = false
                heldResult.takeIf { it.isNotBlank() }?.let(textCallback)
            }
        }
    }, releaseOnResult = { released = true }, cancel = {
        if (processing) {
            listening = false
            processing = false
            pendingText = null
            recognizer?.cancel()
        }
    })
}

internal fun Modifier.holdForDictation(enabled: Boolean, controls: State<DictationControls?>): Modifier =
    if (!enabled) this else pointerInput(controls) {
        val cancelDistance = 48.dp.toPx()
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            if (down.type != PointerType.Touch) return@awaitEachGesture
            val endedEarly = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                var tracking = true
                while (tracking) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val pointer = event.changes.firstOrNull { it.id == down.id }
                    tracking = pointer?.pressed == true && event.changes.count { it.pressed } == 1 &&
                        (pointer.position - down.position).getDistance() <= maxOf(viewConfiguration.touchSlop, 24.dp.toPx())
                }
                true
            } ?: false
            if (endedEarly) return@awaitEachGesture
            // After the long-press threshold this gesture owns UP, even when the
            // recognizer is absent or requesting permission. Never launch a call as well.
            val dictation = controls.value
            val started = dictation?.start() == true
            var released = false
            try {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val pointer = event.changes.firstOrNull { it.id == down.id } ?: break
                    pointer.consume()
                    if (started && (down.position.y - pointer.position.y >= cancelDistance || event.changes.count { it.pressed } > 1)) break
                    if (!pointer.pressed) {
                        if (started) dictation?.release()
                        released = true
                        break
                    }
                }
            } finally {
                if (started && !released) dictation?.cancel()
            }
        }
    }

@Composable
internal fun DictationWaveform(level: State<Float>) {
    val color = MaterialTheme.colorScheme.onSurface
    Canvas(Modifier.size(width = 31.dp, height = 18.dp)) {
        repeat(5) { index ->
            val reach = 2.dp.toPx() + (size.height / 2f - 2.dp.toPx()) * level.value * (1f - kotlin.math.abs(index - 2) * .22f)
            val x = size.width * (index + 1) / 6f
            drawLine(color, Offset(x, center.y - reach), Offset(x, center.y + reach), 2.dp.toPx(), StrokeCap.Round)
        }
    }
}
