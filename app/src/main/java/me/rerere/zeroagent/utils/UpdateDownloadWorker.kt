package me.rerere.zeroagent.utils

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.pm.ServiceInfo
import androidx.core.app.NotificationCompat
import androidx.work.*
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import me.rerere.zeroagent.R
import me.rerere.zeroagent.ui.components.ui.DownloadProgress
import okhttp3.OkHttpClient
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

internal const val UpdateWorkName = "zeroagent-signed-apk"
internal const val UpdateAssetKey = "release_asset"
internal const val UpdateReadyId = 12014
private const val Channel = "zeroagent-app-updates"
private const val ProgressId = 12013

class UpdateDownloadWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params), KoinComponent {
    private val client: OkHttpClient by inject()
    private val checker: UpdateChecker by inject()

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val app = applicationContext.zeroAgentLocalizedContext()
        val manager = app.getSystemService(NotificationManager::class.java)
        val data = inputData.getString(UpdateAssetKey) ?: return@withContext Result.failure()
        val asset = Json.decodeFromString<UpdateDownload>(data)
        manager.createNotificationChannel(NotificationChannel(Channel, app.getString(R.string.update_download_channel), NotificationManager.IMPORTANCE_LOW))
        fun builder() = NotificationCompat.Builder(app, Channel).setSmallIcon(R.drawable.ic_stat_zeroagent)
            .setOnlyAlertOnce(true).setContentTitle(app.getString(R.string.update_download_channel))
        fun notifyResult(ready: Boolean) {
            val launch = app.packageManager.getLaunchIntentForPackage(app.packageName) ?: return
            val open = PendingIntent.getActivity(app, UpdateReadyId, launch, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            val message = if (ready) R.string.update_download_ready else R.string.update_download_failed
            if (manager.areNotificationsEnabled()) runCatching {
                manager.notify(UpdateReadyId, builder().setAutoCancel(true).setContentIntent(open).setContentText(app.getString(message)).build())
            }
        }
        try {
            val start = builder().setOngoing(true).setProgress(100, 0, true).setContentText(app.getString(R.string.update_card_downloading)).build()
            setForeground(ForegroundInfo(ProgressId, start, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC))
            SignedUpdateInstaller(client).download(app, asset) { progress, verifying ->
                checker.progress(progress, verifying)
                setProgressAsync(workDataOf("bytes" to progress.bytes, "total" to (progress.total ?: 0L), "verify" to verifying))
                val detail = if (verifying) app.getString(R.string.transfer_verifying_update) else progress.label(app)
                val percent = progress.fraction?.let { (it * 100).toInt() }
                if (manager.areNotificationsEnabled()) runCatching {
                    manager.notify(ProgressId, builder().setContentText(detail).setOngoing(true)
                        .setProgress(100, percent ?: 0, percent == null || verifying).build())
                }
            }
            notifyResult(true)
            Result.success(workDataOf(UpdateAssetKey to data))
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (failure: Exception) {
            if (failure is IOException && runAttemptCount < 6) Result.retry() else {
                notifyResult(false)
                Result.failure(workDataOf(UpdateAssetKey to data))
            }
        }
    }
}
