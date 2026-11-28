package me.rerere.zeroagent.ui.zeroflow

import android.content.ComponentName
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import org.junit.rules.RuleChain
import org.junit.rules.TestRule
import org.junit.runners.model.Statement
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

class ZeroFlowTestActivity : ComponentActivity()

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
