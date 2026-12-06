package me.rerere.zeroagent.ui.zeroflow

import android.app.Application
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import java.io.File
import me.rerere.zeroagent.R
import me.rerere.zeroagent.Screen
import me.rerere.zeroagent.ui.context.LocalNavController
import me.rerere.zeroagent.ui.context.Navigator
import me.rerere.zeroagent.ui.designsystem.ZeroTheme
import me.rerere.zeroagent.ui.pages.setting.AppearanceSheet
import me.rerere.zeroagent.ui.pages.setting.ClearCacheDialog
import me.rerere.zeroagent.ui.pages.setting.LanguageList
import me.rerere.zeroagent.ui.pages.setting.SettingHomeContent
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "zh-rTW-w393dp-h800dp-mdpi")
class ZeroFlowSettingsPreferencesScreenshotTest {
    private val compose = createZeroFlowComposeRule()
    @get:Rule val rules = withZeroFlowTestActivity(compose)

    @Test fun homeSelection() {
        val selected = mutableStateOf(false)
        compose.setContent {
            ZeroTheme.Provide(isDark = true) {
                CompositionLocalProvider(LocalNavController provides Navigator(mutableListOf(Screen.AgentHub))) {
                    SettingHomeContent(selected.value) { selected.value = it }
                }
            }
        }
        compose.onNodeWithText(text(R.string.zero_settings_home_all)).assertIsSelected()
        compose.onNodeWithText(text(R.string.zero_settings_home_last)).performClick().assertIsSelected()
        capture("settings-home-preview")
    }

    @Test fun languageSelection() {
        val selected = mutableStateOf("en")
        compose.setContent { ZeroTheme.Provide(isDark = true) { LanguageList(selected.value) { selected.value = it } } }
        compose.onNodeWithText("繁體中文（台灣）").performClick().assertIsSelected()
        capture("settings-language-list")
    }

    @Test fun appearanceOptions() {
        var closed = false
        compose.setContent { ZeroTheme.Provide(isDark = true) { AppearanceSheet { closed = true } } }
        compose.onNodeWithText(text(R.string.zero_settings_theme_dark)).assertIsDisplayed()
        capture("settings-appearance-sheet")
        compose.onNodeWithText(text(R.string.zero_settings_theme_dark)).performClick()
        check(closed)
    }

    @Test fun clearCacheConfirmation() {
        var confirmed = false
        compose.setContent { ZeroTheme.Provide(isDark = true) { ClearCacheDialog(false, false, {}, { confirmed = true }) } }
        compose.onNodeWithText(text(R.string.doctor_fix_clear_cache)).assertIsDisplayed()
        capture("settings-clear-cache-dialog")
        compose.onNodeWithText(text(R.string.zero_settings_cache_confirm)).performClick()
        check(confirmed)
    }

    private fun text(id: Int): String = compose.activity.getString(id)

    @OptIn(ExperimentalRoborazziApi::class)
    private fun capture(name: String) {
        val output = System.getProperty("zeroagent.screenshot.dir") ?: return
        val target = File(output, "$name.png")
        require(target.isAbsolute)
        check(target.parentFile?.let { it.isDirectory || it.mkdirs() } == true)
        captureScreenRoboImage(target.absolutePath)
        check(target.isFile && target.length() > 0)
    }
}
