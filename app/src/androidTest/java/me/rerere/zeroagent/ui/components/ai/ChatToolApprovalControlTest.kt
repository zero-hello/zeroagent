package me.rerere.zeroagent.ui.components.ai

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import me.rerere.ai.ui.UIMessagePart
import me.rerere.ai.ui.ToolApprovalState
import me.rerere.zeroagent.R
import me.rerere.zeroagent.data.ai.tools.TOOL_REVIEW_METADATA
import me.rerere.zeroagent.ui.components.message.ToolReviewSummary
import me.rerere.zeroagent.ui.components.message.ChatMessageToolStep
import me.rerere.zeroagent.ui.components.ui.ChainOfThought
import me.rerere.zeroagent.ui.designsystem.ZeroTheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ChatToolApprovalControlTest {
    @Test fun oneTimeApprovalHasNoReusableGrantAndKeeps48dpTouchTarget() {
        val scopes = mutableListOf<me.rerere.zeroagent.service.ChatService.ApprovalScope>()
        var density = 1f
        val tool = UIMessagePart.Tool("pending-call", "test_tool", "{}", approvalState = ToolApprovalState.Pending)
        compose.setContent {
            density = LocalDensity.current.density
            Theme { ChainOfThought(steps = listOf(tool), forceExpanded = true) {
                ChatMessageToolStep(tool = it,
                    onToolApproval = { _, _, _, scope, _ -> scopes += scope })
            } }
        }
        compose.onNodeWithText(text(R.string.tool_approval_review)).assertDoesNotExist()
        compose.onNodeWithText(text(R.string.access_chat_grant)).assertDoesNotExist()
        val approve = compose.onNodeWithText(text(R.string.chat_message_tool_approve))
        val bounds = approve.fetchSemanticsNode().boundsInRoot
        assertTrue(bounds.width >= 48f * density - 1f && bounds.height >= 48f * density - 1f)
        approve.performClick()
        compose.runOnIdle { assertEquals(listOf(me.rerere.zeroagent.service.ChatService.ApprovalScope.Once), scopes) }
    }

    @get:Rule val compose = createComposeRule()
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private fun text(id: Int) = instrumentation.targetContext.getString(id)

    @Composable
    private fun Theme(dark: Boolean = false, content: @Composable () -> Unit) {
        ZeroTheme.Provide(isDark = dark) {
            Surface(Modifier.fillMaxSize()) { content() }
        }
    }

    @Test fun reviewSummaryShowsAConcreteReasonAndLocalizesUnavailableChecks() {
        fun tool(status: String, reason: String) = UIMessagePart.Tool("review-$status", "read_file", "{}", metadata = buildJsonObject {
            put(TOOL_REVIEW_METADATA, buildJsonObject { put("status", status); put("reason", reason) })
        })
        compose.setContent { Theme { Column {
            ToolReviewSummary(tool("allow", "Read the requested README only."))
            ToolReviewSummary(tool("unavailable", ""))
        } } }
        compose.onNodeWithText(text(R.string.access_review_allowed)).assertIsDisplayed()
        compose.onNodeWithText("Read the requested README only.").assertIsDisplayed()
        compose.onNodeWithText(text(R.string.access_review_unavailable)).assertIsDisplayed()
    }

}
