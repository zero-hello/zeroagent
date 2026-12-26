package me.rerere.zeroagent.ui.components.ai

import ui.feice.mochi.basic.MochiHorizontalDivider
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.theme.MochiTheme
import me.rerere.zeroagent.ui.mochi.RichListRow


import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import me.rerere.zeroagent.ui.components.ui.ExpressiveDivider as HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import me.rerere.zeroagent.ui.mochi.ContentSheet as ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import me.rerere.zeroagent.ui.mochi.ZeroIcons
import me.rerere.zeroagent.R
import me.rerere.zeroagent.data.db.entity.WorkspaceEntity
import me.rerere.zeroagent.data.model.Assistant
import me.rerere.zeroagent.ui.pages.extensions.workspace.toShellStatusLabel

@Composable
internal fun WorkspaceSelectSheet(
    assistant: Assistant,
    workspaces: List<WorkspaceEntity>,
    onSelect: (String?) -> Unit,
    onManage: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = ui.feice.mochi.basic.rememberMochiSheetState(detents = listOf(ui.feice.mochi.basic.MochiSheetDetent.Large)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = stringResource(R.string.workspace_select),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier.padding(vertical = 8.dp),
            )

            Column(
                modifier = Modifier
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                // 不绑定
                WorkspaceSelectRow(
                    title = stringResource(R.string.workspace_no_binding),
                    selected = assistant.workspaceId == null,
                    onClick = { onSelect(null) },
                )
                workspaces.forEach { workspace ->
                    WorkspaceSelectRow(
                        title = workspace.name,
                        status = workspace.shellStatus.toShellStatusLabel(),
                        selected = workspace.id == assistant.workspaceId?.toString(),
                        onClick = { onSelect(workspace.id) },
                    )
                }
            }

            MochiHorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

            // 管理工作区
            RichListRow(
                leading = {
                    Icon(ZeroIcons.Code, contentDescription = null)
                },
                titleContent = {
                    Text(stringResource(R.string.workspace_manage))
                },
                trailing = {
                    Icon(
                        imageVector = ZeroIcons.Next,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                modifier = Modifier
                    .clip(MochiTheme.shapes.large)
                    .clickable { onManage() },
            )
        }
    }
}

@Composable
private fun WorkspaceSelectRow(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    status: String? = null,
) {
    MochiListRow(
        title = title,
        subtitle = status,
        checked = selected,
        onClick = onClick,
        leading = { Icon(ZeroIcons.Code, contentDescription = null) },
    )
}
