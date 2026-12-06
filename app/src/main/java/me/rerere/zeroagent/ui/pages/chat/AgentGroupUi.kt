package me.rerere.zeroagent.ui.pages.chat

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import me.rerere.zeroagent.data.groups.AgentGroup
import me.rerere.zeroagent.data.model.Assistant
import me.rerere.zeroagent.ui.components.ui.ZeroAgentModalBottomSheet
import me.rerere.zeroagent.ui.components.ui.ZeroFlowAvatar
import me.rerere.zeroagent.ui.designsystem.ZeroIconButton
import me.rerere.zeroagent.ui.designsystem.ZeroIcons
import kotlin.uuid.Uuid

@Composable
internal fun GroupAvatar(members: List<Assistant>, modifier: Modifier = Modifier) {
    val visible = members.take(3)
    Box(modifier.width(50.dp).heightIn(min = 44.dp)) {
        visible.forEachIndexed { index, member ->
            val x = if (index == 2) 22 else 0
            val y = if (index == 0) 0 else if (index == 1) 16 else 8
            ZeroFlowAvatar(member.name, member.avatar, Modifier.offset(x.dp, y.dp).size(visible.size.takeIf { it == 1 }?.let { 44.dp } ?: 28.dp))
        }
    }
}

@Composable
internal fun GroupEditorSheet(
    agents: List<Assistant>,
    group: AgentGroup? = null,
    saving: Boolean = false,
    onDismiss: () -> Unit,
    onSave: (name: String, memberIds: List<Uuid>) -> Unit,
    onSharedFiles: (() -> Unit)? = null,
) {
    var name by remember(group?.id) { mutableStateOf(group?.name.orEmpty()) }
    var selected by remember(group?.id) { mutableStateOf(group?.memberIds.orEmpty().toSet()) }
    val members = agents.filter { it.id in selected }
    ZeroAgentModalBottomSheet(onDismissRequest = onDismiss) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth().imePadding(),
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "title") {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (members.isNotEmpty()) GroupAvatar(members)
                    Text(if (group == null) "建立群組聊天" else "群組資訊", style = MaterialTheme.typography.titleLarge)
                }
            }
            item(key = "name") {
                OutlinedTextField(name, { name = it.take(80) }, Modifier.fillMaxWidth(), label = { Text("群組名稱") }, singleLine = true)
            }
            item(key = "selection") {
                Text(if (members.size >= 2) "已選擇 ${members.size} 位成員" else "請選擇至少兩位 Agent", style = MaterialTheme.typography.labelLarge)
            }
            items(agents, key = { it.id.toString() }) { agent ->
                Row(
                    Modifier.fillMaxWidth().clickable { selected = if (agent.id in selected) selected - agent.id else selected + agent.id }.heightIn(min = 48.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(agent.id in selected, onCheckedChange = null)
                    ZeroFlowAvatar(agent.name, agent.avatar, Modifier.size(34.dp))
                    Text(agent.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (onSharedFiles != null) item(key = "shared") {
                androidx.compose.material3.TextButton(onClick = onSharedFiles) { Text("共享檔案") }
            }
            item(key = "save") {
                Button(
                    onClick = {
                        val title = name.trim().ifBlank { members.joinToString("、", transform = Assistant::name).take(80) }
                        onSave(title, members.map(Assistant::id))
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = members.size >= 2 && !saving,
                ) { Text(if (group == null) "建立群組" else "儲存變更") }
            }
        }
    }
}

@Composable
internal fun GroupRoomHeader(
    group: AgentGroup,
    members: List<Assistant>,
    onBack: () -> Unit,
    onInfo: () -> Unit,
    onPin: () -> Unit,
    onDelete: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth()) {
        ChatRoomHeader("${group.name} (${members.size})", onBack, onInfo) {
            GroupAvatar(members)
        }
        Box(Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(top = 8.dp, end = 16.dp)) {
            ZeroIconButton(onClick = { menu = true }) { Icon(ZeroIcons.More, "群組選單") }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, shape = androidx.compose.foundation.shape.RoundedCornerShape(18.dp)) {
                DropdownMenuItem(text = { Text("群組資訊") }, onClick = { menu = false; onInfo() })
                DropdownMenuItem(text = { Text(if (group.pinned) "取消置頂" else "置頂對話") }, onClick = { menu = false; onPin() })
                DropdownMenuItem(text = { Text("刪除群組", color = MaterialTheme.colorScheme.error) }, onClick = { menu = false; onDelete() })
            }
        }
    }
}

@Composable
internal fun GroupWorkStatus(members: List<Assistant>, status: String, onStop: () -> Unit) {
    val speaker = members.sortedByDescending { it.name.length }.firstOrNull { status.startsWith("${it.name} ") }
    Row(
        Modifier.fillMaxWidth().padding(start = 8.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (speaker != null) ZeroFlowAvatar(speaker.name, speaker.avatar, Modifier.size(26.dp))
        Column(Modifier.weight(1f)) {
            Text(status, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        TextButton(onClick = onStop) {
            Icon(ZeroIcons.Stop, null, Modifier.size(16.dp))
            Text("停止", Modifier.padding(start = 4.dp))
        }
    }
}