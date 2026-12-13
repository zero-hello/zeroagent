package me.rerere.zeroagent.ui.pages.setting

import me.rerere.zeroagent.ui.designsystem.glass.LocalZeroGlassSettings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.LargeFlexibleTopAppBar
import me.rerere.zeroagent.ui.components.ui.ZeroAgentScaffold as Scaffold
import me.rerere.zeroagent.ui.components.ui.Switch
import androidx.compose.material3.Text
import android.os.Build
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.RadioButton
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.rerere.zeroagent.Screen
import me.rerere.zeroagent.ui.context.LocalNavController
import me.rerere.zeroagent.ui.designsystem.glass.ZeroGlassCustomizer
import me.rerere.zeroagent.ui.designsystem.glass.zeroGlassTier
import me.rerere.zeroagent.ui.display.supportsZeroHdr
import me.rerere.zeroagent.ui.hooks.rememberColorMode
import me.rerere.zeroagent.ui.theme.ColorMode
import org.koin.androidx.compose.koinViewModel
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import me.rerere.zeroagent.R
import me.rerere.zeroagent.ui.components.nav.BackButton
import me.rerere.zeroagent.ui.components.ui.CardGroup
import me.rerere.zeroagent.ui.designsystem.rememberZeroAppearance
import me.rerere.zeroagent.ui.designsystem.ZeroTheme
import me.rerere.zeroagent.utils.plus

@Composable
fun SettingPreferencesThemePage(vm: SettingVM = koinViewModel()) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val displaySettings = settings.displaySetting
    var liveAmount by remember(displaySettings.glassTranslucency) {
        mutableFloatStateOf(displaySettings.glassTranslucency)
    }
    var colorMode by rememberColorMode()
    val nav = LocalNavController.current
    val display = LocalView.current.display
    val sdk = Build.VERSION.SDK_INT
    val supportsHdr = supportsZeroHdr(sdk, display?.isHdr == true)
    val appearance = rememberZeroAppearance()

    val colors = ZeroTheme.colors
    CompositionLocalProvider(LocalZeroGlassSettings provides LocalZeroGlassSettings.current.copy(amount = liveAmount)) {
        Scaffold(
            topBar = {
                LargeFlexibleTopAppBar(
                    title = {
                        Text(stringResource(R.string.zero_appearance_glass), color = colors.textPrimary)
                    },
                    navigationIcon = {
                        BackButton()
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = colors.background,
                        titleContentColor = colors.textPrimary,
                        navigationIconContentColor = colors.textPrimary,
                    )
                )
            },
            containerColor = colors.background
        ) { contentPadding ->
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = contentPadding + PaddingValues(8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item("material-preview") {
                    androidx.compose.foundation.layout.Box(Modifier.padding(horizontal = 8.dp)) {
                        ZeroGlassCustomizer(
                            value = liveAmount,
                            onValueChange = { liveAmount = it },
                            onValueChangeFinished = { amount ->
                                vm.updateSettings { current ->
                                    current.copy(displaySetting = current.displaySetting.copy(glassTranslucency = amount))
                                }
                            },
                        )
                    }
                }
                item("appearance-preferences") {
                    CardGroup(
                        modifier = Modifier.padding(horizontal = 8.dp),
                    ) {
                        item(
                            headlineContent = { Text(stringResource(R.string.zero_material_enabled)) },
                            supportingContent = {
                                Text(stringResource(R.string.zero_material_display_status, zeroGlassTier(sdk).number, display?.refreshRate ?: 0f))
                            },
                            trailingContent = {
                                Switch(checked = displaySettings.glassEnabled, onCheckedChange = { enabled ->
                                    vm.updateSettings { current ->
                                        current.copy(displaySetting = current.displaySetting.copy(glassEnabled = enabled))
                                    }
                                })
                            },
                        )
                        item(
                            headlineContent = { Text(stringResource(R.string.zero_hdr_effects)) },
                            supportingContent = {
                                val ratio = if (supportsHdr && sdk >= 34) display?.hdrSdrRatio else null
                                Text(if (ratio == null) stringResource(R.string.zero_hdr_unavailable)
                                    else stringResource(R.string.zero_hdr_display_ratio, ratio))
                            },
                            trailingContent = {
                                Switch(checked = displaySettings.hdrEffectsEnabled, onCheckedChange = { enabled ->
                                    vm.updateSettings { current ->
                                        current.copy(displaySetting = current.displaySetting.copy(hdrEffectsEnabled = enabled))
                                    }
                                })
                            },
                        )
                        item(
                            headlineContent = { Text(stringResource(R.string.zero_v6_sound)) },
                            trailingContent = {
                                Switch(
                                    checked = appearance.soundEnabled,
                                    onCheckedChange = appearance::updateSoundPreference,
                                )
                            },
                        )
                    }
                }
                item("theme") {
                    CardGroup(
                        modifier = Modifier.padding(horizontal = 8.dp).selectableGroup(),
                        title = { Text(stringResource(R.string.setting_page_preferences_theme)) },
                    ) {
                        listOf(ColorMode.DARK to R.string.zero_slate_dusk, ColorMode.LIGHT to R.string.zero_mist_light).forEach { (mode, label) ->
                            item(
                                headlineContent = { Text(stringResource(label)) },
                                trailingContent = { RadioButton(selected = colorMode == mode, onClick = { colorMode = mode }) },
                            )
                        }
                    }
                }
                item("launcher-icon") {
                    CardGroup(modifier = Modifier.padding(horizontal = 8.dp)) {
                        item(
                            headlineContent = { Text(stringResource(R.string.agent_hub_app_icon)) },
                            onClick = { nav.navigate(Screen.SettingLauncherIcon) { launchSingleTop = true } },
                        )
                    }
                }
            }
        }
    }
}
