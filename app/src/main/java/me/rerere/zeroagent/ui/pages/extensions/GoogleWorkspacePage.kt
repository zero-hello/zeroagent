package me.rerere.zeroagent.ui.pages.extensions

import android.accounts.AccountManager
import android.app.Activity
import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.android.gms.common.api.ApiException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import me.rerere.zeroagent.R
import me.rerere.zeroagent.data.google.GoogleAccountRepository
import me.rerere.zeroagent.data.google.GoogleAccountState
import me.rerere.zeroagent.data.google.GoogleService
import me.rerere.zeroagent.ui.components.nav.BackButton
import me.rerere.zeroagent.ui.components.ui.ZeroAgentAlertDialog
import me.rerere.zeroagent.ui.components.ui.ZeroAgentScaffold
import me.rerere.zeroagent.ui.designsystem.ZeroAnimatedSwitch
import me.rerere.zeroagent.ui.designsystem.ZeroCapsuleButton
import me.rerere.zeroagent.ui.designsystem.ZeroHairlineCard
import me.rerere.zeroagent.ui.designsystem.ZeroInlineBanner
import me.rerere.zeroagent.ui.designsystem.ZeroStatusDot
import me.rerere.zeroagent.ui.designsystem.ZeroTheme
import org.koin.compose.koinInject

@Composable
internal fun GoogleAccountState.serviceStatusLabel(): String = if (connected) {
    stringResource(R.string.google_workspace_active_count, availableServices.size)
} else {
    stringResource(R.string.google_workspace_disconnected_status)
}

@Composable
internal fun GoogleWorkspacePage() {
    val repository: GoogleAccountRepository = koinInject()
    val state by repository.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var selectedIds by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    val selected = GoogleService.entries.filterTo(mutableSetOf()) { it.name in selectedIds }
    var pendingName by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingServiceIds by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    var busy by remember { mutableStateOf(false) }
    var error by rememberSaveable { mutableStateOf<Int?>(null) }
    var confirmDisconnect by rememberSaveable { mutableStateOf(false) }

    fun onFailure(failure: Exception) {
        error = when {
            failure is ActivityNotFoundException -> R.string.google_workspace_unavailable
            failure is ApiException && failure.statusCode == 10 -> R.string.google_workspace_developer_error
            else -> R.string.google_workspace_connect_failed
        }
    }

    val consent = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        val name = pendingName
        val services = GoogleService.entries.filterTo(mutableSetOf()) { it.name in pendingServiceIds }
        pendingName = null
        pendingServiceIds = arrayListOf()
        if (result.resultCode != Activity.RESULT_OK || name == null || services.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            busy = true
            try {
                repository.finishAuthorization(name, services, result.data)
            } catch (failure: CancellationException) {
                throw failure
            } catch (failure: Exception) {
                onFailure(failure)
            } finally {
                busy = false
            }
        }
    }

    fun authorize(name: String, services: Set<GoogleService>) {
        error = null
        scope.launch {
            busy = true
            try {
                val resolution = repository.beginAuthorization(name, services)
                if (resolution != null) {
                    pendingName = name
                    pendingServiceIds = ArrayList(services.map { it.name })
                    consent.launch(IntentSenderRequest.Builder(resolution).build())
                }
            } catch (failure: CancellationException) {
                throw failure
            } catch (failure: Exception) {
                pendingName = null
                pendingServiceIds = arrayListOf()
                onFailure(failure)
            } finally {
                busy = false
            }
        }
    }

    val chooseAccount = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val name = result.data?.getStringExtra(AccountManager.KEY_ACCOUNT_NAME)?.takeUnless(String::isBlank)
        val type = result.data?.getStringExtra(AccountManager.KEY_ACCOUNT_TYPE)
        if (result.resultCode == Activity.RESULT_OK && name != null && type == GoogleAccountRepository.ACCOUNT_TYPE && selected.isNotEmpty()) {
            authorize(name, selected)
        }
    }

    ZeroAgentScaffold(topBar = {
        TopAppBar(title = { Text(stringResource(R.string.google_workspace_title)) }, navigationIcon = { BackButton() })
    }) { padding ->
        GoogleWorkspaceContent(
            state = state,
            selectedServices = selected,
            busy = busy || pendingName != null,
            error = error,
            onConnect = {
                error = null
                try {
                    chooseAccount.launch(AccountManager.newChooseAccountIntent(
                        null, null, arrayOf(GoogleAccountRepository.ACCOUNT_TYPE), null, null, null, null,
                    ))
                } catch (failure: Exception) {
                    onFailure(failure)
                }
            },
            onReconnect = {
                val name = state.accountName
                if (name != null && state.grantedServices.isNotEmpty()) authorize(name, state.grantedServices)
            },
            onDisconnect = { confirmDisconnect = true },
            onServiceChange = { service, enabled ->
                val name = state.accountName
                if (!state.connected || name == null) {
                    selectedIds = ArrayList((if (enabled) selected + service else selected - service).map { it.name })
                } else if (enabled && service !in state.grantedServices) {
                    authorize(name, setOf(service))
                } else {
                    scope.launch {
                        try {
                            repository.setEnabled(service, enabled)
                            error = null
                        } catch (failure: CancellationException) {
                            throw failure
                        } catch (failure: Exception) {
                            onFailure(failure)
                        }
                    }
                }
            },
            modifier = Modifier.fillMaxSize().padding(padding),
        )
    }
    if (confirmDisconnect) {
        ZeroAgentAlertDialog(
            onDismissRequest = { confirmDisconnect = false },
            title = { Text(stringResource(R.string.google_workspace_disconnect)) },
            text = { Text(stringResource(R.string.google_workspace_disconnect_note)) },
            confirmButton = {
                ZeroCapsuleButton(onClick = {
                    confirmDisconnect = false
                    scope.launch {
                        busy = true
                        error = null
                        try {
                            repository.disconnect()
                        } catch (failure: CancellationException) {
                            throw failure
                        } catch (_: Exception) {
                            error = if (repository.state.value.connected) R.string.google_workspace_connect_failed
                            else R.string.google_workspace_revoke_failed
                        } finally {
                            if (!repository.state.value.connected) selectedIds = arrayListOf()
                            busy = false
                        }
                    }
                }) { Text(stringResource(R.string.google_workspace_disconnect)) }
            },
            dismissButton = {
                ZeroCapsuleButton(onClick = { confirmDisconnect = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}

@Composable
internal fun GoogleWorkspaceContent(
    state: GoogleAccountState,
    selectedServices: Set<GoogleService>,
    busy: Boolean,
    error: Int?,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    onReconnect: () -> Unit = {},
    onServiceChange: (GoogleService, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ZeroTheme.colors
    Column(
        modifier = modifier.verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        ZeroHairlineCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (state.connected) ZeroStatusDot()
                    Text(stringResource(if (state.connected) R.string.google_workspace_connected else R.string.google_workspace_not_connected), style = MaterialTheme.typography.titleMedium)
                }
                if (state.connected && state.accountName != null) {
                    Text(state.accountName, color = colors.textSecondary, style = MaterialTheme.typography.bodyMedium)
                }
                Text(stringResource(if (state.connected) R.string.google_workspace_privacy else R.string.google_workspace_select_services), color = colors.textSecondary, style = MaterialTheme.typography.bodyMedium)
                if (state.connected) {
                    ZeroCapsuleButton(onClick = onReconnect, enabled = !busy && state.grantedServices.isNotEmpty()) {
                        Text(stringResource(R.string.google_workspace_reauthorize))
                    }
                    ZeroCapsuleButton(onClick = onDisconnect, enabled = !busy) { Text(stringResource(R.string.google_workspace_disconnect)) }
                } else {
                    ZeroCapsuleButton(onClick = onConnect, enabled = !busy && selectedServices.isNotEmpty()) { Text(stringResource(R.string.google_workspace_connect)) }
                }
            }
        }
        if (error != null) ZeroInlineBanner(stringResource(error), error = true)
        if (busy) ZeroInlineBanner(stringResource(R.string.google_workspace_connecting), busy = true)
        ZeroHairlineCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.google_workspace_services), style = MaterialTheme.typography.titleMedium)
                for (service in GoogleService.entries) {
                    val (titleId, descriptionId) = service.labelResources()
                    val title = stringResource(titleId)
                    val authorized = service in state.grantedServices
                    val checked = service in if (state.connected) state.availableServices else selectedServices
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(title, style = MaterialTheme.typography.bodyLarge)
                            Text(stringResource(descriptionId), color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
                            if (state.connected && !authorized) {
                                Text(stringResource(R.string.google_workspace_requires_consent), color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        ZeroAnimatedSwitch(checked = checked, enabled = !busy, onCheckedChange = { onServiceChange(service, it) },
                            modifier = Modifier.semantics { contentDescription = title })
                    }
                }
            }
        }
    }
}

private fun GoogleService.labelResources(): Pair<Int, Int> = when (this) {
    GoogleService.GMAIL -> R.string.google_workspace_gmail to R.string.google_workspace_gmail_desc
    GoogleService.CALENDAR -> R.string.google_workspace_calendar to R.string.google_workspace_calendar_desc
    GoogleService.DRIVE -> R.string.google_workspace_drive to R.string.google_workspace_drive_desc
    GoogleService.TASKS -> R.string.google_workspace_tasks to R.string.google_workspace_tasks_desc
    GoogleService.CONTACTS -> R.string.google_workspace_contacts to R.string.google_workspace_contacts_desc
    GoogleService.DOCS_SHEETS -> R.string.google_workspace_docs_sheets to R.string.google_workspace_docs_sheets_desc
    GoogleService.YOUTUBE -> R.string.google_workspace_youtube to R.string.google_workspace_youtube_desc
}
