package me.rerere.zeroagent.ui.components.message

import androidx.compose.ui.text.TextRange
import org.junit.Assert.assertEquals
import org.junit.Test

class MessageSelectionTest {
    @Test fun reversedRangePreservesTheChosenText() {
        assertEquals("問🌟", selectedExcerpt("a 問🌟 b", TextRange(6, 1)))
        assertEquals("問🌟", selectedExcerpt("a 問🌟 b", TextRange(1, 6)))
    }

    @Test fun collapsedOrStaleSelectionCannotSubmitOtherText() {
        assertEquals("", selectedExcerpt("now", TextRange(1)))
        assertEquals("", selectedExcerpt("now", TextRange(7, 10)))
        assertEquals("", selectedExcerpt("   ", TextRange(0, 3)))
    }
}
