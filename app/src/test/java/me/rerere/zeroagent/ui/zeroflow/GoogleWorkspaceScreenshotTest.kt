package me.rerere.zeroagent.ui.zeroflow

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import com.github.takahirom.roborazzi.captureRoboImage
import me.rerere.zeroagent.R
import me.rerere.zeroagent.data.google.GoogleAccountState
import me.rerere.zeroagent.data.google.GoogleService
import me.rerere.zeroagent.ui.designsystem.ZeroTheme
import me.rerere.zeroagent.ui.pages.extensions.GoogleWorkspaceContent
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "zh-rTW-w393dp-h800dp-mdpi")
class GoogleWorkspaceScreenshotTest {
    private val compose = createZeroFlowComposeRule()
    @get:Rule val rules = withZeroFlowTestActivity(compose)

    @Test
    fun onlyExplicitServiceSelectionEnablesConnect() {
        val selected = mutableStateOf(emptySet<GoogleService>())
        compose.setContent {
            ZeroTheme.Provide(isDark = true) {
                GoogleWorkspaceContent(
                    state = GoogleAccountState(),
                    selectedServices = selected.value,
                    busy = false,
                    error = null,
                    onConnect = {},
                    onDisconnect = {},
                    onServiceChange = { service, enabled ->
                        selected.value = if (enabled) selected.value + service else selected.value - service
                    },
                    modifier = Modifier.fillMaxSize().background(ZeroTheme.colors.background),
                )
            }
        }
        val connect = compose.onNode(hasClickAction() and hasText(compose.activity.getString(R.string.google_workspace_connect)))
        connect.assertIsNotEnabled()
        compose.onNodeWithContentDescription("Gmail").performClick()
        connect.assertIsEnabled()
        capture("google-workspace-select-services-dark")
    }

    @Test
    @Config(qualifiers = "en-w320dp-h560dp-mdpi")
    fun connectedAccountOnNarrowWindow() {
        RuntimeEnvironment.setFontScale(1.3f)
        compose.setContent {
            ZeroTheme.Provide(isDark = false) {
                GoogleWorkspaceContent(
                    state = GoogleAccountState(
                        connected = true,
                        enabledServices = setOf(GoogleService.GMAIL),
                        grantedServices = setOf(GoogleService.GMAIL, GoogleService.DRIVE),
                        accountName = "fixture@example.invalid",
                    ),
                    selectedServices = emptySet(),
                    busy = false,
                    error = null,
                    onConnect = {},
                    onDisconnect = {},
                    onServiceChange = { _, _ -> },
                    modifier = Modifier.fillMaxSize().background(ZeroTheme.colors.background),
                )
            }
        }
        compose.onNodeWithText("fixture@example.invalid").assertIsDisplayed()
        compose.onNodeWithText("Disconnect account").assertIsDisplayed()
        capture("google-workspace-connected-light-narrow")
    }

    private fun capture(name: String) {
        val directory = System.getProperty("zeroagent.screenshot.dir") ?: return
        val target = File(directory, "$name.png")
        require(target.isAbsolute)
        target.parentFile.mkdirs()
        compose.onRoot().captureRoboImage(target.absolutePath)
        check(target.isFile && target.length() > 0)
    }
}
