package me.rerere.zeroagent.ui.zeroflow

import android.app.Application
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import me.rerere.zeroagent.ui.components.ui.ZeroAgentLaunchAnimation
import me.rerere.zeroagent.ui.components.ui.rememberToasterState
import me.rerere.zeroagent.AppScope
import me.rerere.zeroagent.data.db.dao.ManagedFileDAO
import me.rerere.zeroagent.data.files.FilesManager
import me.rerere.zeroagent.data.repository.FilesRepository
import me.rerere.zeroagent.ui.context.LocalToaster
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureRoboImage
import java.io.File
import me.rerere.ai.provider.Model
import me.rerere.ai.provider.ProviderSetting
import me.rerere.zeroagent.R
import me.rerere.zeroagent.ui.designsystem.ZeroTheme
import me.rerere.zeroagent.data.datastore.Settings
import me.rerere.zeroagent.data.datastore.VerifiedProviderModel
import me.rerere.zeroagent.ui.pages.gettingstarted.ThreeStepOnboarding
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

    @Test fun launchDrawsWhileSettingsLoadAndDismissesAfterReady() {
        val settingsReady = mutableStateOf(false)
        compose.mainClock.autoAdvance = false
        compose.setContent {
            ZeroTheme.Provide(isDark = true) {
                ZeroAgentLaunchAnimation(enabled = true, ready = settingsReady.value)
            }
        }
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithText(text(R.string.app_name)).assertIsDisplayed()
        capture("onboarding-launch-first-frame")
        compose.mainClock.advanceTimeBy(1400)
        compose.onNodeWithText(text(R.string.app_name)).assertIsDisplayed()
        compose.runOnIdle { settingsReady.value = true }
        compose.mainClock.autoAdvance = true
        compose.onNodeWithText(text(R.string.app_name)).assertDoesNotExist()
    }

    @Test fun welcome() {
        render(step = 0)
        compose.onNodeWithText(text(R.string.zero_setup_welcome)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.zero_setup_start)).assertIsEnabled()
        capture("onboarding-welcome")
    }

    @Test fun permissionsOnlyShowGrantableActions() {
        var clicked = ""
        compose.setContent {
            ZeroTheme.Provide(isDark = true) {
                ThreeStepOnboarding(step = 2, settings = Settings(), canRequestNotifications = true,
                    onRequestNotifications = { clicked = "notifications" },
                    onOverlayPermission = { clicked = "overlay" }, onMicrophonePermission = { clicked = "microphone" })
            }
        }
        compose.onNodeWithText(text(R.string.zero_setup_files)).assertDoesNotExist()
        compose.onNodeWithText(text(R.string.zero_setup_notifications_allow)).performClick()
        compose.runOnIdle { org.junit.Assert.assertEquals("notifications", clicked) }
        compose.onNodeWithText(text(R.string.zero_setup_permission_settings)).performClick()
        compose.runOnIdle { org.junit.Assert.assertEquals("overlay", clicked) }
        compose.onNodeWithText(text(R.string.zero_setup_allow_permission)).performClick()
        compose.runOnIdle { org.junit.Assert.assertEquals("microphone", clicked) }
        capture("onboarding-permissions")
    }

    @Test
    @Config(qualifiers = "zh-rTW-w320dp-h433dp-mdpi")
    fun permissionsInCompactWindow() {
        RuntimeEnvironment.setFontScale(1.3f)
        render(step = 2)
        compose.onNodeWithText(text(R.string.zero_setup_permissions)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.zero_setup_permissions_later)).assertIsEnabled()
        compose.onNodeWithText(text(R.string.zero_setup_continue)).assertIsEnabled()
        capture("onboarding-permissions-compact")
        compose.onNodeWithText(text(R.string.zero_setup_permission_settings)).performScrollTo().assertIsDisplayed().assertIsEnabled()
        compose.onNodeWithText(text(R.string.zero_setup_allow_permission)).performScrollTo().assertIsDisplayed().assertIsEnabled()
        capture("onboarding-permissions-compact-scrolled")
    }

    @Test fun configuredModelRequiresVerifiedReply() {
        render(step = 3)
        compose.onNodeWithText(text(R.string.zero_setup_start_chat)).assertIsNotEnabled()
        compose.onNodeWithText(text(R.string.zero_setup_skip)).assertIsEnabled()
        compose.onNodeWithText(text(R.string.zero_setup_unverified)).assertIsDisplayed()
        capture("onboarding-provider-unverified")
    }

    @Test fun verifiedModelEnablesConversation() {
        render(step = 3, verified = true)
        compose.onNodeWithText(text(R.string.zero_setup_start_chat)).assertIsEnabled()
        compose.onNodeWithText(compose.activity.getString(R.string.provider_reply_success, "Gemini Flash", 420L))
            .assertIsDisplayed()
        capture("onboarding-provider-verified")
    }

    @Test fun profileRequiresNickname() {
        val scope = AppScope()
        val dao = java.lang.reflect.Proxy.newProxyInstance(ManagedFileDAO::class.java.classLoader,
            arrayOf(ManagedFileDAO::class.java)) { _, method, _ -> error("Unexpected DAO call: ${method.name}") } as ManagedFileDAO
        startKoin { modules(module { single { FilesManager(compose.activity, FilesRepository(dao), scope) } }) }
        try {
            render(step = 1)
            compose.onNodeWithText(text(R.string.zero_setup_profile)).assertIsDisplayed()
            compose.onNodeWithText(text(R.string.zero_setup_continue)).assertIsNotEnabled()
            capture("onboarding-profile")
        } finally {
            stopKoin()
        }
    }

    private fun render(step: Int, verified: Boolean = false) {
        val model = Model(modelId = "gemini-flash", displayName = "Gemini Flash")
        val provider = ProviderSetting.Google(name = "Google Gemini", apiKey = "fixture", models = listOf(model))
        val settings = Settings(
            providers = listOf(provider),
            verifiedProviderModels = if (verified) mapOf(provider.id to VerifiedProviderModel(model.id, 420L)) else emptyMap(),
        )
        compose.setContent {
            ZeroTheme.Provide(isDark = true) {
                CompositionLocalProvider(LocalToaster provides rememberToasterState()) {
                    ThreeStepOnboarding(step = step, settings = settings, canRequestNotifications = true)
                }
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
