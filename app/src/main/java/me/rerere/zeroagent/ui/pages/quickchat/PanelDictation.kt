package me.rerere.zeroagent.ui.pages.quickchat

import android.app.Activity
import me.rerere.zeroagent.data.voice.Rambler
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

@Composable
internal fun rememberPanelDictation(onText: (String) -> Unit): () -> Unit {
    val context = LocalContext.current
    val result = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { event ->
        if (event.resultCode == Activity.RESULT_OK) event.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            ?.firstOrNull()?.let { Rambler.clean(context, it) }?.takeIf(String::isNotBlank)?.let(onText)
    }
    return {
        try {
            result.launch(Rambler.configure(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM), partial = false))
        } catch (_: android.content.ActivityNotFoundException) {
            me.rerere.zeroagent.ui.components.ui.TopNotice.post(context, "裝置未提供語音輸入，請直接鍵入問題。", android.widget.Toast.LENGTH_SHORT)
        }
    }
}
