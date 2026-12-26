package me.rerere.zeroagent.ui.mochiui

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import java.io.File
import me.rerere.zeroagent.data.datastore.DEFAULT_ASSISTANT_ID
import me.rerere.zeroagent.data.model.Conversation
import me.rerere.zeroagent.ui.mochi.AppPalette
import me.rerere.zeroagent.ui.pages.history.ConversationTrashDialog
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "zh-rTW-w393dp-h800dp-mdpi")
class MochiTrashScreenshotTest {
    private val compose = createMochiComposeRule()
    @get:Rule val rules = withMochiTestActivity(compose)

    @Test
    fun trashShowsRemovedConversationAndConfirmsPermanentDeletion() {
        val conversation = Conversation(
            assistantId = DEFAULT_ASSISTANT_ID,
            title = "旅行準備清單",
            messageNodes = emptyList(),
        )
        compose.setContent {
            me.rerere.zeroagent.ui.mochi.AppStyle(isDark = true) {
                ConversationTrashDialog(
                    conversations = listOf(conversation),
                    locked = { false },
                    loadDetails = { it },
                    restore = { error("The screenshot must not restore a conversation") },
                    purge = { error("The screenshot must not permanently delete a conversation") },
                    onClose = {},
                )
            }
        }
        compose.onNodeWithText(conversation.title).assertIsDisplayed()
        capture("conversation-trash-dark")

        val confirmationTitle = compose.onNodeWithText("永久刪除此聊天室？")
        compose.onNodeWithText("永久刪除").assertIsDisplayed().performClick()
        confirmationTitle.assertIsDisplayed()
        capture("conversation-trash-confirmation-dark")
        compose.onNodeWithText("取消").performClick()
        confirmationTitle.assertIsNotDisplayed()
        compose.onNodeWithText(conversation.title).assertIsDisplayed()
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
