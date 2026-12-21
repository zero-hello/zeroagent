package me.rerere.zeroagent.utils

import java.security.MessageDigest
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class VerifiedUpdateCacheTest {
    @get:Rule
    val temporary = TemporaryFolder()

    private val bytes = "verified APK fixture".encodeToByteArray()
    private val hash = MessageDigest.getInstance("SHA-256").digest(bytes).toHexString()
    private val asset = UpdateDownload(
        name = "ZeroAgent-v2.6.1-arm64-v8a.apk",
        url = "https://github.com/zero-hello/zeroagent/releases/download/v2.6.1/ZeroAgent-v2.6.1-arm64-v8a.apk",
        size = "fixture",
        sha256 = hash,
        sizeBytes = bytes.size.toLong(),
    )

    @Test
    fun `verified update remains ready for another installation attempt`() = runBlocking {
        val directory = temporary.newFolder()
        val file = VerifiedUpdateCache(directory).target(asset).apply { writeBytes(bytes) }
        repeat(2) {
            assertEquals(file, VerifiedUpdateCache(directory).find(asset) { it == file })
        }
    }

    @Test
    fun `APK left in the previous cache can be reused`() = runBlocking {
        val legacy = temporary.newFolder()
        val file = legacy.resolve(asset.name).apply { writeBytes(bytes) }
        val cache = VerifiedUpdateCache(temporary.newFolder(), legacy)
        assertEquals(file, cache.find(asset) { it == file })
    }

    @Test
    fun `wrong signature or digest and truncated files are not ready`() = runBlocking {
        val directory = temporary.newFolder()
        val cache = VerifiedUpdateCache(directory)
        val file = cache.target(asset).apply { writeBytes(bytes) }
        assertNull(cache.find(asset) { false })
        file.writeBytes(ByteArray(bytes.size))
        assertNull(cache.find(asset) { true })
        file.writeBytes(bytes.copyOf(1))
        assertNull(cache.find(asset) { true })
    }

    @Test
    fun `local digest supplies integrity for metadata without a release digest or size`() = runBlocking {
        val cache = VerifiedUpdateCache(temporary.newFolder())
        val assetWithoutDigest = asset.copy(sha256 = null, sizeBytes = null)
        val file = cache.target(assetWithoutDigest).apply { writeBytes(bytes) }
        assertNull(cache.find(assetWithoutDigest) { true })
        cache.writeChecksum(file, hash)
        assertEquals(file, cache.find(assetWithoutDigest) { true })
        file.writeBytes(ByteArray(bytes.size))
        assertNull(cache.find(assetWithoutDigest) { true })
    }

    @Test
    fun `replacing an update cleans previous versions and partial files only`() = runBlocking {
        val directory = temporary.newFolder()
        val legacy = temporary.newFolder()
        val cache = VerifiedUpdateCache(directory, legacy)
        val installedVersion = asset.copy(name = "ZeroAgent-v2.6.0-arm64-v8a.apk")
        val stale = cache.target(installedVersion).apply { writeBytes(bytes) }
        val partial = legacy.resolve("download-42.apk").apply { writeBytes(bytes) }
        val unrelated = directory.resolve("relationship.apk").apply { writeBytes(bytes) }
        cache.writeChecksum(stale, hash)
        assertNull(cache.find(asset) { true })
        val kept = directory.resolve(asset.name + ".part").apply { writeBytes(bytes) }
        val resume = directory.resolve(asset.name + ".resume").apply { writeText(asset.url) }
        val outdated = directory.resolve(installedVersion.name + ".part").apply { writeBytes(bytes) }
        cache.cleanStale(resuming = asset)
        assertTrue(kept.readBytes().contentEquals(bytes))
        assertEquals(asset.url, resume.readText())
        assertFalse(outdated.exists())
        assertFalse(stale.exists())
        assertFalse(directory.resolve("${stale.name}.sha256").exists())
        assertFalse(partial.exists())
        assertTrue(unrelated.exists())
    }
}
