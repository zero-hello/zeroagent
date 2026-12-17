package me.rerere.zeroagent.ui.zeroflow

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
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import java.io.File
import me.rerere.ai.ui.ToolApprovalState
import me.rerere.ai.ui.UIMessagePart
import me.rerere.zeroagent.R
import me.rerere.zeroagent.data.ai.tools.CHAT_APPROVAL_METADATA
import me.rerere.zeroagent.data.ai.tools.ChatPermission
import me.rerere.zeroagent.data.ai.tools.chatApprovalQuestion
import me.rerere.zeroagent.service.ChatService
import me.rerere.zeroagent.ui.components.message.ChatMessageToolStep
import me.rerere.zeroagent.ui.components.ui.ChainOfThought
import me.rerere.zeroagent.ui.designsystem.ZeroTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "zh-rTW-w393dp-h800dp-mdpi")
class ZeroFlowToolApprovalScreenshotTest {
    private val compose = createZeroFlowComposeRule()
    @get:Rule val rules = withZeroFlowTestActivity(compose)

    @Test
    fun otherPendingToolShowsInlineOneTimeApproval() {
        val tool = UIMessagePart.Tool(
            toolCallId = "screenshot-tool-call",
            toolName = "fixture_read_notes",
            input = """{"title":"示範筆記"}""",
            approvalState = ToolApprovalState.Pending,
        )
        var approval: Approval? = null
        compose.setContent {
            ZeroTheme.Provide(isDark = true) {
                Box(Modifier.fillMaxSize().background(ZeroTheme.colors.background).padding(16.dp)) {
                    ChainOfThought(steps = listOf(tool), forceExpanded = true) { step ->
                        ChatMessageToolStep(
                            tool = step,
                            onToolApproval = { callId, approved, reason, scope, toolName ->
                                approval = Approval(callId, approved, reason, scope, toolName)
                            },
                        )
                    }
                }
            }
        }
        compose.onNodeWithText(compose.activity.getString(R.string.tool_approval_review)).assertDoesNotExist()
        val approve = compose.onNodeWithText(compose.activity.getString(R.string.chat_message_tool_approve))
        approve.assertIsDisplayed()
        capture("chat-tool-approval-inline-dark")
        approve.performClick()
        compose.runOnIdle {
            assertEquals(Approval(tool.toolCallId, true, "", ChatService.ApprovalScope.Once, tool.toolName), approval)
        }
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
            ZeroTheme.Provide(isDark = true) {
                Column(Modifier.fillMaxSize().background(ZeroTheme.colors.background).padding(16.dp)) {
                    ChainOfThought(steps = listOf(tool), forceExpanded = true) { step ->
                        ChatMessageToolStep(tool = step, onToolApproval = { _, _, _, _, _ -> error("Unexpected approval") })
                    }
                    Text(question.trim())
                }
            }
        }
        compose.onNodeWithText(question.trim()).assertIsDisplayed()
        compose.onNodeWithText(compose.activity.getString(R.string.chat_message_tool_approve)).assertDoesNotExist()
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

    private data class Approval(
        val callId: String,
        val approved: Boolean,
        val reason: String,
        val scope: ChatService.ApprovalScope,
        val toolName: String,
    )
}
