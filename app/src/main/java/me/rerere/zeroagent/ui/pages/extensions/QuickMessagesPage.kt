package me.rerere.zeroagent.ui.pages.extensions

import ui.feice.mochi.navigation.MochiTitleBar
import ui.feice.mochi.effect.glass.LocalMochiBackdrop
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiButtonDefaults
import ui.feice.mochi.list.MochiListRow
import me.rerere.zeroagent.ui.mochi.AnchoredActions

import me.rerere.zeroagent.ui.mochi.AppPalette






import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import me.rerere.zeroagent.ui.mochi.ActionDialog as AlertDialog
import me.rerere.zeroagent.ui.mochi.ContentCard as Card
import androidx.compose.material3.Icon
import ui.feice.mochi.basic.MochiIconButton as IconButton
import androidx.compose.material3.MaterialTheme
import me.rerere.zeroagent.ui.mochi.PreferenceField as OutlinedTextField
import me.rerere.zeroagent.ui.mochi.RouteScaffold as Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.rerere.zeroagent.ui.mochi.ZeroIcons
import me.rerere.zeroagent.R
import me.rerere.zeroagent.data.model.QuickMessage
import me.rerere.zeroagent.ui.components.nav.BackButton
import me.rerere.zeroagent.ui.components.ui.RikkaConfirmDialog
import me.rerere.zeroagent.ui.theme.CustomColors
import me.rerere.zeroagent.utils.plus
import org.koin.androidx.compose.koinViewModel

@Composable
fun QuickMessagesPage(vm: QuickMessagesVM = koinViewModel()) {
    val settings = vm.settings.collectAsStateWithLifecycle().value

    var showAddDialog by rememberSaveable { mutableStateOf(false) }
    var editTarget by remember { mutableStateOf<QuickMessage?>(null) }
    var deleteTarget by remember { mutableStateOf<QuickMessage?>(null) }

    Scaffold(
        topBar = {
            MochiTitleBar(
                title = stringResource(R.string.assistant_page_quick_messages),
                backdrop = LocalMochiBackdrop.current,
                navigationIcon = { BackButton() },
            )
        },
        floatingActionButton = {
            IconButton(onClick = { showAddDialog = true }) {
                Icon(ZeroIcons.Add, contentDescription = stringResource(R.string.accessibility_add_quick_message))
            }
        },

        containerColor = CustomColors.topBarColors.containerColor,
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = innerPadding + PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (settings.quickMessages.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = ZeroIcons.Bolt,
                            contentDescription = null,
                            modifier = Modifier.size(48.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = stringResource(R.string.quick_messages_page_empty_title),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = stringResource(R.string.quick_messages_page_empty_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            items(settings.quickMessages, key = { it.id }) { quickMessage ->
                QuickMessageCard(
                    quickMessage = quickMessage,
                    onEdit = { editTarget = quickMessage },
                    onDelete = { deleteTarget = quickMessage },
                )
            }
        }
    }

    if (showAddDialog) {
        EditQuickMessageDialog(
            title = stringResource(R.string.quick_messages_page_add_title),
            initialQuickMessage = null,
            onDismiss = { showAddDialog = false },
            onConfirm = { title, content ->
                vm.addQuickMessage(title, content)
                showAddDialog = false
            },
        )
    }

    editTarget?.let { quickMessage ->
        EditQuickMessageDialog(
            title = stringResource(R.string.quick_messages_page_edit_title),
            initialQuickMessage = quickMessage,
            onDismiss = { editTarget = null },
            onConfirm = { title, content ->
                vm.updateQuickMessage(
                    quickMessage.copy(
                        title = title,
                        content = content,
                    )
                )
                editTarget = null
            },
        )
    }

    RikkaConfirmDialog(
        show = deleteTarget != null,
        title = stringResource(R.string.quick_messages_page_delete_title),
        confirmText = stringResource(R.string.delete),
        dismissText = stringResource(R.string.cancel),
        onConfirm = {
            deleteTarget?.let { vm.deleteQuickMessage(it.id) }
            deleteTarget = null
        },
        onDismiss = { deleteTarget = null },
    ) {
        Text(stringResource(R.string.quick_messages_page_delete_message, deleteTarget?.title ?: ""))
    }
}

@Composable
private fun QuickMessageCard(
    quickMessage: QuickMessage,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CustomColors.cardColorsOnSurfaceContainer,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = ZeroIcons.Bolt,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = quickMessage.title.ifBlank { stringResource(R.string.quick_messages_page_untitled) },
                    style = MaterialTheme.typography.titleSmallEmphasized,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = quickMessage.content.ifBlank { stringResource(R.string.quick_messages_page_empty_content) },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box {
                AnchoredActions(
                    expanded = menuExpanded,
                    onExpandedChange = { menuExpanded = it },
                    anchor = { toggle ->
                        IconButton(onClick = { toggle() }) {
                            Icon(
                                imageVector = ZeroIcons.More,
                                contentDescription = stringResource(R.string.skills_page_more_actions),
                            )
                        }
                    },
                ) { _, _ ->
                    MochiListRow(
                        title = stringResource(R.string.edit),
                        onClick = {
                            menuExpanded = false
                            onEdit()
                        },
                        leading = {
                            Icon(
                                imageVector = ZeroIcons.Edit,
                                contentDescription = null,
                            )
                        },
                    )
                    MochiListRow(
                        title = stringResource(R.string.delete),
                        onClick = {
                            menuExpanded = false
                            onDelete()
                        },
                        leading = {
                            Icon(
                                imageVector = ZeroIcons.Trash,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                            )
                        },
                        destructive = true,
                    )
                }
            }
        }
    }
}

@Composable
private fun EditQuickMessageDialog(
    title: String,
    initialQuickMessage: QuickMessage?,
    onDismiss: () -> Unit,
    onConfirm: (title: String, content: String) -> Unit,
) {
    var quickMessageTitle by rememberSaveable(initialQuickMessage?.id) {
        mutableStateOf(initialQuickMessage?.title ?: "")
    }
    var quickMessageContent by rememberSaveable(initialQuickMessage?.id) {
        mutableStateOf(initialQuickMessage?.content ?: "")
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = quickMessageTitle,
                    onValueChange = { quickMessageTitle = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.assistant_page_quick_message_title)) },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = quickMessageContent,
                    onValueChange = { quickMessageContent = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.assistant_page_quick_message_content)) },
                    minLines = 4,
                    maxLines = 8,
                )
            }
        },
        confirmButton = {
            MochiButton(
                onClick = { onConfirm(quickMessageTitle.trim(), quickMessageContent.trim()) },
                enabled = quickMessageTitle.isNotBlank() && quickMessageContent.isNotBlank(),
                style = MochiButtonStyle.Tonal,
                minHeight = MochiButtonDefaults.IconSizeSmall,
                contentPadding = MochiButtonDefaults.BarContentPadding,
            ) {
                Text(stringResource(R.string.assistant_page_save))
            }
        },
        dismissButton = {
            MochiButton(
                onClick = onDismiss,
                style = MochiButtonStyle.Tonal,
                minHeight = MochiButtonDefaults.IconSizeSmall,
                contentPadding = MochiButtonDefaults.BarContentPadding,
            ) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}
