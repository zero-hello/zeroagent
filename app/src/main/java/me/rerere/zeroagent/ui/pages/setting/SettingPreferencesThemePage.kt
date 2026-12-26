package me.rerere.zeroagent.ui.pages.setting

import ui.feice.mochi.navigation.MochiTitleBar
import ui.feice.mochi.effect.glass.LocalMochiBackdrop
import me.rerere.zeroagent.ui.mochi.ChoiceSegments
import me.rerere.zeroagent.ui.mochi.displayTier

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.text.style.TextOverflow
import me.rerere.zeroagent.ui.mochi.RouteScaffold as Scaffold
import me.rerere.zeroagent.ui.components.ui.Switch
import androidx.compose.material3.Text
import android.os.Build
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.rerere.zeroagent.ui.display.supportsWaterHdr
import me.rerere.zeroagent.ui.hooks.rememberColorMode
import me.rerere.zeroagent.ui.theme.ColorMode
import org.koin.androidx.compose.koinViewModel
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import me.rerere.zeroagent.R
import me.rerere.zeroagent.ui.components.nav.BackButton
import me.rerere.zeroagent.ui.components.ui.CardGroup
import me.rerere.zeroagent.ui.mochi.rememberZeroAppearance
import me.rerere.zeroagent.ui.mochi.AppPalette

@Composable
fun SettingPreferencesThemePage(vm: SettingVM = koinViewModel()) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val displaySettings = settings.displaySetting
    var colorMode by rememberColorMode()
    val display = LocalView.current.display
    val hz = supportedPanelRate(display?.mode?.refreshRate, display?.refreshRate)
    val sdk = Build.VERSION.SDK_INT
    val supportsHdr = display.supportsWaterHdr()
    androidx.compose.runtime.LaunchedEffect(supportsHdr, displaySettings.hdrEffectsEnabled) {
        if (display != null && !supportsHdr && displaySettings.hdrEffectsEnabled) vm.updateSettings { current ->
            current.copy(displaySetting = current.displaySetting.copy(hdrEffectsEnabled = false))
        }
    }
    val appearance = rememberZeroAppearance()

    val colors = AppPalette.colors
    val preferences = rememberLazyListState()
        Scaffold(
            topBar = {


                MochiTitleBar(
                    title = stringResource(R.string.zero_appearance_glass),
                    backdrop = LocalMochiBackdrop.current,
                    navigationIcon = {
                        BackButton()
                    },
                )
            },
            containerColor = colors.background
        ) { contentPadding ->
            LazyColumn(
                state = preferences,


                modifier = Modifier.fillMaxSize().padding(contentPadding).padding(top = 8.dp).clipToBounds(),
                contentPadding = PaddingValues(start = 8.dp, end = 8.dp, bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item("appearance-preferences") {
                    CardGroup(
                        modifier = Modifier.padding(horizontal = 8.dp),
                    ) {
                        item(
                            headlineContent = { Text(stringResource(R.string.zero_material_enabled)) },
                            supportingContent = {
                                val status = stringResource(R.string.zero_material_display_status, displayTier(sdk), hz ?: 0f)
                        Text(if (hz != null) status else status.substringBefore("·").trim(),
                            maxLines = 1, softWrap = false, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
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
                                val ratio = if (Build.VERSION.SDK_INT >= 34 && supportsHdr && display?.isHdrSdrRatioAvailable == true) display.hdrSdrRatio else null
                                Text(if (ratio == null) stringResource(R.string.zero_hdr_unavailable)
                                    else stringResource(R.string.zero_hdr_display_ratio, ratio))
                            },
                            trailingContent = {
                                Switch(enabled = supportsHdr, checked = supportsHdr && displaySettings.hdrEffectsEnabled, onCheckedChange = { enabled ->
                                    vm.updateSettings { current ->
                                        current.copy(displaySetting = current.displaySetting.copy(hdrEffectsEnabled = enabled))
                                    }
                                })
                            },
                        )
                        item(
                            headlineContent = { Text(stringResource(R.string.zero_glass_dynamic_accent)) },
                            trailingContent = {
                                Switch(checked = settings.dynamicColor, onCheckedChange = { enabled ->
                                    vm.updateSettings { current -> current.copy(dynamicColor = enabled) }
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
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(stringResource(R.string.setting_page_preferences_theme), color = colors.textPrimary)
                        ChoiceSegments(
                            items = listOf(
                                ColorMode.DARK to stringResource(R.string.zero_slate_dusk),
                                ColorMode.LIGHT to stringResource(R.string.zero_mist_light),
                            ),
                            selected = colorMode,
                            onSelected = { colorMode = it },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
}

internal fun supportedPanelRate(mode: Float?, reported: Float?): Float? =
    listOfNotNull(mode, reported).firstOrNull { it.isFinite() && it in 1f..360f }
