package me.rerere.zeroagent.ui.zeroflow

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.clickable
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import me.rerere.ai.provider.Model
import com.dokar.sonner.ToastType
import com.dokar.sonner.rememberToasterState
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import java.io.File
import kotlin.math.abs
import kotlin.time.Duration.Companion.seconds
import me.rerere.ai.provider.ProviderSetting
import me.rerere.zeroagent.R
import me.rerere.zeroagent.ui.components.ui.ShareSheet
import me.rerere.zeroagent.ui.components.ui.ShareSheetState
import me.rerere.zeroagent.ui.components.ui.ZeroAgentToaster
import me.rerere.zeroagent.ui.designsystem.ZeroTheme
import me.rerere.zeroagent.ui.pages.setting.ModelPicker
import me.rerere.zeroagent.ui.pages.setting.ProviderModelCatalog
import me.rerere.zeroagent.ui.pages.setting.ProviderItem
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "en-w320dp-h320dp-mdpi")
class ZeroFlowProviderPolishScreenshotTest {
    private val compose = createZeroFlowComposeRule()
    @get:Rule val rules = withZeroFlowTestActivity(compose)

    @Test
    fun shareSheetFitsTheFullSquareInAShortWindow() {
        RuntimeEnvironment.setFontScale(1.3f)
        val sheet = ShareSheetState()
        compose.setContent {
            ZeroTheme.Provide(isDark = true) {
                Text(
                    text = text(R.string.share_sheet_title),
                    modifier = Modifier.clickable { sheet.show(ProviderSetting.OpenAI(name = "Fixture provider")) },
                )
                ShareSheet(sheet)
            }
        }
        compose.onNodeWithText(text(R.string.share_sheet_title)).performClick()
        val qr = compose.onNodeWithContentDescription(text(R.string.template_qr_title)).assertIsDisplayed()
        val qrBounds = qr.fetchSemanticsNode().boundsInWindow
        check(qrBounds.width > 100 && abs(qrBounds.width - qrBounds.height) <= 1f)
        check(qrBounds.left >= 0f && qrBounds.top >= 0f && qrBounds.right <= 320f && qrBounds.bottom <= 320f)
        capture("provider-share-qr-short-dark")
    }

    @Test
    @Config(qualifiers = "en-w320dp-h560dp-mdpi")
    fun emptyModelCatalogCanReloadWithoutShowingBulkActions() {
        var reloaded = false
        compose.setContent {
            ZeroTheme.Provide(isDark = true) {
                ModelPicker(
                    catalog = ProviderModelCatalog(loading = false),
                    onReload = { reloaded = true },
                    selectedModels = emptyList(),
                    onModelSelected = {},
                    onModelDeselected = {},
                    onAllModelSelected = { error("Nothing to select") },
                    onAllModelDeselected = { error("Nothing to deselect") },
                )
            }
        }
        val title = text(R.string.setting_provider_page_available_models)
        check(title == "Available Models")
        compose.onNodeWithContentDescription(title).performClick()
        compose.onNodeWithText(title).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.provider_catalog_empty)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.setting_provider_page_deselect_models)).assertDoesNotExist()
        capture("provider-catalog-empty-dark")
        compose.onNodeWithText(text(R.string.provider_catalog_reload)).performClick()
        check(reloaded)
    }

    @Test
    fun errorToastKeepsThePageTitleVisibleAndPlacesCloseOnTheRight() {
        val message = text(R.string.zeroagent7_error_auth)
        val title = text(R.string.setting_provider_page_title)
        compose.setContent {
            ZeroTheme.Provide(isDark = true) {
                val toaster = rememberToasterState()
                LaunchedEffect(toaster) { toaster.show(message, id = "provider-error", type = ToastType.Error, duration = 30.seconds) }
                Box(Modifier.fillMaxSize().background(ZeroTheme.colors.background).padding(16.dp)) {
                    Text(title, color = ZeroTheme.colors.textPrimary)
                }
                ZeroAgentToaster(toaster, darkTheme = true)
            }
        }
        compose.onNodeWithText(title).assertIsDisplayed()
        val error = compose.onNodeWithText(message).assertIsDisplayed()
        val errorBounds = error.fetchSemanticsNode().boundsInWindow
        val close = compose.onNodeWithContentDescription(text(R.string.quick_chat_close)).assertIsDisplayed()
        val closeBounds = close.fetchSemanticsNode().boundsInWindow
        check(closeBounds.center.x > errorBounds.center.x && closeBounds.overlapsVertically(errorBounds))
        capture("provider-error-toast-dark")
        close.performClick()
        error.assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "zh-rTW-w320dp-h560dp-mdpi")
    fun providerStatusBadgesAlignWithModelCountsInDarkTheme() = captureStatusBadges(isDark = true)

    @Test
    @Config(qualifiers = "en-w320dp-h560dp-mdpi")
    fun providerStatusBadgesAlignWithModelCountsInLightTheme() = captureStatusBadges(isDark = false)

    private fun captureStatusBadges(isDark: Boolean) {
        RuntimeEnvironment.setFontScale(1.3f)
        val enabled = ProviderSetting.OpenAI(
            name = "OpenAI", enabled = true,
            models = List(52) { Model(modelId = "fixture-$it", displayName = "Model $it") },
        )
        val disabled = ProviderSetting.OpenAI(name = "Gemini", enabled = false)
        compose.setContent {
            ZeroTheme.Provide(isDark = isDark) {
                Column(
                    Modifier.fillMaxSize().background(ZeroTheme.colors.background).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ProviderItem(enabled, dragHandle = {}, onClick = {})
                    ProviderItem(disabled, dragHandle = {}, onClick = {})
                }
            }
        }
        listOf(enabled to R.string.setting_provider_page_enabled, disabled to R.string.setting_provider_page_disabled)
            .forEach { (provider, status) ->
                val statusBounds = compose.onNodeWithText(text(status), useUnmergedTree = true).assertIsDisplayed().fetchSemanticsNode().boundsInWindow
                val count = compose.activity.getString(R.string.setting_provider_page_model_count, provider.models.size)
                val countBounds = compose.onNodeWithText(count, useUnmergedTree = true).assertIsDisplayed().fetchSemanticsNode().boundsInWindow
                check(statusBounds.right < countBounds.left && statusBounds.overlapsVertically(countBounds)) { "Status $statusBounds and model count $countBounds must share a row" }
            }
        capture(if (isDark) "provider-status-dark" else "provider-status-light")
    }

    private fun Rect.overlapsVertically(other: Rect): Boolean = top < other.bottom && bottom > other.top

    private fun text(id: Int): String = compose.activity.getString(id)

    @OptIn(ExperimentalRoborazziApi::class)
    private fun capture(name: String) {
        val output = System.getProperty("zeroagent.screenshot.dir") ?: return
        val target = File(output, "$name.png")
        require(target.isAbsolute)
        check(target.parentFile?.let { it.isDirectory || it.mkdirs() } == true)
        captureScreenRoboImage(target.absolutePath)
        check(target.isFile && target.length() > 0)
    }
}
