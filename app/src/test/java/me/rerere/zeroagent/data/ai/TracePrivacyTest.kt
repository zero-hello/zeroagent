package me.rerere.zeroagent.data.ai

import org.junit.Assert.assertEquals
import org.junit.Test

class TracePrivacyTest {
    @Test fun readsOnlyKnownRequestFields() {
        assertEquals("reasoning_effort=high", ApiTraces.reasoning("""{"reasoning_effort":"high","messages":[{"content":"hidden"}]}"""))
        assertEquals("reasoning.effort=xhigh", ApiTraces.reasoning("""{"reasoning":{"effort":"xhigh"}}"""))
        assertEquals("thinkingBudget=1024", ApiTraces.reasoning("""{"generationConfig":{"thinkingConfig":{"thinkingBudget":1024}}}"""))
        assertEquals("自動", ApiTraces.reasoning("""{"reasoning_effort":"untrusted","apiKey":"private","messages":[{"reasoning_effort":"low"}]}"""))
        assertEquals("—", ApiTraces.reasoning("not a request"))
    }
}
