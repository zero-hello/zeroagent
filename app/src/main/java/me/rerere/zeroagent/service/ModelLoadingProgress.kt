package me.rerere.zeroagent.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import me.rerere.zeroagent.utils.NotificationUtil

/** Native loaders have no byte-progress callback. Never synthesize a completion percentage. */
object ModelLoadingProgress {
    private const val CHANNEL = "on_device_inference"
    private const val ID = 70372
    fun start(context: Context) {
        if (!NotificationUtil.hasNotificationPermission(context)) return
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, "本機模型載入", NotificationManager.IMPORTANCE_LOW))
        NotificationUtil.notify(context, CHANNEL, ID) {
            title = "正在載入本機模型"
            content = "準備推理環境與快取"
            shortCriticalText = "載入中"
            ongoing = true
            onlyAlertOnce = true
            requestPromotedOngoing = true
            category = NotificationCompat.CATEGORY_PROGRESS
        }
    }
    fun stop(context: Context) = NotificationUtil.cancel(context, ID)
}
