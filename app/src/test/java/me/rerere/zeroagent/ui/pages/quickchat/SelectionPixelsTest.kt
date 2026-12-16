package me.rerere.zeroagent.ui.pages.quickchat

import androidx.compose.ui.geometry.Rect
import org.junit.Assert.*
import org.junit.Test

class SelectionPixelsTest {
    @Test fun letterboxAndPixelPrivacy() {
        assertEquals(SelectionPixels(10, 20, 90, 80), selectionPixels(Rect(20f,140f,180f,260f),200,400,100,100))
        assertNull(selectionPixels(Rect(0f,0f,200f,89f),200,400,100,100))
        assertEquals(SelectionPixels(11, 13, 407, 800), selectionPixels(Rect(10.3f,12.4f,407.8f,800.9f),1080,2340,1080,2340))
        assertNull(selectionPixels(Rect(0f,0f,4f,20f),1080,2340,1080,2340))
    }
}
