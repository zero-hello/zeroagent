package me.rerere.zeroagent.ui.pages.chat

import android.content.ClipData
import android.content.ClipboardManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.webkit.WebView
import android.widget.FrameLayout
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import me.rerere.hugeicons.HugeIcons
import me.rerere.hugeicons.stroke.ArrowLeft01
import me.rerere.hugeicons.stroke.Copy01
import me.rerere.hugeicons.stroke.Refresh01
import me.rerere.zeroagent.R
import me.rerere.zeroagent.browser.BrowserAiAction
import me.rerere.zeroagent.browser.BrowserAiActionKind
import me.rerere.zeroagent.browser.BrowserController
import me.rerere.zeroagent.browser.actionSentence
import me.rerere.zeroagent.ui.designsystem.ZeroCapsuleButton
import me.rerere.zeroagent.ui.designsystem.ZeroHairlineCard
import me.rerere.zeroagent.ui.designsystem.ZeroStatusDot
import me.rerere.zeroagent.ui.designsystem.ZeroTheme
import me.rerere.zeroagent.ui.theme.JetbrainsMono

@Composable
internal fun AgentBrowserPreview(
    conversationId: String,
    modifier: Modifier = Modifier,
    viewerVisible: Boolean = false,
    onViewerVisibilityChange: (Boolean) -> Unit = {},
    renderCard: Boolean = true,
) {
    val owner by BrowserController.previewOwner.collectAsStateWithLifecycle()
    if (!renderCard && !viewerVisible) return
    if (owner != conversationId) {
        LaunchedEffect(conversationId, viewerVisible) {
            if (!renderCard && viewerVisible) onViewerVisibilityChange(false)
        }
        return
    }
    val actions by BrowserController.recentActionsFlow().collectAsStateWithLifecycle()
    val active by BrowserController.taskActiveFlow().collectAsStateWithLifecycle()
    var frame by remember(owner) { mutableStateOf(BrowserController.previewFrame(conversationId)) }
    var liveView by remember(owner) { mutableStateOf<WebView?>(null) }
    var manual by remember(owner) { mutableStateOf(false) }
    var waiting by remember(owner) { mutableStateOf(false) }
    LaunchedEffect(owner, actions.firstOrNull(), active, viewerVisible, manual) {
        if (renderCard && viewerVisible) return@LaunchedEffect
        val view = (BrowserController.currentMode() as? BrowserController.Mode.Headless)
            ?.takeIf { it.callerConvId == conversationId }?.webView ?: return@LaunchedEffect
        liveView = view
        do {
            // Page-finished can precede first paint, especially on an offscreen WebView.
            if (!viewerVisible && active) delay(240)
            withContext(Dispatchers.Main.immediate) {
                val session = BrowserController.currentMode() as? BrowserController.Mode.Headless
                if (session?.webView === view) {
                    val previous = BrowserController.previewFrame(conversationId)
                    val url = if (manual) previous?.url else previewUrl(view.url)
                    val previousBitmap = previous?.takeIf { it.url == url }?.bitmap
                    val bitmap = if (renderCard && !viewerVisible && url != null && view.progress == 100) {
                        captureAgentBrowserThumbnail(view) ?: previousBitmap
                    } else previousBitmap
                    val updated = BrowserController.PreviewFrame(url, bitmap, view.progress)
                    frame = updated
                    BrowserController.savePreviewFrame(conversationId, view, updated)
                }
            }
            if (!active && !viewerVisible) break
            delay(if (viewerVisible) 200 else 1_000)
        } while (true)
    }
    val page = frame?.url
    val domain = remember(page) { page?.let { Uri.parse(it).host } }
    val previewBitmap = frame?.bitmap
    val preview: (@Composable (Modifier) -> Unit)? = previewBitmap?.let { bitmap ->
        { imageModifier ->
            AgentBrowserThumbnail(bitmap, active, imageModifier)
        }
    }
    if (renderCard) {
        AgentBrowserPreviewCard(domain, active, actions.firstOrNull(), { onViewerVisibilityChange(true) },
            modifier = modifier, preview = preview)
    } else if (viewerVisible) {
        val view = liveView
        DisposableEffect(conversationId, view) {
            onDispose { BrowserController.releaseManualControl(conversationId) }
        }
        Dialog(
            onDismissRequest = { manual = false; waiting = false; onViewerVisibilityChange(false) },
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
        ) {
            val context = LocalContext.current
            val clipboardLabel = stringResource(R.string.zeroflow_browser_copy_address)
            AgentBrowserLiveContent(
                url = page,
                progress = frame?.progress ?: 0,
                active = active,
                manual = manual,
                waiting = waiting,
                actions = actions,
                onDismiss = { manual = false; waiting = false; onViewerVisibilityChange(false) },
                onCopy = {
                    page?.let {
                        context.getSystemService(ClipboardManager::class.java)
                            ?.setPrimaryClip(ClipData.newPlainText(clipboardLabel, it))
                    }
                },
                onRefresh = { if (manual) view?.reload() },
                onToggleManual = {
                    if (manual) {
                        manual = false
                        BrowserController.releaseManualControl(conversationId)
                    } else {
                        manual = view != null && BrowserController.acquireManualControl(conversationId) === view
                        waiting = !manual
                    }
                },
                viewport = { viewportModifier ->
                    if (view != null) AgentBrowserWebView(view, manual, viewportModifier)
                    else BrowserFramePlaceholder(viewportModifier)
                },
            )
        }
    }
}

private fun previewUrl(url: String?): String? {
    val uri = url?.let(Uri::parse) ?: return null
    val host = uri.host ?: return null
    val scheme = uri.scheme?.takeIf { it == "https" || it == "http" } ?: return null
    val authority = if (uri.port == -1) host else "$host:${uri.port}"
    return Uri.Builder().scheme(scheme).encodedAuthority(authority).encodedPath(uri.encodedPath).build().toString()
}

@Composable
internal fun AgentBrowserThumbnail(bitmap: Bitmap, active: Boolean, modifier: Modifier = Modifier) {
    Image(
        bitmap = bitmap.asImageBitmap(),
        contentDescription = null,
        modifier = modifier,
        alignment = Alignment.TopCenter,
        contentScale = if (active) ContentScale.Crop else ContentScale.Fit,
    )
}

@Composable
internal fun AgentBrowserMiniEntry(
    conversationId: String,
    onExpand: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val active by BrowserController.taskActiveFlow().collectAsStateWithLifecycle()
    if (!active) return
    val actions by BrowserController.recentActionsFlow().collectAsStateWithLifecycle()
    val opened = actions.firstOrNull { it.kind == BrowserAiActionKind.OPEN }?.detail
    val domain = (BrowserController.previewFrame(conversationId)?.url ?: previewUrl(opened))
        ?.let { Uri.parse(it).host }
    ZeroCapsuleButton(onClick = onExpand, modifier = modifier.widthIn(max = 300.dp)) {
        ZeroStatusDot(animated = true)
        Text(
            text = listOfNotNull(stringResource(R.string.zeroflow_browser_ai_control), domain).joinToString(" · "),
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun AgentBrowserPreviewCard(
    domain: String?,
    active: Boolean,
    latest: BrowserAiAction?,
    onExpand: () -> Unit,
    modifier: Modifier = Modifier,
    preview: (@Composable (Modifier) -> Unit)? = null,
) {
    val colors = ZeroTheme.colors
    ZeroHairlineCard(modifier.fillMaxWidth()) {
        Column(
            Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onExpand).padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(Modifier.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                if (active) ZeroStatusDot(animated = true)
                else Box(Modifier.size(7.dp).background(colors.textMuted, CircleShape))
                Column(Modifier.weight(1f)) {
                    Text(
                        if (active) latest?.let { actionSentence(it.safeForPreview()) }
                            ?: stringResource(R.string.zeroflow_browser_ai_control)
                        else stringResource(R.string.zeroflow_agent_browser),
                        style = MaterialTheme.typography.labelLarge, color = colors.textPrimary,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    if (domain != null) Text(domain, color = colors.textSecondary,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetbrainsMono),
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(stringResource(R.string.zeroflow_browser_open_live), style = MaterialTheme.typography.labelMedium,
                    color = colors.textSecondary)
            }
            if (active) {
                val viewportModifier = Modifier.fillMaxWidth().heightIn(max = 245.dp).aspectRatio(1.6f)
                    .clip(RoundedCornerShape(10.dp))
                if (preview == null) BrowserFramePlaceholder(viewportModifier) else preview(viewportModifier)
            }
            Row(Modifier.fillMaxWidth().padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                if (!active && preview != null) {
                    preview(Modifier.size(width = 72.dp, height = 45.dp).clip(RoundedCornerShape(7.dp)))
                }
                Text(
                    latest?.let {
                        stringResource(R.string.zeroflow_browser_step_status, it.step, actionSentence(it.safeForPreview()))
                    } ?: stringResource(R.string.zeroflow_browser_waiting_frame),
                    color = colors.textSecondary, style = MaterialTheme.typography.labelMedium,
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
internal fun AgentBrowserLiveContent(
    url: String?,
    progress: Int,
    active: Boolean,
    manual: Boolean,
    waiting: Boolean,
    actions: List<BrowserAiAction>,
    onDismiss: () -> Unit,
    onCopy: () -> Unit,
    onRefresh: () -> Unit,
    onToggleManual: () -> Unit,
    viewport: @Composable (Modifier) -> Unit,
) {
    val colors = ZeroTheme.colors
    var timeline by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().background(colors.background).windowInsetsPadding(WindowInsets.safeDrawing).imePadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            BrowserIconAction(stringResource(R.string.zeroflow_browser_collapse_view), onDismiss) {
                Icon(HugeIcons.ArrowLeft01, null, Modifier.size(20.dp))
            }
            Column(Modifier.weight(1f).padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(url ?: stringResource(R.string.zeroflow_agent_browser), style = MaterialTheme.typography.titleSmall,
                    color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(stringResource(when {
                    manual -> R.string.zeroflow_browser_manual_control
                    active -> R.string.zeroflow_browser_ai_control
                    else -> R.string.zeroflow_browser_idle
                }), style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
            }
            BrowserIconAction(stringResource(R.string.zeroflow_browser_copy_address), onCopy, enabled = url != null) {
                Icon(HugeIcons.Copy01, null, Modifier.size(18.dp))
            }
            BrowserIconAction(stringResource(R.string.browser_address_bar_refresh), onRefresh, enabled = manual) {
                Icon(HugeIcons.Refresh01, null, Modifier.size(18.dp))
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(colors.borderSubtle)) {
            if (progress in 1..99) Box(Modifier.fillMaxWidth(progress / 100f).fillMaxHeight().background(colors.accentOlive))
        }
        Box(Modifier.fillMaxWidth().weight(1f)) { viewport(Modifier.fillMaxSize()) }
        HorizontalDivider(color = colors.borderSubtle)
        AnimatedVisibility(timeline && actions.isNotEmpty()) {
            Column(Modifier.fillMaxWidth().heightIn(max = 140.dp).verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                actions.asReversed().forEach { action ->
                    Text(stringResource(R.string.zeroflow_browser_step_status, action.step, actionSentence(action.safeForPreview())),
                        style = MaterialTheme.typography.bodySmall, color = colors.textSecondary, maxLines = 2,
                        overflow = TextOverflow.Ellipsis)
                }
            }
        }
        if (waiting) Text(stringResource(R.string.zeroflow_browser_wait_for_tool),
            style = MaterialTheme.typography.bodySmall, color = colors.textSecondary,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            GhostBrowserButton(
                label = stringResource(if (timeline) R.string.zeroflow_browser_hide_timeline else R.string.zeroflow_browser_show_timeline),
                onClick = { timeline = !timeline },
                enabled = actions.isNotEmpty(),
                modifier = Modifier.weight(1f),
            )
            ZeroCapsuleButton(onClick = onToggleManual, enabled = url != null || manual) {
                Text(stringResource(if (manual) R.string.zeroflow_browser_return_control else R.string.zeroflow_browser_take_control),
                    style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun BrowserIconAction(label: String, onClick: () -> Unit, enabled: Boolean = true, icon: @Composable () -> Unit) {
    Box(Modifier.size(48.dp).clip(CircleShape).semantics { contentDescription = label }
        .clickable(enabled = enabled, role = Role.Button, onClickLabel = label, onClick = onClick), contentAlignment = Alignment.Center) {
        androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides
            if (enabled) ZeroTheme.colors.textPrimary else ZeroTheme.colors.textMuted, content = icon)
    }
}

@Composable
private fun GhostBrowserButton(label: String, onClick: () -> Unit, enabled: Boolean, modifier: Modifier = Modifier) {
    Box(modifier.heightIn(min = 48.dp).clickable(enabled = enabled, role = Role.Button, onClick = onClick)
        .padding(horizontal = 4.dp), contentAlignment = Alignment.CenterStart) {
        Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis,
            color = if (enabled) ZeroTheme.colors.textSecondary else ZeroTheme.colors.textMuted)
    }
}

@Composable
private fun BrowserFramePlaceholder(modifier: Modifier) {
    Box(modifier.background(ZeroTheme.colors.surfaceElevated), contentAlignment = Alignment.Center) {
        Text(stringResource(R.string.zeroflow_browser_waiting_frame), color = ZeroTheme.colors.textSecondary,
            style = MaterialTheme.typography.bodySmall)
    }
}

private fun BrowserAiAction.safeForPreview() = copy(detail = when (kind) {
    BrowserAiActionKind.OPEN -> previewUrl(detail)
    else -> detail?.substringBefore('?')?.substringBefore('#')
})

@Composable
private fun AgentBrowserWebView(view: WebView, manual: Boolean, modifier: Modifier) {
    val originalParent = remember(view) { view.parent as? ViewGroup }
    val originalParams = remember(view) { view.layoutParams }
    AndroidView(
        factory = { context ->
            object : FrameLayout(context) {
                var userInputEnabled = false
                override fun onInterceptTouchEvent(event: MotionEvent): Boolean = !userInputEnabled || super.onInterceptTouchEvent(event)
                override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean = userInputEnabled && super.dispatchGenericMotionEvent(event)
                override fun dispatchKeyEvent(event: android.view.KeyEvent): Boolean = userInputEnabled && super.dispatchKeyEvent(event)
            }.apply {
                (view.parent as? ViewGroup)?.removeView(view)
                view.setLayerType(View.LAYER_TYPE_HARDWARE, null)
                addView(view, FrameLayout.LayoutParams(-1, -1))
            }
        },
        update = { host ->
            host.userInputEnabled = manual
            view.importantForAccessibility = if (manual) View.IMPORTANT_FOR_ACCESSIBILITY_AUTO
                else View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
            if (!manual) view.clearFocus()
        },
        onReset = null,
        onRelease = { host ->
            host.removeView(view)
            if ((BrowserController.currentMode() as? BrowserController.Mode.Headless)?.webView === view) {
                view.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_AUTO
                view.setLayerType(View.LAYER_TYPE_SOFTWARE, null)
                if (originalParent != null && view.parent == null) {
                    originalParent.addView(view, originalParams)
                    if (originalParent.width > 0 && originalParent.height > 0) {
                        val width = originalParent.width
                        val height = originalParent.height
                        val exactly = View.MeasureSpec.EXACTLY
                        view.measure(View.MeasureSpec.makeMeasureSpec(width, exactly), View.MeasureSpec.makeMeasureSpec(height, exactly))
                        view.layout(0, 0, width, height)
                    }
                }
            }
        },
        modifier = modifier,
    )
}

internal fun captureAgentBrowserThumbnail(view: WebView): Bitmap? = runCatching {
    val width = minOf(480, view.width)
    if (width <= 0 || view.height <= 0) return null
    val scale = width.toFloat() / view.width
    val height = minOf((width / 1.6f).toInt(), (view.height * scale).toInt()).coerceAtLeast(1)
    Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { image ->
        Canvas(image).apply { scale(scale, scale); view.draw(this) }
    }
}.getOrNull()
