package me.rerere.zeroagent.ui.pages.setting

import ui.feice.mochi.basic.MochiRadioButton
import ui.feice.mochi.navigation.MochiTitleBar
import ui.feice.mochi.effect.glass.LocalMochiBackdrop
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiButtonDefaults
import ui.feice.mochi.list.MochiListRow
import me.rerere.zeroagent.ui.mochi.AnchoredActions

import me.rerere.zeroagent.ui.mochi.AppPalette






import me.rerere.zeroagent.ui.mochi.ZeroIcons
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import ui.feice.mochi.basic.MochiButton as Button
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.BottomSheetDefaults
import me.rerere.zeroagent.ui.mochi.ContentCard as Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import ui.feice.mochi.basic.MochiIconButton as IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import me.rerere.zeroagent.ui.mochi.ContentSheet as ModalBottomSheet
import me.rerere.zeroagent.ui.mochi.RouteScaffold as Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.rerere.zeroagent.R
import me.rerere.zeroagent.data.datastore.DEFAULT_SYSTEM_TTS_ID
import me.rerere.zeroagent.data.datastore.Settings
import me.rerere.zeroagent.ui.components.nav.BackButton
import me.rerere.zeroagent.ui.components.ui.AutoAIIcon
import me.rerere.zeroagent.ui.components.ui.Tag
import me.rerere.zeroagent.ui.components.ui.TagType
import me.rerere.zeroagent.ui.context.LocalTTSState
import me.rerere.zeroagent.ui.pages.setting.components.TTSProviderConfigure
import me.rerere.zeroagent.ui.theme.CustomColors
import me.rerere.zeroagent.utils.plus
import me.rerere.tts.provider.TTSProviderSetting
import org.koin.androidx.compose.koinViewModel
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState


@Composable
fun SettingSpeechPage(vm: SettingVM = koinViewModel()) {
    val settings by vm.settings.collectAsState()
    var tab by remember { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf<TTSProviderSetting?>(null) }
    Scaffold(hasDock = true, topBar = {
        MochiTitleBar(
            title = stringResource(R.string.zeroagent11_speech_services),
            backdrop = LocalMochiBackdrop.current,
            navigationIcon = { BackButton() },
            actions = {
                if (tab == 1) AddTTSProviderButton { provider ->
                    vm.updateSettings { current -> current.copy(ttsProviders = current.ttsProviders + provider,
                        selectedTTSProviderId = current.selectedTTSProviderId ?: provider.id) }
                }
            },
        )
    }, bottomBar = {
        me.rerere.zeroagent.ui.mochi.PageDock(tab, { tab = it },
            stringResource(R.string.zeroagent11_voice_conversation) to io.github.neoruaa.glasmio.icons.SfSymbol.Microphone,
            stringResource(R.string.zeroagent11_read_aloud) to io.github.neoruaa.glasmio.icons.SfSymbol.Waveform,
        )
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(top = padding.calculateTopPadding())) {
            if (tab == 0) {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = padding.calculateBottomPadding()).padding(vertical = 16.dp)) {
                    val voiceContext = androidx.compose.ui.platform.LocalContext.current
                    var filter by remember { mutableStateOf(me.rerere.zeroagent.data.voice.Rambler.enabled(voiceContext)) }
                    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_remove_filler_words_in_rambler), style = MaterialTheme.typography.titleMedium)
                            Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_skip_filler_words_such_as_um_and), style = MaterialTheme.typography.bodySmall)
                        }
                        me.rerere.zeroagent.ui.components.ui.Switch(checked = filter, onCheckedChange = {
                            filter = it
                            me.rerere.zeroagent.data.voice.Rambler.setEnabled(voiceContext, it)
                        })
                    }
                    me.rerere.zeroagent.ui.pages.setting.components.VoiceConversationSettings(settings) { transform -> vm.updateSettings(transform) }
                }
            } else {
                TTSProviderList(settings, vm::updateSettings, onEdit = { editing = it }, modifier = Modifier.weight(1f), bottom = padding.calculateBottomPadding())
            }
        }
    }
    editing?.let { initial ->
        var current by remember(initial.id) { mutableStateOf(initial) }
        ModalBottomSheet(onDismissRequest = { editing = null }, sheetState = ui.feice.mochi.basic.rememberMochiSheetState(detents = listOf(ui.feice.mochi.basic.MochiSheetDetent.Large))) {
            Column(Modifier.fillMaxWidth().fillMaxHeight(.85f).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                TTSProviderConfigure(setting = current, onValueChange = { current = it }, modifier = Modifier.weight(1f))
                Button(onClick = { vm.updateSettings { state -> state.copy(ttsProviders = state.ttsProviders.map { if (it.id == current.id) current else it }) }; editing = null }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.zeroagent11_save)) }
            }
        }
    }
}

@Composable
private fun TTSProviderList(
    settings: Settings,
    onUpdateSettings: (Settings) -> Unit,
    onEdit: (TTSProviderSetting) -> Unit,
    modifier: Modifier = Modifier, bottom: androidx.compose.ui.unit.Dp = 0.dp
) {
    val lazyListState = rememberLazyListState()
    val reorderableState = rememberReorderableLazyListState(lazyListState) { from, to ->
        val newProviders = settings.ttsProviders.toMutableList().apply {
            add(to.index, removeAt(from.index))
        }
        onUpdateSettings(settings.copy(ttsProviders = newProviders))
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 16.dp + bottom),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        state = lazyListState
    ) {
        items(settings.ttsProviders, key = { it.id }) { provider ->
            ReorderableItem(
                state = reorderableState,
                key = provider.id
            ) { isDragging ->
                TTSProviderItem(
                    modifier = Modifier
                        .scale(if (isDragging) 0.95f else 1f)
                        .fillMaxWidth(),
                    provider = provider,
                    dragHandle = {
                        val haptic = LocalHapticFeedback.current
                        IconButton(
                            onClick = {},
                            modifier = Modifier
                                .longPressDraggableHandle(
                                    onDragStarted = {
                                        haptic.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
                                    },
                                    onDragStopped = {
                                        haptic.performHapticFeedback(HapticFeedbackType.GestureEnd)
                                    }
                                )
                        ) {
                            Icon(
                                imageVector = ZeroIcons.Sort,
                                contentDescription = null
                            )
                        }
                    },
                    isSelected = settings.selectedTTSProviderId == provider.id,
                    onSelect = {
                        onUpdateSettings(settings.copy(selectedTTSProviderId = provider.id))
                    },
                    onEdit = {
                        onEdit(provider)
                    },
                    onDelete = {
                        val newProviders = settings.ttsProviders - provider
                        val newSelectedId =
                            if (settings.selectedTTSProviderId == provider.id) DEFAULT_SYSTEM_TTS_ID else settings.selectedTTSProviderId
                        onUpdateSettings(
                            settings.copy(
                                ttsProviders = newProviders,
                                selectedTTSProviderId = newSelectedId
                            )
                        )
                    }
                )
            }
        }
    }
}


@Composable
private fun AddTTSProviderButton(onAdd: (TTSProviderSetting) -> Unit) {
    var showBottomSheet by remember { mutableStateOf(false) }
    var currentProvider: TTSProviderSetting by remember { mutableStateOf(TTSProviderSetting.SystemTTS()) }

    IconButton(
        onClick = {
            currentProvider = TTSProviderSetting.SystemTTS()
            showBottomSheet = true
        }
    ) {
        Icon(ZeroIcons.Add, stringResource(R.string.setting_tts_page_add_provider_content_description))
    }

    if (showBottomSheet) {
        val bottomSheetState = ui.feice.mochi.basic.rememberMochiSheetState(detents = listOf(ui.feice.mochi.basic.MochiSheetDetent.Large))
        ModalBottomSheet(
            onDismissRequest = {
                showBottomSheet = false
            },
            sheetState = bottomSheetState,
            dragHandle = {
                BottomSheetDefaults.DragHandle()
            }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .fillMaxHeight(0.8f),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = stringResource(R.string.setting_tts_page_add_provider),
                    style = MaterialTheme.typography.headlineSmall
                )

                TTSProviderConfigure(
                    setting = currentProvider,
                    onValueChange = { newState ->
                        currentProvider = newState
                    },
                    modifier = Modifier.weight(1f)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MochiButton(
                        onClick = {
                            showBottomSheet = false
                        },
                        modifier = Modifier.weight(1f),
                        style = MochiButtonStyle.Tonal,
                        minHeight = MochiButtonDefaults.IconSizeSmall,
                        contentPadding = MochiButtonDefaults.BarContentPadding,
                    ) {
                        Text(stringResource(R.string.cancel))
                    }

                    MochiButton(
                        onClick = {
                            onAdd(currentProvider)
                            showBottomSheet = false
                        },
                        modifier = Modifier.weight(1f),
                        style = MochiButtonStyle.Tonal,
                        minHeight = MochiButtonDefaults.IconSizeSmall,
                        contentPadding = MochiButtonDefaults.BarContentPadding,
                    ) {
                        Text(stringResource(R.string.setting_tts_page_add))
                    }
                }
            }
        }
    }
}


@Composable
private fun TTSProviderItem(
    provider: TTSProviderSetting,
    modifier: Modifier = Modifier,
    isSelected: Boolean = false,
    dragHandle: @Composable () -> Unit,
    onSelect: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    var showDropdownMenu by remember { mutableStateOf(false) }
    val tts = LocalTTSState.current
    val isSpeaking by tts.isSpeaking.collectAsState()
    val isAvailable by tts.isAvailable.collectAsState()

    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                CustomColors.listItemColors.containerColor
            }
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AutoAIIcon(
                    name = provider.name.ifEmpty { stringResource(R.string.setting_tts_page_default_name) },
                    modifier = Modifier.size(32.dp)
                )

                Column(
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = provider.name.ifEmpty { stringResource(R.string.setting_tts_page_default_name) },
                        style = MaterialTheme.typography.titleMedium,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )

                    Text(
                        text = when (provider) {
                            is TTSProviderSetting.OpenAI -> stringResource(R.string.setting_tts_page_provider_openai)
                            is TTSProviderSetting.Gemini -> stringResource(R.string.setting_tts_page_provider_gemini)
                            is TTSProviderSetting.MiniMax -> "MiniMax"
                            is TTSProviderSetting.SystemTTS -> stringResource(R.string.setting_tts_page_provider_system)
                            is TTSProviderSetting.Qwen -> "Qwen"
                            is TTSProviderSetting.Groq -> "Groq"
                            is TTSProviderSetting.XAI -> "xAI"
                            is TTSProviderSetting.MiMo -> "MiMo"
                            is TTSProviderSetting.Step -> "Step"
                            is TTSProviderSetting.ElevenLabs -> "ElevenLabs"
                            is TTSProviderSetting.FishAudio -> "Fish Audio"
                            is TTSProviderSetting.Volcengine -> "Volcengine"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                MochiRadioButton(
                    selected = isSelected,
                    onClick = onSelect
                )

                dragHandle()
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // 状态标签
                if (isSelected) {
                    Tag(type = TagType.SUCCESS) {
                        Text(stringResource(R.string.setting_tts_page_selected))
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                // TTS测试播放按钮
                if (isSelected && isAvailable) {
                    val testText = stringResource(R.string.setting_tts_page_test_text)
                    IconButton(
                        onClick = {
                            if (!isSpeaking) {
                                tts.speak(testText)
                            } else {
                                tts.stop()
                            }
                        }
                    ) {
                        Icon(
                            imageVector = if (isSpeaking) ZeroIcons.Stop else ZeroIcons.Volume,
                            contentDescription = if (isSpeaking) stringResource(R.string.stop) else stringResource(R.string.test_tts),
                            tint = if (isSpeaking) MaterialTheme.colorScheme.error else LocalContentColor.current
                        )
                    }
                }

                AnchoredActions(
                    expanded = showDropdownMenu,
                    onExpandedChange = { showDropdownMenu = it },
                    anchor = { toggle ->
                        IconButton(
                            onClick = { toggle() }
                        ) {
                            Icon(
                                imageVector = ZeroIcons.Tools,
                                contentDescription = stringResource(R.string.setting_tts_page_more_options_content_description)
                            )
                        }
                    },
                ) { _, _ ->
                        MochiListRow(
                            title = stringResource(R.string.edit),
                            onClick = {
                                showDropdownMenu = false
                                onEdit()
                            },
                            leading = {
                                Icon(ZeroIcons.Edit, contentDescription = null)
                            },
                        )
                        MochiListRow(
                            title = stringResource(R.string.delete),
                            onClick = {
                                showDropdownMenu = false
                                onDelete()
                            },
                            leading = {
                                Icon(ZeroIcons.Trash, contentDescription = null)
                            },
                            enabled = provider.id != DEFAULT_SYSTEM_TTS_ID,
                            destructive = true,
                        )
                    }
            }
        }
    }
}

