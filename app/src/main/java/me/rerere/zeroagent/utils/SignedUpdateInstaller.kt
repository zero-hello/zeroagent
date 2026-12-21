package me.rerere.zeroagent.utils

import android.content.ClipData
import android.content.Context
import android.os.SystemClock
import android.util.Log
import me.rerere.zeroagent.ui.components.ui.DownloadProgress
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.FileProvider
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.rerere.zeroagent.BuildConfig
import me.rerere.zeroagent.R
import me.rerere.zeroagent.reliability.GitHubReleaseChecker
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Response
import okhttp3.Request
import okhttp3.HttpUrl.Companion.toHttpUrl

internal class SignedUpdateInstaller(private val client: OkHttpClient) {
    suspend fun verifiedFile(context: Context, asset: UpdateDownload): File? = withContext(Dispatchers.IO) {
        if (releaseUrl(asset) != null) findCached(context, asset) else null
    }

    suspend fun isReady(context: Context, asset: UpdateDownload): Boolean = withContext(Dispatchers.IO) {
        releaseUrl(asset) != null && findCached(context, asset) != null
    }

    suspend fun download(context: Context, asset: UpdateDownload, report: (DownloadProgress, Boolean) -> Unit): File =
        withContext(Dispatchers.IO) {
            val url = requireNotNull(releaseUrl(asset)) { context.getString(R.string.update_invalid_apk) }
            val cache = cache(context)
            findCached(context, asset, cache)?.let { return@withContext it }
            cache.cleanStale(resuming = asset)
            val verified = cache.target(asset)
            val directory = requireNotNull(verified.parentFile)
            check(directory.isDirectory || directory.mkdirs()) { context.getString(R.string.update_download_failed) }
            val temporary = File(directory, verified.name + ".part")
            val metadata = File(directory, verified.name + ".resume")
            val identity = listOf(asset.url, asset.sha256, asset.sizeBytes).joinToString("\n")
            if (!metadata.isFile || metadata.readText() != identity || temporary.length() > (asset.sizeBytes ?: MaxApkBytes)) {
                check(!temporary.exists() || temporary.delete())
                metadata.writeText(identity)
            }
            val offset = temporary.length()
            if (offset == 0L || offset != asset.sizeBytes) {
                val request = Request.Builder().url(url).header("Accept-Encoding", "identity").apply {
                    if (offset > 0) header("Range", "bytes=$offset-")
                }.build()
                client.newCall(request).readUpdateResponse { response ->
                    if (response.code == 416) {
                        temporary.delete()
                        throw IOException("Expired update range")
                    }
                    if (!response.isSuccessful) throw IOException("Update transfer HTTP ${response.code}")
                    val start = updateResponseStart(offset, response.code, response.header("Content-Range"), asset.sizeBytes)
                    val expected = asset.sizeBytes ?: response.body.contentLength().takeIf { it > 0 }?.plus(start)
                    var total = start
                    var lastReport = 0L
                    report(DownloadProgress(total, expected), false)
                    response.body.byteStream().use { input ->
                        java.io.FileOutputStream(temporary, start > 0).buffered().use { output ->
                            val buffer = ByteArray(64 * 1024)
                            while (true) {
                                ensureActive()
                                val count = input.read(buffer)
                                if (count < 0) break
                                total += count
                                check(total <= MaxApkBytes && (expected == null || total <= expected))
                                output.write(buffer, 0, count)
                                val now = SystemClock.elapsedRealtime()
                                if (now - lastReport >= 350) {
                                    report(DownloadProgress(total, expected), false)
                                    lastReport = now
                                }
                            }
                        }
                    }
                    if (expected != null && total < expected) throw IOException("Incomplete update")
                }
            }
            report(DownloadProgress(temporary.length(), temporary.length()), true)
            val checksum = VerifiedUpdateCache.checksum(temporary)
            // PackageManager requires an APK suffix on some devices. Only inspect a complete file.
            val staged = File(directory, "download-" + asset.name.hashCode().toUInt() + ".apk")
            android.system.Os.rename(temporary.absolutePath, staged.absolutePath)
            try {
                check(VerifiedUpdateCache.matchesSize(staged, asset) &&
                    (asset.sha256 == null || checksum.equals(asset.sha256, ignoreCase = true)) &&
                    hasExpectedIdentity(context, staged, asset)) { context.getString(R.string.update_invalid_apk) }
                try {
                    retainInstalledApk(context)
                } catch (error: IOException) {
                    Log.w("SignedUpdateInstaller", "Could not retain the previous APK", error)
                } catch (error: android.system.ErrnoException) {
                    Log.w("SignedUpdateInstaller", "Could not retain the previous APK", error)
                }
                cache.writeChecksum(verified, checksum)
                android.system.Os.rename(staged.absolutePath, verified.absolutePath)
                metadata.delete()
                verified
            } finally {
                staged.delete()
            }
        }

    fun installIntent(context: Context, target: File): Intent {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", target)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            clipData = ClipData.newRawUri(context.getString(R.string.app_name), uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    private fun cache(context: Context) = VerifiedUpdateCache(
        directory = File(context.filesDir, "verified_updates"),
        legacyDirectory = File(context.cacheDir, "verified_updates"),
    )

    private suspend fun findCached(context: Context, asset: UpdateDownload, cache: VerifiedUpdateCache = cache(context)): File? =
        cache.find(asset) { hasExpectedIdentity(context, it, asset) }

    private fun releaseUrl(asset: UpdateDownload) = runCatching { asset.url.toHttpUrl() }.getOrNull()?.takeIf { url ->
        val segments = url.pathSegments
        val officialPath = GitHubReleaseChecker.DEFAULT_REPO.split('/') + listOf("releases", "download")
        url.isHttps && url.host == "github.com" && segments.size == 6 &&
            segments.take(4) == officialPath && segments.last() == asset.name &&
            segments[4] == "v${expectedVersionName(asset)}" && isCompatible(asset)
    }

    @Suppress("DEPRECATION")
    private fun hasExpectedIdentity(context: Context, file: File, asset: UpdateDownload): Boolean {
        val pm = context.packageManager
        val flags = PackageManager.GET_SIGNING_CERTIFICATES
        val installed = pm.getPackageInfo(context.packageName, flags)
        val downloaded = pm.getPackageArchiveInfo(file.absolutePath, flags)
        val expected = installed.signingInfo?.apkContentsSigners?.toSet().orEmpty()
        return downloaded != null && downloaded.packageName == installed.packageName &&
            downloaded.longVersionCode > installed.longVersionCode && downloaded.versionName == expectedVersionName(asset) &&
            expected.isNotEmpty() && downloaded.signingInfo?.apkContentsSigners?.toSet() == expected
    }

    private fun expectedVersionName(asset: UpdateDownload): String =
        asset.name.removePrefix("ZeroAgent-v").substringBefore('-')

    private fun retainInstalledApk(context: Context) {
        val app = context.applicationInfo
        if (!app.splitSourceDirs.isNullOrEmpty()) return
        val previous = File(context.filesDir, "previous-installation.apk")
        val temporary = File.createTempFile("previous-", ".apk", context.filesDir)
        try {
            File(app.sourceDir).copyTo(temporary, overwrite = true)
            android.system.Os.rename(temporary.absolutePath, previous.absolutePath)
            context.getSharedPreferences("version_notice", Context.MODE_PRIVATE).edit()
                .putString("previous_version", BuildConfig.VERSION_NAME).apply()
        } finally {
            temporary.delete()
        }
    }

    companion object {
        fun isCompatible(asset: UpdateDownload): Boolean = Build.SUPPORTED_ABIS.any { abi ->
            abi in setOf("arm64-v8a", "x86_64") && asset.name.endsWith("-$abi.apk") &&
                asset.name.matches(Regex("ZeroAgent-v[0-9]+\\.[0-9]+\\.[0-9]+-(arm64-v8a|x86_64)\\.apk"))
        }
    }
}

/** Bind cancellation through the blocking response reads, not just until headers arrive. */
internal suspend fun <T> Call.readUpdateResponse(read: (Response) -> T): T = coroutineScope {
    val cancelOnExit = launch(Dispatchers.Unconfined, start = CoroutineStart.UNDISPATCHED) {
        try {
            awaitCancellation()
        } finally {
            this@readUpdateResponse.cancel()
        }
    }
    try {
        ensureActive()
        execute().use(read)
    } catch (error: IOException) {
        ensureActive()
        throw error
    } finally {
        cancelOnExit.cancel()
    }
}

private const val MaxApkBytes = 250L * 1024 * 1024

/** A full 200 replaces the prefix. Only append an exact, same-length 206 response. */
internal fun updateResponseStart(offset: Long, status: Int, range: String?, size: Long?): Long {
    if (status == 200) return 0L
    val fields = Regex("bytes ([0-9]+)-([0-9]+)/([0-9]+)").matchEntire(range.orEmpty())?.groupValues
    if (status != 206 || fields == null || fields[1].toLongOrNull() != offset ||
        fields[3].toLongOrNull()?.let { it > offset && it <= MaxApkBytes && (size == null || it == size) &&
            fields[2].toLongOrNull() == it - 1 } != true) throw IOException("Mismatched update range")
    return offset
}
