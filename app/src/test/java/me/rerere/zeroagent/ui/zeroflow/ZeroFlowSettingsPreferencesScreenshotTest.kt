package me.rerere.zeroagent.ui.zeroflow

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
import me.rerere.zeroagent.ui.designsystem.ZeroTheme
import me.rerere.zeroagent.ui.designsystem.glass.GlassDensitySliderTag
import me.rerere.zeroagent.ui.designsystem.glass.GlassPreviewScrollTag
import me.rerere.zeroagent.ui.designsystem.glass.ZeroGlassCustomizer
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
        compose.setContent { ZeroTheme.Provide(isDark = true) { LanguageList(selected.value) { selected.value = it } } }
        compose.onNodeWithText("繁體中文（台灣）").performClick().assertIsSelected()
        capture("settings-language-list")
    }

    @Config(qualifiers = "zh-rTW-w393dp-h800dp-xxhdpi")
    @Test fun glassDegreeZero() = captureGlassPreview(0f, "settings-glass-degree-00")

    @Config(qualifiers = "zh-rTW-w393dp-h800dp-xxhdpi")
    @Test fun glassDegreeHalf() = captureGlassPreview(.5f, "settings-glass-degree-50")

    @Config(qualifiers = "zh-rTW-w393dp-h800dp-xxhdpi")
    @Test fun glassDegreeFull() = captureGlassPreview(1f, "settings-glass-degree-100")

    @Config(qualifiers = "zh-rTW-w393dp-h800dp-xxhdpi")
    @Test fun previewScrollDoesNotMoveSettingsEvenAtTheEnd() {
        val outer = ScrollState(93)
        compose.setContent {
            ZeroTheme.Provide(isDark = true) {
                Column(Modifier.verticalScroll(outer)) {
                    Spacer(Modifier.height(96.dp))
                    ZeroGlassCustomizer(1f, {}, {})
                    Spacer(Modifier.height(1200.dp))
                }
            }
        }
        val preview = compose.onNodeWithTag(GlassPreviewScrollTag)
        preview.performTouchInput { swipe(Offset(centerX, 42f), Offset(centerX, height * .9f)) }
        compose.runOnIdle { check(outer.value == 93) { "Outer scroll moved to "+outer.value } }
        repeat(8) { preview.performTouchInput { swipeUp() } }
        compose.onNodeWithText(text(R.string.zero_glass_preview_travel)).assertIsDisplayed()
        compose.runOnIdle { check(outer.value == 93) { "Outer scroll moved to "+outer.value } }
        repeat(8) { preview.performTouchInput { swipeDown() } }
        compose.runOnIdle { check(outer.value == 93) { "Outer scroll moved to "+outer.value } }
        preview.performTouchInput { swipe(Offset(centerX, 55f), Offset(centerX, 1f)) }
        compose.runOnIdle { check(outer.value == 93) { "Outer scroll moved to "+outer.value } }
    }

    @Config(qualifiers = "zh-rTW-w393dp-h800dp-xxhdpi")
    @Test fun glassSliderPreviewsAndSavesContinuousValues() {
        val live = mutableFloatStateOf(.35f)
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
        compose.runOnIdle { check(saved.single() in .68f..0.83f); check(saved.single() == live.floatValue) }

        for (position in listOf(.02f, .21f, .63f, .98f)) {
            slider.performTouchInput {
                down(Offset(width * position, centerY))
                up()
            }
            compose.runOnIdle {
                check(kotlin.math.abs(live.floatValue - position) < .09f)
                check(saved.last() == live.floatValue)
            }
        }
    }

    private fun captureGlassPreview(amount: Float, screenshot: String) {
        compose.setContent {
            ZeroTheme.Provide(isDark = true) { ZeroGlassCustomizer(amount, {}, {}) }
        }
        check(compose.activity.resources.displayMetrics.density == 3f)
        val label = compose.activity.getString(R.string.zero_glass_strength, (amount * 100).toInt())
        compose.onNodeWithText(label).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.zero_glass_preview_calendar)).assertIsDisplayed()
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
