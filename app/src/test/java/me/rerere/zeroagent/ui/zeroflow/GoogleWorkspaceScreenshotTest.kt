package me.rerere.zeroagent.ui.zeroflow

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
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
import me.rerere.zeroagent.ui.designsystem.ZeroAnimatedSwitch
import me.rerere.zeroagent.ui.designsystem.ZeroCapsuleButton
import me.rerere.zeroagent.ui.designsystem.ZeroHairlineCard
import me.rerere.zeroagent.ui.designsystem.ZeroTheme
import me.rerere.zeroagent.ui.pages.extensions.GoogleWorkspaceContent
import org.junit.Assert.assertEquals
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
    fun signInIsRequiredBeforeServiceSwitchesCanChange() {
        var changes = 0
        var signInPrompts = 0
        compose.setContent {
            ZeroTheme.Provide(isDark = true) {
                GoogleWorkspaceContent(
                    state = GoogleAccountState(),
                    busy = false,
                    error = null,
                    onConnect = {},
                    onDisconnect = {},
                    onSignInRequired = { signInPrompts++ },
                    onServiceChange = { _, _ -> changes++ },
                    modifier = Modifier.fillMaxSize().background(ZeroTheme.colors.background),
                )
            }
        }
        val connect = compose.onNode(hasClickAction() and hasText(compose.activity.getString(R.string.google_workspace_connect)))
        connect.assertIsEnabled()
        compose.onNodeWithContentDescription("Gmail", useUnmergedTree = true).assertIsNotEnabled()
        compose.onNode(hasClickAction() and hasText("Gmail")).performClick()
        assertEquals(1, signInPrompts)
        assertEquals(0, changes)
        capture("google-workspace-sign-in-first-dark")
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


    @Test
    fun compareGoogleAccountDirections() {
        val direction = mutableStateOf(0)
        compose.setContent {
            ZeroTheme.Provide(isDark = true) {
                val design = direction.value
                Column(Modifier.fillMaxSize().background(ZeroTheme.colors.background).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text(stringResource(R.string.google_workspace_title), style = MaterialTheme.typography.headlineSmall)
                    val account: @Composable () -> Unit = {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(stringResource(R.string.google_workspace_not_connected), style = MaterialTheme.typography.titleMedium)
                            if (design == 2) SignInDirectionButton()
                            Text("連結 Google 帳號後，即可自訂要開放給 Agent 使用的 Google 服務。", color = ZeroTheme.colors.textSecondary, style = MaterialTheme.typography.bodyMedium)
                            if (design != 2) SignInDirectionButton()
                        }
                    }
                    if (design == 0) ZeroHairlineCard(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp)) { account() } } else account()
                    val services: @Composable () -> Unit = {
                        Column(verticalArrangement = Arrangement.spacedBy(if (design == 2) 8.dp else 12.dp)) {
                            Text(stringResource(R.string.google_workspace_services), style = MaterialTheme.typography.titleMedium)
                            for (label in listOf("Gmail", "Google Calendar", "Google Drive", "Google Tasks", "Google Contacts", "Google Docs / Sheets", "YouTube")) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(label, Modifier.weight(1f), color = ZeroTheme.colors.textSecondary, style = MaterialTheme.typography.bodyLarge)
                                    ZeroAnimatedSwitch(checked = false, enabled = false, onCheckedChange = {})
                                }
                            }
                        }
                    }
                    if (design == 1) ZeroHairlineCard(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp)) { services() } } else services()
                }
            }
        }
        for (index in 0..2) {
            compose.runOnIdle { direction.value = index }
            capture("google-workspace-explore-${index + 1}-dark")
        }
    }

    @Composable
    private fun SignInDirectionButton() {
        ZeroCapsuleButton(onClick = {}) { Text(stringResource(R.string.google_workspace_connect)) }
    }

    @Test
    fun multiAccountConnectorShowsConnectedAndExpiredAccounts() {
        val permission = me.rerere.zeroagent.data.google.GoogleConnectorPermission.READ_MAIL
        val personal = me.rerere.zeroagent.data.google.ConnectorAccount("personal@example.invalid", setOf(permission.url))
        val work = personal.copy(email = "work@example.invalid", needsReconnect = true)
        compose.setContent {
            ZeroTheme.Provide(isDark = true) {
                Column(Modifier.fillMaxSize().background(ZeroTheme.colors.background).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text("Google Gmail", style = MaterialTheme.typography.headlineSmall)
                    me.rerere.zeroagent.ui.pages.extensions.ConnectorAccountList(listOf(personal, work), permission, false) {}
                }
            }
        }
        compose.onNodeWithText(personal.email).assertIsDisplayed()
        compose.onNodeWithText(work.email).assertIsDisplayed()
        compose.onNodeWithText(compose.activity.getString(R.string.google_connectors_reconnect)).assertIsDisplayed()
        capture("google-connectors-multi-account-dark")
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
