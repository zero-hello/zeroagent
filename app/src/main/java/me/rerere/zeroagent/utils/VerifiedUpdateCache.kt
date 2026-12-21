package me.rerere.zeroagent.utils

import java.io.File
import java.io.IOException
import java.security.MessageDigest
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

internal class VerifiedUpdateCache(private val directory: File, private val legacyDirectory: File? = null) {
    fun target(asset: UpdateDownload): File = File(directory, checkedName(asset))

    private fun legacyTarget(asset: UpdateDownload): File? =
        legacyDirectory?.let { File(it, checkedName(asset)) }

    /** Recheck the release bytes and package identity before offering a download for installation. */
    suspend fun find(asset: UpdateDownload, isValidPackage: (File) -> Boolean): File? {
        for (candidate in listOfNotNull(target(asset), legacyTarget(asset))) {
            if (!candidate.isFile) continue
            val verified = try {
                val expected = asset.sha256 ?: readChecksum(candidate)
                val hasIntegrityEvidence = expected != null || positiveSize(asset) != null
                hasIntegrityEvidence && matchesSize(candidate, asset) &&
                    (expected == null || checksum(candidate).equals(expected, ignoreCase = true)) &&
                    isValidPackage(candidate)
            } catch (_: IOException) {
                false
            }
            if (verified) return candidate
        }
        return null
    }

    /** Call before downloading a replacement. Only delete APKs owned by this updater. */
    fun cleanStale(resuming: UpdateDownload? = null) {
        val keep = resuming?.let(::checkedName)
        for (folder in listOfNotNull(directory, legacyDirectory)) {
            folder.listFiles()?.forEach { file ->
                val partial = file.name.endsWith(".part") || file.name.endsWith(".resume")
                val original = file.name.substringBeforeLast('.')
                val abandoned = partial && apkName.matches(original) && (folder != directory || original != keep)
                if (file.isFile && (abandoned || apkName.matches(file.name.removeSuffix(".sha256")) ||
                        partialName.matches(file.name))) {
                    file.delete()
                }
            }
        }
    }

    fun writeChecksum(file: File, checksum: String) {
        checksumFile(file).writeText(checksum)
    }

    private fun readChecksum(file: File): String? = checksumFile(file).takeIf { it.isFile && it.length() == 64L }
        ?.readText()?.takeIf { it.matches(Regex("[a-fA-F0-9]{64}")) }

    private fun checksumFile(file: File) = File(file.parentFile, "${file.name}.sha256")

    companion object {
        private val apkName = Regex("ZeroAgent-v[0-9]+\\.[0-9]+\\.[0-9]+-(arm64-v8a|x86_64)\\.apk")
        private val partialName = Regex("download-[0-9]+\\.apk")
        private const val MAX_BYTES = 250L * 1024 * 1024

        private fun checkedName(asset: UpdateDownload): String =
            asset.name.also { require(apkName.matches(it)) }

        private fun positiveSize(asset: UpdateDownload): Long? = asset.sizeBytes?.takeIf { it > 0 }

        fun matchesSize(file: File, asset: UpdateDownload): Boolean {
            val size = file.length()
            return size in 1..MAX_BYTES && (positiveSize(asset)?.let { size == it } ?: true)
        }

        internal suspend fun checksum(file: File): String {
            val context = currentCoroutineContext()
            val digest = MessageDigest.getInstance("SHA-256")
            file.inputStream().buffered().use { input ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    context.ensureActive()
                    val read = input.read(buffer)
                    if (read == -1) break
                    digest.update(buffer, 0, read)
                }
            }
            return digest.digest().toHexString()
        }
    }
}
