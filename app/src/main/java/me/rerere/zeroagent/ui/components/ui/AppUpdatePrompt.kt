package me.rerere.zeroagent.ui.components.ui
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiButtonDefaults
import me.rerere.zeroagent.ui.mochi.ActionDialog


import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import me.rerere.zeroagent.ui.components.ui.ToastType
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.rerere.zeroagent.BuildConfig
import me.rerere.zeroagent.R
import me.rerere.zeroagent.Screen
import me.rerere.zeroagent.ui.context.LocalNavController
import me.rerere.zeroagent.ui.context.LocalToaster
import me.rerere.zeroagent.utils.SignedUpdateInstaller
import me.rerere.zeroagent.utils.UiState
import me.rerere.zeroagent.utils.UpdateChecker
import me.rerere.zeroagent.utils.localizedErrorMessage
import org.koin.compose.koinInject

@Composable
internal fun AppUpdatePrompt(disabledUntil: Long, onboarding: Boolean = false) {
    val checker: UpdateChecker = koinInject()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val context = LocalContext.current
    val toaster = LocalToaster.current
    val scope = rememberCoroutineScope()
    val state by checker.updateState.collectAsStateWithLifecycle()
    val manualInfo by checker.manualUpdate.collectAsStateWithLifecycle()
    val info = manualInfo ?: (state as? UiState.Success)?.data
    var checksEnabled by remember(disabledUntil) { mutableStateOf(System.currentTimeMillis() >= disabledUntil) }
    val preferences = remember(context) { context.getSharedPreferences("version_notice", Context.MODE_PRIVATE) }
    val navigation = LocalNavController.current
    val installedVersion = BuildConfig.VERSION_NAME
    val lastSeenCode = remember(preferences) { preferences.getInt("seen_version_code", 0) }
    val upgraded = lastSeenCode in 1 until BuildConfig.VERSION_CODE.toInt()
    var showChanges by remember(upgraded) { mutableStateOf(upgraded) }
    var dismissedVersion by rememberSaveable { mutableStateOf<String?>(null) }
    val transfer by checker.transfer.collectAsStateWithLifecycle()
    val downloading = transfer != null
    val withNotifications = rememberUpdateNotificationRequest()
    LaunchedEffect(checker, context, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            checker.observeDownloads(context) { name, success ->
                if (success) {
                    preferences.edit().putString("hidden_update", name).apply()
                    checker.manualUpdate.value?.let(checker::dismissManualUpdate)
                    dismissedVersion = name.substringAfter("ZeroAgent-v").substringBefore('-')
                } else {
                    preferences.edit().remove("hidden_update").apply()
                    toaster.show(context.getString(R.string.update_download_failed), type = ToastType.Error)
                }
            }
        }
    }
    LaunchedEffect(disabledUntil, lifecycle, checker) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                val remainingPause = (disabledUntil - System.currentTimeMillis()).coerceAtLeast(0L)
                checksEnabled = remainingPause == 0L
                delay(if (remainingPause > 0L) remainingPause else checker.refresh())
            }
        }
    }
    LaunchedEffect(preferences, upgraded, onboarding) {
        if (!upgraded || onboarding) {
            showChanges = false
            preferences.edit().putInt("seen_version_code", BuildConfig.VERSION_CODE.toInt()).apply()
        }
    }
    val asset = remember(info, installedVersion) {
        info?.newerDownload(installedVersion, SignedUpdateInstaller::isCompatible)
    }
    val showUpdate = info != null && asset != null &&
        (manualInfo != null || (checksEnabled && dismissedVersion != info.version && preferences.getString("hidden_update", null) != asset.name))
    var ready by remember(asset, manualInfo) { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(asset, manualInfo, showUpdate, downloading) {
        if (showUpdate && asset != null && !downloading) ready = checker.isUpdateReady(context, asset)
    }
    if (!onboarding && showChanges && manualInfo == null) {
        val close = {
            showChanges = false
            preferences.edit().putInt("seen_version_code", BuildConfig.VERSION_CODE.toInt()).apply()
        }
        ActionDialog(
            onDismissRequest = close,
            title = { Text(stringResource(R.string.update_installed_version, installedVersion)) },
            text = {
                Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                    Text(stringResource(R.string.update_bundled_changes))
                    PreviousApkExport(showInstallNote = true, onBackup = {
                        close()
                        navigation.navigate(Screen.Backup)
                    })
                }
            },
            confirmButton = { MochiButton(
                onClick = close,
                style = MochiButtonStyle.Tonal,
                minHeight = MochiButtonDefaults.IconSizeSmall,
                contentPadding = MochiButtonDefaults.BarContentPadding,
            ) { Text(stringResource(android.R.string.ok)) } },
        )
    } else if (!onboarding && showUpdate && info != null && asset != null) {
        val dismiss = {
            if (downloading) preferences.edit().putString("hidden_update", asset.name).apply()
            dismissedVersion = info.version
            checker.dismissManualUpdate(info)
        }
        UpdateInstallDialog(
            version = info.version,
            changelog = info.changelog,
            ready = ready,
            downloading = downloading,
            transfer = transfer,
            onDismiss = dismiss,
            onInstall = {
                val install: () -> Unit = {
                    scope.launch {
                        try {
                            if (checker.downloadUpdate(context, asset)) dismiss()
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            toaster.show(context.localizedErrorMessage(e), type = ToastType.Error)
                        }
                    }
                }
                if (ready == true) install() else withNotifications { install() }
            },
        )
    }
}

@Composable
internal fun UpdateInstallDialog(
    version: String,
    changelog: String,
    ready: Boolean?,
    downloading: Boolean,
    transfer: me.rerere.zeroagent.utils.UpdateTransfer?,
    onDismiss: () -> Unit,
    onInstall: () -> Unit,
) {
    ActionDialog(
        properties = androidx.compose.ui.window.DialogProperties(dismissOnBackPress = !downloading, dismissOnClickOutside = !downloading),
        onDismissRequest = { if (!downloading) onDismiss() },
        title = { Text(stringResource(R.string.update_card_new_version_found, version)) },
        text = {
            Column(verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)) {
                ReleaseNotes(
                    changelog.ifBlank { stringResource(R.string.update_installed_changes_unavailable) },
                    Modifier.heightIn(max = 260.dp).verticalScroll(rememberScrollState()),
                )
                transfer?.let { UpdateDownloadProgress(it) }
                if (ready == true && !downloading) Text(stringResource(R.string.update_apk_ready))
            }
        },
        confirmButton = {
            MochiButton(
                enabled = !downloading && ready != null,
                onClick = onInstall,
                style = MochiButtonStyle.Tonal,
                minHeight = MochiButtonDefaults.IconSizeSmall,
                contentPadding = MochiButtonDefaults.BarContentPadding,
            ) {
                Text(stringResource(when {
                    downloading -> R.string.update_card_downloading
                    ready == true -> R.string.update_install_ready_apk
                    else -> R.string.update_download_install
                }))
            }
        },
        dismissButton = {
            MochiButton(
                onClick = onDismiss,
                style = MochiButtonStyle.Tonal,
                minHeight = MochiButtonDefaults.IconSizeSmall,
                contentPadding = MochiButtonDefaults.BarContentPadding,
            ) {
                Text(stringResource(if (downloading) R.string.update_in_background else R.string.cancel))
            }
        },
    )
}

@Composable
internal fun PreviousApkExport(showInstallNote: Boolean = false, onBackup: (() -> Unit)? = null) {
    val context = LocalContext.current
    val previousVersion = remember(context) {
        context.getSharedPreferences("version_notice", Context.MODE_PRIVATE).getString("previous_version", null)
    }
    val previousApk = remember(context) { File(context.filesDir, "previous-installation.apk") }
    if (previousVersion == null || previousVersion == BuildConfig.VERSION_NAME || !previousApk.isFile) return
    val scope = rememberCoroutineScope()
    val toaster = LocalToaster.current
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/vnd.android.package-archive")) { uri ->
        if (uri != null) scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val output = requireNotNull(context.contentResolver.openOutputStream(uri))
                    output.use { target -> previousApk.inputStream().use { source -> source.copyTo(target) } }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                toaster.show(context.localizedErrorMessage(e), type = ToastType.Error)
            }
        }
    }
    if (showInstallNote) Text(stringResource(R.string.update_rollback_requires_uninstall))
    if (onBackup != null) MochiButton(
        onClick = onBackup,
        style = MochiButtonStyle.Tonal,
        minHeight = MochiButtonDefaults.IconSizeSmall,
        contentPadding = MochiButtonDefaults.BarContentPadding,
    ) {
        Text(stringResource(R.string.update_open_backup))
    }
    MochiButton(
        onClick = { export.launch("ZeroAgent-v$previousVersion.apk") },
        style = MochiButtonStyle.Tonal,
        minHeight = MochiButtonDefaults.IconSizeSmall,
        contentPadding = MochiButtonDefaults.BarContentPadding,
    ) {
        Text(stringResource(R.string.update_export_previous_apk))
    }
}
