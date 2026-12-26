package me.rerere.zeroagent.ui.mochiui

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import java.io.File
import me.rerere.ai.provider.Model
import me.rerere.zeroagent.data.provider.ProviderReplyVerifier
import me.rerere.zeroagent.ui.mochi.AppPalette
import me.rerere.zeroagent.ui.pages.setting.ProviderReplyStatus
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "zh-rTW-w393dp-h780dp-mdpi")
class ProviderReplyStatusScreenshotTest {
    private val compose = createMochiComposeRule()
    @get:Rule val rules = withMochiTestActivity(compose)

    private val first = ProviderReplyVerifier.Attempt(
        "chat-standard",
        ProviderReplyVerifier.Diagnostic(403, "Your project cannot access this model."),
    )

    @Test fun retry() = capture("retry") {
        ProviderReplyStatus(true, ProviderReplyVerifier.Progress("chat-fast", 2, 3, first), null)
    }

    @Test fun success() = capture("verified") {
        ProviderReplyStatus(false, null, ProviderReplyVerifier.Result.Verified(Model("chat-fast", "Chat Fast"), 420L))
    }

    @Test fun allFailed() = capture("failed") {
        val second = ProviderReplyVerifier.Attempt("chat-fast", ProviderReplyVerifier.Diagnostic(429, "Rate limit exceeded."))
        val third = ProviderReplyVerifier.Attempt("chat-small", ProviderReplyVerifier.Diagnostic(503, "Provider unavailable."))
        ProviderReplyStatus(false, null, ProviderReplyVerifier.Result.Failed(listOf(first, second, third)))
    }

    @OptIn(ExperimentalRoborazziApi::class)
    private fun capture(state: String, content: @Composable () -> Unit) {
        val output = System.getProperty("zeroagent.screenshot.dir") ?: return
        compose.setContent {
            me.rerere.zeroagent.ui.mochi.AppStyle(isDark = true) {
                Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                    Text("AI 供應商", Modifier.padding(16.dp), style = MaterialTheme.typography.headlineSmall)
                    content()
                }
            }
        }
        val target = File(output, "provider-reply-$state.png")
        check(target.parentFile?.let { it.isDirectory || it.mkdirs() } == true)
        captureScreenRoboImage(target.absolutePath)
        check(target.length() > 0)
    }
}
