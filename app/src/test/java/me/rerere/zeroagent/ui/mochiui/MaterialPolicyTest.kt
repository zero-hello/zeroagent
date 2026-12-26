package me.rerere.zeroagent.ui.mochiui

import me.rerere.zeroagent.ui.pages.home.hubPreviewText
import androidx.compose.ui.graphics.luminance
import kotlinx.serialization.json.Json
import me.rerere.zeroagent.data.datastore.DisplaySetting
import me.rerere.zeroagent.ui.mochi.AppPalette
import me.rerere.zeroagent.ui.mochi.displayTier
import me.rerere.zeroagent.ui.pages.chat.shouldShowJumpToLatest
import org.junit.Assert.*
import org.junit.Test

class MaterialPolicyTest {
    @Test fun archivedIntensityIsIgnoredWithoutChangingOtherSettings() {
        val json = me.rerere.zeroagent.utils.JsonInstant
        for (amount in listOf("0", "0.42", "1", "null", "{}")) {
            val saved = json.decodeFromString<DisplaySetting>(
                """{"glassTranslucency":0,"glass_intensity_level":$amount,"glassEnabled":false,"hdrEffectsEnabled":false,"userNickname":"Zero"}"""
            )
            assertFalse(saved.glassEnabled)
            assertFalse(saved.hdrEffectsEnabled)
            assertEquals("Zero", saved.userNickname)
            assertFalse(json.encodeToString(DisplaySetting.serializer(), saved).contains("glass_intensity_level"))
        }
    }

    @Test fun readablePreviewKeepsCodeAndEmoji() {
        assertEquals("原來我們都叫 Zero ! 😊", hubPreviewText("原來我們都叫 **Zero** ! 😊"))
        assertEquals("Zero OK 測試 foo_bar_baz", hubPreviewText("## __Zero__ \n`OK` *測試* foo_bar_baz"))
        assertEquals("連結", hubPreviewText("[連結](https://example.org)"))
    }

    @Test fun lightInkMeetsMinimumContrastOnSettingsSurfaces() {
        val colors = AppPalette.paletteFor(isDark = false)
        for (surface in listOf(colors.background, colors.surface, colors.surfaceElevated)) {
            for (ink in listOf(colors.textPrimary, colors.textSecondary)) {
                assertTrue((surface.luminance() + .05f) / (ink.luminance() + .05f) >= 4.5f)
            }
        }
    }

    @Test fun aPartlyVisibleFinalMessageDoesNotNeedAJumpAffordance() {
        assertFalse(shouldShowJumpToLatest(false, null, null))
        assertFalse(shouldShowJumpToLatest(true, 55, 56))
        assertTrue(shouldShowJumpToLatest(true, 56, 56))
        assertTrue(shouldShowJumpToLatest(true, null, null))
    }

    @Test fun blurFallbackDoesNotChangeTheShaderTiers() {
        for (sdk in 25..30) assertEquals(0, displayTier(sdk))
        assertEquals(1, displayTier(31))
        assertEquals(1, displayTier(32))
        assertEquals(2, displayTier(33))
        assertEquals(2, displayTier(34))
        assertEquals(3, displayTier(35))
        assertEquals(4, displayTier(36))
        assertEquals(4, displayTier(37))
    }
}
