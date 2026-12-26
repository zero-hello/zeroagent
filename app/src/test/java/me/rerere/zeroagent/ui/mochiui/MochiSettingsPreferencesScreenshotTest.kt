package me.rerere.zeroagent.ui.mochiui

import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipe
import android.app.Application
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import java.io.File
import me.rerere.zeroagent.R
import me.rerere.zeroagent.Screen
import me.rerere.zeroagent.ui.context.LocalNavController
import me.rerere.zeroagent.ui.context.Navigator
import me.rerere.zeroagent.ui.mochi.AppPalette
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
class MochiSettingsPreferencesScreenshotTest {
    private val compose = createMochiComposeRule()
    @get:Rule val rules = withMochiTestActivity(compose)

    @Test fun homeSelection() {
        val selected = mutableStateOf(false)
        compose.setContent {
            me.rerere.zeroagent.ui.mochi.AppStyle(isDark = true) {
                CompositionLocalProvider(LocalNavController provides Navigator(mutableListOf(Screen.AgentHub))) {
                    SettingHomeContent(selected.value, onSelect = { selected.value = it })
                }
            }
        }
        compose.onNodeWithText(text(R.string.zero_settings_home_all)).assertIsSelected()
        compose.onNodeWithText(text(R.string.zero_settings_home_last)).performClick().assertIsSelected()
        capture("settings-home-preview")
    }

    @Test fun languageSelection() {
        val selected = mutableStateOf("en")
        compose.setContent { me.rerere.zeroagent.ui.mochi.AppStyle(isDark = true) { LanguageList(selected.value) { selected.value = it } } }
        compose.onNodeWithText("繁體中文（台灣）").performClick().assertIsSelected()
        capture("settings-language-list")
    }

    @Test fun lightMaterialsAreFrosted() = checkMaterial(false, true)
    @Test fun darkMaterialsAreFrosted() = checkMaterial(true, true)
    @Test fun disabledMaterialsDoNotCapture() = checkMaterial(false, false)
    @Test fun darkDisabledMaterialsDoNotCapture() = checkMaterial(true, false)
    @Test fun disablingGlassDoesNotResetTheTheme() {
        val enabled = androidx.compose.runtime.mutableStateOf(true)
        compose.setContent {
            me.rerere.zeroagent.ui.mochi.AppStyle(isDark = true, glass = enabled.value) {
                val m = ui.feice.mochi.theme.MochiTheme.materials
                check(m.anyGlass == enabled.value)
                check(ui.feice.mochi.theme.MochiTheme.colorScheme.isDark)
            }
        }
        compose.runOnIdle { enabled.value = false }
        compose.waitForIdle()
        compose.runOnIdle { enabled.value = true }
        compose.waitForIdle()
    }

    private fun checkMaterial(dark: Boolean, enabled: Boolean) {
        compose.setContent {
            me.rerere.zeroagent.ui.mochi.AppStyle(isDark = dark, glass = enabled) {
                val m = ui.feice.mochi.theme.MochiTheme.materials
                check(m.anyGlass == enabled)
                if (enabled) listOf(m.bar, m.controlGlass, m.alertGlass, m.menuGlass, m.sheetGlass).forEach {
                    check(it?.style == ui.feice.mochi.theme.MochiGlassStyle.Frosted)
                }
            }
        }
        compose.waitForIdle()
    }

    @Test fun clearCacheConfirmation() {
        var confirmed = false
        compose.setContent { me.rerere.zeroagent.ui.mochi.AppStyle(isDark = true) { ClearCacheDialog(false, false, {}, { confirmed = true }) } }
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
