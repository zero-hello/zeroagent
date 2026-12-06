package me.rerere.zeroagent.ui.pages.setting

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class CachePreferenceTest {
    @get:Rule val files = TemporaryFolder()

    @Test fun clearingTemporaryFilesPreservesOtherDataAndCacheDirectories() {
        val cache = files.newFolder("cache")
        val nested = cache.resolve("nested").apply { mkdir() }
        val cached = nested.resolve("part").apply { writeBytes(ByteArray(32)) }
        val profile = files.newFile("profile").apply { writeText("Zero") }
        assertEquals(32L, appCacheFiles(cache).size)
        assertFalse(appCacheFiles(cache, clear = true).failed)
        assertFalse(cached.exists())
        assertTrue(nested.isDirectory)
        assertEquals("Zero", profile.readText())
        assertEquals(0L, appCacheFiles(cache).size)
    }
}
