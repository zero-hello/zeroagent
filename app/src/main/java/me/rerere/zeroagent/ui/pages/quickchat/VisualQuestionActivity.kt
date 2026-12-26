package me.rerere.zeroagent.ui.pages.quickchat

import app.zeroagent.mochi.mochiRoundedShape

import me.rerere.zeroagent.ui.mochi.PreferenceField
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiButtonDefaults
import ui.feice.mochi.list.MochiListRow

import me.rerere.zeroagent.ui.mochi.AppPalette





import android.app.Activity
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidPath
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import android.util.Base64
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import me.rerere.zeroagent.ui.mochi.ActionDialog as AlertDialog
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.*
import me.rerere.ai.core.MessageRole
import me.rerere.ai.provider.*
import me.rerere.ai.ui.UIMessage
import me.rerere.ai.ui.UIMessagePart
import me.rerere.zeroagent.data.datastore.SettingsStore
import me.rerere.zeroagent.data.datastore.getCurrentChatModel
import me.rerere.zeroagent.service.VisualCaptureService
import me.rerere.zeroagent.ui.components.ui.ChatPrivacy
import me.rerere.zeroagent.ui.components.ui.ChatPrivacyGate
import me.rerere.zeroagent.ui.context.LocalSettings
import me.rerere.zeroagent.ui.mochi.*
import me.rerere.zeroagent.ui.theme.ZeroAgentTheme
import org.koin.compose.koinInject
import java.io.ByteArrayOutputStream
import kotlin.math.*

class VisualQuestionActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        if (android.os.Build.VERSION.SDK_INT >= 33) setRecentsScreenshotEnabled(false)
        setContent {
            val settings by koinInject<SettingsStore>().settingsFlow.collectAsStateWithLifecycle()
            ZeroAgentTheme {
                CompositionLocalProvider(LocalSettings provides settings) {
                    val id = remember { kotlin.uuid.Uuid.random() }
                    ChatPrivacyGate(ChatPrivacy.appLocked(this), id) {
                        me.rerere.zeroagent.data.local.LocalModelGuard.Host()
                        CaptureQuestion(onClose = { finishAndRemoveTask() })
                    }
                }
            }
        }
    }
}

@Composable
private fun CaptureQuestion(onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var snapshot by remember { mutableStateOf<Bitmap?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val permit = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val grant = result.data
        if (result.resultCode != Activity.RESULT_OK || grant == null) onClose()
        else scope.launch {
            try {
                // Let the system consent surface disappear before acquiring the only frame.
                delay(310)
                val raw = VisualCaptureService.captureOnce(context, grant)
                val image = withContext(Dispatchers.Default) {
                    try { BitmapFactory.decodeByteArray(raw, 0, raw.size) } finally { raw.fill(0) }
                }
                snapshot = checkNotNull(image)
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { error = "無法取得畫面。請先停止其他畫面分享，再重新開啟磁貼。" }
        }
    }
    LaunchedEffect(Unit) {
        try { permit.launch(context.getSystemService(MediaProjectionManager::class.java).createScreenCaptureIntent()) }
        catch (_: Exception) { error = "此裝置無法分享畫面。" }
    }
    error?.let { AlertDialog(onDismissRequest = onClose, confirmButton = { MochiButton(
        onClick = onClose,
        style = MochiButtonStyle.Tonal,
        minHeight = MochiButtonDefaults.IconSizeSmall,
        contentPadding = MochiButtonDefaults.BarContentPadding,
    ) { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_close)) } }, text = { Text(it) }) }
    snapshot?.let { SelectionOverlay(it, onClose) }
}

/** Map the fitted image, excluding letterboxing and any area outside the user's selection. */
internal data class SelectionPixels(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    fun width() = right - left
    fun height() = bottom - top
}

internal fun selectionPixels(rect: Rect, w: Int, h: Int, bw: Int, bh: Int): SelectionPixels? {
    if (minOf(w, h, bw, bh) < 1) return null
    val scale = min(w.toFloat() / bw, h.toFloat() / bh)
    val dx = (w - bw * scale) / 2f
    val dy = (h - bh * scale) / 2f
    return SelectionPixels(ceil((rect.left - dx) / scale).toInt().coerceIn(0, bw),
        ceil((rect.top - dy) / scale).toInt().coerceIn(0, bh),
        floor((rect.right - dx) / scale).toInt().coerceIn(0, bw),
        floor((rect.bottom - dy) / scale).toInt().coerceIn(0, bh))
        .takeIf { it.width() >= 8 && it.height() >= 8 }
}

private fun encodeArea(bitmap: Bitmap, bounds: SelectionPixels, mask: android.graphics.Path?): String {
    // Draw into an empty bitmap: no source pixels outside a freehand outline reach the encoder.
    val crop = Bitmap.createBitmap(bounds.width(), bounds.height(), Bitmap.Config.ARGB_8888)
    android.graphics.Canvas(crop).apply {
        drawColor(0xff161820.toInt())
        translate(-bounds.left.toFloat(), -bounds.top.toFloat())
        if (mask != null) clipPath(mask)
        drawBitmap(bitmap, 0f, 0f, null)
    }
    return try {
        ByteArrayOutputStream().use { stream ->
            check(crop.compress(Bitmap.CompressFormat.JPEG, 93, stream))
            "data:image/jpeg;base64," + Base64.encodeToString(stream.toByteArray(), Base64.NO_WRAP)
        }
    } finally { if (crop !== bitmap) crop.recycle() }
}

@Composable
private fun SelectionOverlay(image: Bitmap, onClose: () -> Unit) {
    val settings = LocalSettings.current
    val providers = koinInject<ProviderManager>()
    val choices = settings.providers.filter { it.enabled }.flatMap { provider ->
        provider.models.filter { it.type == ModelType.CHAT && Modality.IMAGE in it.inputModalities && Modality.TEXT in it.outputModalities }
            .map { provider to it }
    }
    var modelId by remember { mutableStateOf(settings.getCurrentChatModel()?.id) }
    val target = choices.firstOrNull { it.second.id == modelId } ?: choices.firstOrNull()
    var choosing by remember { mutableStateOf(false) }
    var redraw by remember { mutableIntStateOf(0) }
    var freehand by remember { mutableStateOf(false) }
    var outline by remember { mutableStateOf<Path?>(null) }
    var rect by remember { mutableStateOf<Rect?>(null) }
    var cropped by remember { mutableStateOf<String?>(null) }
    var question by remember { mutableStateOf("") }
    var answer by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val voice = rememberPanelDictation { question = it }
    val scope = rememberCoroutineScope()
    val img = remember(image) { image.asImageBitmap() }
    fun ask() {
        val (provider, model) = target ?: return
        val area = cropped ?: return
        val prompt = question.trim().ifBlank { "請簡潔說明框選範圍中的內容。" }
        busy = true
        scope.launch {
            try {
                // No ChatService, conversation id, memory pipeline, tools, files or persisted history.
                val response = providers.getProviderByType(provider).generateText(provider,
                    listOf(UIMessage(role = MessageRole.USER, parts = listOf(
                        UIMessagePart.Text(prompt), UIMessagePart.Image(url = area)))),
                    TextGenerationParams(model = model, customHeaders = model.customHeaders, customBody = model.customBodies))
                answer = response.message.toText().ifBlank { "模型沒有回傳文字，請換個問題。" }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { answer = "未能取得回答，請檢查模型或網路連線。" }
            finally { busy = false }
        }
    }
    RouteLayers(Modifier.fillMaxSize(), sampledContent = {
        Image(img, "目前畫面", Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
        Canvas(Modifier.fillMaxSize().pointerInput(image, busy, freehand) {
            if (busy) return@pointerInput
            var start = Offset.Zero
            detectDragGestures(onDragStart = {
                start = it; rect = null; cropped = null; answer = ""
                outline = if (freehand) Path().apply { moveTo(it.x, it.y) } else null
            }, onDragCancel = { rect = null; outline = null }, onDragEnd = {
                val pixels = rect?.let { selectionPixels(it, size.width, size.height, image.width, image.height) }
                if (pixels == null) { rect = null; outline = null } else {
                    val mask = outline?.let { path ->
                        val scale = min(size.width.toFloat() / image.width, size.height.toFloat() / image.height)
                        val transform = android.graphics.Matrix().apply {
                            setTranslate((image.width * scale - size.width) / 2f, (image.height * scale - size.height) / 2f)
                            postScale(1f / scale, 1f / scale)
                        }
                        android.graphics.Path(path.asAndroidPath()).apply { close(); transform(transform) }
                    }
                    busy = true
                    scope.launch {
                        try { cropped = withContext(Dispatchers.Default) { encodeArea(image, pixels, mask) } }
                        finally { busy = false }
                    }
                }
            }) { change, _ ->
                change.consume()
                val p = change.position
                val path = outline
                if (path != null) {
                    path.lineTo(p.x, p.y)
                    rect = path.getBounds()
                    redraw++
                } else rect = Rect(min(start.x, p.x), min(start.y, p.y), max(start.x, p.x), max(start.y, p.y))
            }
        }) {
            val selected = rect
            val dim = Color(0x550A1020)
            val path = outline
            if (selected == null) drawRect(dim) else if (path != null) {
                @Suppress("UNUSED_VARIABLE") val frame = redraw
                clipPath(path, androidx.compose.ui.graphics.ClipOp.Difference) { drawRect(dim) }
                drawPath(path, Color(0xFF82BAFF), style = Stroke(2.dp.toPx()))
            } else {
                clipRect(selected.left, selected.top, selected.right, selected.bottom,
                    androidx.compose.ui.graphics.ClipOp.Difference) { drawRect(dim) }
                drawRect(Color(0xFF82BAFF), selected.topLeft, selected.size, style = Stroke(2.dp.toPx()))
            }
        }
    }, overlayContent = {
        Box(Modifier.fillMaxSize().safeDrawingPadding().imePadding().padding(14.dp)) {
            RoutePanel(Modifier.align(Alignment.TopCenter), role = PanelKind.Header) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 16.dp)) {
                    Text(if (cropped != null) "只傳送選取範圍" else if (freehand) "圈出要詢問的範圍" else "拖曳框選畫面",
                        style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f, fill = false))
                    MochiButton(
                        onClick = { freehand = !freehand; rect = null; outline = null; cropped = null; answer = "" },
                        enabled = !busy,
                        style = MochiButtonStyle.Tonal,
                        minHeight = MochiButtonDefaults.IconSizeSmall,
                        contentPadding = MochiButtonDefaults.BarContentPadding,
                    ) {
                        Text(if (freehand) "改框選" else "改圈選")
                    }
                    MochiButton(
                        onClick = onClose,
                        style = MochiButtonStyle.Tonal,
                        minHeight = MochiButtonDefaults.IconSizeSmall,
                        contentPadding = MochiButtonDefaults.BarContentPadding,
                    ) { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_close)) }
                }
            }
            if (cropped != null) RoutePanel(Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
                shape = mochiRoundedShape(26.dp), role = PanelKind.Menu) {
                Column(Modifier.fillMaxWidth().padding(18.dp).heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (target == null) Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_enable_a_model_that_supports_image_input)) else {
                        Box {
                            AnchoredActions(
                                expanded = choosing,
                                onExpandedChange = { choosing = it },
                                anchor = { toggle ->
                                    MochiButton(
                                        onClick = { toggle() },
                                        enabled = !busy,
                                        style = MochiButtonStyle.Tonal,
                                        minHeight = MochiButtonDefaults.IconSizeSmall,
                                        contentPadding = MochiButtonDefaults.BarContentPadding,
                                    ) {
                                        Text(target.first.name + " · " + target.second.displayName.ifBlank { target.second.modelId } + "  ▾")
                                    }
                                },
                            ) { _, _ ->
                                choices.forEach { (p, m) -> MochiListRow(
                                    title = p.name + " · " + m.displayName.ifBlank { m.modelId },
                                    onClick = { modelId = m.id; choosing = false; answer = "" },
                                ) }
                            }
                        }
                        if (answer.isNotBlank()) SelectionContainer { Text(answer) }
                        PreferenceField(question, { question = it.take(500) }, Modifier.fillMaxWidth(),
                            placeholder = { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_want_to_know_what_s_in_the)) }, maxLines = 3, enabled = !busy)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            MochiButton(
                                onClick = { rect = null; outline = null; cropped = null; answer = "" },
                                enabled = !busy,
                                style = MochiButtonStyle.Tonal,
                                minHeight = MochiButtonDefaults.IconSizeSmall,
                                contentPadding = MochiButtonDefaults.BarContentPadding,
                            ) { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_select_again)) }
                            MochiButton(
                                onClick = voice,
                                enabled = !busy,
                                style = MochiButtonStyle.Tonal,
                                minHeight = MochiButtonDefaults.IconSizeSmall,
                                contentPadding = MochiButtonDefaults.BarContentPadding,
                            ) { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_voice)) }
                            MochiButton(style = MochiButtonStyle.Filled, onClick = ::ask, enabled = !busy) { Text(if (busy) "詢問中…" else "詢問") }
                        }
                    }
                }
            }
        }
    })
}
