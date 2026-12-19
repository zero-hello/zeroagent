package me.rerere.zeroagent.service

import android.app.*
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import me.rerere.zeroagent.R
import me.rerere.zeroagent.RouteActivity
import java.io.ByteArrayOutputStream

data class CapturedVisualFrame(val jpeg: ByteArray, val timestamp: Long)
data class VisualCaptureStatus(val active: Boolean = false, val frame: CapturedVisualFrame? = null, val error: String? = null)

/** User-initiated MediaProjection only; no accessibility or silent capture fallback. */
class VisualCaptureService : Service() {
    private var projection: MediaProjection? = null
    private var display: VirtualDisplay? = null
    private var reader: ImageReader? = null
    private var thread: HandlerThread? = null
    private var lastFrame = 0L
    private var singleFrame: kotlinx.coroutines.CompletableDeferred<ByteArray>? = null
    @Volatile private var stopping = false

    override fun onBind(intent: Intent?) = null

    @Synchronized
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == STOP) { stopCapture(); return START_NOT_STICKY }
        if (projection != null || stopping) {
            if (intent?.action == ONCE) {
                val request = pending.get()
                if (request != null && request.id == intent.getStringExtra(REQUEST_ID)) {
                    request.frame.completeExceptionally(IllegalStateException("已有畫面分享正在執行"))
                }
            }
            return START_NOT_STICKY
        }
        if (intent?.action == ONCE) {
            // A delayed service start must not deliver a prior screen to a newer question.
            val request = pending.get()
            if (request == null || request.id != intent.getStringExtra(REQUEST_ID)) {
                stopSelfResult(startId)
                return START_NOT_STICKY
            }
            singleFrame = request.frame
            if (singleFrame?.isActive != true) { stopSelf(); return START_NOT_STICKY }
            singleFrame?.invokeOnCompletion { Handler(Looper.getMainLooper()).post { stopCapture() } }
        }
        val data = if (Build.VERSION.SDK_INT >= 33) intent?.getParcelableExtra("capture_data", Intent::class.java)
            else @Suppress("DEPRECATION") (intent?.getParcelableExtra("capture_data") as? Intent)
        if (data == null || intent?.getIntExtra("capture_code", 0) != Activity.RESULT_OK) {
            mutable.value = VisualCaptureStatus(error = "需要重新同意螢幕擷取。")
            stopSelf(); return START_NOT_STICKY
        }
        try {
            val channel = "visual_assistance"
            getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(channel, "畫面協助", NotificationManager.IMPORTANCE_LOW))
            val open = PendingIntent.getActivity(this, 198, Intent(this, RouteActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .putExtra("open_visual_assist", true),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val stop = PendingIntent.getService(this, 199, Intent(this, javaClass).setAction(STOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val notification = Notification.Builder(this, channel).setSmallIcon(android.R.drawable.ic_menu_camera)
                .setContentTitle("ZeroAgent 畫面協助").setContentText(if (singleFrame != null) "擷取單張畫面後自動停止" else "僅在本機預覽；按停止保留目前畫面，再回 App 提問。")
                .setContentIntent(open).setOngoing(true)
                .addAction(Notification.Action.Builder(null, "擷取並停止", stop).build()).build()
            startForeground(198, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
            thread = HandlerThread("visual-capture").apply { start() }
            val handler = Handler(thread!!.looper)
            projection = getSystemService(MediaProjectionManager::class.java).getMediaProjection(Activity.RESULT_OK, data)
            projection!!.registerCallback(object : MediaProjection.Callback() {
                override fun onStop() { Handler(Looper.getMainLooper()).post { stopCapture() } }
                override fun onCapturedContentResize(width: Int, height: Int) {
                    try { resize(width, height, handler) }
                    catch (_: Exception) {
                        mutable.value = mutable.value.copy(error = "畫面尺寸變更失敗，請重新開始分享。")
                        Handler(Looper.getMainLooper()).post { stopCapture() }
                    }
                }
            }, handler)
            val metrics = resources.displayMetrics
            val captureReader = createReader(metrics.widthPixels, metrics.heightPixels, handler)
            display = projection!!.createVirtualDisplay("ZeroAgent visual assistance", captureReader.width,
                captureReader.height, metrics.densityDpi, DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                captureReader.surface, null, handler)
            mutable.value = VisualCaptureStatus(active = true)
        } catch (_: Exception) {
            mutable.value = mutable.value.copy(error = "無法開始畫面擷取；請重新授權，或確認裝置未限制螢幕分享。")
            stopCapture()
        }
        return START_NOT_STICKY
    }

    private fun createReader(width: Int, height: Int, handler: Handler): ImageReader {
        val scale = minOf(1f, (if (singleFrame == null) 960f else 2560f) / maxOf(width, height).coerceAtLeast(1))
        return ImageReader.newInstance((width * scale).toInt().coerceAtLeast(1),
            (height * scale).toInt().coerceAtLeast(1), PixelFormat.RGBA_8888, 2).apply {
            reader = this
            setOnImageAvailableListener({ source ->
                synchronized(this@VisualCaptureService) {
                if (stopping || reader !== source || singleFrame?.isActive == false) return@synchronized
                try {
                source.acquireLatestImage()?.use { image ->
                    val now = SystemClock.elapsedRealtime()
                    if (stopping || now - lastFrame < 1000) return@use
                    lastFrame = now
                    val plane = image.planes[0]
                    val paddedWidth = plane.rowStride / plane.pixelStride
                    val padded = Bitmap.createBitmap(paddedWidth, image.height, Bitmap.Config.ARGB_8888)
                    try {
                        padded.copyPixelsFromBuffer(plane.buffer)
                        val cropped = Bitmap.createBitmap(padded, 0, 0, image.width, image.height)
                        try {
                            val bytes = ByteArrayOutputStream().use { output ->
                                cropped.compress(Bitmap.CompressFormat.JPEG, 80, output); output.toByteArray()
                            }
                            val receiver = singleFrame
                            if (receiver != null) receiver.complete(bytes)
                            else mutable.value = VisualCaptureStatus(active = true, frame = CapturedVisualFrame(bytes, System.currentTimeMillis()))
                        } finally { if (cropped !== padded) cropped.recycle() }
                    } catch (_: Exception) {
                        mutable.value = mutable.value.copy(error = "此畫面無法擷取，受保護內容可能呈現黑色。")
                    } finally { padded.recycle() }
                }
                } catch (_: Exception) {
                    if (!stopping) mutable.value = mutable.value.copy(error = "畫面擷取中斷，請重新開始分享。")
                }
                }
            }, handler)
        }
    }

    @Synchronized
    private fun resize(width: Int, height: Int, handler: Handler) {
        if (stopping || display == null || width <= 0 || height <= 0) return
        val old = reader
        try {
            val next = createReader(width, height, handler)
            display?.resize(next.width, next.height, resources.displayMetrics.densityDpi)
            display?.surface = next.surface
        } finally {
            if (reader !== old) old?.close()
        }
    }

    @Synchronized
    private fun stopCapture() {
        if (stopping) return
        stopping = true
        singleFrame?.completeExceptionally(IllegalStateException("畫面擷取已停止"))
        runCatching { display?.release() }; display = null
        runCatching { reader?.close() }; reader = null
        runCatching { projection?.stop() }; projection = null
        thread?.quitSafely(); thread = null
        mutable.value = mutable.value.copy(active = false)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() { stopCapture(); super.onDestroy() }

    companion object {
        private const val REQUEST_ID = "request_id"
        private class CaptureRequest(val frame: kotlinx.coroutines.CompletableDeferred<ByteArray>) {
            val id = java.util.UUID.randomUUID().toString()
        }
        private val pending = java.util.concurrent.atomic.AtomicReference<CaptureRequest?>()
        private const val ONCE = "app.zeroagent.visual.ONCE"
        suspend fun captureOnce(context: android.content.Context, data: Intent): ByteArray {
            val frame = kotlinx.coroutines.CompletableDeferred<ByteArray>()
            val request = CaptureRequest(frame)
            check(!state.value.active && pending.compareAndSet(null, request)) { "已有畫面分享正在執行" }
            try {
                context.startForegroundService(Intent(context, VisualCaptureService::class.java)
                    .setAction(ONCE).putExtra(REQUEST_ID, request.id).putExtra("capture_data", data).putExtra("capture_code", Activity.RESULT_OK))
                return kotlinx.coroutines.withTimeoutOrNull(10000L) { frame.await() }
                    ?: error("等候畫面逾時，請再次授權")
            } finally {
                pending.compareAndSet(request, null)
                frame.cancel()
            }
        }
        const val STOP = "app.zeroagent.visual.STOP"
        private val mutable = MutableStateFlow(VisualCaptureStatus())
        val state = mutable.asStateFlow()
        fun clearFrame() { mutable.value = mutable.value.copy(frame = null) }
    }
}
