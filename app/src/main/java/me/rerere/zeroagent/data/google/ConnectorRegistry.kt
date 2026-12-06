package me.rerere.zeroagent.data.google

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import me.rerere.oauth.OAuthHttpClient
import me.rerere.zeroagent.BuildConfig
import me.rerere.zeroagent.data.security.CredentialCipher
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit

internal enum class GoogleConnectorPermission(val scope: String) {
    READ_MAIL("gmail.readonly"), MANAGE_MAIL("gmail.modify"),
    READ_CALENDAR("calendar.events.readonly"), MANAGE_CALENDAR("calendar.events");

    val url get() = "https://www.googleapis.com/auth/$scope"
    val service get() = if (this == READ_MAIL || this == MANAGE_MAIL) "gmail" else "calendar"
}

internal data class ConnectorAccount(
    val email: String,
    val scopes: Set<String>,
    val needsReconnect: Boolean = false,
    val unavailableServices: Set<String> = emptySet(),
    val grantVersions: Map<String, String> = emptyMap(),
) {
    fun permits(permission: GoogleConnectorPermission): Boolean = !needsReconnect && permission.service !in unavailableServices && when (permission) {
        GoogleConnectorPermission.READ_MAIL -> permission.url in scopes || GoogleConnectorPermission.MANAGE_MAIL.url in scopes
        GoogleConnectorPermission.READ_CALENDAR -> permission.url in scopes || GoogleConnectorPermission.MANAGE_CALENDAR.url in scopes
        else -> permission.url in scopes
    }
}

internal fun selectConnectorAccount(accounts: List<ConnectorAccount>, email: String?, permission: GoogleConnectorPermission): ConnectorAccount? {
    val eligible = accounts.filter { it.permits(permission) }
    return if (email == null) eligible.singleOrNull() else eligible.singleOrNull { it.email.equals(email, ignoreCase = true) }
}

internal interface GoogleConnectorAccess {
    val accounts: kotlinx.coroutines.flow.StateFlow<List<ConnectorAccount>>
    suspend fun initialize()
    suspend fun tokenFor(account: ConnectorAccount, permission: GoogleConnectorPermission, forceRefresh: Boolean = false): String?
}

internal class ConnectorRegistry(context: Context) : GoogleConnectorAccess {
    private val preferences = context.applicationContext.getSharedPreferences("google_connectors", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }
    private val mutex = Mutex()
    private val http = OkHttpClient.Builder().followRedirects(false).followSslRedirects(false)
        .retryOnConnectionFailure(false).callTimeout(25, TimeUnit.SECONDS).build()
    private val oauth = OAuthHttpClient(http)
    private val accountsState = MutableStateFlow<List<ConnectorAccount>>(emptyList())
    override val accounts = accountsState.asStateFlow()
    private val completionState = MutableStateFlow<LinkResult?>(null)
    val completion = completionState.asStateFlow()
    private var grants = emptyList<Grant>()
    private var loaded = false

    data class LinkResult(val email: String? = null, val cancelled: Boolean = false)

    @Serializable
    private data class Grant(
        val email: String, val subject: String, val scopes: Set<String>, val clientId: String,
        val accessToken: String, val refreshToken: String?, val expiresAt: Long, val needsReconnect: Boolean = false,
        val service: String,
        val grantVersion: String,
    ) {
        fun summary() = ConnectorAccount(email, scopes, needsReconnect)
    }

    @Serializable
    private data class Pending(val state: String, val verifier: String, val clientId: String, val scopes: Set<String>, val expiresAt: Long, val service: String)

    override suspend fun initialize() {
        try { locked { Unit } }
        catch (_: IOException) { reportFailure() }
        catch (_: kotlinx.serialization.SerializationException) { reportFailure() }
    }

    fun reportFailure() { completionState.value = LinkResult() }

    fun clearCompletion() { completionState.value = null }

    fun configuredClientId(): String = preferences.getString("client_id_override", null) ?: BuildConfig.GOOGLE_OAUTH_CLIENT_ID

    suspend fun setClientOverride(clientId: String) = locked {
        require(clientId.isEmpty() || CLIENT_ID.matches(clientId))
        require(clientId.isEmpty() || clientId in registeredClientIds()) {
            "The client ID must have a registered callback in this build."
        }
        check(preferences.edit().putString("client_id_override", clientId.ifEmpty { null }).commit())
    }

    suspend fun begin(permissions: Set<GoogleConnectorPermission>): String = locked {
        val service = permissions.map { it.service }.distinct().single()
        val clientId = configuredClientId()
        require(CLIENT_ID.matches(clientId) && clientId in registeredClientIds())
        val state = oauth.generateState()
        val pkce = oauth.generatePkce()
        val scopes = permissions.mapTo(mutableSetOf("openid", "email")) { it.url }
        putEncrypted("pending", json.encodeToString(Pending.serializer(), Pending(state, pkce.verifier, clientId, scopes, now() + 600_000, service)))
        completionState.value = null
        oauth.buildAuthorizationUrl(OAuthHttpClient.AuthorizationRequest(
            "https://accounts.google.com/o/oauth2/v2/auth", clientId, redirect(clientId), pkce, state,
            scopes.joinToString(" "), additionalParameters = mapOf("prompt" to "select_account consent", "access_type" to "offline"),
        ))
    }

    suspend fun finish(uri: Uri): Boolean = locked {
        if (!uri.isHierarchical || uri.encodedAuthority != null || uri.encodedFragment != null) return@locked false
        val pending = encrypted("pending")?.let { json.decodeFromString(Pending.serializer(), it) } ?: return@locked false
        if (pending.clientId !in registeredClientIds() || "${uri.scheme}:${uri.encodedPath}" != redirect(pending.clientId)) return@locked false
        if (uri.getQueryParameters("state").singleOrNull() != pending.state || now() > pending.expiresAt) return@locked false
        check(preferences.edit().remove("pending").commit())
        val error = uri.getQueryParameters("error").singleOrNull()
        if (error != null) {
            completionState.value = LinkResult(cancelled = error == "access_denied")
            return@locked true
        }
        completionState.value = try {
            val code = uri.getQueryParameters("code").singleOrNull()?.takeIf(String::isNotBlank) ?: throw GoogleAuthorizationRequired()
            val token = oauth.exchangeAuthorizationCode(OAuthHttpClient.AuthorizationCodeTokenRequest(
                TOKEN_ENDPOINT, pending.clientId, code = code, codeVerifier = pending.verifier, redirectUri = redirect(pending.clientId),
            ))
            val scopes = (token.scope?.split(' ')?.filter(String::isNotBlank)?.toSet() ?: pending.scopes).intersect(pending.scopes)
            val request = Request.Builder().url("https://openidconnect.googleapis.com/v1/userinfo")
                .header("Authorization", "Bearer ${token.accessToken}").build()
            val (subject, email) = runInterruptible { http.newCall(request).execute().use {
                if (!it.isSuccessful) throw GoogleAuthorizationRequired()
                val info = json.parseToJsonElement(it.body.string()).jsonObject
                if (info["email_verified"]?.jsonPrimitive?.booleanOrNull != true) throw GoogleAuthorizationRequired()
                val subject = info["sub"]?.jsonPrimitive?.contentOrNull?.takeIf(String::isNotBlank) ?: throw GoogleAuthorizationRequired()
                val email = info["email"]?.jsonPrimitive?.contentOrNull?.takeIf(String::isNotBlank) ?: throw GoogleAuthorizationRequired()
                subject to email
            } }
            val previous = grants.singleOrNull { it.subject == subject && it.clientId == pending.clientId && it.service == pending.service }
            val refreshToken = token.refreshToken?.takeUnless(String::isBlank)
                ?: previous?.takeIf { it.scopes == scopes }?.refreshToken
                ?: throw GoogleAuthorizationRequired()
            val grant = Grant(
                email = email,
                subject = subject,
                scopes = scopes,
                clientId = pending.clientId,
                accessToken = token.accessToken.takeUnless(String::isBlank) ?: throw GoogleAuthorizationRequired(),
                refreshToken = refreshToken,
                expiresAt = expiry(token.expiresIn),
                service = pending.service,
                grantVersion = oauth.generateState(),
            )
            if (GoogleConnectorPermission.entries.none { grant.summary().permits(it) }) throw GoogleAuthorizationRequired()
            save(grants.filterNot { it.service == pending.service && (it.subject == subject || it.email.equals(email, true)) }
                .map { if (it.subject == subject) it.copy(email = email) else it } + grant)
            LinkResult(email)
        } catch (error: kotlinx.coroutines.CancellationException) {
            throw error
        } catch (_: Exception) {
            LinkResult()
        }
        true
    }

    override suspend fun tokenFor(account: ConnectorAccount, permission: GoogleConnectorPermission, forceRefresh: Boolean): String? = locked {
        val grant = grants.singleOrNull {
            it.email.equals(account.email, ignoreCase = true) && it.service == permission.service &&
                it.grantVersion == account.grantVersions[permission.service] && it.summary().permits(permission)
        } ?: return@locked null
        if (!forceRefresh && grant.expiresAt > now() + 60_000) return@locked grant.accessToken
        val refreshToken = grant.refreshToken ?: run {
            save(grants.map { if (it == grant) it.copy(needsReconnect = true) else it })
            return@locked null
        }
        val token = try {
            oauth.refreshToken(OAuthHttpClient.RefreshTokenRequest(tokenEndpoint = TOKEN_ENDPOINT, clientId = grant.clientId, refreshToken = refreshToken))
        } catch (error: IOException) {
            if (error.message?.startsWith("HTTP 400 ") == true) {
                save(grants.map { if (it == grant) it.copy(needsReconnect = true) else it })
                return@locked null
            }
            throw error
        }
        val updated = grant.copy(accessToken = token.accessToken, refreshToken = token.refreshToken ?: refreshToken,
            scopes = (token.scope?.split(' ')?.filter(String::isNotBlank)?.toSet() ?: grant.scopes).intersect(grant.scopes), expiresAt = expiry(token.expiresIn))
        save(grants.map { if (it == grant) updated else it })
        updated.accessToken.takeIf { updated.summary().permits(permission) }
    }

    suspend fun disconnect(email: String): Boolean = locked {
        val selected = grants.filter { it.email.equals(email, ignoreCase = true) }
        if (selected.isEmpty()) return@locked true
        save(grants - selected.toSet())
        val token = selected.firstNotNullOfOrNull { it.refreshToken } ?: selected.first().accessToken
        val request = Request.Builder().url("https://oauth2.googleapis.com/revoke")
            .post(FormBody.Builder().add("token", token).build()).build()
        try { runInterruptible { http.newCall(request).execute().use { it.isSuccessful } } } catch (_: IOException) { false }
    }

    private fun save(next: List<Grant>) {
        putEncrypted("grants", json.encodeToString(kotlinx.serialization.builtins.ListSerializer(Grant.serializer()), next))
        grants = next
        publish()
    }

    private fun publish() {
        accountsState.value = grants.groupBy { it.subject }.values.map { accountGrants ->
            ConnectorAccount(
                email = accountGrants.last().email,
                scopes = accountGrants.flatMapTo(mutableSetOf()) { it.scopes },
                needsReconnect = accountGrants.all { it.needsReconnect },
                unavailableServices = accountGrants.filter { it.needsReconnect }.mapTo(mutableSetOf()) { it.service },
                grantVersions = accountGrants.associate { it.service to it.grantVersion },
            )
        }
    }

    private fun putEncrypted(key: String, value: String) {
        val ciphertext = CredentialCipher.device.encrypt(value, "google.connectors.$key")
        if (!preferences.edit().putString(key, ciphertext).commit()) throw IOException("Google connector data could not be saved")
    }

    private fun encrypted(key: String): String? = preferences.getString(key, null)?.let {
        CredentialCipher.device.decrypt(it, "google.connectors.$key")
    }

    private suspend fun <T> locked(action: suspend () -> T): T = withContext(Dispatchers.IO) {
        mutex.withLock {
            if (!loaded) {
                grants = encrypted("grants")?.let { json.decodeFromString(kotlinx.serialization.builtins.ListSerializer(Grant.serializer()), it) }.orEmpty()
                publish()
                loaded = true
            }
            action()
        }
    }

    private fun registeredClientIds() = setOf(BuildConfig.GOOGLE_OAUTH_CLIENT_ID, BuildConfig.GOOGLE_OAUTH_OVERRIDE_CLIENT_ID) - ""

    private fun expiry(seconds: Long?): Long = now() + (seconds ?: 3600).coerceIn(0, 86_400) * 1000
    private fun now() = System.currentTimeMillis()

    private companion object {
        val CLIENT_ID = Regex("[0-9]+-[A-Za-z0-9_-]+\\.apps\\.googleusercontent\\.com")
        const val TOKEN_ENDPOINT = "https://oauth2.googleapis.com/token"
        fun redirect(clientId: String): String = if (clientId == BuildConfig.GOOGLE_OAUTH_CLIENT_ID) {
            BuildConfig.GOOGLE_OAUTH_REDIRECT_URI
        } else {
            "com.googleusercontent.apps.${clientId.substringBefore('.')}:/oauth2redirect"
        }
    }
}
