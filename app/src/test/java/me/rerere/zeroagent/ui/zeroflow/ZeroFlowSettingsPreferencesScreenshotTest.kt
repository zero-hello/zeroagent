package me.rerere.zeroagent.ui.zeroflow

import android.app.Application
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import java.io.File
import me.rerere.zeroagent.R
import me.rerere.zeroagent.Screen
import me.rerere.zeroagent.ui.context.LocalNavController
import me.rerere.zeroagent.ui.context.Navigator
import me.rerere.zeroagent.ui.designsystem.ZeroTheme
import me.rerere.zeroagent.ui.designsystem.glass.GlassDensitySliderTag
import me.rerere.zeroagent.ui.designsystem.glass.ZeroGlassCustomizer
import me.rerere.zeroagent.ui.designsystem.glass.ZeroGlassStops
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

    @Test fun glassPreviewClear() = captureGlassPreview(0f, "settings-glass-clear")

    @Test fun glassPreviewTinted() = captureGlassPreview(1f, "settings-glass-tinted")

    @Test fun glassSliderPreviewsContinuouslyAndSavesFourStops() {
        val live = mutableFloatStateOf(ZeroGlassStops[1])
        val saved = mutableListOf<Float>()
        compose.setContent {
            ZeroTheme.Provide(isDark = true) {
                ZeroGlassCustomizer(live.floatValue, { live.floatValue = it }, { saved.add(it) })
            }
        }
        val slider = compose.onNodeWithTag(GlassDensitySliderTag)
        slider.performTouchInput { down(Offset(width * .35f, centerY)) }
        slider.performTouchInput {
            moveTo(Offset(width * .55f, centerY))
            moveTo(Offset(width * .73f, centerY))
        }
        compose.mainClock.advanceTimeBy(450)
        compose.runOnIdle {
            check(live.floatValue in .68f..0.83f) { "Expected a continuous preview, got ${live.floatValue}" }
            check(saved.isEmpty())
        }
        capture("settings-glass-slider-pressed")
        slider.performTouchInput { up() }
        compose.runOnIdle { check(saved.single() == ZeroGlassStops[2]) }

        for ((index, position) in listOf(.02f, .34f, .66f, .98f).withIndex()) {
            slider.performTouchInput {
                down(Offset(width * position, centerY))
                up()
            }
            compose.runOnIdle {
                check(live.floatValue == ZeroGlassStops[index])
                check(saved.last() == ZeroGlassStops[index])
            }
        }
    }

    private fun captureGlassPreview(amount: Float, screenshot: String) {
        compose.setContent {
            ZeroTheme.Provide(isDark = true) { ZeroGlassCustomizer(amount, {}, {}) }
        }
        val current = if (amount == 0f) R.string.zero_glass_clear else R.string.zero_glass_tinted
        compose.onAllNodes(androidx.compose.ui.test.hasText(text(current)))[0].assertIsDisplayed()
        capture(screenshot)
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
