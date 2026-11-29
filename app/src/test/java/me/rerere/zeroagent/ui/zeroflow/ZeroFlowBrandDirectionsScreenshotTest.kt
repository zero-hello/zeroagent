package me.rerere.zeroagent.ui.zeroflow

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import java.io.File
import me.rerere.zeroagent.R
import me.rerere.zeroagent.ui.designsystem.ZeroAnimatedSwitch
import me.rerere.zeroagent.ui.designsystem.ZeroTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "zh-rTW-w393dp-h700dp-mdpi")
class ZeroFlowBrandDirectionsScreenshotTest {
    private val compose = createZeroFlowComposeRule()
    @get:Rule val rules = withZeroFlowTestActivity(compose)

    @Test fun inlineStatus() = render("inline")
    @Test fun trailingStatus() = render("trailing")
    @Test fun stackedStatus() = render("stacked")

    @OptIn(ExperimentalRoborazziApi::class)
    private fun render(direction: String) {
        val output = System.getProperty("zeroagent.screenshot.dir") ?: return
        compose.setContent {
            ZeroTheme.Provide(isDark = true) {
                Column(
                    Modifier.fillMaxSize().background(ZeroTheme.colors.background).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(stringResource(R.string.setting_provider_page_title), style = MaterialTheme.typography.titleLarge)
                    ProviderSample("OpenAI", true, 52, direction)
                    ProviderSample("Gemini", false, 12, direction)
                    Text(stringResource(R.string.setting_page_preferences_theme), style = MaterialTheme.typography.titleLarge)
                    if (direction == "inline") {
                        ThemeSample(grouped = true, soundFirst = false)
                    } else {
                        ThemeSample(grouped = false, soundFirst = direction == "stacked")
                    }
                }
            }
        }
        val target = File(output, "brand-exploration-$direction.png")
        check(target.parentFile?.let { it.isDirectory || it.mkdirs() } == true)
        captureScreenRoboImage(target.absolutePath)
        check(target.isFile && target.length() > 0)
    }

    @Composable
    private fun ProviderSample(provider: String, enabled: Boolean, count: Int, direction: String) {
        val color = if (enabled) Color(0xFF4ADE80) else Color(0xFFF87171)
        val fill = if (enabled) Color(0xFF16A34A) else Color(0xFFDC2626)
        val status = stringResource(if (enabled) R.string.setting_provider_page_enabled else R.string.setting_provider_page_disabled)
        val models = stringResource(R.string.setting_provider_page_model_count, count)
        Row(
            Modifier.fillMaxWidth().background(ZeroTheme.colors.surface, RoundedCornerShape(14.dp)).padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(provider, style = MaterialTheme.typography.titleMedium)
                val modelLabel: @Composable () -> Unit = {
                    Text(models, color = ZeroTheme.colors.textSecondary, style = MaterialTheme.typography.labelSmall)
                }
                when (direction) {
                    "inline" -> Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        StatusSample(status, color, fill)
                        modelLabel()
                    }
                    "stacked" -> {
                        StatusSample(status, color, fill)
                        modelLabel()
                    }
                    else -> modelLabel()
                }
            }
            if (direction == "trailing") StatusSample(status, color, fill)
        }
    }

    @Composable
    private fun StatusSample(label: String, ink: Color, fill: Color) {
        Text(
            label,
            modifier = Modifier.background(fill.copy(alpha = .18f), RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 2.dp),
            color = ink,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
        )
    }

    @Composable
    private fun ThemeSample(grouped: Boolean, soundFirst: Boolean) {
        val shape = RoundedCornerShape(14.dp)
        val rowModifier = Modifier.fillMaxWidth().background(ZeroTheme.colors.surface, shape).padding(12.dp)
        val mode: @Composable () -> Unit = {
            Row(rowModifier, horizontalArrangement = Arrangement.SpaceBetween) {
                Text(stringResource(R.string.setting_page_color_mode))
                Text(stringResource(R.string.setting_page_color_mode_system), color = ZeroTheme.colors.textSecondary)
            }
        }
        val sound: @Composable () -> Unit = {
            Row(rowModifier, verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.zero_v6_sound), Modifier.weight(1f))
                ZeroAnimatedSwitch(true, {})
            }
        }
        if (grouped) {
            Box(Modifier.background(ZeroTheme.colors.surface, shape)) {
                Column { mode(); sound() }
            }
        } else if (soundFirst) {
            sound()
            mode()
        } else {
            mode()
            sound()
        }
    }
}
