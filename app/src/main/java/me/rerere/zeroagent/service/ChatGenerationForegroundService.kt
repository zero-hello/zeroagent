package me.rerere.zeroagent.service

import android.app.KeyguardManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import me.rerere.zeroagent.CHAT_LIVE_UPDATE_NOTIFICATION_CHANNEL_ID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import me.rerere.zeroagent.R
import me.rerere.zeroagent.RouteActivity
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import kotlin.uuid.Uuid
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

private const val TAG = "ChatGenerationFgs"

/**
 * Keeps an interactive generation alive after the UI is backgrounded. It owns no generation
 * state; [ChatService] starts it before a request begins and stops it after the final task ends.
 */
class ChatGenerationForegroundService : Service(), KoinComponent {
    private val chatService by inject<ChatService>()
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var observingGenerations = false
    private var stopTarget: NotificationStopTarget? = null

    private data class NotificationStopTarget(val conversationId: Uuid, val generation: Job, val actionId: String)
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // A stop request can race a subsequent Send. The shared desired-state flag makes a
        // delayed stale stop a no-op instead of tearing down the foreground service for the
        // newer generation.
        if (!shouldRun.get()) {
            readiness.markUnavailable()
            stopForeground(STOP_FOREGROUND_REMOVE)
            releaseWakeLock()
            stopSelfResult(startId)
            return START_NOT_STICKY
        }

        if (!startForegroundCompat()) {
            readiness.markUnavailable()
            stopSelf(startId)
            return START_NOT_STICKY
        }
        acquireWakeLock()
        // Do not let ChatService open the streaming socket until both startForeground() and the
        // partial wake lock are active. Merely calling startForegroundService() does not provide
        // that ordering guarantee when the user presses Home immediately after Send.
        readiness.markReady()
        observeGenerations()
        when (intent?.action) {
            ACTION_STOP_GENERATION -> intent.data?.lastPathSegment?.let(::stopFromNotification)
            ACTION_STOP_PIP_GENERATION -> intent.data?.lastPathSegment?.let(::stopFromPictureInPicture)
        }
        // An OEM may reclaim the service while the process remains alive. Sticky restart lets it
        // reacquire the foreground notification and wake lock while work is still requested.
        return START_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        chatService.interruptAttendedWorkOnTaskRemoval()
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        serviceScope.cancel()
        if (shouldRun.get()) readiness.markUnavailable()
        releaseWakeLock()
        super.onDestroy()
    }

    private fun startForegroundCompat(): Boolean = try {
        val returnIntent = returnToChat(this, stopTarget?.conversationId)
        val notificationBuilder = NotificationCompat.Builder(this, CHAT_LIVE_UPDATE_NOTIFICATION_CHANNEL_ID)
            .setSmallIcon(R.drawable.small_icon)
            .setContentTitle(getString(R.string.notification_live_update_title))
            .setContentText(getString(R.string.app_name))
            .setContentIntent(returnIntent)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .addAction(0, getString(R.string.notification_generation_return), returnIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
        stopTarget?.let { target ->
            notificationBuilder.addAction(0, getString(R.string.notification_generation_stop), buildStopPendingIntent(this, ACTION_STOP_GENERATION, target.actionId))
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            notificationBuilder.setRequestPromotedOngoing(true)
        }
        if (Build.VERSION.SDK_INT >= 36) {
            notificationBuilder.setShortCriticalText(
                getString(R.string.notification_live_update_chip_thinking)
            )
        }
        val notification = notificationBuilder.build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        true
    } catch (error: Exception) {
        // Generation keeps running on the app scope when an OEM rejects the FGS request. The
        // failure is logged because the device's battery policy can then still interrupt it.
        Log.w(TAG, "Unable to start chat-generation foreground service", error)
        false
    }

    private fun observeGenerations() {
        if (observingGenerations) return
        observingGenerations = true
        serviceScope.launch {
            chatService.getConversationJobs().collect { jobs ->
                val active = singleActiveNotificationGeneration(jobs)
                if (active?.first == stopTarget?.conversationId && active?.second === stopTarget?.generation) return@collect
                stopTarget = active?.let { (id, generation) ->
                    NotificationStopTarget(id, generation, Uuid.random().toString())
                }
                if (shouldRun.get()) startForegroundCompat()
            }
        }
    }

    private fun stopFromNotification(actionId: String) {
        val target = stopTarget?.takeIf { it.actionId == actionId } ?: return
        if (getSystemService(KeyguardManager::class.java)?.isDeviceLocked != false) return
        serviceScope.launch {
            val active = singleActiveNotificationGeneration(chatService.getConversationJobs().first())
            if (active == null || active.first != target.conversationId ||
                active.second !== target.generation || stopTarget !== target
            ) return@launch
            stopTarget = null
            startForegroundCompat()
            chatService.stopGenerationIfCurrent(target.conversationId, target.generation)
        }
    }

    private fun stopFromPictureInPicture(actionId: String) {
        if (getSystemService(KeyguardManager::class.java)?.isDeviceLocked != false) return
        val target = pipStopTarget.get()?.takeIf { it.actionId == actionId } ?: return
        if (!pipStopTarget.compareAndSet(target, null)) return
        serviceScope.launch {
            val privacy = me.rerere.zeroagent.ui.components.ui.ChatPrivacy
            if (getSystemService(KeyguardManager::class.java)?.isDeviceLocked != false ||
                privacy.appLocked(this@ChatGenerationForegroundService) ||
                privacy.chatLocked(this@ChatGenerationForegroundService, target.conversationId)
            ) return@launch
            chatService.stopGenerationIfCurrent(target.conversationId, target.generation)
        }
    }

    private fun acquireWakeLock() {
        val lock = wakeLock ?: getSystemService(PowerManager::class.java)
            ?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "zeroagent:chat_generation")
            ?.also {
                it.setReferenceCounted(false)
                wakeLock = it
            }
            ?: return
        if (!lock.isHeld) lock.acquire()
    }

    private fun releaseWakeLock() {
        runCatching {
            wakeLock?.takeIf { it.isHeld }?.release()
        }.onFailure { Log.w(TAG, "Unable to release chat-generation wake lock", it) }
        wakeLock = null
    }

    companion object {
        private const val ACTION_RECONCILE = "me.rerere.zeroagent.action.RECONCILE_CHAT_GENERATION_FGS"
        private const val ACTION_STOP_GENERATION = "me.rerere.zeroagent.action.STOP_CHAT_GENERATION"
        private const val ACTION_STOP_PIP_GENERATION = "me.rerere.zeroagent.action.STOP_PIP_CHAT_GENERATION"
        private val pipStopTarget = AtomicReference<NotificationStopTarget?>()

        internal fun returnToChat(context: Context, conversationId: Uuid?): PendingIntent {
            val intent = Intent(context, RouteActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                conversationId?.let { putExtra("conversationId", it.toString()) }
                setIdentifier("return-from-generation:${conversationId ?: "app"}")
            }
            return PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_IMMUTABLE)
        }

        internal fun registerPictureInPictureStop(context: Context, conversationId: Uuid, generation: Job): PendingIntent {
            val target = NotificationStopTarget(conversationId, generation, Uuid.random().toString())
            val intent = buildStopPendingIntent(context, ACTION_STOP_PIP_GENERATION, target.actionId)
            pipStopTarget.set(target)
            return intent
        }

        internal fun revokePictureInPictureStop(generation: Job) {
            val target = pipStopTarget.get()?.takeIf { it.generation === generation } ?: return
            pipStopTarget.compareAndSet(target, null)
        }

        private fun buildStopPendingIntent(context: Context, actionName: String, actionId: String): PendingIntent {
            val intent = Intent(context, ChatGenerationForegroundService::class.java).apply {
                action = actionName
                data = Uri.Builder().scheme("zeroagent-private").authority("generation-notification").appendPath(actionId).build()
            }
            return PendingIntent.getService(context, 0, intent, PendingIntent.FLAG_IMMUTABLE)
        }
        private const val NOTIFICATION_ID = 2002
        private const val STARTUP_TIMEOUT_MS = 5_000L
        private val shouldRun = AtomicBoolean(false)
        private val readiness = ForegroundServiceReadiness()

        fun start(context: Context) {
            shouldRun.set(true)
            readiness.requestStart()
            runCatching {
                ContextCompat.startForegroundService(
                    context.applicationContext,
                    Intent(context, ChatGenerationForegroundService::class.java).apply {
                        action = ACTION_RECONCILE
                    },
                )
            }.onFailure {
                readiness.markUnavailable()
                Log.w(TAG, "Unable to request chat-generation foreground service", it)
            }
        }

        suspend fun awaitReady(): Boolean = readiness.awaitReady(STARTUP_TIMEOUT_MS)

        fun stop(context: Context) {
            shouldRun.set(false)
            readiness.requestStop()
            val serviceIntent = Intent(context, ChatGenerationForegroundService::class.java).apply {
                action = ACTION_RECONCILE
            }
            runCatching {
                // This delivers an ordered state reconciliation to an already-running FGS.
                // It avoids stopService() racing a new start and killing its service instance.
                context.applicationContext.startService(serviceIntent)
            }.recoverCatching {
                // If the platform refuses a normal background start, there is no active work
                // left according to the tracker, so a direct stop is safe as a last resort.
                context.applicationContext.stopService(serviceIntent)
            }.onFailure { Log.w(TAG, "Unable to stop chat-generation foreground service", it) }
        }
    }
}

/** The system notification may only stop a generation when its destination is unambiguous. */
internal fun singleActiveNotificationGeneration(jobs: Map<Uuid, Job?>): Pair<Uuid, Job>? =
    jobs.mapNotNull { (id, job) -> job?.takeUnless { it.isCompleted || it.isCancelled }?.let { id to it } }.singleOrNull()
