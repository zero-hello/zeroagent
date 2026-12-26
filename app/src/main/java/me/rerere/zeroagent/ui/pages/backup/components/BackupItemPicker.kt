package me.rerere.zeroagent.ui.pages.backup.components
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiButtonDefaults

import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import me.rerere.zeroagent.R
import me.rerere.zeroagent.data.sync.BackupItem

/**
 * Multi-select chip list of the backup slices. Replaces the two-button segmented row now that the
 * selection has grown past what a single row can hold (and wraps on narrow screens).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BackupItemPicker(
    selected: Collection<BackupItem>,
    onToggle: (BackupItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        BackupItem.selectable.forEach { item ->
            MochiButton(
                onClick = { onToggle(item) },
                modifier = Modifier.semantics { this.selected = item in selected },
                style = if (item in selected) MochiButtonStyle.Filled else MochiButtonStyle.Tonal,
                minHeight = MochiButtonDefaults.IconSizeSmall,
                contentPadding = MochiButtonDefaults.BarContentPadding,
            ) { Text(stringResource(backupItemLabelRes(item))) }
        }
    }
}

private fun backupItemLabelRes(item: BackupItem): Int = when (item) {
    BackupItem.DATABASE -> R.string.backup_page_chat_records
    BackupItem.FILES -> R.string.backup_page_files
    BackupItem.SKILLS -> R.string.backup_item_skills
    BackupItem.UPLOAD -> R.string.backup_item_upload
    BackupItem.IMAGES -> R.string.backup_item_images
    BackupItem.VIDEOS -> R.string.backup_item_videos
    BackupItem.FONTS -> R.string.backup_item_fonts
    BackupItem.WORKSPACES -> R.string.backup_item_workspaces
    BackupItem.TOOL_OUTPUTS -> R.string.backup_item_tool_outputs
    BackupItem.CONFIG -> R.string.backup_item_config
}
