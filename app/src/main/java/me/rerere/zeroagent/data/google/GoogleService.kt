package me.rerere.zeroagent.data.google

internal enum class GoogleService(val id: String, vararg requestedScopes: String) {
    GMAIL("gmail", "gmail.readonly", "gmail.compose"),
    CALENDAR("calendar", "calendar.events", "calendar.freebusy"),
    DRIVE("drive", "drive"),
    TASKS("tasks", "tasks"),
    CONTACTS("contacts", "contacts.readonly"),
    DOCS_SHEETS("docs_sheets", "documents", "spreadsheets"),
    YOUTUBE("youtube", "youtube.readonly"),
    ;

    val scopes: Set<String> = requestedScopes.mapTo(linkedSetOf()) { "https://www.googleapis.com/auth/$it" }

    companion object {
        fun fromId(id: String): GoogleService? = entries.firstOrNull { it.id == id }
    }
}

internal data class GoogleAccountState(
    val connected: Boolean = false,
    val enabledServices: Set<GoogleService> = emptySet(),
    val grantedServices: Set<GoogleService> = emptySet(),
    val accountName: String? = null,
) {
    fun withLinkedAccount(accountName: String): GoogleAccountState =
        if (connected && this.accountName.equals(accountName, ignoreCase = true)) this
        else GoogleAccountState(connected = true, accountName = accountName)

    fun withAuthorization(accountName: String, newlyAuthorized: Set<GoogleService>): GoogleAccountState {
        if (!connected || !this.accountName.equals(accountName, ignoreCase = true)) {
            return GoogleAccountState(true, newlyAuthorized, newlyAuthorized, accountName)
        }
        return copy(
            enabledServices = enabledServices + (newlyAuthorized - grantedServices),
            grantedServices = grantedServices + newlyAuthorized,
        )
    }

    val availableServices: Set<GoogleService>
        get() = if (connected) enabledServices.intersect(grantedServices) else emptySet()
}
