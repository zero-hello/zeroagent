package me.rerere.zeroagent.ui.pages.setting

import me.rerere.zeroagent.ui.designsystem.glass.LocalZeroGlassSettings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.text.style.TextOverflow
import me.rerere.zeroagent.ui.components.ui.ZeroAgentScaffold as Scaffold
import me.rerere.zeroagent.ui.components.ui.Switch
import androidx.compose.material3.Text
import android.os.Build
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import io.github.neoruaa.glasmio.ui.GlasmioSegmentedControl
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberCanvasBackdrop
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.rerere.zeroagent.ui.theme.LocalGlassIntensityAdjustment
import me.rerere.zeroagent.ui.designsystem.glass.ZeroGlassCustomizer
import me.rerere.zeroagent.ui.designsystem.glass.zeroGlassTier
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
import me.rerere.zeroagent.ui.designsystem.rememberZeroAppearance
import me.rerere.zeroagent.ui.designsystem.ZeroTheme

@Composable
fun SettingPreferencesThemePage(vm: SettingVM = koinViewModel()) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val displaySettings = settings.displaySetting
    var liveAmount by LocalGlassIntensityAdjustment.current ?: remember(displaySettings.glassIntensity) {
        mutableFloatStateOf(displaySettings.glassIntensity)
    }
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

    val colors = ZeroTheme.colors
    val preferences = rememberLazyListState()
    CompositionLocalProvider(LocalZeroGlassSettings provides LocalZeroGlassSettings.current.copy(amount = liveAmount)) {
        Scaffold(
            topBar = {
                // A compact header keeps the 400 dp viewport and its adjustment within reach.
                // A collapsing scrollBehavior would consume the preview's pre-scroll events.
                CenterAlignedTopAppBar(
                    expandedHeight = 56.dp,
                    title = {
                        Text(
                            stringResource(R.string.zero_appearance_glass),
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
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
                state = preferences,
                // Bound the scrolling viewport itself. Content padding alone lets the
                // preview and its foreground slots travel underneath the title.
                modifier = Modifier.fillMaxSize().padding(contentPadding).padding(top = 8.dp).clipToBounds(),
                contentPadding = PaddingValues(start = 8.dp, end = 8.dp, bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item("material-preview") {
                    androidx.compose.foundation.layout.Box(Modifier.padding(horizontal = 8.dp)) {
                        ZeroGlassCustomizer(
                            value = liveAmount,
                            outerList = preferences,
                            onValueChange = { liveAmount = it },
                            onValueChangeFinished = { amount ->
                                vm.updateSettings { current ->
                                    current.copy(displaySetting = current.displaySetting.copy(glassIntensity = amount))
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
                                val status = stringResource(R.string.zero_material_display_status, zeroGlassTier(sdk).number, hz ?: 0f)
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
                        GlasmioSegmentedControl(
                            items = listOf(
                                ColorMode.DARK to stringResource(R.string.zero_slate_dusk),
                                ColorMode.LIGHT to stringResource(R.string.zero_mist_light),
                            ),
                            selected = colorMode,
                            onSelected = { colorMode = it },
                            modifier = Modifier.fillMaxWidth(),
                            height = 44.dp,
                            backdrop = rememberCanvasBackdrop(colors.background),
                            deferSelection = true,
                        )
                    }
                }
            }
        }
    }
}

internal fun supportedPanelRate(mode: Float?, reported: Float?): Float? =
    listOfNotNull(mode, reported).firstOrNull { it.isFinite() && it in 1f..360f }
