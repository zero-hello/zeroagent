package me.rerere.zeroagent.data.ai

import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import me.rerere.zeroagent.browser.BrowserToolDefaults
import me.rerere.zeroagent.data.ai.tools.local.PublicWebPreflight

/** A fresh observation runs through the normal tool availability and approval path. */
enum class InterruptedAgentSurface(private val observeTool: String) {
    BROWSER(BrowserToolDefaults.OBSERVE),
    PHONE("read_window_tree");

    internal fun nextObservation(available: Set<String>, attempted: Set<String>): PublicWebPreflight? {
        if (observeTool !in available || observeTool in attempted) return null
        val arguments = buildJsonObject {
            if (this@InterruptedAgentSurface == PHONE) {
                put("full", true)
                put("max_nodes", 120)
            }
        }
        return PublicWebPreflight(observeTool, arguments)
    }
}
