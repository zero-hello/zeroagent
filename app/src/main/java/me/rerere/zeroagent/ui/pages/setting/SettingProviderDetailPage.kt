package me.rerere.zeroagent.ui.pages.setting

import me.rerere.zeroagent.ui.motion.MotionVisibility as AnimatedVisibility

import androidx.compose.material3.FilterChip
import androidx.compose.material3.ButtonDefaults

import me.rerere.ai.provider.withCatalogCapabilities

import me.rerere.zeroagent.utils.localizedErrorMessage
import me.rerere.zeroagent.ui.designsystem.ZeroIcons
import me.rerere.zeroagent.ui.designsystem.ZeroMessageBlue
import me.rerere.zeroagent.ui.designsystem.ZeroOnAccentBlue
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import me.rerere.zeroagent.ui.components.ui.ZeroAgentAlertDialog as AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import me.rerere.zeroagent.ui.designsystem.ZeroCapsuleButton as Button
import androidx.compose.material3.Checkbox
import me.rerere.zeroagent.ui.components.ui.ZeroAgentCard as Card
import androidx.compose.material3.FloatingToolbarDefaults.ScreenOffset
import androidx.compose.material3.FloatingToolbarDefaults.floatingToolbarVerticalNestedScroll
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import me.rerere.zeroagent.ui.designsystem.ZeroIconButton as IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import me.rerere.zeroagent.ui.components.ui.ZeroAgentModalBottomSheet as ModalBottomSheet
import androidx.compose.material3.MultiChoiceSegmentedButtonRow
import me.rerere.zeroagent.ui.components.ui.ZeroAgentOutlinedCard as OutlinedCard
import me.rerere.zeroagent.ui.designsystem.ZeroTextField as OutlinedTextField
import me.rerere.zeroagent.ui.components.ui.ZeroAgentScaffold as Scaffold
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import me.rerere.zeroagent.ui.components.ui.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastFilter
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dokar.sonner.ToastType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import me.rerere.ai.provider.BuiltInTools
import me.rerere.ai.provider.Modality
import me.rerere.ai.provider.Model
import me.rerere.ai.provider.ModelAbility
import me.rerere.ai.provider.ModelType
import me.rerere.ai.provider.ProviderManager
import me.rerere.ai.provider.ProviderSetting
import me.rerere.ai.provider.TextGenerationParams
import me.rerere.ai.registry.ModelRegistry
import me.rerere.ai.ui.UIMessage
import me.rerere.zeroagent.R
import me.rerere.zeroagent.ui.components.ai.ModelAbilityTag
import me.rerere.zeroagent.ui.components.ai.ModelModalityTag
import me.rerere.zeroagent.ui.components.ai.ModelSelector
import me.rerere.zeroagent.ui.components.ai.ModelTypeTag
import me.rerere.zeroagent.ui.components.ai.ProviderBalanceText
import me.rerere.zeroagent.ui.components.nav.BackButton
import me.rerere.zeroagent.ui.components.ui.AutoAIIcon
import me.rerere.zeroagent.ui.components.ui.ShareSheet
import me.rerere.zeroagent.ui.components.ui.Tag
import me.rerere.zeroagent.ui.components.ui.TagType
import me.rerere.zeroagent.ui.components.ui.rememberShareSheetState
import me.rerere.zeroagent.ui.context.LocalNavController
import me.rerere.zeroagent.ui.context.LocalToaster
import me.rerere.zeroagent.ui.hooks.useEditState
import me.rerere.zeroagent.ui.pages.assistant.detail.CustomBodies
import me.rerere.zeroagent.ui.pages.assistant.detail.CustomHeaders
import me.rerere.zeroagent.ui.pages.setting.components.ProviderConfigure
import me.rerere.zeroagent.ui.pages.setting.components.LocalModelDownloadContent
import me.rerere.zeroagent.ui.pages.setting.components.CodexProviderConfigure
import me.rerere.zeroagent.ui.pages.setting.components.GeminiProviderConfigure
import me.rerere.zeroagent.ui.pages.setting.components.GrokProviderConfigure
import me.rerere.zeroagent.data.datastore.SettingsStore
import me.rerere.zeroagent.data.datastore.saveVerifiedProvider
import me.rerere.zeroagent.data.provider.ProviderReplyVerifier
import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.ui.platform.LocalView
import me.rerere.zeroagent.ui.display.ZeroHaptic
import me.rerere.zeroagent.ui.display.zeroHaptic
import me.rerere.zeroagent.ui.pages.setting.components.SettingProviderBalanceOption
import me.rerere.zeroagent.data.provider.isUsingDefaultBaseUrl
import me.rerere.zeroagent.data.provider.resetBaseUrlToDefault
import me.rerere.zeroagent.ui.theme.CustomColors
import me.rerere.zeroagent.ui.theme.extendColors
import me.rerere.zeroagent.utils.UiState
import me.rerere.zeroagent.utils.plus
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
import kotlin.uuid.Uuid
import me.rerere.zeroagent.ui.pages.setting.components.ModelPricingPage

@Composable
fun SettingProviderDetailPage(
    id: Uuid,
    vm: SettingVM = koinViewModel(),
    onClose: (() -> Unit)? = null,
) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val navController = LocalNavController.current
    val savedProvider = settings.providers.find { it.id == id } ?: return
    var provider by remember(savedProvider) { mutableStateOf(savedProvider) }
    val stableProvider = provider
    val store = koinInject<SettingsStore>()
    val view = LocalView.current
    val context = LocalContext.current
    val toaster = LocalToaster.current
    var modelPickerRequest by remember(id) { mutableStateOf(0) }
    var verifiedSuggestion by remember(id) { mutableStateOf<Model?>(null) }
    var explicitModel by remember(id) { mutableStateOf<Model?>(null) }
    var verifying by remember(id) { mutableStateOf(false) }
    var credentialsRevision by remember(id) { mutableStateOf(0) }
    var progress by remember(id) { mutableStateOf<ProviderReplyVerifier.Progress?>(null) }
    var result by remember(id) { mutableStateOf<ProviderReplyVerifier.Result?>(null) }
    val manager = koinInject<ProviderManager>()
    val verifier = remember(manager) { ProviderReplyVerifier(manager) }
    val isLocal = stableProvider is ProviderSetting.LiteRtLocal || provider is ProviderSetting.LlamaCppLocal
    val pager = rememberPagerState { if (isLocal) 4 else 3 }
    val scope = rememberCoroutineScope()

    val persistWithoutEnabling = { newProvider: ProviderSetting ->
        vm.updateSettings { current ->
            val oldProvider = current.providers.find { it.id == newProvider.id }
                ?: return@updateSettings current
            val removed = oldProvider.models.map { it.id }.toSet() - newProvider.models.map { it.id }.toSet()
            val replacement = newProvider.models.firstOrNull { it.type == ModelType.CHAT }?.id
            val verified = current.verifiedProviderModels[newProvider.id]
            val unchangedModel = verified != null &&
                oldProvider.models.firstOrNull { it.id == verified.modelId }?.let { previous ->
                    newProvider.models.any { it == previous }
                } == true
            val modelsOnlyChanged = newProvider.copyProvider(models = oldProvider.models) == oldProvider
            val keepVerification = unchangedModel && modelsOnlyChanged
            current.copy(
                providers = current.providers.map {
                    if (it.id == newProvider.id) newProvider.copyProvider(
                        enabled = newProvider.enabled && oldProvider.enabled && keepVerification,
                    ) else it
                },
                chatModelId = if (current.chatModelId in removed) replacement ?: Uuid.NIL else current.chatModelId,
                verifiedProviderModels = if (keepVerification) current.verifiedProviderModels
                    else current.verifiedProviderModels - newProvider.id,
            )
        }
    }
    fun verify(form: ProviderSetting, save: Boolean) {
        if (verifying) return
        val chosen = explicitModel?.let { selected -> form.models.firstOrNull { it.id == selected.id } }
            ?: form.models.firstOrNull(ProviderReplyVerifier::canReply)
        val checkedRevision = credentialsRevision
        verifying = true
        progress = null
        result = null
        scope.launch {
            try {
                val checked = verifier.verify(form, chosen) { progress = it }
                if (checkedRevision != credentialsRevision) return@launch
                result = checked
                view.zeroHaptic(if (checked is ProviderReplyVerifier.Result.Verified) ZeroHaptic.Success else ZeroHaptic.Warning)
                if (save && checked is ProviderReplyVerifier.Result.Verified) {
                    if (chosen == null) {
                        verifiedSuggestion = checked.model
                        modelPickerRequest++
                        pager.animateScrollToPage(1)
                    } else {
                        store.update { it.saveVerifiedProvider(form, checked.model, checked.latencyMs) }
                        toaster.show(context.getString(R.string.provider_reply_success, checked.model.displayName, checked.latencyMs), type = ToastType.Success)
                        if (onClose != null) onClose() else navController.popBackStack()
                    }
                }
            } finally {
                verifying = false
            }
        }
    }
    val onEdit: (ProviderSetting) -> Unit = { edited ->
        if (!verifying) {
            when {
                edited.enabled == provider.enabled -> {
                    if (provider.copyProvider(models = emptyList()) != edited.copyProvider(models = emptyList())) {
                        verifiedSuggestion = null
                    }
                    provider = edited
                    result = null
                }
                edited.enabled -> verify(edited, save = true)
                else -> {
                    provider = edited
                    result = null
                    vm.updateSettings { current -> current.copy(
                        providers = current.providers.map { entry ->
                            if (entry.id == id) entry.copyProvider(enabled = false) else entry
                        },
                        verifiedProviderModels = current.verifiedProviderModels - id,
                    ) }
                }
            }
        }
    }
    val onDelete = {
        vm.updateSettings { current -> current.copy(
            providers = current.providers.filterNot { it.id == id },
            verifiedProviderModels = current.verifiedProviderModels - id,
        ) }
        if (onClose != null) onClose() else navController.popBackStack()
    }

    Scaffold(
        containerColor = CustomColors.topBarColors.containerColor,
        topBar = {
            TopAppBar(
                navigationIcon = {
                    BackButton(onBack = onClose)
                },
                colors = CustomColors.topBarColors,
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AutoAIIcon(provider.name, modifier = Modifier.size(22.dp))
                        Text(text = provider.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                },
                actions = {
                    androidx.compose.material3.Button(
                        enabled = !verifying && provider.name.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = ZeroMessageBlue, contentColor = ZeroOnAccentBlue),
                        onClick = { verify(provider.copyProvider(name = provider.name.trim()), save = true) },
                    ) { Text(stringResource(R.string.provider_reply_save)) }
                }
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)) {
            val tabs = buildList {
                add(R.string.provider_reply_basics)
                add(R.string.setting_provider_page_models)
                add(R.string.setting_provider_page_advanced_settings)
                if (isLocal) add(R.string.zeroagent8_download_models)
            }
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                tabs.forEachIndexed { index, label ->
                    SegmentedButton(
                        selected = pager.currentPage == index,
                        onClick = { scope.launch { pager.animateScrollToPage(index) } },
                        shape = SegmentedButtonDefaults.itemShape(index, tabs.size),
                        icon = {},
                    ) {
                        Text(stringResource(label), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            ProviderReplyStatus(verifying, progress, result)
            HorizontalPager(state = pager, modifier = Modifier.weight(1f)) { page ->
                when (page) {
                    0 -> {
                        SettingProviderConfigPage(
                            provider = provider,
                            onEdit = if (stableProvider is ProviderSetting.Codex ||
                                stableProvider is ProviderSetting.Grok || stableProvider is ProviderSetting.GeminiOAuth
                            ) persistWithoutEnabling else onEdit,
                            onDelete = onDelete,
                            onTest = { verify(it, save = false) },
                            onSave = { verify(it, save = true) },
                            verifying = verifying,
                            onOAuthChanged = {
                                credentialsRevision++
                                result = null
                                vm.updateSettings { current -> current.copy(
                                    providers = current.providers.map { entry ->
                                        if (entry.id == id) entry.copyProvider(enabled = false) else entry
                                    },
                                    verifiedProviderModels = current.verifiedProviderModels - id,
                                ) }
                            },
                        )
                    }

                    1 -> {
                        Column {
                            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (verifiedSuggestion != null && provider.models.none(ProviderReplyVerifier::canReply)) {
                                    Text(stringResource(R.string.zero_provider_select_after_probe), Modifier.padding(vertical = 8.dp))
                                }
                                provider.models.filter { ProviderReplyVerifier.canReply(it) }.forEach { model ->
                                    FilterChip(selected = explicitModel?.id == model.id, onClick = { explicitModel = model },
                                        label = { Text(model.displayName) })
                                }
                            }
                            Box(Modifier.weight(1f)) {
                                SettingProviderModelPage(provider = provider, onEdit = onEdit, openRequest = modelPickerRequest, suggested = verifiedSuggestion)
                            }
                        }
                    }

                    3 -> Column(
                        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) { LocalModelDownloadContent(provider) }
                    2 -> {
                        SettingProviderAdvancedPage(
                            provider = provider,
                            onEdit = onEdit
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun ProviderReplyStatus(
    verifying: Boolean,
    progress: ProviderReplyVerifier.Progress?,
    result: ProviderReplyVerifier.Result?,
) {
    val context = LocalContext.current
    val noStatus = stringResource(R.string.provider_reply_no_http)
    val noModels = stringResource(R.string.provider_reply_no_models)
    fun reason(diagnostic: ProviderReplyVerifier.Diagnostic): String =
        "${diagnostic.httpStatus?.let { "HTTP $it" } ?: noStatus} · ${diagnostic.reason}"
    when {
        verifying -> {
            val message = if (progress == null) stringResource(R.string.provider_reply_discovering)
                else stringResource(R.string.provider_reply_progress, progress.index, progress.total, progress.modelId)
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                progress?.previous?.let { previous ->
                    Text(
                        stringResource(R.string.provider_reply_retry, previous.modelId),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Text(message)
            }
        }
        result is ProviderReplyVerifier.Result.Verified -> Text(
            stringResource(R.string.provider_reply_success, result.model.displayName, result.latencyMs),
            Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
        result is ProviderReplyVerifier.Result.Failed -> {
            val report = buildList {
                result.discovery?.let { add(reason(it)) }
                result.attempts.forEach { add("${it.modelId} · ${reason(it.diagnostic)}") }
                if (isEmpty()) add(noModels)
            }.joinToString("\n")
            Column(Modifier.fillMaxWidth().heightIn(max = 192.dp).verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp)) {
                me.rerere.zeroagent.ui.designsystem.ZeroInlineBanner(message = report, error = true)
                TextButton(onClick = {
                    context.getSystemService(ClipboardManager::class.java)
                        .setPrimaryClip(ClipData.newPlainText("ZeroAgent", report))
                }) { Text(stringResource(R.string.provider_reply_copy)) }
            }
        }
    }
}

@Composable
private fun SettingProviderModelPage(
    provider: ProviderSetting,
    onEdit: (ProviderSetting) -> Unit,
    openRequest: Int,
    suggested: Model?,
) {
    var handledRequest by rememberSaveable { mutableStateOf(0) }
    ModelList(
        providerSetting = provider,
        onUpdateProvider = onEdit,
        openPicker = openRequest > handledRequest,
        onPickerOpened = { handledRequest = openRequest },
        suggested = suggested,
    )
}

@Composable
private fun SettingProviderAdvancedPage(
    provider: ProviderSetting,
    onEdit: (ProviderSetting) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (provider is ProviderSetting.Google) {
            me.rerere.zeroagent.ui.pages.setting.components.GeminiSafetyControls(provider.safetySettings) {
                onEdit(provider.copy(safetySettings = it))
            }
            me.rerere.zeroagent.ui.pages.setting.components.ProviderVertexSettings(provider, onEdit)
        }
        CustomHeaders(
            headers = provider.customHeaders,
            onUpdate = { headers ->
                onEdit(provider.copyProvider(customHeaders = headers))
            }
        )
    }
}

@Composable
private fun ModelList(
    providerSetting: ProviderSetting,
    onUpdateProvider: (ProviderSetting) -> Unit,
    openPicker: Boolean = false,
    onPickerOpened: () -> Unit = {},
    suggested: Model? = null,
) {
    val context = LocalContext.current
    val providerManager = koinInject<ProviderManager>()
    val verifier = remember(providerManager) { ProviderReplyVerifier(providerManager) }
    var refreshCount by remember(providerSetting.id) { mutableStateOf(0) }
    val catalog by produceState(ProviderModelCatalog(), providerSetting.copyProvider(models = emptyList()), refreshCount) {
        value = ProviderModelCatalog()
        value = try {
            ProviderModelCatalog(
                models = verifier.refresh(providerSetting)
                    .sortedBy { it.modelId },
                loading = false,
            )
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            val diagnostic = verifier.diagnose(providerSetting, null, error)
            ProviderModelCatalog(loading = false, error = listOfNotNull(
                diagnostic.httpStatus?.let { "HTTP $it" }, diagnostic.reason,
            ).joinToString(" · "))
        }
    }
    var expanded by rememberSaveable { mutableStateOf(true) }
    var showBatchDelete by rememberSaveable(providerSetting.id.toString()) { mutableStateOf(false) }
    if (showBatchDelete) {
        DeleteProviderModelsDialog(
            models = providerSetting.models,
            onDismiss = { showBatchDelete = false },
            onDelete = { ids ->
                onUpdateProvider(providerSetting.models.filter { it.id in ids }.fold(providerSetting) { provider, model ->
                    provider.delModel(model)
                })
                showBatchDelete = false
            },
        )
    }
    val lazyListState = rememberLazyListState()
    val reorderableLazyListState = rememberReorderableLazyListState(lazyListState) { from, to ->
        onUpdateProvider(providerSetting.moveMove(from.index, to.index))
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .floatingToolbarVerticalNestedScroll(
                    expanded = expanded,
                    onExpand = { expanded = true },
                    onCollapse = { expanded = false },
                ),
            contentPadding = PaddingValues(16.dp) + PaddingValues(bottom = 128.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            state = lazyListState
        ) {
            catalog.error?.let { error ->
                item(key = "provider-model-catalog-error") {
                    Column {
                        me.rerere.zeroagent.ui.designsystem.ZeroInlineBanner(
                            message = error,
                            modifier = Modifier.fillMaxWidth(),
                            error = true,
                        )
                        TextButton(onClick = {
                            context.getSystemService(ClipboardManager::class.java)
                                .setPrimaryClip(ClipData.newPlainText("ZeroAgent", error))
                        }) { Text(stringResource(R.string.provider_reply_copy)) }
                    }
                }
            }
            if (providerSetting.models.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillParentMaxHeight(0.8f)
                            .fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = stringResource(R.string.setting_provider_page_no_models),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = stringResource(R.string.setting_provider_page_add_models_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                        )
                    }
                }
            } else {
                items(providerSetting.models, key = { it.id }) { item ->
                    ReorderableItem(
                        state = reorderableLazyListState,
                        key = item.id
                    ) { isDragging ->
                        ModelCard(
                            model = item,
                            onDelete = {
                                onUpdateProvider(providerSetting.delModel(item))
                            },
                            onEdit = { editedModel ->
                                onUpdateProvider(providerSetting.editModel(editedModel))
                            },
                            parentProvider = providerSetting,
                            modifier = Modifier
                                .longPressDraggableHandle()
                                .graphicsLayer {
                                    if (isDragging) {
                                        scaleX = 1.05f
                                        scaleY = 1.05f
                                    } else {
                                        scaleX = 1f
                                        scaleY = 1f
                                    }
                                },
                        )
                    }
                }
            }
        }
        HorizontalFloatingToolbar(
            expanded = expanded,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .offset(y = -ScreenOffset),
        ) {
            if (providerSetting.models.isNotEmpty() && providerSetting !is ProviderSetting.AICore) {
                IconButton(onClick = { showBatchDelete = true }) {
                    Icon(ZeroIcons.Trash, stringResource(R.string.batch_delete_models))
                }
            }
            AddModelButton(
                catalog = if (suggested == null || catalog.models.any { it.modelId == suggested.modelId }) catalog
                    else catalog.copy(models = listOf(suggested) + catalog.models),
                onReloadCatalog = { refreshCount++ },
                selectedModels = providerSetting.models,
                onAddModel = {
                    onUpdateProvider(providerSetting.addModel(it))
                },
                onRemoveModel = {
                    onUpdateProvider(providerSetting.delModel(it))
                },
                expanded = expanded,
                parentProvider = providerSetting,
                onUpdateProvider = onUpdateProvider,
                openPicker = openPicker,
                onPickerOpened = onPickerOpened,
            )
        }
    }
}

@Composable
private fun DeleteProviderModelsDialog(
    models: List<Model>,
    onDismiss: () -> Unit,
    onDelete: (Set<Uuid>) -> Unit,
) {
    var selection by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    val selected = models.mapNotNull { model -> model.id.takeIf { it.toString() in selection } }.toSet()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.batch_delete_models)) },
        text = {
            Column {
                Text(stringResource(R.string.batch_delete_models_description))
                TextButton(onClick = {
                    selection = if (selected.size == models.size) arrayListOf()
                    else ArrayList(models.map { it.id.toString() })
                }) {
                    Text(stringResource(if (selected.size == models.size) R.string.batch_delete_clear else R.string.batch_delete_all))
                }
                LazyColumn(Modifier.heightIn(max = 320.dp)) {
                    items(models, key = { it.id.toString() }) { model ->
                        val checked = model.id in selected
                        Row(
                            modifier = Modifier.fillMaxWidth()
                                .toggleable(value = checked, role = Role.Checkbox) { select ->
                                    val key = model.id.toString()
                                    selection = ArrayList(if (select) selection + key else selection - key)
                                }.padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(checked = checked, onCheckedChange = null)
                            Text(model.displayName.ifBlank { model.modelId }, Modifier.padding(start = 12.dp))
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = selected.isNotEmpty(), onClick = { onDelete(selected) }) {
                Text(stringResource(R.string.batch_delete_models_count, selected.size))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun ModelSettingsForm(
    model: Model,
    onModelChange: (Model) -> Unit,
    isEdit: Boolean,
    parentProvider: ProviderSetting? = null
) {
    val pagerState = rememberPagerState { 4 }
    val scope = rememberCoroutineScope()

    fun setModelId(id: String) {
        val inputModality = ModelRegistry.MODEL_INPUT_MODALITIES.getData(id)
        val outputModality = ModelRegistry.MODEL_OUTPUT_MODALITIES.getData(id)
        val abilities = ModelRegistry.MODEL_ABILITIES.getData(id)
        onModelChange(
            model.copy(
                modelId = id,
                displayName = id,
                inputModalities = inputModality,
                outputModalities = outputModality,
                abilities = abilities
            ).withCatalogCapabilities()
        )
    }

    Column {
        SecondaryTabRow(
            selectedTabIndex = pagerState.currentPage,
            containerColor = Color.Transparent,
        ) {
            Tab(
                selected = pagerState.currentPage == 0,
                onClick = {
                    scope.launch {
                        pagerState.animateScrollToPage(0)
                    }
                },
                text = { Text(stringResource(R.string.setting_provider_page_basic_settings)) }
            )
            Tab(
                selected = pagerState.currentPage == 1,
                onClick = {
                    scope.launch {
                        pagerState.animateScrollToPage(1)
                    }
                },
                text = { Text(stringResource(R.string.setting_provider_page_advanced_settings)) }
            )
            Tab(
                selected = pagerState.currentPage == 2,
                onClick = {
                    scope.launch {
                        pagerState.animateScrollToPage(2)
                    }
                },
                text = { Text(stringResource(R.string.setting_page_built_in_tools)) }
            )
            Tab(
                selected = pagerState.currentPage == 3,
                onClick = {
                    scope.launch {
                        pagerState.animateScrollToPage(3)
                    }
                },
                text = { Text(stringResource(R.string.setting_provider_page_pricing)) }
            )
        }

        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxWidth()
        ) { page ->
            when (page) {
                0 -> {
                    // 基本设置页面
                    Column(
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(vertical = 16.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        OutlinedTextField(
                            value = model.modelId,
                            onValueChange = {
                                if (!isEdit) {
                                    setModelId(it.trim())
                                }
                            },
                            label = { Text(stringResource(R.string.setting_provider_page_model_id)) },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = {
                                if (!isEdit) {
                                    Text(stringResource(R.string.setting_provider_page_model_id_placeholder))
                                }
                            },
                            enabled = !isEdit
                        )

                        OutlinedTextField(
                            value = model.displayName,
                            onValueChange = {
                                onModelChange(model.copy(displayName = it))
                            },
                            label = { Text(stringResource(if (isEdit) R.string.setting_provider_page_model_name else R.string.setting_provider_page_model_display_name)) },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = {
                                if (!isEdit) {
                                    Text(stringResource(R.string.setting_provider_page_model_display_name_placeholder))
                                }
                            }
                        )

                        ModelTypeSelector(
                            selectedType = model.type,
                            onTypeSelected = {
                                onModelChange(model.copy(type = it))
                            }
                        )

                        ModelModalitySelector(
                            model = model,
                            inputModalities = model.inputModalities,
                            onUpdateInputModalities = {
                                onModelChange(model.copy(inputModalities = it))
                            },
                            outputModalities = model.outputModalities,
                            onUpdateOutputModalities = {
                                onModelChange(model.copy(outputModalities = it))
                            }
                        )

                        if (model.type == ModelType.CHAT || (model.type == ModelType.IMAGE && model.modelId.startsWith("gemini", true))) {
                            me.rerere.zeroagent.ui.pages.setting.components.ModelGenerationControls(model, model.providerOverwrite ?: parentProvider, onModelChange)
                            ModalAbilitySelector(
                                modelId = model.modelId,
                                abilities = model.abilities,
                                onUpdateAbilities = {
                                    onModelChange(model.copy(abilities = it))
                                }
                            )
                        }
                    }
                }

                1 -> {
                    // 高级设置页面
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        ProviderOverrideSettings(
                            providerOverride = model.providerOverwrite,
                            onUpdateProviderOverride = { providerOverride ->
                                onModelChange(model.copy(providerOverwrite = providerOverride))
                            },
                            parentProvider = parentProvider
                        )

                        CustomHeaders(
                            headers = model.customHeaders,
                            onUpdate = { headers ->
                                onModelChange(model.copy(customHeaders = headers))
                            }
                        )

                        CustomBodies(
                            customBodies = model.customBodies,
                            onUpdate = { bodies ->
                                onModelChange(model.copy(customBodies = bodies))
                            }
                        )
                    }
                }

                2 -> {
                    // 内置工具页面
                    BuiltInToolsSettings(
                        tools = model.tools,
                        onUpdateTools = { tools ->
                            onModelChange(model.copy(tools = tools))
                        }
                    )
                }

                3 -> {
                    // 价格页面
                    ModelPricingPage(
                        model = model,
                        onModelChange = onModelChange
                    )
                }
            }
        }
    }
}

@Composable
private fun AddModelButton(
    catalog: ProviderModelCatalog,
    onReloadCatalog: () -> Unit,
    selectedModels: List<Model>,
    expanded: Boolean,
    onAddModel: (Model) -> Unit,
    onRemoveModel: (Model) -> Unit,
    parentProvider: ProviderSetting,
    onUpdateProvider: (ProviderSetting) -> Unit,
    openPicker: Boolean,
    onPickerOpened: () -> Unit,
) {
    val dialogState = useEditState<Model> {
        onAddModel(it.copy(displayName = it.displayName.trim()))
    }
    val scope = rememberCoroutineScope()

    Row(
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ModelPicker(
            catalog = catalog,
            onReload = onReloadCatalog,
            selectedModels = selectedModels,
            openPicker = openPicker,
            onPickerOpened = onPickerOpened,
            onModelSelected = { model ->
                onAddModel(model.enrichCapabilities())
            },
            onModelDeselected = { model ->
                onRemoveModel(model)
            },
            onAllModelSelected = {
                onUpdateProvider(
                    parentProvider.copyProvider(
                        models = parentProvider.models + it.filter { model ->
                            parentProvider.models.none { existing -> existing.modelId == model.modelId }
                        }.map { model -> model.enrichCapabilities() }
                    )
                )
            },
            onAllModelDeselected = { filteredModels ->
                onUpdateProvider(
                    parentProvider.copyProvider(
                        models = parentProvider.models.filter { model ->
                            filteredModels.none { filtered -> filtered.modelId == model.modelId }
                        }
                    )
                )
            }
        )

        Button(
            onClick = {
                dialogState.open(Model())
            }
        ) {
            Row(
                modifier = Modifier,
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    ZeroIcons.Add,
                    contentDescription = stringResource(R.string.setting_provider_page_add_model)
                )
                AnimatedVisibility(expanded) {
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(
                        stringResource(R.string.setting_provider_page_add_new_model),
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }
        }
    }

    if (dialogState.isEditing) {
        dialogState.currentState?.let { modelState ->
            val sheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden, enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded))
            ModalBottomSheet(
                onDismissRequest = {
                    dialogState.dismiss()
                },
                sheetState = sheetState,
                sheetGesturesEnabled = false,
                dragHandle = {
                    IconButton(
                        onClick = {
                            scope.launch {
                                sheetState.hide()
                                dialogState.dismiss()
                            }
                        }
                    ) {
                        Icon(ZeroIcons.Down, null)
                    }
                }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(0.95f)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = stringResource(R.string.setting_provider_page_add_model),
                        style = MaterialTheme.typography.titleLarge
                    )
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        ModelSettingsForm(
                            model = modelState,
                            onModelChange = { dialogState.currentState = it },
                            isEdit = false,
                            parentProvider = parentProvider
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    ) {
                        TextButton(
                            shapes = ButtonDefaults.shapes(), onClick = {
                                dialogState.dismiss()
                            },
                        ) {
                            Text(stringResource(R.string.cancel))
                        }
                        TextButton(
                            shapes = ButtonDefaults.shapes(), onClick = {
                                if (modelState.modelId.isNotBlank() && modelState.displayName.isNotBlank()) {
                                    dialogState.confirm()
                                }
                            },
                        ) {
                            Text(stringResource(R.string.setting_provider_page_add))
                        }
                    }
                }
            }
        }
    }
}

internal data class ProviderModelCatalog(
    val models: List<Model> = emptyList(),
    val loading: Boolean = true,
    val error: String? = null,
)

@Composable
internal fun ModelPicker(
    catalog: ProviderModelCatalog,
    onReload: () -> Unit,
    selectedModels: List<Model>,
    onModelSelected: (Model) -> Unit,
    onModelDeselected: (Model) -> Unit,
    onAllModelSelected: (List<Model>) -> Unit,
    onAllModelDeselected: (List<Model>) -> Unit,
    openPicker: Boolean = false,
    onPickerOpened: () -> Unit = {},
) {
    val models = catalog.models
    var showModal by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(openPicker) {
        if (openPicker) {
            showModal = true
            onPickerOpened()
        }
    }
    if (showModal) {
        ModalBottomSheet(
            onDismissRequest = { showModal = false },
            sheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden, enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)),
        ) {
            var filterText by remember { mutableStateOf("") }
            val filterKeywords = filterText.split(" ").filter { it.isNotBlank() }
            val filteredModels = models.fastFilter {
                if (filterKeywords.isEmpty()) {
                    true
                } else {
                    filterKeywords.all { keyword ->
                        it.modelId.contains(keyword, ignoreCase = true) ||
                            it.displayName.contains(keyword, ignoreCase = true)
                    }
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.9f)
                    .padding(8.dp)
                    .imePadding(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // 标题栏和添加所有按钮
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.setting_provider_page_available_models),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f),
                    )

                    val unselectedCount = filteredModels.count { model ->
                        selectedModels.none { it.modelId == model.modelId }
                    }

                    if (filteredModels.isNotEmpty()) TextButton(
                        shapes = ButtonDefaults.shapes(), onClick = {
                            if (unselectedCount > 0) {
                                onAllModelSelected(filteredModels)
                            } else {
                                onAllModelDeselected(filteredModels)
                            }
                        },
                    ) {
                        Text(
                            if (unselectedCount > 0) stringResource(
                                R.string.setting_provider_page_select_all,
                                unselectedCount
                            ) else stringResource(R.string.setting_provider_page_deselect_models)
                        )
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(8.dp),
                ) {
                    if (filteredModels.isEmpty()) {
                        item(key = "provider-catalog-empty") {
                            when {
                                catalog.loading -> me.rerere.zeroagent.ui.designsystem.ZeroInlineBanner(
                                    message = stringResource(R.string.provider_catalog_loading),
                                    modifier = Modifier.fillMaxWidth(),
                                    busy = true,
                                )
                                else -> me.rerere.zeroagent.ui.designsystem.ZeroEmptyState(
                                    title = stringResource(
                                        when {
                                            catalog.error != null -> R.string.provider_catalog_failed
                                            models.isEmpty() -> R.string.provider_catalog_empty
                                            else -> R.string.provider_catalog_no_match
                                        }
                                    ),
                                    detail = catalog.error ?: if (models.isEmpty()) {
                                        stringResource(R.string.provider_catalog_check_settings)
                                    } else null,
                                ) {
                                    if (models.isEmpty()) {
                                        TextButton(onClick = onReload) {
                                            Text(stringResource(R.string.provider_catalog_reload))
                                        }
                                    }
                                }
                            }
                        }
                    }
                    items(filteredModels, key = { it.id }) {
                        Card {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(
                                    8.dp
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(8.dp),
                            ) {
                                AutoAIIcon(
                                    it.modelId,
                                    Modifier.size(32.dp)
                                )
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(
                                        4.dp
                                    ),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text(
                                        text = it.modelId,
                                        style = MaterialTheme.typography.titleSmall,
                                    )

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        val modelMeta = remember(it) { it.enrichCapabilities() }
                                        ModelModalityTag(
                                            model = modelMeta,
                                        )
                                        ModelAbilityTag(
                                            model = modelMeta,
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = {
                                        if (selectedModels.any { model -> model.modelId == it.modelId }) {
                                            // 从selectedModels中计算出要删除的model，因为删除需要id匹配，而不是ModelId
                                            onModelDeselected(selectedModels.firstOrNull { model -> model.modelId == it.modelId }
                                                ?: it)
                                        } else {
                                            onModelSelected(it)
                                        }
                                    }
                                ) {
                                    if (selectedModels.any { model -> model.modelId == it.modelId }) {
                                        Icon(ZeroIcons.Close, stringResource(R.string.delete))
                                    } else {
                                        Icon(ZeroIcons.Add, stringResource(R.string.add))
                                    }
                                }
                            }
                        }
                    }
                }
                if (models.isNotEmpty()) {
                    OutlinedTextField(
                        value = filterText,
                        onValueChange = {
                            filterText = it
                        },
                        label = { Text(stringResource(R.string.setting_provider_page_filter_placeholder)) },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = {
                            Text(stringResource(R.string.setting_provider_page_filter_example))
                        },
                    )
                }
            }
        }
    }
    BadgedBox(
        badge = {
            if (models.isNotEmpty()) {
                Badge {
                    Text(models.size.toString())
                }
            }
        }
    ) {
        IconButton(
            onClick = {
                showModal = true
            }
        ) {
            Icon(ZeroIcons.Box, stringResource(R.string.setting_provider_page_available_models))
        }
    }
}

@Composable
private fun ModelTypeSelector(
    selectedType: ModelType,
    onTypeSelected: (ModelType) -> Unit
) {
    Text(
        stringResource(R.string.setting_provider_page_model_type),
        style = MaterialTheme.typography.titleSmall
    )
    SingleChoiceSegmentedButtonRow(
        modifier = Modifier.fillMaxWidth()
    ) {
        ModelType.entries.forEachIndexed { index, type ->
            SegmentedButton(
                shape = SegmentedButtonDefaults.itemShape(index, ModelType.entries.size),
                label = {
                    Text(
                        text = stringResource(
                            when (type) {
                                ModelType.CHAT -> R.string.setting_provider_page_chat_model
                                ModelType.EMBEDDING -> R.string.setting_provider_page_embedding_model
                                ModelType.IMAGE -> R.string.setting_provider_page_image_model
                                ModelType.VIDEO -> R.string.setting_provider_page_video_model
                            }
                        )
                    )
                },
                selected = selectedType == type,
                onClick = { onTypeSelected(type) }
            )
        }
    }
}

@Composable
private fun ModelModalitySelector(
    model: Model,
    inputModalities: List<Modality>,
    onUpdateInputModalities: (List<Modality>) -> Unit,
    outputModalities: List<Modality>,
    onUpdateOutputModalities: (List<Modality>) -> Unit
) {
    if (model.type == ModelType.CHAT) {
        Text(
            stringResource(R.string.setting_provider_page_input_modality),
            style = MaterialTheme.typography.titleSmall
        )
        MultiChoiceSegmentedButtonRow(
            modifier = Modifier.fillMaxWidth(),
        ) {
            Modality.entries.forEachIndexed { index, modality ->
                SegmentedButton(
                    checked = modality in inputModalities,
                    shape = SegmentedButtonDefaults.itemShape(index, Modality.entries.size),
                    onCheckedChange = {
                        if (it) {
                            onUpdateInputModalities(inputModalities + modality)
                        } else {
                            onUpdateInputModalities(inputModalities - modality)
                        }
                    }
                ) {
                    Text(
                        text = stringResource(
                            when (modality) {
                                Modality.TEXT -> R.string.setting_provider_page_text
                                Modality.IMAGE -> R.string.setting_provider_page_image
                                Modality.AUDIO -> R.string.setting_provider_page_audio
                                Modality.VIDEO -> R.string.setting_provider_page_video
                            }
                        )
                    )
                }
            }
        }

        Text(
            stringResource(R.string.setting_provider_page_output_modality),
            style = MaterialTheme.typography.titleSmall
        )
        MultiChoiceSegmentedButtonRow(
            modifier = Modifier.fillMaxWidth(),
        ) {
            Modality.entries.forEachIndexed { index, modality ->
                SegmentedButton(
                    checked = modality in outputModalities,
                    shape = SegmentedButtonDefaults.itemShape(index, Modality.entries.size),
                    onCheckedChange = {
                        if (it) {
                            onUpdateOutputModalities(outputModalities + modality)
                        } else {
                            onUpdateOutputModalities(outputModalities - modality)
                        }
                    }
                ) {
                    Text(
                        text = stringResource(
                            when (modality) {
                                Modality.TEXT -> R.string.setting_provider_page_text
                                Modality.IMAGE -> R.string.setting_provider_page_image
                                Modality.AUDIO -> R.string.setting_provider_page_audio
                                Modality.VIDEO -> R.string.setting_provider_page_video
                            }
                        )
                    )
                }
            }
        }
    }
}

@Composable
fun ModalAbilitySelector(
    modelId: String,
    abilities: List<ModelAbility>,
    onUpdateAbilities: (List<ModelAbility>) -> Unit
) {
    // A model id the built-in registry has never heard of gets Tool assumed for it (see
    // ModelRegistry.MODEL_ABILITIES), so this row has to say that out loud — otherwise the one
    // setting that decides whether the model is sent any tools at all is a guess the user cannot
    // see.
    val registryKnowsModel = remember(modelId) { ModelRegistry.hasEntryFor(modelId) }
    Text(
        stringResource(R.string.setting_provider_page_abilities),
        style = MaterialTheme.typography.titleSmall
    )
    MultiChoiceSegmentedButtonRow(
        modifier = Modifier.fillMaxWidth(),
    ) {
        ModelAbility.entries.forEachIndexed { index, ability ->
            SegmentedButton(
                checked = ability in abilities,
                shape = SegmentedButtonDefaults.itemShape(index, ModelAbility.entries.size),
                onCheckedChange = {
                    if (it) {
                        onUpdateAbilities(abilities + ability)
                    } else {
                        onUpdateAbilities(abilities - ability)
                    }
                },
                label = {
                    Text(
                        text = stringResource(
                            when (ability) {
                                ModelAbility.TOOL -> R.string.setting_provider_page_tool
                                ModelAbility.REASONING -> R.string.setting_provider_page_reasoning
                            }
                        )
                    )
                }
            )
        }
    }

    // What turning Tool off actually does is invisible from here, and so is the assumption made
    // for an unrecognised id. Either one leaves the user with a model that "just doesn't use
    // tools", so both get said.
    if (ModelAbility.TOOL !in abilities) {
        Text(
            text = stringResource(R.string.setting_provider_page_abilities_tool_off_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (!registryKnowsModel) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(R.string.setting_provider_page_abilities_unknown_model_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                TextButton(shapes = ButtonDefaults.shapes(), onClick = { onUpdateAbilities(abilities + ModelAbility.TOOL) }) {
                    Text(stringResource(R.string.setting_provider_page_abilities_assume_tool))
                }
            }
        }
    } else if (!registryKnowsModel) {
        Text(
            text = stringResource(R.string.setting_provider_page_abilities_assumed_tool_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
internal fun ModelCard(
    model: Model,
    modifier: Modifier = Modifier,
    onDelete: () -> Unit,
    onEdit: (Model) -> Unit,
    parentProvider: ProviderSetting
) {
    val dialogState = useEditState<Model> {
        onEdit(it.copy(displayName = it.displayName.trim()))
    }
    var confirmDelete by remember(model.id) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.local_llm_delete_confirm_title)) },
            text = { Text(model.displayName) },
            confirmButton = {
                TextButton(shapes = ButtonDefaults.shapes(), onClick = {
                    confirmDelete = false
                    onDelete()
                }) { Text(stringResource(R.string.confirm_delete)) }
            },
            dismissButton = {
                TextButton(shapes = ButtonDefaults.shapes(), onClick = { confirmDelete = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    if (dialogState.isEditing) {
        dialogState.currentState?.let { editingModel ->
            val sheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden, enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded))
            ModalBottomSheet(
                onDismissRequest = {
                    dialogState.dismiss()
                },
                sheetState = sheetState,
                sheetGesturesEnabled = false,
                dragHandle = null,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(0.95f)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        IconButton(
                            onClick = {
                                scope.launch {
                                    sheetState.hide()
                                    dialogState.dismiss()
                                }
                            },
                            modifier = Modifier.align(Alignment.CenterStart)
                        ) {
                            Icon(ZeroIcons.Close, null)
                        }
                        Text(
                            text = stringResource(R.string.setting_provider_page_edit_model),
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.align(Alignment.Center),
                        )
                    }
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        ModelSettingsForm(
                            model = editingModel,
                            onModelChange = { dialogState.currentState = it },
                            isEdit = true,
                            parentProvider = parentProvider
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    ) {
                        TextButton(
                            shapes = ButtonDefaults.shapes(), onClick = {
                                dialogState.dismiss()
                            },
                        ) {
                            Text(stringResource(R.string.cancel))
                        }
                        TextButton(
                            shapes = ButtonDefaults.shapes(), onClick = {
                                if (editingModel.displayName.isNotBlank()) {
                                    dialogState.confirm()
                                }
                            },
                        ) {
                            Text(stringResource(R.string.confirm))
                        }
                    }
                }
            }
        }
    }

    OutlinedCard(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = MaterialTheme.shapes.small,
            ) {
                AutoAIIcon(
                    name = model.modelId,
                    modifier = Modifier.size(36.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = model.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (model.providerOverwrite != null) {
                        Tag(type = TagType.INFO) {
                            Text(
                                model.providerOverwrite?.javaClass?.simpleName ?: model.providerOverwrite?.name
                                ?: "ProviderOverwrite"
                            )
                        }
                    }
                    ModelTypeTag(model = model)
                    ModelModalityTag(model = model)
                    ModelAbilityTag(model = model)
                }
            }

            // Edit button
            IconButton(
                onClick = {
                    dialogState.open(model.copy())
                }
            ) {
                Icon(ZeroIcons.Tools, stringResource(R.string.accessibility_edit_model))
            }
            IconButton(onClick = { confirmDelete = true }) {
                Icon(ZeroIcons.Trash, stringResource(R.string.chat_page_delete))
            }
        }
    }
}

@Composable
private fun BuiltInToolsSettings(
    tools: Set<BuiltInTools>,
    onUpdateTools: (Set<BuiltInTools>) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = stringResource(R.string.setting_page_built_in_tools),
            style = MaterialTheme.typography.titleMedium
        )

        Text(
            text = stringResource(R.string.setting_page_built_in_tools_desc),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        val availableTools = listOf(
            BuiltInTools.Search to Pair(
                stringResource(R.string.setting_page_built_in_tools_search),
                stringResource(R.string.setting_page_built_in_tools_search_desc)
            ),
            BuiltInTools.UrlContext to Pair(
                stringResource(R.string.setting_page_built_in_tools_url_context),
                stringResource(R.string.setting_page_built_in_tools_url_context_desc)
            ),
            BuiltInTools.ImageGeneration to Pair(
                stringResource(R.string.setting_page_built_in_tools_image_generation),
                stringResource(R.string.setting_page_built_in_tools_image_generation_desc)
            )
        )

        availableTools.forEach { (tool, info) ->
            val (title, description) = info
            Card(
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = tool in tools,
                        onCheckedChange = { checked ->
                            if (checked) {
                                onUpdateTools(tools + tool)
                            } else {
                                onUpdateTools(tools - tool)
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ProviderOverrideSettings(
    providerOverride: ProviderSetting?,
    onUpdateProviderOverride: (ProviderSetting?) -> Unit,
    parentProvider: ProviderSetting?
) {
    var showProviderConfig by remember { mutableStateOf(false) }
    var editingProvider by remember { mutableStateOf<ProviderSetting?>(null) }

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = stringResource(R.string.setting_provider_page_provider_override),
            style = MaterialTheme.typography.titleSmall
        )

        Text(
            text = stringResource(R.string.setting_provider_page_provider_override_desc),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (providerOverride != null) {
            OutlinedCard(
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AutoAIIcon(
                            providerOverride.name,
                            modifier = Modifier.size(24.dp)
                        )
                        Text(
                            text = "${providerOverride.name} (Override)",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                editingProvider = providerOverride
                                showProviderConfig = true
                            }
                        ) {
                            Icon(ZeroIcons.Tools, contentDescription = stringResource(R.string.accessibility_edit_override))
                        }
                        IconButton(
                            onClick = {
                                onUpdateProviderOverride(null)
                            }
                        ) {
                            Icon(ZeroIcons.Close, contentDescription = stringResource(R.string.accessibility_remove_override))
                        }
                    }
                }
            }
        } else {
            Button(
                onClick = {
                    editingProvider = parentProvider?.copyProvider(
                        id = Uuid.random(),
                        builtIn = false,
                        models = emptyList(), // 这里必须设置为空，不然会导致循环依赖JSON
                        description = {},
                    )
                    showProviderConfig = true
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(ZeroIcons.Add, contentDescription = null)
                Spacer(modifier = Modifier.size(8.dp))
                Text(stringResource(R.string.setting_provider_page_add_provider_override))
            }
        }

        // Provider configuration modal
        val currentEditingProvider = editingProvider
        if (showProviderConfig && currentEditingProvider != null) {
            ModalBottomSheet(
                onDismissRequest = {
                    showProviderConfig = false
                    editingProvider = null
                },
                sheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden, enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded))
            ) {
                var internalProvider by remember(currentEditingProvider) { mutableStateOf(currentEditingProvider) }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(0.9f)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = stringResource(R.string.setting_provider_page_configure_provider_override),
                        style = MaterialTheme.typography.titleLarge,
                    )

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        ProviderConfigure(
                            provider = internalProvider,
                            onEdit = { internalProvider = it }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    ) {
                        TextButton(
                            shapes = ButtonDefaults.shapes(), onClick = {
                                showProviderConfig = false
                                editingProvider = null
                            },
                        ) {
                            Text(stringResource(R.string.cancel))
                        }
                        TextButton(
                            shapes = ButtonDefaults.shapes(), onClick = {
                                onUpdateProviderOverride(internalProvider.copyProvider(name = internalProvider.name.trim()))
                                showProviderConfig = false
                                editingProvider = null
                            },
                        ) {
                            Text(stringResource(R.string.setting_provider_page_save))
                        }
                    }
                }
            }
        }
    }
}

/**
 * Prefer capabilities auto-detected at fetch time (OpenRouter's /models populates
 * supportedParameters, modalities, abilities and the IMAGE model type); only fall back to
 * the static ModelRegistry lookup for providers that return bare model ids. Without this,
 * the registry lookup clobbered OpenRouter's detected image/tool/reasoning capabilities.
 */
private fun Model.enrichCapabilities(): Model =
    if (supportedParameters.isNotEmpty()) {
        this
    } else {
        copy(
            inputModalities = ModelRegistry.MODEL_INPUT_MODALITIES.getData(modelId),
            outputModalities = ModelRegistry.MODEL_OUTPUT_MODALITIES.getData(modelId),
            abilities = (ModelRegistry.MODEL_ABILITIES.getData(modelId) + abilities +
                if (supportedReasoningEfforts.isNotEmpty()) listOf(ModelAbility.REASONING) else emptyList()).distinct(),
        )
    }
