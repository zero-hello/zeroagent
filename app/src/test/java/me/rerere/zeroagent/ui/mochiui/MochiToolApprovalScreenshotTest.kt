package me.rerere.zeroagent.ui.mochiui

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import java.io.File
import me.rerere.ai.ui.ToolApprovalState
import me.rerere.ai.ui.UIMessagePart
import me.rerere.zeroagent.data.ai.tools.CHAT_APPROVAL_METADATA
import me.rerere.zeroagent.data.ai.tools.ChatPermission
import me.rerere.zeroagent.data.ai.tools.chatApprovalQuestion
import me.rerere.zeroagent.ui.components.message.ChatMessageToolStep
import me.rerere.zeroagent.ui.components.ui.ChainOfThought
import me.rerere.zeroagent.ui.mochi.AppPalette
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "zh-rTW-w393dp-h800dp-mdpi")
class MochiToolApprovalScreenshotTest {
    private val compose = createMochiComposeRule()
    @get:Rule val rules = withMochiTestActivity(compose)

    @Test
    fun pendingToolOnlyShowsItsNaturalQuestion() {
        val tool = UIMessagePart.Tool(
            toolCallId = "screenshot-tool-call",
            toolName = "fixture_read_notes",
            input = """{"title":"示範筆記"}""",
            approvalState = ToolApprovalState.Pending,
        )
        val question = checkNotNull(chatApprovalQuestion(listOf(tool))).text.trim()
        compose.setContent {
            me.rerere.zeroagent.ui.mochi.AppStyle(isDark = true) {
                Box(Modifier.fillMaxSize().background(AppPalette.colors.background).padding(16.dp)) {
                    Column {
                        ChainOfThought(steps = listOf(tool), forceExpanded = true) { step -> ChatMessageToolStep(tool = step) }
                        Text(question)
                    }
                }
            }
        }
        compose.onNodeWithText(question).assertIsDisplayed()
        compose.onNodeWithText("接受調用工具", substring = true).assertDoesNotExist()
        capture("chat-tool-question-dark")
    }

    @Test
    fun externalAppApprovalAsksInChatAndOmitsReviewControls() {
        val tool = UIMessagePart.Tool(
            toolCallId = "externalApp-approval-fixture",
            toolName = "launch_app",
            input = """{"package_name":"com.example.app"}""",
            approvalState = ToolApprovalState.Pending,
            metadata = buildJsonObject { put(CHAT_APPROVAL_METADATA, ChatPermission.ExternalApp.name) },
        )
        val question = checkNotNull(chatApprovalQuestion(listOf(tool))).text
        compose.setContent {
            me.rerere.zeroagent.ui.mochi.AppStyle(isDark = true) {
                Column(Modifier.fillMaxSize().background(AppPalette.colors.background).padding(16.dp)) {
                    ChainOfThought(steps = listOf(tool), forceExpanded = true) { step ->
                        ChatMessageToolStep(tool = step)
                    }
                    Text(question.trim())
                }
            }
        }
        compose.onNodeWithText(question.trim()).assertIsDisplayed()
        compose.onNodeWithText("接受調用工具", substring = true).assertDoesNotExist()
        capture("chat-tool-approval-externalApp-conversation-dark")
    }

    @OptIn(ExperimentalRoborazziApi::class)
    private fun capture(name: String) {
        val output = System.getProperty("zeroagent.screenshot.dir") ?: return
        val target = File(output, "$name.png")
        require(target.isAbsolute) { "Use an absolute screenshot output directory" }
        check(target.parentFile?.let { it.isDirectory || it.mkdirs() } == true)
        captureScreenRoboImage(target.absolutePath)
        check(target.isFile && target.length() > 0) { "No PNG produced at $target" }
    }
}
