package me.rerere.zeroagent.ui.pages.extensions

import android.accounts.AccountManager
import android.app.Activity
import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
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
import com.google.android.gms.common.api.CommonStatusCodes
import android.os.SystemClock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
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

internal enum class GoogleLinkPhase(val timeoutMillis: Long) {
    IDLE(0L),
    CHOOSING_ACCOUNT(120_000L),
    REQUESTING(15_000L),
    AWAITING_CONSENT(120_000L),
}

internal data class GoogleLinkFlowState(
    val phase: GoogleLinkPhase = GoogleLinkPhase.IDLE,
    val deadline: Long = 0L,
    val feedback: Int? = null,
) {
    val busy: Boolean get() = phase != GoogleLinkPhase.IDLE

    fun advance(next: GoogleLinkPhase, now: Long): GoogleLinkFlowState =
        GoogleLinkFlowState(next, now + next.timeoutMillis)

    fun finish(feedback: Int? = null): GoogleLinkFlowState = GoogleLinkFlowState(feedback = feedback)

    fun acceptActivityResult(expected: GoogleLinkPhase, now: Long): Boolean = phase == expected && now < deadline

    fun activityResult(expected: GoogleLinkPhase, now: Long, cancelled: Boolean, valid: Boolean): GoogleLinkFlowState? = when {
        !acceptActivityResult(expected, now) -> null
        cancelled -> finish(R.string.google_workspace_cancelled)
        !valid -> finish(R.string.google_workspace_connect_failed)
        else -> advance(GoogleLinkPhase.REQUESTING, now)
    }

    companion object {
        val Saver = listSaver<GoogleLinkFlowState, Any>(
            save = { listOf(it.phase.name, it.deadline, it.feedback ?: 0) },
            restore = { GoogleLinkFlowState(GoogleLinkPhase.valueOf(it[0] as String), it[1] as Long, (it[2] as Int).takeIf { id -> id != 0 }) },
        )
    }
}

@Composable
internal fun LegacyGoogleWorkspacePage(onBack: () -> Unit) {
    val repository: GoogleAccountRepository = koinInject()
    val state by repository.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var flow by rememberSaveable(stateSaver = GoogleLinkFlowState.Saver) { mutableStateOf(GoogleLinkFlowState()) }
    var pendingName by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingServiceId by rememberSaveable { mutableStateOf<String?>(null) }
    var confirmDisconnect by rememberSaveable { mutableStateOf(false) }
    val busy = flow.busy

    fun advance(next: GoogleLinkPhase) {
        flow = flow.advance(next, SystemClock.elapsedRealtime())
    }

    fun finish(message: Int? = null) {
        flow = flow.finish(message)
        pendingName = null
        pendingServiceId = null
    }

    // A lost result or a recreated activity must never leave the controls locked.
    LaunchedEffect(flow.phase, flow.deadline) {
        if (flow.phase == GoogleLinkPhase.CHOOSING_ACCOUNT || flow.phase == GoogleLinkPhase.AWAITING_CONSENT) {
            delay((flow.deadline - SystemClock.elapsedRealtime()).coerceAtLeast(0L))
            finish(R.string.google_workspace_timeout)
        } else if (busy) {
            // The coroutine that awaited the SDK task belongs to the previous composition.
            // Bound recovery even if the process was recreated while the request ran.
            delay((flow.deadline - SystemClock.elapsedRealtime() + 1_000).coerceAtLeast(0L))
            finish(R.string.google_workspace_timeout)
        }
    }

    fun failureMessage(failure: Exception): Int = when {
        failure is ActivityNotFoundException -> R.string.google_workspace_unavailable
        failure is ApiException -> when (failure.statusCode) {
            CommonStatusCodes.DEVELOPER_ERROR -> R.string.google_workspace_developer_error
            CommonStatusCodes.NETWORK_ERROR -> R.string.google_workspace_network_error
            CommonStatusCodes.CANCELED -> R.string.google_workspace_cancelled
            CommonStatusCodes.TIMEOUT -> R.string.google_workspace_timeout
            else -> R.string.google_workspace_connect_failed
        }
        else -> R.string.google_workspace_connect_failed
    }

    fun runOperation(block: suspend () -> Unit) {
        scope.launch {
            try {
                val completed = withTimeoutOrNull(GoogleLinkPhase.REQUESTING.timeoutMillis) { block(); true }
                if (completed == null) finish(R.string.google_workspace_timeout)
            } catch (failure: CancellationException) {
                throw failure
            } catch (failure: Exception) {
                finish(failureMessage(failure))
            }
        }
    }

    val consent = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        val name = pendingName
        val service = pendingServiceId?.let { GoogleService.fromId(it) }
        val next = flow.activityResult(
            GoogleLinkPhase.AWAITING_CONSENT, SystemClock.elapsedRealtime(),
            cancelled = result.resultCode != Activity.RESULT_OK,
            valid = name != null && result.data != null,
        ) ?: return@rememberLauncherForActivityResult
        if (!next.busy || name == null) {
            finish(next.feedback)
        } else {
            flow = next
            runOperation {
                repository.finishAuthorization(name, service, result.data)
                finish()
            }
        }
    }

    fun authorize(name: String, service: GoogleService? = null) {
        advance(GoogleLinkPhase.REQUESTING)
        runOperation {
            val resolution = repository.beginAuthorization(name, service)
            if (resolution == null) {
                finish()
            } else {
                pendingName = name
                pendingServiceId = service?.id
                advance(GoogleLinkPhase.AWAITING_CONSENT)
                consent.launch(IntentSenderRequest.Builder(resolution).build())
            }
        }
    }

    val chooseAccount = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val name = result.data?.getStringExtra(AccountManager.KEY_ACCOUNT_NAME)?.takeUnless(String::isBlank)
        val type = result.data?.getStringExtra(AccountManager.KEY_ACCOUNT_TYPE)
        val next = flow.activityResult(
            GoogleLinkPhase.CHOOSING_ACCOUNT, SystemClock.elapsedRealtime(),
            cancelled = result.resultCode != Activity.RESULT_OK,
            valid = name != null && type == GoogleAccountRepository.ACCOUNT_TYPE,
        ) ?: return@rememberLauncherForActivityResult
        if (next.busy && name != null) authorize(name) else finish(next.feedback)
    }

    fun pickAccount() {
        if (busy) return
        advance(GoogleLinkPhase.CHOOSING_ACCOUNT)
        try {
            chooseAccount.launch(AccountManager.newChooseAccountIntent(
                null, null, arrayOf(GoogleAccountRepository.ACCOUNT_TYPE), null, null, null, null,
            ))
        } catch (failure: Exception) {
            finish(failureMessage(failure))
        }
    }

    ZeroAgentScaffold(topBar = {
        TopAppBar(title = { Text(stringResource(R.string.google_workspace_title)) }, navigationIcon = { BackButton(onBack = onBack) })
    }) { padding ->
        GoogleWorkspaceContent(
            state = state,
            busy = busy,
            error = flow.feedback,
            onConnect = ::pickAccount,
            onSwitchAccount = ::pickAccount,
            onDisconnect = { confirmDisconnect = true },
            onSignInRequired = { if (!busy) finish(R.string.google_workspace_sign_in_required) },
            onServiceChange = { service, enabled ->
                val name = state.accountName
                if (name != null && state.connected && !busy) {
                    if (enabled && service !in state.grantedServices) {
                        authorize(name, service)
                    } else {
                        advance(GoogleLinkPhase.REQUESTING)
                        runOperation {
                            repository.setEnabled(service, enabled)
                            finish()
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
                    advance(GoogleLinkPhase.REQUESTING)
                    runOperation {
                        try {
                            repository.disconnect()
                            finish()
                        } catch (failure: CancellationException) {
                            throw failure
                        } catch (failure: Exception) {
                            finish(if (repository.state.value.connected) failureMessage(failure) else R.string.google_workspace_revoke_failed)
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
    busy: Boolean,
    error: Int?,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    onSwitchAccount: () -> Unit = {},
    onSignInRequired: () -> Unit = {},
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
                    ZeroCapsuleButton(onClick = onSwitchAccount, enabled = !busy) {
                        Text(stringResource(R.string.google_workspace_switch_account))
                    }
                    ZeroCapsuleButton(onClick = onDisconnect, enabled = !busy) { Text(stringResource(R.string.google_workspace_disconnect)) }
                } else {
                    ZeroCapsuleButton(onClick = onConnect, enabled = !busy) { Text(stringResource(R.string.google_workspace_connect)) }
                }
            }
        }
        if (error != null) ZeroInlineBanner(stringResource(error), error = true)
        if (busy) ZeroInlineBanner(stringResource(R.string.google_workspace_connecting), busy = true)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.google_workspace_services), style = MaterialTheme.typography.titleMedium)
            for (service in GoogleService.entries) {
                val (titleId, descriptionId) = service.labelResources()
                val title = stringResource(titleId)
                val authorized = service in state.grantedServices
                val checked = service in state.availableServices
                Row(
                    Modifier.fillMaxWidth().then(
                        if (!state.connected && !busy) Modifier.clickable(onClick = onSignInRequired) else Modifier,
                    ),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(title, style = MaterialTheme.typography.bodyLarge)
                        Text(stringResource(descriptionId), color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
                        if (state.connected && !authorized) {
                            Text(stringResource(R.string.google_workspace_requires_consent), color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    ZeroAnimatedSwitch(checked = checked, enabled = state.connected && !busy, onCheckedChange = { onServiceChange(service, it) },
                        modifier = Modifier.semantics { contentDescription = title })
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
