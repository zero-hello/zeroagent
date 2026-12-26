package me.rerere.zeroagent.ui.mochiui

import android.app.Application
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import java.io.File
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import me.rerere.zeroagent.R
import me.rerere.zeroagent.Screen
import me.rerere.zeroagent.ui.context.LocalNavController
import me.rerere.zeroagent.ui.context.Navigator
import me.rerere.zeroagent.ui.mochi.AppPalette
import me.rerere.zeroagent.ui.pages.setting.doctor.AppRouteKey
import me.rerere.zeroagent.ui.pages.setting.doctor.DoctorCategory
import me.rerere.zeroagent.ui.pages.setting.doctor.DoctorCheck
import me.rerere.zeroagent.ui.pages.setting.doctor.DoctorChecks
import me.rerere.zeroagent.ui.pages.setting.doctor.DoctorScreen
import me.rerere.zeroagent.ui.pages.setting.doctor.DoctorViewModel
import me.rerere.zeroagent.ui.pages.setting.doctor.FixAction
import me.rerere.zeroagent.ui.pages.setting.doctor.Severity
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import sun.misc.Unsafe

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(
    application = Application::class,
    sdk = [35],
    qualifiers = "zh-rTW-w393dp-h800dp-mdpi",
)
class MochiDoctorScreenshotTest {
    private val compose = createMochiComposeRule()
    @get:Rule val rules = withMochiTestActivity(compose)

    @Test
    fun doctorReportDark() = renderDoctor(dark = true, "settings-doctor-dark")

    @Test
    @Config(qualifiers = "zh-rTW-w320dp-h560dp-mdpi")
    fun doctorReportCompactLight() = renderDoctor(dark = false, "settings-doctor-compact-light")

    @OptIn(ExperimentalRoborazziApi::class)
    private fun renderDoctor(dark: Boolean, outputName: String) {
        val app = compose.activity.application
        val factory = viewModelFactory {
            initializer { DoctorViewModel(app, inactiveChecks()).also { it.viewModelScope.cancel() } }
        }
        val vm = ViewModelProvider.create(compose.activity, factory)[DoctorViewModel::class]
        compose.setContent {
            val navigator = remember { Navigator(mutableListOf(Screen.Setting, Screen.SettingDoctor)) }
            me.rerere.zeroagent.ui.mochi.AppStyle(isDark = dark) {
                CompositionLocalProvider(LocalNavController provides navigator) {
                    DoctorScreen(vm)
                }
            }
        }
        compose.onNodeWithText(compose.activity.getString(R.string.setting_page_doctor)).assertIsDisplayed()
        compose.runOnIdle { seedResults(vm) }
        check(vm.state.value.results.any { it.id == "fixture.permission" })
        compose.onNodeWithText(compose.activity.getString(R.string.setting_page_doctor_run_again)).assertIsDisplayed()
        val result = compose.onNodeWithText(FIXTURE_FIRST_LABEL)
        if (!result.isDisplayed()) {
            compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText(FIXTURE_FIRST_LABEL))
        }
        result.assertIsDisplayed()
        val directory = System.getProperty("zeroagent.screenshot.dir") ?: return
        val target = File(directory, "$outputName.png")
        require(target.isAbsolute) { "Use an absolute screenshot output directory" }
        check(target.parentFile?.let { it.isDirectory || it.mkdirs() } == true)
        captureScreenRoboImage(target.absolutePath)
        check(target.isFile && target.length() > 0) { "No PNG produced at $target" }
    }

    private fun inactiveChecks(): DoctorChecks {
        // This screenshot only renders stored results. Leave all checker fields uninitialized
        // so the ViewModel's startup work cannot reach device checks or DNS.
        val field = Unsafe::class.java.getDeclaredField("theUnsafe").apply { isAccessible = true }
        return (field.get(null) as Unsafe).allocateInstance(DoctorChecks::class.java) as DoctorChecks
    }

    private fun seedResults(vm: DoctorViewModel) {
        val field = DoctorViewModel::class.java.getDeclaredField("mutable").apply { isAccessible = true }
        @Suppress("UNCHECKED_CAST")
        val state = field.get(vm) as MutableStateFlow<DoctorViewModel.State>
        state.value = DoctorViewModel.State(
            results = listOf(
                DoctorCheck("fixture.permission", DoctorCategory.Permissions, FIXTURE_FIRST_LABEL,
                    "已允許顯示通知。", Severity.OK),
                DoctorCheck("fixture.provider", DoctorCategory.Network, "模型供應商",
                    "尚未設定模型供應商。", Severity.WARN,
                    FixAction.OpenAppRoute("前往設定", AppRouteKey.SettingProvider)),
                DoctorCheck("fixture.storage", DoctorCategory.Database, "裝置儲存空間",
                    "尚有 12 GB 可用空間。", Severity.INFO),
                DoctorCheck("fixture.service", DoctorCategory.Services, "選用服務",
                    "服務未啟用。", Severity.FAIL),
            ),
            lastRunAtMs = 1_790_000_000_000L,
        )
    }
}

private const val FIXTURE_FIRST_LABEL = "通知權限"
