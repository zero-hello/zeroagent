package me.rerere.zeroagent.ui.mochiui

import android.content.ComponentName
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.SemanticsNodeInteractionsProvider
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import me.rerere.zeroagent.service.ChatService
import sun.misc.Unsafe
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import org.junit.rules.RuleChain
import org.junit.rules.TestRule
import org.junit.runners.model.Statement
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

class MochiTestActivity : ComponentActivity()

internal fun ComposeContentTestRule.setMochiContent(content: @Composable () -> Unit) =
    setContent(content)

internal fun inactiveChatService(): ChatService {
    // These screenshot fixtures never open a conversation or apply an import.
    val field = Unsafe::class.java.getDeclaredField("theUnsafe").apply { isAccessible = true }
    return (field.get(null) as Unsafe).allocateInstance(ChatService::class.java) as ChatService
}

internal fun createMochiComposeRule() = createAndroidComposeRule<MochiTestActivity>()

internal fun withMochiTestActivity(inner: TestRule): RuleChain = RuleChain.outerRule(
    TestRule { base, _ ->
        object : Statement() {
            override fun evaluate() {
                val app = RuntimeEnvironment.getApplication()
                val activity = ComponentName(app, MochiTestActivity::class.java)
                shadowOf(app.packageManager).addActivityIfNotPresent(activity)
                base.evaluate()
            }
        }
    },
).around(inner)

// Mochi places click and disabled semantics on ButtonCore, not on the label Text.
internal fun SemanticsNodeInteractionsProvider.onMochiAction(label: String) =
    onNode(hasClickAction() and (hasText(label) or hasAnyDescendant(hasText(label))))
