package me.rerere.zeroagent.ui.pages.backup.tabs
import ui.feice.mochi.basic.MochiCheckbox
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiButtonDefaults


import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import me.rerere.zeroagent.ui.mochi.ProgressIndicator as CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.rerere.zeroagent.data.datastore.SettingsStore
import me.rerere.zeroagent.data.db.AppDatabase
import me.rerere.zeroagent.data.repository.ConversationRepository
import me.rerere.zeroagent.data.sync.ConversationTransfer
import me.rerere.zeroagent.data.sync.PortableLabSection
import me.rerere.zeroagent.service.ChatService
import me.rerere.zeroagent.ui.components.ui.ChatPrivacy
import me.rerere.zeroagent.ui.mochi.ActionDialog
import org.koin.compose.koinInject
import kotlin.uuid.Uuid

@Composable
internal fun PortableBackupActions() {
    val context = LocalContext.current.applicationContext
    val repository = koinInject<ConversationRepository>()
    val settings = koinInject<SettingsStore>()
    val database = koinInject<AppDatabase>()
    val chatService = koinInject<ChatService>()
    val transfer = remember(context, repository, settings, database, chatService) {
        ConversationTransfer(context, repository, settings, database, chatService)
    }
    val scope = rememberCoroutineScope()
    var selected by remember { mutableStateOf(emptySet<Uuid>()) }
    var includeDisplay by remember { mutableStateOf(false) }
    var includePreferences by remember { mutableStateOf(false) }
    var selectedFeatures by remember { mutableStateOf(emptySet<PortableLabSection>()) }
    var choosingExport by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var preview by remember { mutableStateOf<ConversationTransfer.Preview?>(null) }
    var restoreChats by remember { mutableStateOf(true) }
    DisposableEffect(preview) {
        val file = preview?.file
        onDispose { file?.delete() }
    }

    fun perform(task: suspend () -> String) {
        scope.launch {
            busy = true
            status = null
            try {
                status = task().ifBlank { null }
            } catch (e: CancellationException) {
                throw e
            } catch (e: IllegalArgumentException) {
                status = e.message?.takeIf { it.length < 160 && it.any { c -> c in '\u4e00'..'\u9fff' } }
                    ?: "無法處理此備份。請確認檔案格式與可用的儲存空間。"
            } catch (_: Exception) {
                status = "無法處理此備份。請確認檔案格式與可用的儲存空間。"
            } finally {
                busy = false
            }
        }
    }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        uri?.let {
            perform {
                transfer.export(it, selected, includeDisplay, includePreferences, selectedFeatures)
                "已儲存備份。"
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let {
            perform {
                restoreChats = true
                preview = transfer.preview(it)
                ""
            }
        }
    }
    fun applyImport(replace: Boolean) {
        val choice = preview ?: return
        perform {
            val result = try {
                transfer.apply(choice, replace, includeChats = restoreChats)
            } finally {
                withContext(Dispatchers.IO) { choice.file.delete() }
                preview = null
            }
            val summary = when {
                result.conversationCount > 0 -> "已匯入 ${result.conversationCount} 個聊天室。"
                result.warnings.isEmpty() -> "已匯入所選資料。"
                else -> "匯入未能完整套用。"
            }
            (listOf(summary) + result.warnings).joinToString(" ")
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_choose_the_chat_rooms_and_preferences_you))
        MochiButton(
            enabled = !busy,
            onClick = { choosingExport = true },
            style = MochiButtonStyle.Tonal,
            minHeight = MochiButtonDefaults.IconSizeSmall,
            contentPadding = MochiButtonDefaults.BarContentPadding,
        ) { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_select_and_export)) }
        MochiButton(
            enabled = !busy,
            onClick = { importLauncher.launch(arrayOf("application/zip", "application/octet-stream")) },
            style = MochiButtonStyle.Tonal,
            minHeight = MochiButtonDefaults.IconSizeSmall,
            contentPadding = MochiButtonDefaults.BarContentPadding,
        ) {
            Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_open_the_backup_and_preview))
        }
        if (busy) CircularProgressIndicator()
        status?.let { Text(it) }
    }

    if (choosingExport) {
        val conversations = remember(repository) { repository.getAllConversations() }
            .collectAsStateWithLifecycle(initialValue = emptyList()).value
        val available = conversations.filterNot { ChatPrivacy.chatLocked(context, it.id) }
        ActionDialog(
            onDismissRequest = { choosingExport = false },
            title = { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_select_the_data_to_export)) },
            text = {
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 360.dp)) {
                    item { BackupChoice("外觀與閱讀設定", includeDisplay) { includeDisplay = it } }
                    item { BackupChoice("回覆與趣味功能偏好", includePreferences) { includePreferences = it } }
                    items(PortableLabSection.entries.filter { it.available(context) }, key = { it.name }) { section ->
                        BackupChoice(section.label, section in selectedFeatures) { checked ->
                            selectedFeatures = if (checked) selectedFeatures + section else selectedFeatures - section
                        }
                    }
                    if (PortableLabSection.DRAFTS in selectedFeatures) item { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_draft_text_for_the_selected_chat_room)) }
                    if (PortableLabSection.RELAY in selectedFeatures) item { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_the_relay_summary_binds_the_original_chat)) }
                    if (PortableLabSection.PROJECTS in selectedFeatures) item { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_the_project_will_export_the_references_together)) }
                    if (PortableLabSection.MEMORY in selectedFeatures) item {
                        Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_general_backup_is_not_encrypted_memory_may))
                    }
                    if (available.isEmpty()) item { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_there_are_currently_no_chat_rooms_available)) }
                    items(available, key = { it.id.toString() }) { chat ->
                        BackupChoice(chat.title.ifBlank { "未命名聊天" }, chat.id in selected) { checked ->
                            selected = if (!checked) selected - chat.id
                            else if (selected.size < 200) selected + chat.id
                            else selected
                        }
                    }
                }
            },
            confirmButton = {
                MochiButton(
                    enabled = available.any { it.id in selected } || includeDisplay || includePreferences || selectedFeatures.any { it.available(context) },
                    onClick = {
                    selected = selected.intersect(available.map { it.id }.toSet())
                    choosingExport = false
                    export.launch("ZeroAgent-聊天備份.zip")
                },
                    style = MochiButtonStyle.Tonal,
                    minHeight = MochiButtonDefaults.IconSizeSmall,
                    contentPadding = MochiButtonDefaults.BarContentPadding,
                ) { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_export)) }
            },
            dismissButton = { MochiButton(
                onClick = { choosingExport = false },
                style = MochiButtonStyle.Tonal,
                minHeight = MochiButtonDefaults.IconSizeSmall,
                contentPadding = MochiButtonDefaults.BarContentPadding,
            ) { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_cancel)) } },
        )
    }
    preview?.let { backup ->
        ActionDialog(
            onDismissRequest = { if (!busy) preview = null },
            title = { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_confirm_import)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_chats_attachments_matching_ids, backup.payload.conversations.size, backup.attachmentCount, backup.matches))
                    if (backup.payload.display != null) Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_appearance_and_reading_settings_will_replace_the))
                    if (backup.payload.labPreferences.isNotEmpty()) Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_the_reply_and_fun_features_in_the))
                    backup.payload.featureData?.let { Text("功能資料包括 ${it.labels.joinToString("、")}。") }
                    if (backup.payload.featureData != null) Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_when_combined_the_product_mood_card_and))
                    if (backup.payload.conversations.isNotEmpty() && (backup.payload.display != null || backup.payload.labPreferences.isNotEmpty() || backup.payload.featureData?.let { it.labels.size > listOfNotNull(it.draftTexts, it.drafts, it.relays).size } == true)) {
                        BackupChoice("一併匯入聊天室及其草稿與接力摘要", restoreChats) { if (!busy) restoreChats = it }
                    }
                    if (restoreChats && backup.matches > 0) Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_the_merger_will_save_a_duplicate_chat))
                    if (restoreChats && backup.lockedMatches > 0) Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_locked_matching_chats_you_can_merge_as, backup.lockedMatches))
                    if (busy) CircularProgressIndicator()
                    if (!busy) MochiButton(
                        onClick = { preview = null },
                        style = MochiButtonStyle.Tonal,
                        minHeight = MochiButtonDefaults.IconSizeSmall,
                        contentPadding = MochiButtonDefaults.BarContentPadding,
                    ) { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_cancel)) }
                }
            },
            confirmButton = {
                MochiButton(
                    enabled = !busy,
                    onClick = { applyImport(false) },
                    style = MochiButtonStyle.Tonal,
                    minHeight = MochiButtonDefaults.IconSizeSmall,
                    contentPadding = MochiButtonDefaults.BarContentPadding,
                ) { Text(if (restoreChats && backup.matches > 0) "合併" else "匯入") }
            },
            dismissButton = if ((!restoreChats || backup.lockedMatches == 0) && ((restoreChats && backup.matches > 0) || backup.payload.featureData != null)) {
                { MochiButton(
                    enabled = !busy,
                    onClick = { applyImport(true) },
                    style = MochiButtonStyle.Tonal,
                    minHeight = MochiButtonDefaults.IconSizeSmall,
                    contentPadding = MochiButtonDefaults.BarContentPadding,
                ) { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_replace_matching_data)) } }
            } else null,
        )
    }
}

@Composable
private fun BackupChoice(title: String, checked: Boolean, setChecked: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        MochiCheckbox(checked = checked, onCheckedChange = setChecked)
        Text(title)
    }
}
