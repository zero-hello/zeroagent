package me.rerere.zeroagent.data.google

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GoogleAccountStateTest {
    @Test
    fun freshInstallHasNoAccountOrTools() {
        val state = GoogleAccountState()
        assertFalse(state.connected)
        assertTrue(state.availableServices.isEmpty())
    }

    @Test
    fun renewingAuthorizationKeepsPreviouslyDisabledServiceOff() {
        val previous = GoogleAccountState(
            connected = true,
            enabledServices = setOf(GoogleService.CALENDAR),
            grantedServices = setOf(GoogleService.CALENDAR, GoogleService.GMAIL),
            accountName = "fixture@example.invalid",
        )
        val next = previous.withAuthorization(
            "fixture@example.invalid",
            setOf(GoogleService.GMAIL, GoogleService.TASKS),
        )
        assertEquals(setOf(GoogleService.CALENDAR, GoogleService.TASKS), next.availableServices)
        assertTrue(GoogleService.GMAIL in next.grantedServices)
    }

    @Test
    fun replacingAccountDoesNotInheritPreviousGrants() {
        val old = GoogleAccountState().withAuthorization("first@example.invalid", setOf(GoogleService.GMAIL))
        val replacement = old.withAuthorization("second@example.invalid", setOf(GoogleService.CONTACTS))
        assertEquals(setOf(GoogleService.CONTACTS), replacement.availableServices)
        assertEquals(setOf(GoogleService.CONTACTS), replacement.grantedServices)
    }
}
