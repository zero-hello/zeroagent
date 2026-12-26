package me.rerere.zeroagent.ui.pages.chat

import ui.feice.mochi.basic.MochiRadioButton
import ui.feice.mochi.basic.MochiCheckbox
import me.rerere.zeroagent.ui.mochi.PreferenceField
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiButtonDefaults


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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import me.rerere.zeroagent.data.groups.GroupMode
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.Role
import me.rerere.zeroagent.data.model.Assistant
import me.rerere.zeroagent.ui.mochi.ContentSheet
import me.rerere.zeroagent.ui.components.ui.AgentAvatarContent
import me.rerere.zeroagent.ui.mochi.ZeroIcons
import me.rerere.zeroagent.ui.mochi.ActionMenu
import me.rerere.zeroagent.ui.mochi.MenuCommand
import kotlin.uuid.Uuid

@Composable
internal fun GroupAvatar(members: List<Assistant>, modifier: Modifier = Modifier) {
    val visible = members.take(3)
    Box(modifier.width(50.dp).heightIn(min = 44.dp)) {
        visible.forEachIndexed { index, member ->
            val x = if (index == 2) 22 else 0
            val y = if (index == 0) 0 else if (index == 1) 16 else 8
            AgentAvatarContent(member.name, member.avatar, Modifier.offset(x.dp, y.dp).size(visible.size.takeIf { it == 1 }?.let { 44.dp } ?: 28.dp))
        }
    }
}

internal val GroupMode.title: String get() = when (this) {
    GroupMode.RELAY -> "@點名接力"
    GroupMode.CONSULT -> "多模型會診"
    GroupMode.DISPATCH -> "主控派工"
}

@Composable
internal fun GroupEditorSheet(
    agents: List<Assistant>,
    group: AgentGroup? = null,
    saving: Boolean = false,
    onDismiss: () -> Unit,
    onSave: (name: String, memberIds: List<Uuid>) -> Unit,
    onSharedFiles: (() -> Unit)? = null,
    onModeChange: ((GroupMode) -> Unit)? = null,
    initialMode: GroupMode = GroupMode.RELAY,
) {
    var name by remember(group?.id) { mutableStateOf(group?.name.orEmpty()) }
    var selected by remember(group?.id) { mutableStateOf(group?.memberIds.orEmpty().toSet()) }
    val members = selected.mapNotNull { id -> agents.firstOrNull { it.id == id } }
    var mode by remember(group?.id) { mutableStateOf(group?.mode ?: initialMode) }
    ContentSheet(onDismissRequest = onDismiss) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth().imePadding(),
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "title") {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (members.isNotEmpty()) GroupAvatar(members)
                    Text(if (group == null) "建立協作群組" else "群組資訊 · ${group.mode.title}", style = MaterialTheme.typography.titleLarge)
                }
            }
            item(key = "name") {
                PreferenceField(name, { name = it.take(80) }, Modifier.fillMaxWidth(), label = { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_group_name)) }, singleLine = true)
            }
            if (onModeChange != null) item(key = "mode") {
                Column {
                    GroupMode.entries.forEach { option ->
                        Row(Modifier.fillMaxWidth().selectable(mode == option, enabled = !saving, role = Role.RadioButton) {
                            mode = option
                            onModeChange(option)
                        }.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            MochiRadioButton(selected = mode == option, onClick = null)
                            Text(option.title, style = MaterialTheme.typography.titleSmall)
                        }
                    }
                    Text(when (mode) {
                        GroupMode.DISPATCH -> "${members.firstOrNull()?.name ?: "第一位勾選的專家"}負責拆解任務與彙整結果。"
                        GroupMode.CONSULT -> "讓每位專家各自回答同一個問題，並排比較觀點。"
                        GroupMode.RELAY -> "用 @ 加上成員名稱，依點名順序接續作答。"
                    }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            item(key = "selection") {
                Text(if (members.size >= 2) "已選擇 ${members.size} 位成員" else "請選擇至少兩位 Agent", style = MaterialTheme.typography.labelLarge)
            }
            items(agents, key = { it.id.toString() }) { agent ->
                Row(
                    Modifier.fillMaxWidth().clickable { selected = if (agent.id in selected) selected - agent.id else selected + agent.id }.heightIn(min = 48.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
                ) {
                    MochiCheckbox(agent.id in selected, onCheckedChange = null)
                    AgentAvatarContent(agent.name, agent.avatar, Modifier.size(34.dp))
                    Text(agent.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (onSharedFiles != null) item(key = "shared") {
                MochiButton(
                    onClick = onSharedFiles,
                    style = MochiButtonStyle.Tonal,
                    minHeight = MochiButtonDefaults.IconSizeSmall,
                    contentPadding = MochiButtonDefaults.BarContentPadding,
                ) { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_shared_files)) }
            }
            item(key = "save") {
                MochiButton(
                    style = MochiButtonStyle.Filled,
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
    Box(Modifier.fillMaxWidth()) {
        ChatRoomHeader("${group.name} (${members.size})", onBack, onInfo) {
            GroupAvatar(members)
        }
        ActionMenu(
            icon = ZeroIcons.More,
            description = "群組選單",
            modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(top = 8.dp, end = 16.dp),
            actions = listOf(
                MenuCommand("群組資訊", ZeroIcons.Info, onClick = onInfo),
                MenuCommand(if (group.pinned) "取消置頂" else "置頂對話", if (group.pinned) ZeroIcons.PinOff else ZeroIcons.Pin, onClick = onPin),
                MenuCommand("刪除群組", ZeroIcons.Trash, destructive = true, onClick = onDelete),
            ),
        )
    }
}

@Composable
internal fun GroupWorkStatus(members: List<Assistant>, status: String) {
    val speaker = members.sortedByDescending { it.name.length }.firstOrNull { status.startsWith("${it.name} ") }
        ?: members.firstOrNull()
    Row(
        Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (speaker != null) AgentAvatarContent(speaker.name, speaker.avatar, Modifier.size(24.dp))
        Column(Modifier.weight(1f)) {
            Text(status, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}