package me.rerere.zeroagent.ui.mochi

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.MochiGlassStyle
import ui.feice.mochi.effect.glass.LocalMochiBackdrop
import io.github.neoruaa.glasmio.icons.SfSymbol
import org.junit.Rule
import org.junit.Test

/** Device checks use semantics and composition values only. */
class MochiDeviceTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun lightSurfacesUseFrosted() = layers(false)
    @Test fun darkSurfacesUseFrosted() = layers(true)
    private fun layers(dark: Boolean) {
        compose.setContent {
            AppStyle(dark) {
                val materials = MochiTheme.materials
                check(materials.alertGlass?.style == MochiGlassStyle.Frosted)
                RouteLayers(Modifier.fillMaxSize(), sampledContent = {
                    check(LocalMochiBackdrop.current == null)
                    Text("密集文字")
                }, overlayContent = {
                    check(LocalMochiBackdrop.current != null)
                    RoutePanel { Text("標題") }
                })
            }
        }
        compose.onNodeWithText("標題").assertIsDisplayed()
    }

    @Test fun dockRendersOnlyNamedIconsAndCommitsSelection() {
        compose.setContent {
            AppStyle(false) {
                var selected by remember { mutableIntStateOf(0) }
                DestinationBar(listOf(DockDestination("對話", SfSymbol.House), DockDestination("團隊", SfSymbol.Layers),
                    DockDestination("我的", SfSymbol.PersonFilled)), selected, { selected = it })
            }
        }
        for (label in listOf("團隊", "我的", "對話")) {
            compose.onNodeWithText(label).assertDoesNotExist()
            compose.onNodeWithContentDescription(label).performClick()
            compose.onNodeWithContentDescription(label).assertIsSelected()
        }
    }

    @Test fun switchRemainsControlledByPreference() {
        compose.setContent { AppStyle(true) { PreferenceSwitch(false, {}) } }
        compose.onNode(isToggleable()).performClick().assertIsOff()
    }

    @Test fun actionDialogCancelsWithoutConfirming() {
        var saved = false
        compose.setContent { AppStyle(true) {
            var open by remember { mutableStateOf(true) }
            if (open) ActionDialog(onDismissRequest = { open = false }, confirmButton = {
                ui.feice.mochi.basic.MochiButton(onClick = { saved = true }) { Text("確認") }
            }, dismissButton = { ui.feice.mochi.basic.MochiButton(onClick = { open = false }) { Text("取消") } })
        } }
        compose.onNodeWithText("取消").performClick()
        compose.onNodeWithText("確認").assertDoesNotExist()
        check(!saved)
    }
}
