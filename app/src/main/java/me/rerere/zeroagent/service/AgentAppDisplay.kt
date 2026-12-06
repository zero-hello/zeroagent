package me.rerere.zeroagent.service

import android.app.ActivityManager
import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.view.Display
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import androidx.annotation.MainThread
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.roundToInt

/** One own-content display for the foreground chat. The OS must allow the target on it. */
internal object AgentAppDisplay {
    class ManualTakeover : CancellationException("User took control of the app")
    class DisplayClosed : CancellationException("App preview closed")

    enum class ActionAccess { DEFAULT, VIRTUAL, MANUAL, OTHER_CONVERSATION }

    data class Preview(
        val owner: String,
        val packageName: String,
        val label: String,
        val frame: Bitmap,
        val manual: Boolean = false,
    )

    private class Session(
        val owner: String,
        val packageName: String,
        val display: VirtualDisplay,
        val reader: ImageReader,
        val thread: HandlerThread,
        val label: String,
    ) {
        @Volatile var frame: Bitmap? = null
        @Volatile var published = false
        var lastFrameAt = 0L
        var manual = false
        var activeAction: Job? = null
        val displayId = display.display.displayId
    }

    private val state = MutableStateFlow<Preview?>(null)
    val preview = state.asStateFlow()
    private val manualOwnerState = MutableStateFlow<String?>(null)
    val manualOwner = manualOwnerState.asStateFlow()
    private val lock = Any()
    @Volatile private var session: Session? = null

    @MainThread
    suspend fun launch(context: Context, owner: String, packageName: String, label: String, intent: Intent): Boolean =
        withContext(Dispatchers.Main.immediate) {
            val accessibility = ZeroAgentAccessibilityService.instance ?: return@withContext false
            val current = session
            if (current?.owner == owner && current.packageName == packageName && current.published) {
                return@withContext true
            }
            val manager = context.getSystemService(DisplayManager::class.java) ?: return@withContext false
            close()
            val frameWidth = 540
            val dm = context.resources.displayMetrics
            val ratio = (maxOf(dm.widthPixels, dm.heightPixels).toFloat() / minOf(dm.widthPixels, dm.heightPixels).coerceAtLeast(1))
                .coerceIn(1.4f, 2.35f)
            val frameHeight = (frameWidth * ratio).roundToInt()
            val reader = ImageReader.newInstance(frameWidth, frameHeight, PixelFormat.RGBA_8888, 2)
            val display = runCatching {
                manager.createVirtualDisplay(
                    "ZeroAgent: $label", frameWidth, frameHeight, (dm.densityDpi * .7f).roundToInt().coerceAtLeast(160),
                    reader.surface, DisplayManager.VIRTUAL_DISPLAY_FLAG_PUBLIC or DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY,
                )
            }.getOrNull()
            if (display == null) {
                reader.close()
                return@withContext false
            }
            val thread = HandlerThread("AgentAppPreview").apply { start() }
            val candidate = Session(owner, packageName, display, reader, thread, label)
            session = candidate
            var ready = false
            try {
                val options = ActivityOptions.makeBasic().setLaunchDisplayId(candidate.displayId)
                val activities = context.getSystemService(ActivityManager::class.java) ?: return@withContext false
                if (!activities.isActivityStartAllowedOnDisplay(context, candidate.displayId, intent)) return@withContext false
                reader.setOnImageAvailableListener({ capture(candidate) }, Handler(thread.looper))
                val launched = runCatching { context.startActivity(intent, options.toBundle()) }.isSuccess
                if (!launched) return@withContext false
                ready = withTimeoutOrNull(2_500) {
                    while (session === candidate && (candidate.frame == null || rootOnDisplay(accessibility, candidate) == null)) delay(100)
                    synchronized(lock) {
                        val frame = candidate.frame
                        if (session !== candidate || frame == null) false else {
                            state.value = Preview(owner, packageName, label, frame)
                            candidate.published = true
                            true
                        }
                    }
                } == true
                ready
            } finally {
                if (!ready && session === candidate) close()
            }
        }

    private fun capture(candidate: Session) {
        try {
            candidate.reader.acquireLatestImage()?.use { image ->
                val now = SystemClock.elapsedRealtime()
                if (now - candidate.lastFrameAt < 240 || session !== candidate) return
                candidate.lastFrameAt = now
                val plane = image.planes.first()
                val bitmap = Bitmap.createBitmap(plane.rowStride / plane.pixelStride, image.height, Bitmap.Config.ARGB_8888)
                bitmap.copyPixelsFromBuffer(plane.buffer)
                val frame = Bitmap.createBitmap(bitmap, 0, 0, image.width, image.height)
                if (frame !== bitmap) bitmap.recycle()
                val visible = (1..5).any { y -> (1..5).any { x ->
                    frame.getPixel(frame.width * x / 6, frame.height * y / 6) and 0xFFFFFF != 0
                } }
                synchronized(lock) {
                    if (session !== candidate || !visible) {
                        frame.recycle()
                        if (session === candidate && candidate.published) {
                            // Android may blank protected content. Do not retain the previous frame.
                            state.value = null
                            candidate.frame = null
                        }
                        return
                    }
                    candidate.frame = frame
                    if (candidate.published) {
                        state.value = Preview(candidate.owner, candidate.packageName, candidate.label, frame,
                            manual = candidate.manual)
                    }
                }
            }
        } catch (_: IllegalStateException) {
            // Queued image callback after release.
        }
    }

    @MainThread
    fun close(owner: String? = null) {
        val previous = synchronized(lock) {
            val value = session ?: return
            if (owner != null && value.owner != owner) return
            session = null
            state.value = null
            manualOwnerState.value = null
            value
        }
        previous.activeAction?.cancel(DisplayClosed())
        previous.reader.setOnImageAvailableListener(null, null)
        previous.display.release()
        previous.reader.close()
        previous.thread.quitSafely()
    }

    fun manual(owner: String, enable: Boolean) {
        val action = synchronized(lock) {
            val current = session?.takeIf { it.owner == owner && it.published } ?: return
            val interrupted = current.activeAction?.takeIf { enable && !current.manual }
            current.manual = enable
            manualOwnerState.value = owner.takeIf { enable }
            state.value = state.value?.copy(manual = enable)
            interrupted
        }
        action?.cancel(ManualTakeover())
    }

    fun beginAction(owner: String?, action: Job): ActionAccess = synchronized(lock) {
        val current = session ?: return@synchronized ActionAccess.DEFAULT
        if (current.owner != owner || !current.published) return@synchronized ActionAccess.OTHER_CONVERSATION
        if (current.manual) return@synchronized ActionAccess.MANUAL
        if (current.activeAction != null) return@synchronized ActionAccess.OTHER_CONVERSATION
        current.activeAction = action
        ActionAccess.VIRTUAL
    }

    fun endAction(action: Job) = synchronized(lock) {
        val current = session
        if (current?.activeAction === action) current.activeAction = null
    }

    fun virtualDisplayId(owner: String?): Int? = session?.takeIf { it.owner == owner && it.published }?.displayId

    fun windows(service: ZeroAgentAccessibilityService, owner: String?): List<AccessibilityWindowInfo> {
        val id = virtualDisplayId(owner) ?: return service.windows.orEmpty()
        return service.windowsOnAllDisplays[id].orEmpty()
    }

    fun root(service: ZeroAgentAccessibilityService, owner: String?): AccessibilityNodeInfo? {
        val current = session?.takeIf { it.owner == owner && it.published } ?: return service.rootInActiveWindow
        return rootOnDisplay(service, current)
    }

    private fun rootOnDisplay(service: ZeroAgentAccessibilityService, current: Session): AccessibilityNodeInfo? =
        service.windowsOnAllDisplays[current.displayId].orEmpty().asSequence()
            .filter { it.type == AccessibilityWindowInfo.TYPE_APPLICATION }
            .mapNotNull { it.root }
            .firstOrNull { it.packageName?.toString() == current.packageName }

    fun size(service: ZeroAgentAccessibilityService, owner: String?): Pair<Int, Int> {
        val current = session?.takeIf { it.owner == owner && it.published }
        return if (current == null) service.resources.displayMetrics.let { it.widthPixels to it.heightPixels }
        else current.reader.width to current.reader.height
    }

    fun defaultOrVirtual(owner: String?): Int = virtualDisplayId(owner) ?: Display.DEFAULT_DISPLAY
}
