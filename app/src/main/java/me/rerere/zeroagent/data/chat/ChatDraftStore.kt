package me.rerere.zeroagent.data.chat

import android.content.Context
import android.content.SharedPreferences
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import me.rerere.ai.ui.UIMessagePart
import kotlin.uuid.Uuid

@Serializable
internal data class ComposerDraft(val text: String, val attachments: List<UIMessagePart>)

internal class ChatDraftStore(context: Context) {
    private val preferences: SharedPreferences = context.getSharedPreferences("conversation_drafts", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    // Legacy waiting turns must never replay after an upgrade. Keep editable drafts intact.
    fun discardLegacyQueue() {
        val keys = preferences.all.keys.filter { it.startsWith("unsent:") }
        if (keys.isEmpty()) return
        val edit = preferences.edit()
        keys.forEach { edit.remove(it) }
        edit.apply()
    }

    fun read(id: Uuid): ComposerDraft? = preferences.getString(id.toString(), null)?.let { stored ->
        runCatching { json.decodeFromString<ComposerDraft>(stored) }.getOrNull()
    }

    fun remove(id: Uuid) = preferences.edit().remove(id.toString()).apply()

    fun restorePortableDrafts(drafts: Map<Uuid, ComposerDraft>, replace: Boolean) {
        if (drafts.isEmpty()) return
        val editor = preferences.edit()
        for ((id, draft) in drafts) {
            if (!replace && preferences.contains(id.toString())) continue
            editor.putString(id.toString(), json.encodeToString(draft))
        }
        if (!editor.commit()) throw java.io.IOException("Could not persist imported drafts")
    }

    fun restorePortableText(drafts: Map<Uuid, String>, replace: Boolean) {
        if (drafts.isEmpty()) return
        val editor = preferences.edit()
        for ((id, text) in drafts) {
            if (!replace && preferences.contains(id.toString())) continue
            val attachments = read(id)?.attachments.orEmpty()
            editor.putString(id.toString(), json.encodeToString(ComposerDraft(text, attachments)))
        }
        if (!editor.commit()) throw java.io.IOException("Could not persist imported drafts")
    }

    fun write(id: Uuid, draft: ComposerDraft) {
        val key = id.toString()
        if (draft.text.isEmpty() && draft.attachments.isEmpty()) {
            if (preferences.contains(key)) preferences.edit().remove(key).apply()
        } else {
            preferences.edit().putString(key, json.encodeToString(draft)).apply()
        }
    }
}
