package me.rerere.zeroagent.ui.pages.setting

import ui.feice.mochi.shape.MochiCapsule
import app.zeroagent.mochi.mochiRoundedShape

import ui.feice.mochi.navigation.MochiTitleBar
import ui.feice.mochi.effect.glass.LocalMochiBackdrop
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiButtonDefaults

import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics

import me.rerere.zeroagent.data.datastore.SettingsStore
import org.koin.compose.koinInject
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope

import android.net.Uri
import me.rerere.zeroagent.ui.mochi.ZeroIcons
import me.rerere.zeroagent.ui.pages.setting.components.ProviderRequirement
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import me.rerere.zeroagent.ui.mochi.ActionDialog as AlertDialog
import ui.feice.mochi.basic.MochiButton as Button
import me.rerere.zeroagent.ui.mochi.ContentCard as Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import ui.feice.mochi.basic.MochiIconButton as IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import me.rerere.zeroagent.ui.mochi.ToolSheet
import me.rerere.zeroagent.ui.mochi.ContentSheet as ModalBottomSheet
import me.rerere.zeroagent.ui.mochi.PreferenceField as OutlinedTextField
import androidx.compose.material3.ProvideTextStyle
import me.rerere.zeroagent.ui.mochi.RouteScaffold as Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.rerere.zeroagent.ui.components.ui.ToastType
import io.github.g00fy2.quickie.QRResult
import io.github.g00fy2.quickie.ScanQRCode
import me.rerere.ai.provider.ProviderSetting
import me.rerere.zeroagent.R
import me.rerere.zeroagent.Screen
import me.rerere.zeroagent.data.datastore.isLocalEngine
import me.rerere.zeroagent.data.datastore.RECOMMENDED_PROVIDERS
import me.rerere.zeroagent.data.provider.supportsPixelAICore
import me.rerere.zeroagent.ui.components.nav.BackButton
import me.rerere.zeroagent.ui.components.ui.AutoAIIcon
import me.rerere.zeroagent.ui.components.ui.Tag
import me.rerere.zeroagent.ui.components.ui.decodeProviderSetting
import me.rerere.zeroagent.ui.context.LocalNavController
import me.rerere.zeroagent.ui.context.LocalToaster
import me.rerere.zeroagent.ui.mochi.AppPalette
import me.rerere.zeroagent.ui.hooks.useEditState
import me.rerere.zeroagent.ui.pages.setting.components.ProviderConfigure
import me.rerere.zeroagent.ui.theme.CustomColors
import me.rerere.zeroagent.utils.ImageUtils
import me.rerere.zeroagent.utils.plus
import org.koin.androidx.compose.koinViewModel
import kotlin.uuid.Uuid

@Composable
fun SettingProviderPage(vm: SettingVM = koinViewModel()) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val navController = LocalNavController.current
    val scope = rememberCoroutineScope()
    val store = koinInject<SettingsStore>()
    val showAICore = remember { supportsPixelAICore() }

    var searchQuery by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(0) }
    val lazyListState = rememberLazyListState()
    var providerToDelete by remember { mutableStateOf<ProviderSetting?>(null) }
    // D12 - enabled providers first. A stable sort keeps the user's manual order inside each
    // group, so reordering within "enabled" or within "disabled" still sticks.
    val filteredProviders = remember(settings.providers, searchQuery, category) {
        val supportedProviders = settings.providers.filterNot { provider ->
            provider is ProviderSetting.AICore && !showAICore
        }
        val visible = if (searchQuery.isBlank()) {
            supportedProviders
        } else {
            supportedProviders.filter { provider ->
                provider.name.contains(searchQuery, ignoreCase = true)
            }
        }
        visible.filter { provider ->
            when (category) {
                0 -> provider.builtIn && !provider.isLocalEngine() &&
                    (provider is ProviderSetting.OpenAI || provider is ProviderSetting.Google || provider is ProviderSetting.Claude)
                1 -> provider.isLocalEngine()
                else -> !provider.builtIn || provider is ProviderSetting.Codex || provider is ProviderSetting.Grok
            }
        }.sortedByDescending { it.enabled }
    }

    Scaffold(
        topBar = {
            MochiTitleBar(
                title = stringResource(R.string.setting_provider_page_title),
                backdrop = LocalMochiBackdrop.current,
                navigationIcon = {
                    BackButton()
                },
                actions = {
                    RecommendProviderButton { provider ->
                        vm.updateSettings(
                            settings.copy(
                                providers = listOf(provider.copyProvider(Uuid.random(), enabled = false)) + settings.providers
                            )
                        )
                    }
                    ImportProviderButton { imported ->
                        vm.updateSettings { current ->
                            current.copy(providers = listOf(imported.copyProvider(enabled = false)) + current.providers)
                        }
                    }
                    AddButton { addedProvider ->
                        scope.launch {
                            store.update { current -> current.copy(providers = listOf(addedProvider) + current.providers) }
                            category = 2
                            searchQuery = ""
                            navController.navigate(Screen.SettingProviderDetail(addedProvider.id.toString()))
                        }
                    }
                },
            )
        },

        containerColor = CustomColors.topBarColors.containerColor,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding())
        ) {
            Text(stringResource(R.string.zeroagent_catalog_hint),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                style = MaterialTheme.typography.bodyMedium)
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(R.string.zeroagent_cloud, R.string.zeroagent_on_device, R.string.zeroagent_connections).forEachIndexed { index, label ->
                    MochiButton(
                        onClick = { category = index },
                        modifier = Modifier.semantics { this.selected = category == index },
                        style = if (category == index) MochiButtonStyle.Filled else MochiButtonStyle.Tonal,
                        minHeight = MochiButtonDefaults.IconSizeSmall,
                        contentPadding = MochiButtonDefaults.BarContentPadding,
                    ) { Text(stringResource(label)) }
                }
            }
            // Search bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                placeholder = { Text(stringResource(R.string.setting_provider_page_search_providers)) },
                leadingIcon = {
                    Icon(ZeroIcons.Search, contentDescription = null)
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(ZeroIcons.Close, contentDescription = stringResource(R.string.accessibility_clear_text))
                        }
                    }
                },
                singleLine = true,
                shape = MochiCapsule,
            )


            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .imePadding(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp) +
                    PaddingValues(bottom = innerPadding.calculateBottomPadding()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                state = lazyListState,
            ) {
                items(filteredProviders, key = { it.id }) { provider ->
                    ProviderItem(
                        modifier = Modifier.fillMaxWidth(), provider = provider,
                        onClick = { navController.navigate(Screen.SettingProviderDetail(providerId = provider.id.toString())) },
                        onLongClick = { providerToDelete = provider },
                    )
                }
            }
        }

        providerToDelete?.let { target ->
            AlertDialog(
                onDismissRequest = { providerToDelete = null },
                title = { Text(stringResource(R.string.setting_provider_delete_title)) },
                text = {
                    Text(stringResource(R.string.setting_provider_delete_body, target.name))
                },
                confirmButton = {
                    MochiButton(
                        onClick = {
                            vm.updateSettings(
                                settings.copy(
                                    providers = settings.providers.filter { it.id != target.id },
                                    // If the user removed a built-in default, remember the
                                    // intent so the re-seed pass on settings load doesn't
                                    // resurrect it. Without this gate the row just bobs to
                                    // the bottom of the list on next reload.
                                    deletedBuiltInProviderIds =
                                        if (target.builtIn) settings.deletedBuiltInProviderIds + target.id
                                        else settings.deletedBuiltInProviderIds,
                                )
                            )
                            providerToDelete = null
                        },
                        style = MochiButtonStyle.Tonal,
                        minHeight = MochiButtonDefaults.IconSizeSmall,
                        contentPadding = MochiButtonDefaults.BarContentPadding,
                    ) {
                        Text(
                            text = stringResource(R.string.setting_provider_delete_confirm),
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                },
                dismissButton = {
                    MochiButton(
                        onClick = { providerToDelete = null },
                        style = MochiButtonStyle.Tonal,
                        minHeight = MochiButtonDefaults.IconSizeSmall,
                        contentPadding = MochiButtonDefaults.BarContentPadding,
                    ) {
                        Text(stringResource(R.string.setting_provider_delete_cancel))
                    }
                },
            )
        }
    }
}

@Composable
private fun RecommendProviderButton(
    onAdd: (ProviderSetting) -> Unit
) {
    val toaster = LocalToaster.current
    var showSheet by remember { mutableStateOf(false) }
    val listMaxHeight = LocalConfiguration.current.screenHeightDp.dp * 0.72f
    val importSuccessMessage = stringResource(R.string.setting_provider_page_import_success)

    IconButton(
        onClick = { showSheet = true }
    ) {
        Icon(ZeroIcons.Sparkle, contentDescription = stringResource(R.string.setting_provider_page_recommend))
    }

    if (showSheet) {
        ToolSheet(
            onDismissRequest = { showSheet = false },
            sheetState = ui.feice.mochi.basic.rememberMochiSheetState(detents = listOf(ui.feice.mochi.basic.MochiSheetDetent.Large)),

        ) {
            Text(
                text = stringResource(R.string.setting_provider_page_recommend),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 12.dp),
            )
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .heightIn(max = listMaxHeight)
                    .testTag("recommended-providers"),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(RECOMMENDED_PROVIDERS, key = { it.id.toString() }) { provider ->
                    RecommendProviderItem(
                        provider = provider,
                        onAdd = {
                            onAdd(provider)
                            toaster.show(importSuccessMessage, type = ToastType.Success)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun RecommendProviderItem(
    provider: ProviderSetting,
    onAdd: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = CustomColors.listItemColors.containerColor
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AutoAIIcon(
                name = provider.name,
                modifier = Modifier.size(40.dp)
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = provider.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                ProvideTextStyle(MaterialTheme.typography.labelSmall) {
                    CompositionLocalProvider(LocalContentColor provides LocalContentColor.current.copy(alpha = 0.7f)) {
                        provider.description()
                    }
                }
            }
            IconButton(onClick = onAdd) {
                Icon(ZeroIcons.Add, contentDescription = stringResource(R.string.setting_provider_page_add))
            }
        }
    }
}

@Composable
private fun ImportProviderButton(
    onAdd: (ProviderSetting) -> Unit
) {
    val toaster = LocalToaster.current
    val context = LocalContext.current
    val resources = LocalResources.current
    var showImportDialog by remember { mutableStateOf(false) }
    var pendingProvider by remember { mutableStateOf<ProviderSetting?>(null) }

    pendingProvider?.let { provider ->
        val endpoint = when (provider) {
            is ProviderSetting.OpenAI -> provider.baseUrl
            is ProviderSetting.Google -> provider.baseUrl
            is ProviderSetting.Claude -> provider.baseUrl
            else -> null
        }
        AlertDialog(
            onDismissRequest = { pendingProvider = null },
            title = { Text(stringResource(R.string.template_preview_import)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(provider.name.take(80))
                    if (endpoint != null) {
                        val host = runCatching { java.net.URI(endpoint.take(2_048)).host }.getOrNull()
                        if (host != null) Text(host)
                    }
                    Text(stringResource(R.string.template_disabled_import))
                }
            },
            confirmButton = {
                MochiButton(
                    onClick = {
                    onAdd(provider.copyProvider(enabled = false))
                    pendingProvider = null
                    toaster.show(resources.getString(R.string.setting_provider_page_import_success), type = ToastType.Success)
                },
                    style = MochiButtonStyle.Tonal,
                    minHeight = MochiButtonDefaults.IconSizeSmall,
                    contentPadding = MochiButtonDefaults.BarContentPadding,
                ) { Text(stringResource(R.string.template_confirm_import)) }
            },
            dismissButton = {
                MochiButton(
                    onClick = { pendingProvider = null },
                    style = MochiButtonStyle.Tonal,
                    minHeight = MochiButtonDefaults.IconSizeSmall,
                    contentPadding = MochiButtonDefaults.BarContentPadding,
                ) { Text(stringResource(R.string.cancel)) }
            },
        )
    }

    val scanQrCodeLauncher = rememberLauncherForActivityResult(ScanQRCode()) { result ->
        handleQRResult(result, { pendingProvider = it }, toaster, context)
    }

    val pickImageLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri?.let {
            handleImageQRCode(it, { provider -> pendingProvider = provider }, toaster, context)
        }
    }

    IconButton(
        onClick = {
            showImportDialog = true
        }
    ) {
        Icon(ZeroIcons.Download, null)
    }

    if (showImportDialog) {
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            title = {
                Text(
                    text = stringResource(R.string.setting_provider_page_import_dialog_title),
                    style = MaterialTheme.typography.headlineSmall
                )
            },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(24.dp)
                ) {
                    Text(
                        text = stringResource(R.string.setting_provider_page_import_dialog_message),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // 主要操作：扫描二维码
                        Button(
                            onClick = {
                                showImportDialog = false
                                scanQrCodeLauncher.launch(null)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp),
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(
                                    imageVector = ZeroIcons.Camera,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = stringResource(R.string.setting_provider_page_scan_qr_code),
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }

                        // 次要操作：从相册选择
                        MochiButton(
                            onClick = {
                                showImportDialog = false
                                pickImageLauncher.launch(
                                    androidx.activity.result.PickVisualMediaRequest(
                                        ActivityResultContracts.PickVisualMedia.ImageOnly
                                    )
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp),
                            style = MochiButtonStyle.Tonal,
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(
                                    imageVector = ZeroIcons.Image,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = stringResource(R.string.setting_provider_page_select_from_gallery),
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                MochiButton(
                    onClick = { showImportDialog = false },
                    style = MochiButtonStyle.Tonal,
                    minHeight = MochiButtonDefaults.IconSizeSmall,
                    contentPadding = MochiButtonDefaults.BarContentPadding,
                ) {
                    Text(
                        text = stringResource(R.string.cancel),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        )
    }
}

private fun handleQRResult(
    result: QRResult,
    onAdd: (ProviderSetting) -> Unit,
    toaster: me.rerere.zeroagent.ui.components.ui.ToasterState,
    context: android.content.Context
) {
    runCatching {
        when (result) {
            is QRResult.QRError -> {
                toaster.show(
                    context.getString(
                        R.string.setting_provider_page_scan_error,
                        result
                    ), type = ToastType.Error
                )
            }

            QRResult.QRMissingPermission -> {
                toaster.show(
                    context.getString(R.string.setting_provider_page_no_permission),
                    type = ToastType.Error
                )
            }

            is QRResult.QRSuccess -> {
                val setting = decodeProviderSetting(result.content.rawValue ?: "")
                onAdd(setting)
            }

            QRResult.QRUserCanceled -> {}
        }
    }.onFailure { error ->
        toaster.show(
            context.getString(R.string.setting_provider_page_qr_decode_failed, ""),
            type = ToastType.Error
        )
    }
}

private fun handleImageQRCode(
    uri: Uri,
    onAdd: (ProviderSetting) -> Unit,
    toaster: me.rerere.zeroagent.ui.components.ui.ToasterState,
    context: android.content.Context
) {
    runCatching {
        // 使用ImageUtils解析二维码
        val qrContent = ImageUtils.decodeQRCodeFromUri(context, uri)

        if (qrContent.isNullOrEmpty()) {
            toaster.show(
                context.getString(R.string.setting_provider_page_no_qr_found),
                type = ToastType.Error
            )
            return
        }

        val setting = decodeProviderSetting(qrContent)
        onAdd(setting)
    }.onFailure { error ->
        toaster.show(
            context.getString(R.string.setting_provider_page_image_qr_decode_failed, ""),
            type = ToastType.Error
        )
    }
}


@Composable
internal fun AddButton(onAdd: (ProviderSetting) -> Unit) {
    IconButton(onClick = { onAdd(ProviderSetting.OpenAI(enabled = false)) }) {
        Icon(ZeroIcons.Add, stringResource(R.string.accessibility_add_provider))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ProviderItem(
    provider: ProviderSetting,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongClick: () -> Unit = {},
) {
    Card(
        modifier = modifier.combinedClickable(
            onClick = onClick,
            onLongClick = onLongClick,
        ),
        colors = CardDefaults.cardColors(
            containerColor = CustomColors.listItemColors.containerColor,
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AutoAIIcon(
                name = provider.name,
                modifier = Modifier.size(40.dp)
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = provider.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
                ProvideTextStyle(MaterialTheme.typography.labelSmall) {
                    CompositionLocalProvider(LocalContentColor provides LocalContentColor.current.copy(alpha = 0.7f)) {
                        provider.shortDescription()
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ProviderStatusSummary(provider.enabled, provider.models.size)
                    if (provider.name == "AiHubMix") {
                        Tag {
                            Text(stringResource(R.string.setting_provider_page_discount_badge))
                        }
                    }
                    ProviderRequirement.from(provider).forEach { req ->
                        Tag(type = req.severity) {
                            Text(req.label)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProviderStatusSummary(enabled: Boolean, modelCount: Int) {
    val colors = AppPalette.colors
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = stringResource(if (enabled) R.string.setting_provider_page_enabled else R.string.setting_provider_page_disabled),
            modifier = Modifier.alignByBaseline()
                .background(
                    color = if (enabled) colors.positiveStatusFill else colors.negativeStatusFill,
                    shape = mochiRoundedShape(6.dp),
                )
                .padding(horizontal = 6.dp, vertical = 2.dp),
            color = if (enabled) colors.positiveStatusInk else colors.negativeStatusInk,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
        )
        Text(
            text = stringResource(R.string.setting_provider_page_model_count, modelCount),
            modifier = Modifier.alignByBaseline(),
            color = colors.textSecondary,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
