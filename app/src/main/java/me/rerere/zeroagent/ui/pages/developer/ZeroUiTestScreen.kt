package me.rerere.zeroagent.ui.pages.developer

import ui.feice.mochi.shape.MochiCapsule
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiIconButton
import ui.feice.mochi.basic.MochiSlider

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import me.rerere.zeroagent.R
import me.rerere.zeroagent.ui.mochi.ActionDialog
import me.rerere.zeroagent.ui.mochi.ContentSheet
import me.rerere.zeroagent.ui.mochi.RouteScaffold
import me.rerere.zeroagent.ui.mochi.*
import me.rerere.zeroagent.ui.theme.LocalDarkMode
import me.rerere.zeroagent.ui.theme.JetbrainsMono

@Composable
internal fun ZeroUiTestScreen(onBack: () -> Unit) {
    val systemDark = LocalDarkMode.current
    var dark by rememberSaveable { mutableStateOf(systemDark) }
    var toggle by rememberSaveable { mutableStateOf(false) }
    var text by rememberSaveable { mutableStateOf("") }
    var slider by rememberSaveable { mutableFloatStateOf(.5f) }
    var quote by rememberSaveable { mutableStateOf(true) }
    var dialog by rememberSaveable { mutableStateOf(false) }
    var sheet by rememberSaveable { mutableStateOf(false) }
    var sampleKey by remember { mutableStateOf("") }
    var hidden by rememberSaveable { mutableStateOf(true) }
    var toast by remember { mutableStateOf<NoticeTone?>(null) }
    var lastToast by remember { mutableStateOf(NoticeTone.Neutral) }
    val feedback = rememberZeroFeedback()
    LaunchedEffect(toast) { if (toast != null) { delay(2200); toast = null } }
    val back = rememberZeroPredictiveDismiss(enabled = !dialog && !sheet, onDismiss = onBack)
    AppStyle(dark) {
        val colors = AppPalette.colors
        RouteScaffold(modifier = Modifier.graphicsLayer {
            translationX = size.width * .56f * back.value
            scaleX = 1f - .045f * back.value
            scaleY = scaleX
        }, topBar = {
            TopActions(navigation = { MochiIconButton(onBack) { Text("‹") } },
                title = { Text(stringResource(R.string.zero_v6_showcase), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                actions = { PreferenceSwitch(dark, { dark = it }) })
        }) { insets ->
            Box(Modifier.fillMaxSize().padding(insets)) {
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    item {
                        ContentCard(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                val samples = listOf("background" to colors.background, "surface" to colors.surface,
                                    "surfaceElevated" to colors.surfaceElevated, "textPrimary" to colors.textPrimary,
                                    "textSecondary" to colors.textSecondary, "textMuted" to colors.textMuted,
                                    "borderSubtle" to colors.borderSubtle, "borderStrong" to colors.borderStrong,
                                    "accentOlive" to colors.accentOlive, "accentOliveSubtle" to colors.accentOliveSubtle,
                                    "destructive" to colors.destructive, "destructiveSubtle" to colors.destructiveSubtle)
                                samples.forEach { (label, color) ->
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Box(Modifier.size(16.dp).background(color, MochiCapsule))
                                        Text(label, style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }
                    }
                    item {
                        ContentCard(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    PreferenceSwitch(toggle, { toggle = it })
                                    ZeroStatusDot(animated = toggle)
                                }
                                PreferenceField(text, { text = it }, Modifier.fillMaxWidth(), label = { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_type_sample)) })
                                PreferenceField(sampleKey, { sampleKey = it }, Modifier.fillMaxWidth(), label = { Text("API Key (sample)") },
                                    singleLine = true, visualTransformation = if (hidden) androidx.compose.ui.text.input.PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
                                    trailingIcon = { MochiIconButton({ hidden = !hidden }) { Text(if (hidden) "●" else "○") } })
                                val percentage = "${(slider * 100).toInt()}%"
                                Text(percentage, style = MaterialTheme.typography.labelMedium)
                                MochiSlider(slider, { slider = it }, Modifier.fillMaxWidth(), steps = 19)
                                if (quote) ZeroQuotePreviewCard("ZeroAgent · 選取一段內容來追問。", stringResource(R.string.quick_chat_close), { quote = false })
                                Text("val answer = 42", fontFamily = JetbrainsMono)
                                me.rerere.zeroagent.ui.components.richtext.LatexText(
                                    latex = "\\frac{x^2}{2} + C", fontSize = MaterialTheme.typography.bodyLarge.fontSize,
                                )
                            }
                        }
                    }
                    item {
                        androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MochiButton({ dialog = true }) { Text("Dialog") }
                            MochiButton({ sheet = true }) { Text("Sheet") }
                            NoticeTone.entries.forEach { tone ->
                                MochiButton({ lastToast = tone; toast = tone }) { Text(tone.name) }
                            }
                        }
                    }
                    items(ZeroFeedbackEvent.entries.size) { index ->
                        val event = ZeroFeedbackEvent.entries[index]
                        MochiButton({ feedback(event) }) { Text(event.name) }
                    }
                }
                AnimatedVisibility(
                    visible = toast != null,
                    modifier = Modifier.align(Alignment.TopCenter).padding(16.dp),
                    enter = fadeIn() + slideInVertically(AppMotion.snappy()) { -it / 3 },
                    exit = fadeOut() + slideOutVertically(AppMotion.fluid()) { -it / 3 },
                ) {
                    Notice(tone = lastToast) { Text(lastToast.name) }
                }
            }
        }
        if (dialog) ActionDialog(onDismissRequest = { dialog = false }, title = { Text("ZeroAgent") },
            confirmButton = { MochiButton({ dialog = false }) { Text(stringResource(android.R.string.ok)) } })
        if (sheet) ContentSheet({ sheet = false }) {
            Column(Modifier.fillMaxWidth().padding(24.dp)) {
                ZeroQuotePreviewCard("問問ZeroAgent", stringResource(R.string.quick_chat_close), { sheet = false })
                PreferenceField(text, { text = it }, Modifier.fillMaxWidth())
            }
        }
    }
}
