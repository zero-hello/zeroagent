package me.rerere.zeroagent.data.groups

import android.content.Context
import android.util.AtomicFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import me.rerere.zeroagent.utils.JsonInstant
import java.io.File
import kotlin.uuid.Uuid

@Serializable
internal data class AgentGroup(
    val id: Uuid = Uuid.random(),
    val name: String,
    val memberIds: List<Uuid>,
    val pinned: Boolean = false,
    val mode: GroupMode = GroupMode.RELAY,
)

/** Each group uses its own ID as its conversation and ownership ID. */
internal class AgentGroupStore private constructor(context: Context) {
    private val storage = AtomicFile(File(context.filesDir, "agent-groups.json"))
    private val state by lazy { MutableStateFlow(read()) }
    val groups get() = state.asStateFlow()

    fun find(id: Uuid): AgentGroup? = state.value.firstOrNull { it.id == id }

    suspend fun save(group: AgentGroup) = withContext(Dispatchers.IO) {
        require(group.name.isNotBlank() && group.memberIds.distinct().size >= 2)
        mutate { current ->
            val index = current.indexOfFirst { it.id == group.id }
            if (index < 0) current + group else current.toMutableList().apply { set(index, group) }
        }
    }

    suspend fun setPinned(id: Uuid, pinned: Boolean) = withContext(Dispatchers.IO) {
        mutate { groups -> groups.map { if (it.id == id) it.copy(pinned = pinned) else it } }
    }

    suspend fun remove(id: Uuid) = withContext(Dispatchers.IO) {
        mutate { current -> current.filterNot { it.id == id } }
    }

    private fun read(): List<AgentGroup> = try {
        storage.openRead().bufferedReader().use { JsonInstant.decodeFromString<List<AgentGroup>>(it.readText()) }
    } catch (e: java.io.FileNotFoundException) {
        if (storage.baseFile.exists()) throw e
        emptyList()
    }

    private fun mutate(transform: (List<AgentGroup>) -> List<AgentGroup>) = synchronized(this) {
        val next = transform(state.value)
        if (next == state.value) return@synchronized
        val output = storage.startWrite()
        try {
            output.write(JsonInstant.encodeToString(next).encodeToByteArray())
            storage.finishWrite(output)
            state.value = next
        } catch (e: Exception) {
            storage.failWrite(output)
            throw e
        }
    }

    companion object {
        @Volatile private var instance: AgentGroupStore? = null

        fun get(context: Context): AgentGroupStore = instance ?: synchronized(this) {
            instance ?: AgentGroupStore(context.applicationContext).also { instance = it }
        }
    }
}
