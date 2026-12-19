package me.rerere.zeroagent.data.chat

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.uuid.Uuid

@RunWith(AndroidJUnit4::class)
class ChatDraftStoreTest {
    @Test
    fun upgradeDiscardsLegacyOutgoingMessagesAndPreservesOrdinaryDrafts() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val id = Uuid.random()
        val draft = ComposerDraft("已編輯的內容", emptyList())
        val storage = context.getSharedPreferences("conversation_drafts", android.content.Context.MODE_PRIVATE)
        val store = ChatDraftStore(context)
        try {
            store.write(id, draft)
            storage.edit().putString("unsent:$id", "[{}]").apply()
            store.discardLegacyQueue()
            store.discardLegacyQueue()
            assertTrue(!storage.contains("unsent:$id"))
            assertEquals(draft, ChatDraftStore(context).read(id))
        } finally { store.remove(id) }
    }
}
