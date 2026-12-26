package me.rerere.zeroagent.ui.components.ui
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiButtonDefaults


import me.rerere.zeroagent.utils.localizedErrorMessage
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import me.rerere.zeroagent.ui.mochi.ContentCard as Card
import androidx.compose.material3.Icon
import ui.feice.mochi.basic.MochiIconButton as IconButton
import androidx.compose.material3.MaterialTheme
import me.rerere.zeroagent.ui.mochi.ContentSheet as ModalBottomSheet
import me.rerere.zeroagent.ui.mochi.OutlinedContentCard as OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import me.rerere.zeroagent.utils.SignedUpdateInstaller
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastForEach
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.rerere.zeroagent.ui.components.ui.ToastType
import me.rerere.zeroagent.ui.mochi.ZeroIcons
import me.rerere.zeroagent.BuildConfig
import me.rerere.zeroagent.R
import me.rerere.zeroagent.ui.context.LocalToaster
import me.rerere.zeroagent.utils.UpdateChecker
import me.rerere.zeroagent.utils.UpdateDownload
import me.rerere.zeroagent.utils.Version
import me.rerere.zeroagent.utils.onError
import me.rerere.zeroagent.utils.onSuccess
import me.rerere.zeroagent.utils.toLocalDateTime
import kotlin.time.ExperimentalTime
import kotlin.time.Instant
import kotlin.time.toJavaInstant

@OptIn(ExperimentalTime::class)
@Composable
fun UpdateCard(updateChecker: UpdateChecker) {
    val state by updateChecker.updateState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val toaster = LocalToaster.current
    state.onError {
        Card {
            Column(
                modifier = Modifier
                    .padding(8.dp)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stringResource(R.string.update_card_check_failed),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.error
                )
                Text(
                    text = androidx.compose.ui.platform.LocalContext.current.localizedErrorMessage(it),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
    state.onSuccess { info ->
        var showDetail by remember { mutableStateOf(false) }
        var dismissed by remember { mutableStateOf(false) }
        val current = remember { Version(BuildConfig.VERSION_NAME) }
        val latest = remember(info) { Version(info.version) }
        if (latest > current && !dismissed) {
            Card(
                onClick = {
                    showDetail = true
                }
            ) {
                Column(
                    modifier = Modifier
                        .padding(8.dp)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.update_card_new_version_found, info.version),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { dismissed = true }) {
                            Icon(
                                imageVector = ZeroIcons.Close,
                                contentDescription = stringResource(R.string.update_card_close),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    ReleaseNotes(
                        content = info.changelog,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.heightIn(max = 200.dp)
                    )
                }
            }
        }
        if (showDetail) {
            val scope = rememberCoroutineScope()
            val transfer by updateChecker.transfer.collectAsStateWithLifecycle()
            val downloading = transfer != null
            val withNotifications = rememberUpdateNotificationRequest()
            val downloads = remember(info) { info.downloads.filter(SignedUpdateInstaller::isCompatible) }
            var readyDownloads by remember(downloads) { mutableStateOf<Set<UpdateDownload>?>(null) }
            LaunchedEffect(downloads, downloading) {
                if (!downloading) readyDownloads = downloads.filter { updateChecker.isUpdateReady(context, it) }.toSet()
            }
            val downloadHandler: (UpdateDownload) -> Unit = { item ->
                if (!downloading && readyDownloads != null) {
                    val install: () -> Unit = {
                        scope.launch {
                            try {
                                if (updateChecker.downloadUpdate(context, item)) showDetail = false
                            } catch (exception: CancellationException) {
                                throw exception
                            } catch (exception: Exception) {
                                toaster.show(context.localizedErrorMessage(exception), type = ToastType.Error)
                            }
                        }
                    }
                    if (item in readyDownloads.orEmpty()) install() else withNotifications(install)
                }
            }
            ModalBottomSheet(
                onDismissRequest = { if (!downloading) showDetail = false },
                properties = androidx.compose.material3.ModalBottomSheetProperties(
                    shouldDismissOnBackPress = !downloading, shouldDismissOnClickOutside = !downloading),
                sheetState = ui.feice.mochi.basic.rememberMochiSheetState(detents = listOf(ui.feice.mochi.basic.MochiSheetDetent.Large)),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = info.version,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    runCatching { Instant.parse(info.publishedAt).toJavaInstant().toLocalDateTime() }.getOrNull()?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall)
                    }
                    transfer?.let { active ->
                        UpdateDownloadProgress(active)
                        MochiButton(
                            onClick = {
                            downloads.firstOrNull()?.let { asset ->
                                context.getSharedPreferences("version_notice", android.content.Context.MODE_PRIVATE)
                                    .edit().putString("hidden_update", asset.name).apply()
                            }
                            showDetail = false
                        },
                            style = MochiButtonStyle.Tonal,
                            minHeight = MochiButtonDefaults.IconSizeSmall,
                            contentPadding = MochiButtonDefaults.BarContentPadding,
                        ) { Text(stringResource(R.string.update_in_background)) }
                    }
                    ReleaseNotes(
                        content = info.changelog,
                        modifier = Modifier.fillMaxWidth(),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    downloads.fastForEach { downloadItem ->
                        val ready = downloadItem in readyDownloads.orEmpty()
                        OutlinedCard(
                            onClick = { downloadHandler(downloadItem) },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = if (ready) stringResource(R.string.update_install_ready_apk) else downloadItem.name,
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = ZeroIcons.Download,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = if (ready) stringResource(R.string.update_apk_ready) else downloadItem.size,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
