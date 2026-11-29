package me.rerere.zeroagent.data.google

import me.rerere.zeroagent.R
import me.rerere.zeroagent.ui.pages.extensions.GoogleLinkFlowState
import me.rerere.zeroagent.ui.pages.extensions.GoogleLinkPhase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GoogleLinkFlowTest {
    @Test
    fun validAccountAndConsentCallbacksReachIdleAfterCompletion() {
        val picker = GoogleLinkFlowState().advance(GoogleLinkPhase.CHOOSING_ACCOUNT, 0)
        val requesting = requireNotNull(picker.activityResult(GoogleLinkPhase.CHOOSING_ACCOUNT, 1, cancelled = false, valid = true))
        assertEquals(GoogleLinkPhase.REQUESTING, requesting.phase)
        val consent = requesting.advance(GoogleLinkPhase.AWAITING_CONSENT, 2)
        val completed = requireNotNull(consent.activityResult(GoogleLinkPhase.AWAITING_CONSENT, 3, cancelled = false, valid = true)).finish()
        assertFalse(completed.busy)
        assertNull(completed.feedback)
    }

    @Test
    fun cancelledOrMissingCallbackDataUnlocksControlsWithFeedback() {
        val pending = GoogleLinkFlowState().advance(GoogleLinkPhase.AWAITING_CONSENT, 0)
        val cancelled = requireNotNull(pending.activityResult(GoogleLinkPhase.AWAITING_CONSENT, 1, cancelled = true, valid = false))
        val invalid = requireNotNull(pending.activityResult(GoogleLinkPhase.AWAITING_CONSENT, 1, cancelled = false, valid = false))
        assertFalse(cancelled.busy)
        assertFalse(invalid.busy)
        assertEquals(R.string.google_workspace_cancelled, cancelled.feedback)
        assertEquals(R.string.google_workspace_connect_failed, invalid.feedback)
    }

    @Test
    fun expiredResultCannotResumePendingFlow() {
        val pending = GoogleLinkFlowState().advance(GoogleLinkPhase.AWAITING_CONSENT, 0)
        assertTrue(pending.busy)
        assertNull(pending.activityResult(GoogleLinkPhase.AWAITING_CONSENT, pending.deadline, cancelled = false, valid = true))
        val timedOut = pending.finish(R.string.google_workspace_timeout)
        assertFalse(timedOut.busy)
        assertEquals(R.string.google_workspace_timeout, timedOut.feedback)
    }
}
