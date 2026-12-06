package me.rerere.zeroagent.ui.pages.extensions

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import me.rerere.oauth.CustomTabsOAuthAuthorizationLauncher
import me.rerere.zeroagent.R
import me.rerere.zeroagent.data.google.ConnectorAccount
import me.rerere.zeroagent.data.google.ConnectorRegistry
import me.rerere.zeroagent.data.google.GoogleConnectorPermission
import me.rerere.zeroagent.ui.components.nav.BackButton
import me.rerere.zeroagent.ui.components.ui.ZeroAgentAlertDialog
import me.rerere.zeroagent.ui.components.ui.ZeroAgentModalBottomSheet
import me.rerere.zeroagent.ui.components.ui.ZeroAgentScaffold
import me.rerere.zeroagent.ui.designsystem.ZeroAnimatedSwitch
import me.rerere.zeroagent.ui.designsystem.ZeroCapsuleButton
import me.rerere.zeroagent.ui.designsystem.ZeroHairlineCard
import me.rerere.zeroagent.ui.designsystem.ZeroInlineBanner
import me.rerere.zeroagent.ui.designsystem.ZeroIcons
import org.koin.compose.koinInject

@Composable
internal fun GoogleWorkspacePage() {
    val registry: ConnectorRegistry = koinInject()
    val accounts by registry.accounts.collectAsStateWithLifecycle()
    val completion by registry.completion.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var legacy by rememberSaveable { mutableStateOf(false) }
    var selectedConnector by rememberSaveable { mutableStateOf<String?>(null) }
    var configuring by rememberSaveable { mutableStateOf(false) }
    var enableRead by rememberSaveable { mutableStateOf(true) }
    var enableWrite by rememberSaveable { mutableStateOf(false) }
    var advanced by rememberSaveable { mutableStateOf(false) }
    var overrideId by rememberSaveable { mutableStateOf("") }
    var unlink by rememberSaveable { mutableStateOf<String?>(null) }
    var error by rememberSaveable { mutableStateOf<Int?>(null) }
    var busy by remember { mutableStateOf(false) }
    val mail = selectedConnector == "gmail"
    val readPermission = if (mail) GoogleConnectorPermission.READ_MAIL else GoogleConnectorPermission.READ_CALENDAR
    val writePermission = if (mail) GoogleConnectorPermission.MANAGE_MAIL else GoogleConnectorPermission.MANAGE_CALENDAR

    fun openAuthorization() {
        enableRead = true
        enableWrite = false
        error = null
        configuring = true
    }

    fun backFromConnector() {
        val hasAccounts = accounts.any { readPermission.url in it.scopes || writePermission.url in it.scopes }
        if (configuring && hasAccounts) configuring = false else selectedConnector = null
    }

    fun operation(block: suspend () -> Unit) {
        if (busy) return
        busy = true
        error = null
        scope.launch {
            try { block() }
            catch (failure: CancellationException) { throw failure }
            catch (_: Exception) { error = R.string.google_workspace_connect_failed }
            finally { busy = false }
        }
    }
    LaunchedEffect(registry) {
        try { registry.initialize() }
        catch (failure: CancellationException) { throw failure }
        catch (_: Exception) { error = R.string.google_workspace_connect_failed }
    }
    LaunchedEffect(completion) {
        if (completion != null && completion?.email == null) {
            error = if (completion?.cancelled == true) R.string.google_workspace_cancelled else R.string.google_workspace_connect_failed
            registry.clearCompletion()
        } else if (completion?.email != null) {
            configuring = false
        }
    }
    BackHandler(legacy || selectedConnector != null) {
        if (legacy) legacy = false else backFromConnector()
    }
    if (legacy) {
        LegacyGoogleWorkspacePage(onBack = { legacy = false })
        return
    }
    ZeroAgentScaffold(topBar = {
        TopAppBar(
            title = { Text(when (selectedConnector) {
                "gmail" -> "Google Gmail"
                "calendar" -> "Google Calendar"
                else -> stringResource(R.string.google_connectors_title)
            }) },
            navigationIcon = { BackButton(onBack = if (selectedConnector != null) ({ backFromConnector() }) else null) },
            actions = {
                if (selectedConnector == null) {
                    TextButton(onClick = { overrideId = registry.configuredClientId(); advanced = true }) {
                        Text(stringResource(R.string.google_connectors_advanced))
                    }
                }
            },
        )
    }) { padding ->
        key(selectedConnector, configuring) {
            Column(Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)) {
                error?.let { ZeroInlineBanner(stringResource(it), error = true) }
                if (selectedConnector == null) {
                    Text(stringResource(R.string.zero_google_shared_accounts), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    ConnectorCard("Google Gmail", stringResource(R.string.google_connectors_mail_read), accounts, GoogleConnectorPermission.READ_MAIL) {
                        selectedConnector = "gmail"
                        enableRead = true
                        enableWrite = false
                        configuring = false
                        error = null
                    }
                    ConnectorCard("Google Calendar", stringResource(R.string.google_connectors_calendar_read), accounts, GoogleConnectorPermission.READ_CALENDAR) {
                        selectedConnector = "calendar"
                        enableRead = true
                        enableWrite = false
                        configuring = false
                        error = null
                    }
                    TextButton(onClick = { legacy = true }) { Text(stringResource(R.string.google_connectors_other)) }
                } else {
                    val linked = accounts.filter { readPermission.url in it.scopes || writePermission.url in it.scopes }
                    if (linked.isNotEmpty() && !configuring) {
                        ConnectorAccountList(linked, readPermission, busy, onUnlink = { unlink = it })
                        ZeroCapsuleButton(onClick = ::openAuthorization, modifier = Modifier.fillMaxWidth(), enabled = !busy) {
                            Icon(ZeroIcons.Add, null)
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.google_connectors_add_account))
                        }
                    } else {
                        ZeroHairlineCard(Modifier.fillMaxWidth()) {
                            PermissionRow(stringResource(if (mail) R.string.google_connectors_mail_read else R.string.google_connectors_calendar_read),
                                enableRead || enableWrite, !enableWrite && !busy) { enableRead = it }
                            PermissionRow(stringResource(if (mail) R.string.google_connectors_mail_write else R.string.google_connectors_calendar_write),
                                enableWrite, !busy) { enableWrite = it }
                        }
                        ZeroCapsuleButton(onClick = {
                            operation {
                                val permissions = buildSet {
                                    if (enableWrite) add(writePermission) else if (enableRead) add(readPermission)
                                }
                                CustomTabsOAuthAuthorizationLauncher.launch(context, registry.begin(permissions))
                            }
                        }, modifier = Modifier.fillMaxWidth(), enabled = !busy && (enableRead || enableWrite)) {
                            Text(stringResource(R.string.google_connectors_authorize))
                        }
                    }
                }
            }
        }
    }
    completion?.email?.let { email ->
        ZeroAgentModalBottomSheet(onDismissRequest = registry::clearCompletion) {
            Column(Modifier.fillMaxWidth().padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.google_connectors_connected), style = MaterialTheme.typography.headlineSmall)
                Text(email)
                ZeroCapsuleButton(onClick = registry::clearCompletion, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.google_connectors_done))
                }
            }
        }
    }
    if (advanced) {
        ZeroAgentAlertDialog(
            onDismissRequest = { advanced = false },
            title = { Text(stringResource(R.string.google_connectors_advanced)) },
            text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.google_connectors_client_hint))
                OutlinedTextField(value = overrideId, onValueChange = { overrideId = it }, label = { Text("OAuth Client ID") }, singleLine = true)
            } },
            confirmButton = { TextButton(onClick = {
                operation {
                    try { registry.setClientOverride(overrideId.trim()); advanced = false }
                    catch (_: IllegalArgumentException) { advanced = false; error = R.string.google_connectors_callback_mismatch }
                }
            }, enabled = !busy) { Text(stringResource(R.string.google_connectors_save)) } },
            dismissButton = { TextButton(onClick = { advanced = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    unlink?.let { email ->
        ZeroAgentAlertDialog(
            onDismissRequest = { unlink = null },
            title = { Text(stringResource(R.string.google_workspace_disconnect)) },
            text = { Text(stringResource(R.string.google_connectors_unlink_account, email)) },
            confirmButton = { TextButton(onClick = {
                unlink = null
                operation { if (!registry.disconnect(email)) error = R.string.google_workspace_revoke_failed }
            }, enabled = !busy) { Text(stringResource(R.string.google_workspace_disconnect)) } },
            dismissButton = { TextButton(onClick = { unlink = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun ConnectorCard(title: String, description: String, accounts: List<ConnectorAccount>, permission: GoogleConnectorPermission, open: () -> Unit) {
    ZeroHairlineCard(Modifier.fillMaxWidth()) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(if (permission.service == "gmail") ZeroIcons.Mail else ZeroIcons.Calendar, contentDescription = null)
            Text(title, style = MaterialTheme.typography.titleLarge)
        }
        Text(description, style = MaterialTheme.typography.bodyMedium)
        val count = accounts.count { it.permits(permission) }
        TextButton(onClick = open) { Text(stringResource(R.string.google_connectors_manage, count)) }
    }
}

@Composable
private fun PermissionRow(label: String, checked: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        ZeroAnimatedSwitch(checked, onChange, enabled = enabled)
    }
}

@Composable
internal fun ConnectorAccountList(
    accounts: List<ConnectorAccount>, permission: GoogleConnectorPermission, busy: Boolean, onUnlink: (String) -> Unit,
) {
    accounts.forEach { account ->
        ZeroHairlineCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(account.email, style = MaterialTheme.typography.titleMedium)
                Text(stringResource(if (account.permits(permission)) R.string.google_connectors_connected else R.string.google_connectors_reconnect))
                TextButton(onClick = { onUnlink(account.email) }, enabled = !busy, contentPadding = PaddingValues()) {
                    Text(stringResource(R.string.google_workspace_disconnect))
                }
            }
        }
    }
}
