package me.rerere.zeroagent.data.google

import android.accounts.Account
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.auth.api.identity.RevokeAccessRequest
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import me.rerere.zeroagent.data.security.CredentialCipher
import java.io.IOException

internal class GoogleAccountRepository(context: Context, scope: CoroutineScope) {
    private val app = context.applicationContext
    private val preferences = app.getSharedPreferences("google_workspace_account", Context.MODE_PRIVATE)
    private val authorizationClient by lazy { Identity.getAuthorizationClient(app) }
    private val lock = Mutex()
    private var account: Account? = null
    private var loaded = false
    private val mutableState = MutableStateFlow(GoogleAccountState())
    val state: StateFlow<GoogleAccountState> = mutableState.asStateFlow()

    init {
        scope.launch(Dispatchers.IO) {
            lock.withLock { ensureLoaded() }
        }
    }

    suspend fun beginAuthorization(accountName: String, service: GoogleService? = null): PendingIntent? = locked {
        val selectedAccount = Account(accountName, ACCOUNT_TYPE)
        if (service != null) requireLinkedAccount(selectedAccount)
        val result = authorizationClient.authorize(request(selectedAccount, service?.scopes ?: IDENTITY_SCOPES)).await()
        if (result.hasResolution()) {
            result.pendingIntent ?: throw GoogleAuthorizationRequired()
        } else {
            saveAuthorization(selectedAccount, service, result)
            null
        }
    }

    suspend fun finishAuthorization(accountName: String, service: GoogleService?, data: Intent?) = locked {
        val result = authorizationClient.getAuthorizationResultFromIntent(data ?: throw GoogleAuthorizationRequired())
        saveAuthorization(Account(accountName, ACCOUNT_TYPE), service, result)
    }

    suspend fun setEnabled(service: GoogleService, enabled: Boolean) = locked {
        val current = state.value
        if (enabled && service !in current.grantedServices) throw GoogleAuthorizationRequired()
        val next = if (enabled) current.enabledServices + service else current.enabledServices - service
        persistServices(next, current.grantedServices)
        mutableState.value = current.copy(enabledServices = next)
    }

    suspend fun tokenFor(serviceId: String): String = tokenFor(
        GoogleService.fromId(serviceId) ?: throw GoogleAuthorizationRequired(),
    )

    /** Gets a foreground OAuth access token silently. Consent can only be launched from settings. */
    suspend fun tokenFor(service: GoogleService): String = locked {
        val selectedAccount = account ?: throw GoogleAuthorizationRequired()
        if (service !in state.value.availableServices) throw GoogleAuthorizationRequired()
        val result = authorizationClient.authorize(request(selectedAccount, service.scopes)).await()
        if (result.hasResolution() || !result.grantedScopes.containsAll(service.scopes)) {
            val previous = state.value
            val enabled = previous.enabledServices - service
            val granted = previous.grantedServices - service
            persistServices(enabled, granted)
            mutableState.value = previous.copy(enabledServices = enabled, grantedServices = granted)
            throw GoogleAuthorizationRequired()
        }
        result.accessToken?.takeUnless(String::isBlank) ?: throw GoogleAuthorizationRequired()
    }

    suspend fun disconnect() = locked {
        val selectedAccount = account
        val previous = state.value
        // Close local access even if Google is offline or the grant has already been revoked.
        if (!preferences.edit().clear().commit()) throw IOException("Could not clear Google authorization")
        account = null
        mutableState.value = GoogleAccountState()
        if (selectedAccount != null && previous.connected) {
            authorizationClient.revokeAccess(RevokeAccessRequest.builder()
                .setAccount(selectedAccount)
                .setScopes((IDENTITY_SCOPES + previous.grantedServices.flatMap { it.scopes }).map(::Scope))
                .build()).await()
        }
    }

    private fun request(account: Account, scopes: Set<String>) = AuthorizationRequest.builder()
        .setAccount(account)
        .setRequestedScopes(scopes.map(::Scope))
        .setOptOutIncludingGrantedScopes(true)
        .build()

    private fun requireLinkedAccount(selectedAccount: Account) {
        if (!state.value.connected || !account?.name.equals(selectedAccount.name, ignoreCase = true)) {
            throw GoogleAuthorizationRequired()
        }
    }

    private fun saveAuthorization(selectedAccount: Account, service: GoogleService?, result: AuthorizationResult) {
        val returnedName = result.toGoogleSignInAccount()?.email
        if (returnedName != null && !returnedName.equals(selectedAccount.name, ignoreCase = true)) {
            throw GoogleAuthorizationRequired()
        }
        if (result.hasResolution() || result.accessToken.isNullOrBlank()) throw GoogleAuthorizationRequired()
        val next = if (service == null) {
            state.value.withLinkedAccount(selectedAccount.name)
        } else {
            requireLinkedAccount(selectedAccount)
            if (!result.grantedScopes.containsAll(service.scopes)) throw GoogleAuthorizationRequired()
            state.value.withAuthorization(selectedAccount.name, setOf(service))
        }
        val encryptedAccount = CredentialCipher.device.encrypt(selectedAccount.name, ACCOUNT_SCOPE)
        if (!preferences.edit().putString("account", encryptedAccount)
                .putStringSet("enabled", next.enabledServices.mapTo(mutableSetOf()) { it.name })
                .putStringSet("granted", next.grantedServices.mapTo(mutableSetOf()) { it.name })
                .commit()) throw IOException("Could not save Google authorization")
        account = selectedAccount
        mutableState.value = next
    }

    private fun ensureLoaded() {
        if (loaded) return
        val encrypted = preferences.getString("account", null)
        val name = if (encrypted == null) null else try {
            CredentialCipher.device.decrypt(encrypted, ACCOUNT_SCOPE).takeUnless(String::isBlank)
        } catch (_: IOException) {
            null
        }
        if (name != null) {
            account = Account(name, ACCOUNT_TYPE)
            mutableState.value = GoogleAccountState(true, restoreServices("enabled"), restoreServices("granted"), name)
        }
        loaded = true
    }

    private fun restoreServices(key: String): Set<GoogleService> {
        val stored = preferences.getStringSet(key, emptySet()).orEmpty()
        return GoogleService.entries.filterTo(mutableSetOf()) { it.name in stored }
    }

    private fun persistServices(enabled: Set<GoogleService>, granted: Set<GoogleService>) {
        if (!preferences.edit().putStringSet("enabled", enabled.mapTo(mutableSetOf()) { it.name })
                .putStringSet("granted", granted.mapTo(mutableSetOf()) { it.name }).commit()) {
            throw IOException("Could not save Google service preferences")
        }
    }

    private suspend fun <T> locked(action: suspend () -> T): T = withContext(Dispatchers.IO) {
        lock.withLock {
            ensureLoaded()
            action()
        }
    }

    companion object {
        const val ACCOUNT_TYPE = "com.google"
        private val IDENTITY_SCOPES = setOf("openid", "https://www.googleapis.com/auth/userinfo.email")
        private const val ACCOUNT_SCOPE = "google.workspace.account.v1"
    }
}

internal class GoogleAuthorizationRequired : IOException("Google authorization required")
