package me.rerere.zeroagent.data.datastore

import me.rerere.zeroagent.utils.JsonInstant
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33, 35], application = android.app.Application::class)
class ChatNotificationDefaultsTest {
    @Test fun absentAndExplicitSettingsRoundTrip() {
        val absent = JsonInstant.decodeFromString<DisplaySetting>("{}")
        val expected = android.os.Build.VERSION.SDK_INT >= 35
        assertEquals(expected, absent.enableNotificationOnMessageGeneration)
        assertEquals(expected, absent.enableLiveUpdateNotification)
        for (value in listOf(true, false)) {
            val saved = absent.copy(enableNotificationOnMessageGeneration = value, enableLiveUpdateNotification = !value)
            val result = JsonInstant.decodeFromString<DisplaySetting>(JsonInstant.encodeToString(saved))
            assertEquals(value, result.enableNotificationOnMessageGeneration)
            assertEquals(!value, result.enableLiveUpdateNotification)
        }
    }
}
