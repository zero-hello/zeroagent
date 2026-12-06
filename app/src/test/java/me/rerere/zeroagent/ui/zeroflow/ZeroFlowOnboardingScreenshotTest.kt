package me.rerere.zeroagent.ui.zeroflow

import android.app.Application
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureRoboImage
import java.io.File
import me.rerere.ai.provider.Model
import me.rerere.ai.provider.ProviderSetting
import me.rerere.zeroagent.R
import me.rerere.zeroagent.ui.designsystem.ZeroTheme
import me.rerere.zeroagent.ui.pages.gettingstarted.OnboardingModel
import me.rerere.zeroagent.ui.pages.gettingstarted.OnboardingScreen
import me.rerere.zeroagent.ui.pages.gettingstarted.OnboardingStep
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "zh-rTW-w393dp-h800dp-mdpi")
class ZeroFlowOnboardingScreenshotTest {
    private val compose = createZeroFlowComposeRule()
    @get:Rule val rules = withZeroFlowTestActivity(compose)

    @Test fun welcome() = welcomeShot("onboarding-direction-centered")
    @Test fun leftAlignedWelcome() = welcomeShot("onboarding-direction-left", Alignment.Start)
    @Test fun compactWelcome() = welcomeShot("onboarding-direction-compact", compact = true)

    @Test
    @Config(qualifiers = "zh-rTW-w320dp-h433dp-mdpi")
    fun nameInCompactWindow() {
        RuntimeEnvironment.setFontScale(1.3f)
        render(OnboardingStep.Name, nickname = "Zero")
        compose.onNodeWithText(text(R.string.onboarding_name_title)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.onboarding_continue)).assertIsEnabled()
        capture("onboarding-name-compact")
    }

    @Test fun availableModelStillRequiresSelection() {
        render(OnboardingStep.Model)
        compose.onNodeWithText(text(R.string.onboarding_continue)).assertIsNotEnabled()
        compose.onNodeWithText(text(R.string.onboarding_model_select)).assertIsDisplayed()
        capture("onboarding-model-unselected")
    }

    @Test fun selectedModelEnablesContinue() {
        render(OnboardingStep.Model, chooseModel = true)
        compose.onNodeWithText(text(R.string.onboarding_continue)).assertIsEnabled()
        capture("onboarding-model-selected")
    }

    @Test fun completion() {
        render(OnboardingStep.Ready, nickname = "Zero")
        compose.onNodeWithText(compose.activity.getString(R.string.onboarding_ready_title, "Zero")).assertIsDisplayed()
        capture("onboarding-ready")
    }

    private fun welcomeShot(name: String, alignment: Alignment.Horizontal = Alignment.CenterHorizontally, compact: Boolean = false) {
        render(OnboardingStep.Welcome, alignment = alignment, compact = compact)
        compose.onNodeWithText(text(R.string.onboarding_welcome)).assertIsDisplayed()
        capture(name)
    }

    private fun render(
        step: OnboardingStep,
        nickname: String = "",
        chooseModel: Boolean = false,
        alignment: Alignment.Horizontal = Alignment.CenterHorizontally,
        compact: Boolean = false,
    ) {
        val model = Model(modelId = "gemini-2.5-flash", displayName = "Gemini 2.5 Flash")
        val provider = ProviderSetting.Google(name = "Google Gemini", apiKey = "fixture", models = listOf(model))
        compose.setContent {
            ZeroTheme.Provide(isDark = true) {
                OnboardingScreen(
                    step, nickname, onName = {},
                    providers = listOf(provider),
                    models = listOf(OnboardingModel(provider.name, model)),
                    selected = model.id.takeIf { chooseModel },
                    onSelect = {}, local = false, onLocal = {}, onProvider = {},
                    addProvider = { Text("+") }, onNext = {}, onBack = {},
                    saving = false, saveFailed = false, onFinished = {},
                    welcomeAlignment = alignment, welcomeCompact = compact,
                )
            }
        }
    }

    private fun text(id: Int): String = compose.activity.getString(id)

    @OptIn(ExperimentalRoborazziApi::class)
    private fun capture(name: String) {
        val output = System.getProperty("zeroagent.screenshot.dir") ?: return
        val target = File(output, "$name.png")
        require(target.isAbsolute)
        check(target.parentFile?.let { it.isDirectory || it.mkdirs() } == true)
        compose.onRoot().captureRoboImage(target.absolutePath)
        check(target.isFile && target.length() > 0)
    }
}
