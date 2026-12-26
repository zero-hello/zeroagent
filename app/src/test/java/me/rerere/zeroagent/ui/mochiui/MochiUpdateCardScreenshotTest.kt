package me.rerere.zeroagent.ui.mochiui

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import me.rerere.zeroagent.ui.components.ui.rememberToasterState
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import java.io.File
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import me.rerere.zeroagent.R
import me.rerere.zeroagent.data.datastore.Settings
import me.rerere.zeroagent.ui.components.ui.UpdateCard
import me.rerere.zeroagent.ui.context.LocalSettings
import me.rerere.zeroagent.ui.context.LocalToaster
import me.rerere.zeroagent.ui.mochi.AppPalette
import me.rerere.zeroagent.utils.UiState
import me.rerere.zeroagent.utils.UpdateChecker
import me.rerere.zeroagent.utils.UpdateDownload
import me.rerere.zeroagent.utils.UpdateInfo
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowBuild

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "en-w320dp-h320dp-mdpi")
class MochiUpdateCardScreenshotTest {
    private val compose = createMochiComposeRule()
    @get:Rule val rules = withMochiTestActivity(compose)

    @Test
    fun updateDetailsKeepTheDownloadReachableInAShortWindow() {
        RuntimeEnvironment.setFontScale(1.3f)
        ShadowBuild.setSupportedAbis(arrayOf("arm64-v8a"))
        val version = "999.0.0"
        val assetName = "ZeroAgent-v$version-arm64-v8a.apk"
        val endpoint = "https://updates.invalid/releases/latest"
        val release = UpdateInfo(
            version = version,
            publishedAt = "2026-11-28T00:00:00Z",
            changelog = """
                Updated installation files are kept for another attempt.

                The composer groups media shortcuts and tools by how they are used.

                Search and chat history are available in the sidebar.

                Token statistics open in place with each value on one line.

                The download is listed after these release notes.
            """.trimIndent(),
            downloads = listOf(
                UpdateDownload(
                    name = assetName,
                    url = "https://github.com/zero-hello/zeroagent/releases/download/v$version/$assetName",
                    size = "53.0 MB",
                    sizeBytes = 55_574_528,
                ),
            ),
        )
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            check(request.url.toString() == endpoint)
            Response.Builder()
                .request(request)
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .body(Json.encodeToString(UpdateInfo.serializer(), release).toResponseBody("application/json".toMediaType()))
                .build()
        }.build()
        val checker = runBlocking {
            UpdateChecker(client, this, apiUrl = endpoint, elapsedRealtime = { 0L }).also {
                it.refresh()
                check(it.updateState.value is UiState.Success)
            }
        }

        compose.setContent {
            me.rerere.zeroagent.ui.mochi.AppStyle(isDark = true) {
                CompositionLocalProvider(
                    LocalSettings provides Settings(),
                    LocalToaster provides rememberToasterState(),
                ) {
                    Box(
                        Modifier.widthIn(max = 290.dp).fillMaxSize()
                            .background(AppPalette.colors.surface).padding(horizontal = 12.dp),
                    ) {
                        UpdateCard(checker)
                    }
                }
            }
        }

        val entryText = compose.activity.getString(R.string.update_card_new_version_found, version)
        compose.onNodeWithText(entryText).assertIsDisplayed().performClick()
        compose.onNodeWithText(version).assertIsDisplayed()
        capture("sidebar-update-short-open")
        compose.onNodeWithText(assetName).performScrollTo().assertIsDisplayed()
        capture("sidebar-update-short-scrolled")
    }

    @OptIn(ExperimentalRoborazziApi::class)
    private fun capture(name: String) {
        val output = System.getProperty("zeroagent.screenshot.dir") ?: return
        val target = File(output, "$name.png")
        require(target.isAbsolute) { "Use an absolute screenshot output directory" }
        check(target.parentFile?.let { it.isDirectory || it.mkdirs() } == true)
        captureScreenRoboImage(target.absolutePath)
        check(target.isFile && target.length() > 0) { "No PNG produced at $target" }
    }
}
