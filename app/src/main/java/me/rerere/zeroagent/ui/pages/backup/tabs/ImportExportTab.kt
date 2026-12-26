package me.rerere.zeroagent.ui.pages.backup.tabs
import ui.feice.mochi.basic.MochiActivityIndicator
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiButtonDefaults



import me.rerere.zeroagent.ui.mochi.ZeroIcons
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import me.rerere.zeroagent.ui.mochi.ActionDialog as AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.rerere.zeroagent.ui.components.ui.ToastType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.rerere.zeroagent.R
import me.rerere.zeroagent.data.sync.BackupItem
import me.rerere.zeroagent.ui.components.ui.CardGroup
import me.rerere.zeroagent.ui.components.ui.StickyHeader
import me.rerere.zeroagent.ui.context.LocalToaster
import me.rerere.zeroagent.ui.pages.backup.BackupVM
import me.rerere.zeroagent.ui.pages.backup.components.BackupItemPicker
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

@Composable
fun ImportExportTab(
    vm: BackupVM,
    onShowRestartDialog: () -> Unit
) {
    val toaster = LocalToaster.current
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val localizedResources = androidx.compose.ui.platform.LocalResources.current
    val selectedBackupItems by vm.localBackupItems.collectAsStateWithLifecycle()
    var isExporting by remember { mutableStateOf(false) }
    var isRestoring by remember { mutableStateOf(false) }
    var showImportConfirmDialog by remember { mutableStateOf(false) }

    // 导入类型：local 为本地备份，chatbox 为 Chatbox 导入，cherry 为 Cherry Studio 导入
    var importType by rememberSaveable { mutableStateOf("local") }

    // 创建文件保存的launcher
    val createDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        uri?.let { targetUri ->
            scope.launch {
                isExporting = true
                try {
                    val exportFile = vm.exportToFile()
                    try {
                        withContext(Dispatchers.IO) {
                            val destination = context.contentResolver.openOutputStream(targetUri)
                                ?: error("無法寫入選擇的備份位置。")
                            destination.use { output -> exportFile.inputStream().use { it.copyTo(output) } }
                        }
                    } finally {
                        exportFile.delete()
                    }
                    vm.recordLocalExportSuccess()
                    toaster.show(localizedResources.getString(R.string.backup_page_backup_success), type = ToastType.Success)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    toaster.show(
                        localizedResources.getString(R.string.backup_page_export_failed),
                        type = ToastType.Error,
                    )
                } finally {
                    isExporting = false
                }
            }
        }
    }

    // 创建文件选择的launcher
    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { sourceUri ->
            val selectedImportType = importType
            scope.launch {
                isRestoring = true
                try {
                    withContext(Dispatchers.IO) {
                        val tempFile = File.createTempFile("backup-import-", ".zip", context.cacheDir)
                        try {
                            val budget = (tempFile.usableSpace - 64L * 1024 * 1024).coerceAtLeast(0)
                            val source = context.contentResolver.openInputStream(sourceUri)
                                ?: error("無法讀取選擇的備份檔。")
                            source.use { input ->
                                tempFile.outputStream().use { output ->
                                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                                    var copied = 0L
                                    while (true) {
                                        ensureActive()
                                        val count = input.read(buffer)
                                        if (count < 0) break
                                        copied += count
                                        check(copied <= budget) { "儲存空間不足，無法匯入備份。" }
                                        output.write(buffer, 0, count)
                                    }
                                }
                            }
                            when (selectedImportType) {
                                "local" -> vm.restoreFromLocalFile(tempFile)
                                "chatbox" -> vm.restoreFromChatBox(tempFile)
                                "cherry" -> vm.restoreFromCherryStudio(tempFile)
                            }
                        } finally {
                            tempFile.delete()
                        }
                    }
                    toaster.show(localizedResources.getString(R.string.backup_page_restore_success), type = ToastType.Success)
                    if (selectedImportType == "local") onShowRestartDialog()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    toaster.show(
                        localizedResources.getString(R.string.backup_page_restore_failed, e.message.orEmpty()),
                        type = ToastType.Error,
                    )
                } finally {
                    isRestoring = false
                }
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(16.dp)
    ) {
        stickyHeader {
            StickyHeader { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_selective_backup)) }
        }
        item { PortableBackupActions() }
        item { TemplateBackupActions(vm) }

        stickyHeader {
            StickyHeader {
                Text(stringResource(R.string.backup_page_local_backup_export))
            }
        }

        item {
            CardGroup {
                item(
                    headlineContent = { Text(stringResource(R.string.backup_page_backup_items)) },
                    supportingContent = {
                        BackupItemPicker(
                            selected = selectedBackupItems,
                            onToggle = { item ->
                                val newItems = if (item in selectedBackupItems) {
                                    selectedBackupItems - item
                                } else {
                                    selectedBackupItems + item
                                }
                                vm.updateLocalBackupItems(BackupItem.normalize(newItems))
                            },
                        )
                    },
                )
                item(
                    onClick = if (!isExporting) {
                        {
                            val timestamp = LocalDateTime.now()
                                .format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"))
                            createDocumentLauncher.launch("ZeroAgent_backup_$timestamp.zip")
                        }
                    } else null,
                    headlineContent = { Text(stringResource(R.string.backup_page_local_backup_export)) },
                    supportingContent = {
                        Text(
                            if (isExporting) {
                                stringResource(R.string.backup_page_exporting)
                            } else {
                                stringResource(R.string.backup_page_export_desc)
                            }
                        )
                    },
                    leadingContent = {
                        if (isExporting) {
                            MochiActivityIndicator(modifier = Modifier.size(24.dp))
                        } else {
                            Icon(ZeroIcons.File, null)
                        }
                    },
                )

                item(
                    onClick = if (!isRestoring) {
                        {
                            showImportConfirmDialog = true
                        }
                    } else null,
                    headlineContent = { Text(stringResource(R.string.backup_page_local_backup_import)) },
                    supportingContent = {
                        Text(
                            if (isRestoring) {
                                stringResource(R.string.backup_page_importing)
                            } else {
                                stringResource(R.string.backup_page_import_desc)
                            }
                        )
                    },
                    leadingContent = {
                        if (isRestoring) {
                            MochiActivityIndicator(modifier = Modifier.size(24.dp))
                        } else {
                            Icon(ZeroIcons.Download, null)
                        }
                    },
                )
            }
        }

        stickyHeader {
            StickyHeader {
                Text(stringResource(R.string.backup_page_import_from_other_app))
            }
        }

        item {
            CardGroup {
                item(
                    onClick = if (!isRestoring) {
                        {
                            importType = "chatbox"
                            openDocumentLauncher.launch(arrayOf("application/zip"))
                        }
                    } else null,
                    headlineContent = { Text(stringResource(R.string.backup_page_import_from_chatbox)) },
                    supportingContent = { Text(stringResource(R.string.backup_page_import_chatbox_desc)) },
                    leadingContent = {
                        if (isRestoring && importType == "chatbox") {
                            MochiActivityIndicator(modifier = Modifier.size(24.dp))
                        } else {
                            Icon(ZeroIcons.Download, null)
                        }
                    },
                )

                item(
                    onClick = if (!isRestoring) {
                        {
                            importType = "cherry"
                            openDocumentLauncher.launch(arrayOf("application/zip"))
                        }
                    } else null,
                    headlineContent = { Text(stringResource(R.string.backup_page_import_from_cherry_studio)) },
                    supportingContent = { Text(stringResource(R.string.backup_page_import_cherry_studio_desc)) },
                    leadingContent = {
                        if (isRestoring && importType == "cherry") {
                            MochiActivityIndicator(modifier = Modifier.size(24.dp))
                        } else {
                            Icon(ZeroIcons.Download, null)
                        }
                    },
                )
            }
        }
    }

    if (showImportConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showImportConfirmDialog = false },
            title = { Text(stringResource(R.string.backup_page_local_backup_import)) },
            text = { Text(stringResource(R.string.backup_page_import_overwrite_confirm)) },
            confirmButton = {
                MochiButton(
                    onClick = {
                        showImportConfirmDialog = false
                        importType = "local"
                        openDocumentLauncher.launch(arrayOf("application/zip"))
                    },
                    style = MochiButtonStyle.Tonal,
                    minHeight = MochiButtonDefaults.IconSizeSmall,
                    contentPadding = MochiButtonDefaults.BarContentPadding,
                ) {
                    Text(stringResource(R.string.confirm))
                }
            },
            dismissButton = {
                MochiButton(
                    onClick = { showImportConfirmDialog = false },
                    style = MochiButtonStyle.Tonal,
                    minHeight = MochiButtonDefaults.IconSizeSmall,
                    contentPadding = MochiButtonDefaults.BarContentPadding,
                ) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}
