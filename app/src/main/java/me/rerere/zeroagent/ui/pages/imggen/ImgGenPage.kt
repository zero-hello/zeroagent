package me.rerere.zeroagent.ui.pages.imggen

import ui.feice.mochi.effect.overscroll.MochiScrollDefaults
import ui.feice.mochi.effect.overscroll.rememberMochiOverscrollEffect
import ui.feice.mochi.basic.rememberMochiRefreshState
import ui.feice.mochi.basic.mochiRefreshHold
import ui.feice.mochi.basic.MochiRefreshIndicator
import androidx.compose.foundation.border
import ui.feice.mochi.basic.MochiSurface
import ui.feice.mochi.basic.MochiActivityIndicator
import ui.feice.mochi.basic.MochiCheckbox
import ui.feice.mochi.shape.MochiCapsule
import app.zeroagent.mochi.mochiRoundedShape
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiButtonDefaults
import ui.feice.mochi.navigation.MochiTitleBar
import ui.feice.mochi.effect.glass.LocalMochiBackdrop

import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics

import me.rerere.zeroagent.data.ai.tools.local.resolveImageModel
import me.rerere.zeroagent.data.ai.tools.local.imageProvidersFor

import me.rerere.zeroagent.utils.localizedErrorMessage
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import me.rerere.zeroagent.ui.mochi.ActionDialog as AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import me.rerere.zeroagent.ui.mochi.ContentCard as Card
import androidx.compose.material3.Icon
import ui.feice.mochi.basic.MochiIconButton as IconButton
import androidx.compose.material3.MaterialTheme
import me.rerere.zeroagent.ui.mochi.ContentSheet as ModalBottomSheet
import me.rerere.zeroagent.ui.mochi.PreferenceField as OutlinedTextField
import me.rerere.zeroagent.ui.mochi.RouteScaffold as Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemContentType
import androidx.paging.compose.itemKey
import coil3.compose.AsyncImage
import me.rerere.zeroagent.ui.components.ui.ToastType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.rerere.ai.provider.supportsImageGeneration
import me.rerere.ai.provider.ModelType
import me.rerere.ai.ui.ImageAspectRatio
import me.rerere.common.android.appTempFolder
import me.rerere.zeroagent.ui.mochi.ZeroIcons
import me.rerere.zeroagent.R
import me.rerere.zeroagent.data.datastore.Settings
import me.rerere.zeroagent.data.datastore.findModelById
import me.rerere.zeroagent.data.datastore.findProvider
import me.rerere.zeroagent.data.files.FileUtils
import me.rerere.zeroagent.data.files.FilesManager
import me.rerere.zeroagent.ui.components.ai.ModelSelector
import me.rerere.zeroagent.ui.components.nav.BackButton
import me.rerere.zeroagent.ui.components.ui.FormItem
import me.rerere.zeroagent.ui.components.ui.ImagePreviewDialog
import me.rerere.zeroagent.ui.components.ui.OutlinedNumberInput
import me.rerere.zeroagent.ui.context.LocalToaster
import me.rerere.zeroagent.utils.ImageUtils
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject
import java.io.File
import kotlin.uuid.Uuid

@Composable
fun ImageGenPage(
    modifier: Modifier = Modifier,
    vm: ImgGenVM = koinViewModel()
) {
    val pagerState = rememberPagerState { 2 }
    val scope = rememberCoroutineScope()

    val isGenerating by vm.isGenerating.collectAsStateWithLifecycle()
    var showCancelDialog by remember { mutableStateOf(false) }
    BackHandler(isGenerating) {
        showCancelDialog = true
    }
    if (showCancelDialog) {
        CancelDialog(
            onDismiss = { showCancelDialog = false },
            onConfirm = {
                showCancelDialog = false
                vm.cancelGeneration()
            }
        )
    }

    Scaffold(hasDock = true,
        topBar = {
            MochiTitleBar(
                title = stringResource(R.string.imggen_page_title),
                navigationIcon = {
                    BackButton()
                },
                actions = {
                    IconButton(onClick = vm::startNewSession) {
                        Icon(
                            imageVector = ZeroIcons.Add,
                            contentDescription = stringResource(R.string.accessibility_new_session)
                        )
                    }
                },
                backdrop = LocalMochiBackdrop.current,
            )
        },
        bottomBar = {
            BottomBar(pagerState, scope)
        },
    ) { innerPadding ->
        HorizontalPager(
            state = pagerState,
            modifier = modifier
                .padding(top = innerPadding.calculateTopPadding())
        ) { page ->
            when (page) {
                0 -> androidx.compose.foundation.layout.Box(Modifier.padding(bottom = innerPadding.calculateBottomPadding())) { ImageGenScreen(vm = vm) }
                1 -> ImageGalleryScreen(bottom = innerPadding.calculateBottomPadding(), vm = vm, isActive = pagerState.currentPage == 1)
            }
        }
    }
}

@Composable
private fun CancelDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.imggen_page_cancel_generation_title)) },
        text = { Text(stringResource(R.string.imggen_page_cancel_generation_message)) },
        confirmButton = {
            MochiButton(
                onClick = onConfirm,
                style = MochiButtonStyle.Tonal,
                minHeight = MochiButtonDefaults.IconSizeSmall,
                contentPadding = MochiButtonDefaults.BarContentPadding,
            ) {
                Text(stringResource(R.string.imggen_page_confirm))
            }
        },
        dismissButton = {
            MochiButton(
                onClick = onDismiss,
                style = MochiButtonStyle.Tonal,
                minHeight = MochiButtonDefaults.IconSizeSmall,
                contentPadding = MochiButtonDefaults.BarContentPadding,
            ) {
                Text(stringResource(R.string.imggen_page_cancel))
            }
        }
    )
}

@Composable
private fun BottomBar(
    pagerState: PagerState,
    scope: CoroutineScope
) {
    me.rerere.zeroagent.ui.mochi.PageDock(pagerState.currentPage, { index -> scope.launch { pagerState.animateScrollToPage(index) } },
        stringResource(R.string.imggen_page_title) to io.github.neoruaa.glasmio.icons.SfSymbol.Sparkles,
        stringResource(R.string.imggen_page_gallery) to io.github.neoruaa.glasmio.icons.SfSymbol.SquareStack,
    )
}

@Composable
private fun ImageGenScreen(
    vm: ImgGenVM,
) {
    val prompt by vm.prompt.collectAsStateWithLifecycle()
    val numberOfImages by vm.numberOfImages.collectAsStateWithLifecycle()
    val aspectRatio by vm.aspectRatio.collectAsStateWithLifecycle()
    val isGenerating by vm.isGenerating.collectAsStateWithLifecycle()
    val currentGeneratedImages by vm.currentGeneratedImages.collectAsStateWithLifecycle()
    val referenceImages by vm.referenceImages.collectAsStateWithLifecycle()
    val error by vm.error.collectAsStateWithLifecycle()
    val settings by vm.settingsStore.settingsFlow.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val errorContext = androidx.compose.ui.platform.LocalContext.current
    val toaster = LocalToaster.current
    var showSettingsSheet by remember { mutableStateOf(false) }
    val sheetState = ui.feice.mochi.basic.rememberMochiSheetState(detents = listOf(ui.feice.mochi.basic.MochiSheetDetent.Large))

    LaunchedEffect(error) {
        error?.let { errorMessage ->
            toaster.show(message = errorContext.localizedErrorMessage(raw = errorMessage), type = ToastType.Error)
            vm.clearError()
        }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .imePadding()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                (0 until minOf(2, currentGeneratedImages.size)).forEach { index ->
                    val image = currentGeneratedImages[index]
                    var showPreview by remember { mutableStateOf(false) }
                    AsyncImage(
                        model = File(image.filePath),
                        contentDescription = null,
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .clip(mochiRoundedShape(8.dp))
                            .clickable { showPreview = true },
                        contentScale = ContentScale.Crop
                    )

                    if (showPreview) {
                        ImagePreviewDialog(
                            images = listOf(image.filePath),
                            onDismissRequest = { showPreview = false },
                        )
                    }
                }
            }
            if (isGenerating) {
                MochiActivityIndicator(
                    modifier = Modifier.align(Alignment.Center)
                )
            }
        }
        InputBar(
            prompt = prompt,
            vm = vm,
            isGenerating = isGenerating,
            referenceImages = referenceImages,
            settings = settings,
            onShowSettings = { showSettingsSheet = true },
            modifier = Modifier
        )
    }

    if (showSettingsSheet) {
        SettingsBottomSheet(
            vm = vm,
            settings = settings,
            numberOfImages = numberOfImages,
            aspectRatio = aspectRatio,
            scope = scope,
            sheetState = sheetState,
            onDismiss = { showSettingsSheet = false }
        )
    }
}

@Composable
private fun InputBar(
    prompt: String,
    vm: ImgGenVM,
    isGenerating: Boolean,
    referenceImages: List<String>,
    settings: Settings,
    onShowSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val selectedModel = settings.resolveImageModel(settings.chatModelId.toString(), preferConfigured = true)
    val selectedProvider = selectedModel?.findProvider(settings.providers, checkOverwrite = false)
    val canGenerate = selectedModel != null && selectedProvider?.supportsImageGeneration(selectedModel) == true
    val canEdit = selectedModel != null && selectedProvider?.supportsImageGeneration(selectedModel, editing = true) == true
    var confirmGeneration by remember(prompt, referenceImages, selectedModel?.id, selectedProvider?.id) {
        mutableStateOf(false)
    }
    if (confirmGeneration) {
        AlertDialog(
            onDismissRequest = { confirmGeneration = false },
            title = { Text(stringResource(R.string.imggen_confirm_billable_title)) },
            text = {
                Text(stringResource(R.string.imggen_confirm_billable_body, selectedProvider?.name.orEmpty()))
            },
            confirmButton = {
                MochiButton(
                    onClick = {
                    confirmGeneration = false
                    if (prompt.isNotBlank() && canGenerate && !isGenerating) {
                        if (referenceImages.isEmpty()) vm.generateImage()
                        else if (canEdit) vm.editImage()
                    }
                },
                    style = MochiButtonStyle.Tonal,
                    minHeight = MochiButtonDefaults.IconSizeSmall,
                    contentPadding = MochiButtonDefaults.BarContentPadding,
                ) { Text(stringResource(R.string.imggen_page_confirm)) }
            },
            dismissButton = {
                MochiButton(
                    onClick = { confirmGeneration = false },
                    style = MochiButtonStyle.Tonal,
                    minHeight = MochiButtonDefaults.IconSizeSmall,
                    contentPadding = MochiButtonDefaults.BarContentPadding,
                ) {
                    Text(stringResource(R.string.imggen_page_cancel))
                }
            },
        )
    }

    val scope = rememberCoroutineScope()
    val imagePickerLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { selectedUris ->
            if (selectedUris.isNotEmpty()) {
                scope.launch {
                    val paths = selectedUris.mapNotNull { uri ->
                        withContext(Dispatchers.IO) {
                            runCatching {
                                val bitmap = ImageUtils.loadOptimizedBitmap(context, uri, maxSize = 2048)
                                    ?: error("Failed to decode image")
                                val pngBytes = FileUtils.compressBitmapToPng(bitmap)
                                bitmap.recycle()
                                val file = File(context.appTempFolder, "imggen_ref_${Uuid.random()}.png")
                                file.writeBytes(pngBytes)
                                file.absolutePath
                            }.getOrNull()
                        }
                    }
                    vm.addReferenceImages(paths)
                }
            }
        }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (referenceImages.isNotEmpty()) {
            ReferenceImagesRow(
                images = referenceImages,
                onRemove = vm::removeReferenceImage
            )
        }

        if (!canGenerate || (referenceImages.isNotEmpty() && !canEdit)) Text(
            text = stringResource(if (!canGenerate) R.string.image_model_unavailable else R.string.image_edit_unavailable),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        OutlinedTextField(
            value = prompt,
            onValueChange = vm::updatePrompt,
            placeholder = { Text(stringResource(R.string.imggen_page_prompt_placeholder)) },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 140.dp),
            minLines = 1,
            maxLines = 5,
            shape = MochiTheme.shapes.large,
            textStyle = MaterialTheme.typography.bodySmall,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ModelSelector(
                modelId = settings.resolveImageModel(settings.chatModelId.toString(), preferConfigured = true)?.id,
                providers = settings.imageProvidersFor(settings.chatModelId.toString()),
                type = ModelType.IMAGE,
                onlyIcon = true,
                onSelect = { model ->
                    scope.launch {
                        vm.settingsStore.update { oldSettings ->
                            oldSettings.copy(imageGenerationModelId = model.id)
                        }
                    }
                }
            )

            IconButton(
                onClick = onShowSettings
            ) {
                Icon(ZeroIcons.Tools, null)
            }

            IconButton(
                onClick = { imagePickerLauncher.launch("image/*") },
                enabled = canEdit && !isGenerating
            ) {
                Icon(
                    imageVector = ZeroIcons.Add,
                    contentDescription = stringResource(R.string.accessibility_add_reference_image)
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            val canSend = prompt.isNotBlank() && canGenerate && (referenceImages.isEmpty() || canEdit)
            MochiSurface(
                onClick = {
                    if (isGenerating) vm.cancelGeneration() else confirmGeneration = true
                },
                enabled = isGenerating || canSend,
                modifier = Modifier.size(40.dp),
                shape = MochiCapsule,
                color = when {
                    isGenerating -> MaterialTheme.colorScheme.errorContainer
                    !canSend -> MaterialTheme.colorScheme.surfaceContainerHigh
                    else -> MaterialTheme.colorScheme.primary
                },
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isGenerating) ZeroIcons.Close else ZeroIcons.Send,
                        contentDescription = stringResource(R.string.imggen_page_generate_image),
                        tint = when {
                            isGenerating -> MaterialTheme.colorScheme.onErrorContainer
                            !canSend -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                            else -> MaterialTheme.colorScheme.onPrimary
                        },
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ReferenceImagesRow(
    images: List<String>,
    onRemove: (String) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        images.forEach { image ->
            MochiSurface(
                modifier = Modifier.size(56.dp).border(BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)), mochiRoundedShape(12.dp)),
                shape = mochiRoundedShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                Box {
                    AsyncImage(
                        model = File(image),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )

                    MochiSurface(
                        onClick = { onRemove(image) },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(3.dp)
                            .size(20.dp),
                        shape = MochiCapsule,
                        color = MaterialTheme.colorScheme.scrim.copy(alpha = 0.55f),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = ZeroIcons.Trash,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.inverseOnSurface,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ImageGalleryScreen(
    bottom: androidx.compose.ui.unit.Dp,
    vm: ImgGenVM,
    isActive: Boolean,
) {
    val generatedImages = vm.generatedImages.collectAsLazyPagingItems()
    val context = LocalContext.current
    val localizedResources = androidx.compose.ui.platform.LocalResources.current
    val filesManager: FilesManager = koinInject()
    @Suppress("DEPRECATION")  // LocalClipboard requires a suspend-friendly callsite refactor
    val clipboardManager = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val errorContext = androidx.compose.ui.platform.LocalContext.current
    val toaster = LocalToaster.current
    var selectionMode by remember { mutableStateOf(false) }
    var selectedImages by remember { mutableStateOf<Map<Int, GeneratedImage>>(emptyMap()) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var isDeleting by remember { mutableStateOf(false) }

    fun clearSelection() {
        selectionMode = false
        selectedImages = emptyMap()
        showDeleteDialog = false
    }

    fun toggleSelection(image: GeneratedImage) {
        if (!isDeleting) {
            selectedImages = if (image.id in selectedImages) {
                selectedImages - image.id
            } else {
                selectedImages + (image.id to image)
            }
        }
    }

    BackHandler(enabled = isActive && selectionMode) {
        if (!isDeleting) clearSelection()
    }
    LaunchedEffect(isActive) {
        if (!isActive && !isDeleting) clearSelection()
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text(stringResource(R.string.imggen_page_delete_images_title)) },
            text = { Text(stringResource(R.string.imggen_page_delete_images_message, selectedImages.size)) },
            confirmButton = {
                MochiButton(
                    onClick = {
                    showDeleteDialog = false
                    isDeleting = true
                    val images = selectedImages.values.toList()
                    scope.launch {
                        try {
                            val failed = vm.deleteImages(images)
                            selectedImages = failed.associateBy { it.id }
                            selectionMode = failed.isNotEmpty()
                            toaster.show(
                                message = if (failed.isEmpty()) localizedResources.getString(R.string.imggen_page_delete_images_success, images.size)
                                else localizedResources.getString(
                                    R.string.imggen_page_delete_images_failed,
                                    images.size - failed.size,
                                    failed.size
                                ),
                                type = if (failed.isEmpty()) ToastType.Success else ToastType.Error
                            )
                        } finally {
                            isDeleting = false
                        }
                    }
                },
                    style = MochiButtonStyle.Tonal,
                    minHeight = MochiButtonDefaults.IconSizeSmall,
                    contentPadding = MochiButtonDefaults.BarContentPadding,
                ) { Text(stringResource(R.string.imggen_page_delete)) }
            },
            dismissButton = {
                MochiButton(
                    onClick = { showDeleteDialog = false },
                    style = MochiButtonStyle.Tonal,
                    minHeight = MochiButtonDefaults.IconSizeSmall,
                    contentPadding = MochiButtonDefaults.BarContentPadding,
                ) { Text(stringResource(R.string.imggen_page_cancel)) }
            }
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (selectionMode) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                MochiButton(
                    onClick = { clearSelection() },
                    enabled = !isDeleting,
                    style = MochiButtonStyle.Tonal,
                    minHeight = MochiButtonDefaults.IconSizeSmall,
                    contentPadding = MochiButtonDefaults.BarContentPadding,
                ) {
                    Text(stringResource(R.string.imggen_page_cancel))
                }
                Text(
                    if (isDeleting) stringResource(R.string.imggen_page_deleting)
                    else stringResource(R.string.imggen_page_selected_count, selectedImages.size)
                )
                MochiButton(
                    onClick = { showDeleteDialog = true },
                    enabled = selectedImages.isNotEmpty() && !isDeleting,
                    style = MochiButtonStyle.Tonal,
                    minHeight = MochiButtonDefaults.IconSizeSmall,
                    contentPadding = MochiButtonDefaults.BarContentPadding,
                ) { Text(stringResource(R.string.imggen_page_delete)) }
            }
        }

        val overscroll = rememberMochiOverscrollEffect()
        val refresh = rememberMochiRefreshState(overscroll) { generatedImages.refresh() }
        Box(Modifier.fillMaxSize()) {
            MochiRefreshIndicator(refresh, Modifier.align(Alignment.TopCenter))
            if (generatedImages.itemCount == 0) {
                Box(
                    modifier = Modifier.fillMaxSize().mochiRefreshHold(refresh)
                        .verticalScroll(androidx.compose.foundation.rememberScrollState(), overscrollEffect = overscroll),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = ZeroIcons.Image,
                            contentDescription = null,
                            modifier = Modifier.size(64.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = stringResource(R.string.imggen_page_no_generated_images),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = bottom + 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize().mochiRefreshHold(refresh),
                    overscrollEffect = overscroll,
                    flingBehavior = MochiScrollDefaults.flingBehavior(),
                ) {
                    items(
                        count = generatedImages.itemCount,
                        key = generatedImages.itemKey { it.id },
                        contentType = generatedImages.itemContentType { "GeneratedImage" }
                    ) { index ->
                        val image = generatedImages[index]
                        image?.let {
                            var showPreview by remember { mutableStateOf(false) }

                            Card(
                                modifier = Modifier.fillMaxWidth().combinedClickable(
                                    onClick = {
                                        if (selectionMode) toggleSelection(it) else showPreview = true
                                    },
                                    onLongClick = {
                                        if (!isDeleting) {
                                            selectionMode = true
                                            selectedImages = selectedImages + (it.id to it)
                                        }
                                    },
                                    onLongClickLabel = stringResource(R.string.imggen_page_select_image)
                                ),
                                border = if (it.id in selectedImages) {
                                    BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
                                } else null
                            ) {
                                Column {
                                    Box {
                                        AsyncImage(
                                            model = File(it.filePath),
                                            contentDescription = null,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .aspectRatio(1f),
                                            contentScale = ContentScale.Crop
                                        )
                                        if (selectionMode) {
                                            MochiCheckbox(
                                                checked = it.id in selectedImages,
                                                onCheckedChange = { _ -> toggleSelection(it) },
                                                enabled = !isDeleting,
                                                modifier = Modifier.align(Alignment.TopEnd)
                                            )
                                        }
                                    }

                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Column {
                                            Text(
                                                text = it.model,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            Text(
                                                text = it.prompt.take(20) + if (it.prompt.length > 20) "..." else "",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 2
                                            )
                                        }

                                        if (!selectionMode) Row {
                                            IconButton(
                                                onClick = {
                                                    clipboardManager.setText(AnnotatedString(it.prompt))
                                                    toaster.show(
                                                        message = "Prompt copied to clipboard",
                                                        type = ToastType.Success
                                                    )
                                                },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(
                                                    imageVector = ZeroIcons.Copy,
                                                    contentDescription = stringResource(R.string.accessibility_copy_prompt),
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }

                                            IconButton(
                                                onClick = {
                                                    scope.launch {
                                                        if (!File(it.filePath).exists()) {
                                                            toaster.show(
                                                                message = localizedResources.getString(R.string.imggen_page_image_missing),
                                                                type = ToastType.Error
                                                            )
                                                            return@launch
                                                        }
                                                        try {
                                                            filesManager.saveMessageImage(context, "file://${it.filePath}")
                                                            toaster.show(
                                                                message = localizedResources.getString(R.string.imggen_page_image_saved_success),
                                                                type = ToastType.Success
                                                            )
                                                        } catch (e: Exception) {
                                                            toaster.show(
                                                                message = localizedResources.getString(
                                                                    R.string.imggen_page_save_failed,
                                                                    e.message
                                                                ),
                                                                type = ToastType.Error
                                                            )
                                                        }
                                                    }
                                                },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(
                                                    imageVector = ZeroIcons.Save,
                                                    contentDescription = stringResource(R.string.imggen_page_save),
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }

                                            IconButton(
                                                onClick = { vm.deleteImage(it) },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(
                                                    imageVector = ZeroIcons.Trash,
                                                    contentDescription = stringResource(R.string.imggen_page_delete),
                                                    modifier = Modifier.size(16.dp),
                                                    tint = MaterialTheme.colorScheme.error
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            if (showPreview) {
                                ImagePreviewDialog(
                                    images = listOf(it.filePath),
                                    onDismissRequest = { showPreview = false }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettingsBottomSheet(
    vm: ImgGenVM,
    settings: Settings,
    numberOfImages: Int,
    aspectRatio: ImageAspectRatio,
    scope: CoroutineScope,
    sheetState: ui.feice.mochi.basic.MochiSheetState,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .imePadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = stringResource(R.string.imggen_page_settings_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            FormItem(
                label = { Text(stringResource(R.string.imggen_page_model_selection)) },
                description = { Text(stringResource(R.string.imggen_page_model_selection_desc)) }
            ) {
                ModelSelector(
                    modelId = settings.resolveImageModel(settings.chatModelId.toString(), preferConfigured = true)?.id,
                    providers = settings.imageProvidersFor(settings.chatModelId.toString()),
                    type = ModelType.IMAGE,
                    onlyIcon = false,
                    onSelect = { model ->
                        scope.launch {
                            vm.settingsStore.update { oldSettings ->
                                oldSettings.copy(imageGenerationModelId = model.id)
                            }
                        }
                    }
                )
            }

            FormItem(
                label = { Text(stringResource(R.string.imggen_page_generation_count)) },
                description = { Text(stringResource(R.string.imggen_page_generation_count_desc)) }
            ) {
                OutlinedNumberInput(
                    value = numberOfImages,
                    onValueChange = vm::updateNumberOfImages,
                    modifier = Modifier.width(120.dp)
                )
            }

            FormItem(
                label = { Text(stringResource(R.string.imggen_page_aspect_ratio)) },
                description = { Text(stringResource(R.string.imggen_page_aspect_ratio_desc)) }
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ImageAspectRatio.entries.forEach { ratio ->
                        MochiButton(
                            onClick = { vm.updateAspectRatio(ratio) },
                            modifier = Modifier.semantics { this.selected = aspectRatio == ratio },
                            style = if (aspectRatio == ratio) MochiButtonStyle.Filled else MochiButtonStyle.Tonal,
                            minHeight = MochiButtonDefaults.IconSizeSmall,
                            contentPadding = MochiButtonDefaults.BarContentPadding,
                        ) {
                                Text(
                                    stringResource(
                                        when (ratio) {
                                            ImageAspectRatio.SQUARE -> R.string.imggen_page_aspect_ratio_square
                                            ImageAspectRatio.LANDSCAPE -> R.string.imggen_page_aspect_ratio_landscape
                                            ImageAspectRatio.PORTRAIT -> R.string.imggen_page_aspect_ratio_portrait
                                        }
                                    )
                                )
                            }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
