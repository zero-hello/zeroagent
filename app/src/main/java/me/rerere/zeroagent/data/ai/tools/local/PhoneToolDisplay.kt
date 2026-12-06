package me.rerere.zeroagent.data.ai.tools.local

import android.accessibilityservice.GestureDescription
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asContextElement
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import me.rerere.ai.ui.UIMessagePart
import me.rerere.zeroagent.data.ai.ensureAgentExecutionActive
import me.rerere.zeroagent.data.ai.AgentRunControl
import me.rerere.zeroagent.service.AgentAppDisplay
import me.rerere.zeroagent.service.ZeroAgentAccessibilityService

internal object PhoneToolDisplay {
    private val owner = ThreadLocal<String?>()
    val tools = setOf("read_window_tree", "find_node", "click_node", "set_text", "tap", "long_press", "swipe", "scroll")

    suspend fun <T> withOwner(conversationId: String?, action: suspend () -> T): T =
        withContext(owner.asContextElement(conversationId)) { action() }

    suspend fun awaitManualRelease(conversationId: String?, runControl: AgentRunControl) {
        if (conversationId != null && AgentAppDisplay.manualOwner.value == conversationId) {
            runControl.waitForBrowserControl { AgentAppDisplay.manualOwner.first { it != conversationId } }
        }
    }

    suspend fun runOperation(
        conversationId: String?,
        runControl: AgentRunControl,
        remainingMs: Long,
        operation: suspend () -> List<UIMessagePart>,
    ): List<UIMessagePart> = coroutineScope {
        val pending = async(start = CoroutineStart.LAZY) {
            withTimeoutOrNull(remainingMs) {
                ensureAgentExecutionActive()
                withOwner(conversationId, operation)
            } ?: listOf(UIMessagePart.Text("The phone operation timed out."))
        }
        val access = AgentAppDisplay.beginAction(conversationId, pending)
        try {
            when (access) {
                AgentAppDisplay.ActionAccess.MANUAL -> {
                    pending.cancel()
                    afterTakeover(conversationId, runControl)
                }
                AgentAppDisplay.ActionAccess.OTHER_CONVERSATION -> {
                    pending.cancel()
                    message("app_preview_busy", "The active preview is unavailable for this call. Keep the current display and observe again.")
                }
                else -> pending.await()
            }
        } catch (_: AgentAppDisplay.ManualTakeover) {
            afterTakeover(conversationId, runControl)
        } catch (_: AgentAppDisplay.DisplayClosed) {
            message("app_preview_closed", "The preview closed. No operation was replayed on the phone's main display.")
        } finally {
            AgentAppDisplay.endAction(pending)
        }
    }

    private suspend fun afterTakeover(conversationId: String?, runControl: AgentRunControl): List<UIMessagePart> {
        awaitManualRelease(conversationId, runControl)
        ensureAgentExecutionActive()
        val current = withContext(Dispatchers.Main.immediate + owner.asContextElement(conversationId)) {
            val display = AgentAppDisplay.virtualDisplayId(conversationId) ?: return@withContext null
            val svc = ZeroAgentAccessibilityService.instance ?: return@withContext null
            AgentAppDisplay.root(svc, conversationId)?.takeIf { it.window?.displayId == display }
                ?.let { screenStateJson(svc, screenChanged = null, root = it) }
        }
        return listOf(UIMessagePart.Text(buildJsonObject {
            put("status", "control_returned")
            put("recovery", "The user changed the app state. Inspect the latest window tree and replan without repeating the interrupted operation.")
            if (current != null) put("screen_state", current)
        }.toString()))
    }

    private fun message(status: String, next: String) = listOf(UIMessagePart.Text(buildJsonObject {
        put("status", status)
        put("recovery", next)
    }.toString()))

    fun root(service: ZeroAgentAccessibilityService) = AgentAppDisplay.root(service, owner.get())
    fun windows(service: ZeroAgentAccessibilityService) = AgentAppDisplay.windows(service, owner.get())
    fun size(service: ZeroAgentAccessibilityService) = AgentAppDisplay.size(service, owner.get())
    fun gesture(): GestureDescription.Builder = GestureDescription.Builder().setDisplayId(AgentAppDisplay.defaultOrVirtual(owner.get()))
}
