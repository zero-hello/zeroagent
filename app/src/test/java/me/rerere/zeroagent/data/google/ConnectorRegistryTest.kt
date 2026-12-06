package me.rerere.zeroagent.data.google

import me.rerere.zeroagent.data.ai.tools.GoogleServiceTools
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ConnectorRegistryTest {
    private val readMail = GoogleConnectorPermission.READ_MAIL
    private val manageMail = GoogleConnectorPermission.MANAGE_MAIL
    private val readCalendar = GoogleConnectorPermission.READ_CALENDAR
    private val manageCalendar = GoogleConnectorPermission.MANAGE_CALENDAR
    private val personal = ConnectorAccount("personal@example.com", setOf(readMail.url, manageCalendar.url))
    private val work = ConnectorAccount("work@example.com", setOf(manageMail.url))

    @Test
    fun `multiple eligible accounts require a selection and identity matches case insensitively`() {
        val accounts = listOf(personal, work)
        assertNull(selectConnectorAccount(accounts, null, readMail))
        assertEquals(personal, selectConnectorAccount(accounts, "PERSONAL@example.com", readMail))
        assertEquals(work, selectConnectorAccount(accounts, null, manageMail))
        assertNull(selectConnectorAccount(accounts, personal.email, manageMail))
    }

    @Test
    fun `expired permission on one service does not remove the other service`() {
        val account = personal.copy(unavailableServices = setOf("gmail"))
        assertFalse(account.permits(readMail))
        assertTrue(account.permits(readCalendar))
        assertTrue(account.permits(manageCalendar))
        assertFalse(account.copy(needsReconnect = true).permits(readCalendar))
    }

    @Test
    fun `only the intended read operations are available to unattended runs`() {
        assertEquals(setOf("gmail_list_messages", "gmail_search_messages", "gmail_read_message", "calendar_list_events"),
            GoogleServiceTools.headlessReadNames)
        assertEquals(9, GoogleServiceTools.connectorNames.size)
    }
}
