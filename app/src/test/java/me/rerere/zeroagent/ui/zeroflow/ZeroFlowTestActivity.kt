package me.rerere.zeroagent.ui.zeroflow

import android.content.ComponentName
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import me.rerere.zeroagent.service.ChatService
import me.rerere.zeroagent.ui.components.ui.GlassOverlayHost
import sun.misc.Unsafe
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import org.junit.rules.RuleChain
import org.junit.rules.TestRule
import org.junit.runners.model.Statement
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

class ZeroFlowTestActivity : ComponentActivity()

// Menus must be measured in the Activity viewport, outside the page's scroll constraints.
internal fun ComposeContentTestRule.setZeroFlowContent(content: @Composable () -> Unit) =
    setContent { GlassOverlayHost(content) }

internal fun inactiveChatService(): ChatService {
    // These screenshot fixtures never open a conversation or apply an import.
    val field = Unsafe::class.java.getDeclaredField("theUnsafe").apply { isAccessible = true }
    return (field.get(null) as Unsafe).allocateInstance(ChatService::class.java) as ChatService
}

internal fun createZeroFlowComposeRule() = createAndroidComposeRule<ZeroFlowTestActivity>()

internal fun withZeroFlowTestActivity(inner: TestRule): RuleChain = RuleChain.outerRule(
    TestRule { base, _ ->
        object : Statement() {
            override fun evaluate() {
                val app = RuntimeEnvironment.getApplication()
                val activity = ComponentName(app, ZeroFlowTestActivity::class.java)
                shadowOf(app.packageManager).addActivityIfNotPresent(activity)
                base.evaluate()
            }
        }
    },
).around(inner)
