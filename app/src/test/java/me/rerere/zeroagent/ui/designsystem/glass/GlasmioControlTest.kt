package me.rerere.zeroagent.ui.designsystem.glass

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.unit.dp
import me.rerere.zeroagent.ui.designsystem.ZeroAnimatedSwitch
import me.rerere.zeroagent.ui.designsystem.ZeroSlider
import me.rerere.zeroagent.ui.designsystem.ZeroTheme
import me.rerere.zeroagent.ui.pages.setting.supportedPanelRate
import me.rerere.zeroagent.ui.zeroflow.createZeroFlowComposeRule
import me.rerere.zeroagent.ui.zeroflow.withZeroFlowTestActivity
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "zh-rTW-w393dp-h800dp-xxhdpi")
class GlasmioControlTest {
    private val compose = createZeroFlowComposeRule()
    @get:Rule val rules = withZeroFlowTestActivity(compose)

    @Test fun releaseInsideClicksOnceAndCancelDoesNotClick() {
        var taps = 0
        compose.setContent {
            ZeroTheme.Provide(isDark = true) {
                ModalControlPlane {
                    ZeroGlassSurface(Modifier.size(48.dp).testTag("button"), role = GlassRole.Button,
                        onClick = { taps++ }) {}
                }
            }
        }
        val button = compose.onNodeWithTag("button")
        button.performTouchInput { down(center); moveBy(Offset(2f, 1f)); up() }
        compose.runOnIdle { assertEquals(1, taps) }
        button.performTouchInput { down(center); moveBy(Offset(2f, 1f)); cancel() }
        compose.runOnIdle { assertEquals(1, taps) }
    }

    @Test fun sliderCommitsOnceAndSwitchDelegationStaysReadOnly() {
        val progress = mutableFloatStateOf(0f)
        val toggled = mutableStateOf(false)
        var commits = 0
        compose.setContent {
            ZeroTheme.Provide(isDark = false) {
                Column {
                    ZeroSlider(progress.floatValue, { progress.floatValue = it },
                        Modifier.testTag("slider"), steps = 3, onValueChangeFinished = { commits++ })
                    ZeroAnimatedSwitch(toggled.value, { toggled.value = it })
                    ZeroAnimatedSwitch(false, null)
                }
            }
        }
        compose.onNodeWithTag("slider").performTouchInput {
            down(centerLeft); moveTo(center); moveTo(centerRight - Offset(2f, 0f)); up()
        }
        compose.runOnIdle { assertEquals(1f, progress.floatValue); assertEquals(1, commits) }
        compose.onAllNodes(isToggleable())[0].performClick()
        compose.runOnIdle { assertTrue(toggled.value) }
        compose.onAllNodes(isToggleable())[1].assertHasNoClickAction()
    }

    @Test fun displayModeTakesPriorityAndInvalidReadingsAreNotInvented() {
        assertEquals(120f, supportedPanelRate(120f, 480f))
        assertEquals(60f, supportedPanelRate(480f, 60f))
        assertNull(supportedPanelRate(Float.NaN, 480f))
    }
}
