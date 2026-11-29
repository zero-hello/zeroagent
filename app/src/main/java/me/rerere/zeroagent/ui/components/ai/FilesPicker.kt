package me.rerere.zeroagent.ui.components.ai

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlin.uuid.Uuid
import kotlinx.coroutines.Deferred
import me.rerere.ai.provider.BuiltInTools
import me.rerere.ai.provider.Modality
import me.rerere.ai.provider.Model
import me.rerere.ai.provider.ModelType
import me.rerere.ai.provider.ProviderSetting
import me.rerere.hugeicons.HugeIcons
import me.rerere.hugeicons.stroke.ArrowRight01
import me.rerere.hugeicons.stroke.Brain02
import me.rerere.hugeicons.stroke.Camera01
import me.rerere.hugeicons.stroke.Codesandbox
import me.rerere.hugeicons.stroke.ComputerTerminal01
import me.rerere.hugeicons.stroke.Files02
import me.rerere.hugeicons.stroke.Folder01
import me.rerere.hugeicons.stroke.Image02
import me.rerere.hugeicons.stroke.Link01
import me.rerere.hugeicons.stroke.McpServer
import me.rerere.hugeicons.stroke.MusicNote03
import me.rerere.hugeicons.stroke.Package
import me.rerere.hugeicons.stroke.Package01
import me.rerere.hugeicons.stroke.Search01
import me.rerere.hugeicons.stroke.Settings02
import me.rerere.hugeicons.stroke.Video01
import me.rerere.hugeicons.stroke.Voice
import me.rerere.workspace.WorkspaceShellStatus
import me.rerere.zeroagent.data.ai.mcp.McpManager
import me.rerere.zeroagent.data.ai.mcp.McpStatus
import me.rerere.zeroagent.data.datastore.findProvider
import me.rerere.zeroagent.data.datastore.getCompactionContextLength
import me.rerere.zeroagent.data.datastore.getContextCompactionTargetTokens
import me.rerere.zeroagent.data.datastore.Settings
import me.rerere.zeroagent.data.db.entity.WorkspaceEntity
import me.rerere.zeroagent.data.google.GoogleAccountRepository
import me.rerere.zeroagent.data.model.Assistant
import me.rerere.zeroagent.data.model.Conversation
import me.rerere.zeroagent.data.repository.WorkspaceRepository
import me.rerere.zeroagent.R
import me.rerere.zeroagent.Screen
import me.rerere.zeroagent.ui.components.ui.ExtensionSelector
import me.rerere.zeroagent.ui.components.ui.ZeroAgentModalBottomSheet as ModalBottomSheet
import me.rerere.zeroagent.ui.context.LocalNavController
import me.rerere.zeroagent.ui.context.LocalSettings
import me.rerere.zeroagent.ui.designsystem.ZeroIconButton as IconButton
import me.rerere.zeroagent.ui.designsystem.ZeroTheme
import me.rerere.zeroagent.ui.pages.extensions.serviceStatusLabel
import org.koin.compose.koinInject

@Composable
internal fun FilesPicker(
    conversation: Conversation,
    assistant: Assistant,
    currentModel: Model?,
    mcpManager: McpManager,
    enableSearch: Boolean,
    onUpdateSearchMode: (SearchMode) -> Unit,
    onUpdateChatModel: (Model) -> Unit,
    onUpdateSearchService: (Int) -> Unit,
    onCompressContext: (additionalPrompt: String, targetTokens: Int, keepRecentMessages: Int) -> Deferred<Result<Unit>>,
    onUpdateAssistant: (Assistant) -> Unit,
    onUpdateConversation: (Conversation) -> Unit,
    showInjectionSheet: Boolean,
    onShowInjectionSheetChange: (Boolean) -> Unit,
    showCompressDialog: Boolean,
    onShowCompressDialogChange: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    onTakePic: () -> Unit,
    onPickImage: () -> Unit,
    onPickVideo: () -> Unit,
    onPickAudio: () -> Unit,
    onPickFile: () -> Unit,
    onStartVoiceMode: (() -> Unit)? = null,
    otherActions: @Composable ColumnScope.() -> Unit,
) {
    val settings = LocalSettings.current
    val provider = currentModel?.findProvider(providers = settings.providers)
    // D3 — the video/audio buttons used to appear only for Google, whose provider hard-codes
    // those two modalities. Now any model that DECLARES the modality gets them; Google stays
    // unconditional so an existing Google setup cannot regress.
    val supportsVideo = provider is ProviderSetting.Google ||
        Modality.VIDEO in (currentModel?.inputModalities ?: emptyList())
    val supportsAudio = provider is ProviderSetting.Google ||
        Modality.AUDIO in (currentModel?.inputModalities ?: emptyList())
    val workspaceRepository: WorkspaceRepository = koinInject()
    val workspaces by workspaceRepository.listFlow().collectAsState(initial = emptyList())

    ComposerPanelLayout(onPickImage = onPickImage, onTakePic = onTakePic, onPickFile = onPickFile) {
        if (supportsVideo) ComposerToolRow(HugeIcons.Video01, stringResource(R.string.video), onClick = onPickVideo)
        if (supportsAudio) ComposerToolRow(HugeIcons.MusicNote03, stringResource(R.string.audio), onClick = onPickAudio)
        onStartVoiceMode?.let { start ->
            ComposerToolRow(HugeIcons.Voice, stringResource(R.string.chat_page_voice_title), onClick = start)
        }

        InputQuickConfigRows(
            model = currentModel,
            settings = settings,
            enableSearch = enableSearch,
            onUpdateChatModel = onUpdateChatModel,
            onUpdateSearchMode = onUpdateSearchMode,
            onUpdateSearchService = onUpdateSearchService,
        )

        if (settings.mcpServers.isNotEmpty()) {
            var showMcpPicker by remember { mutableStateOf(false) }
            val statuses by mcpManager.syncingStatus.collectAsStateWithLifecycle()
            val connecting = statuses.values.any { it == McpStatus.Connecting }
            val selected = settings.mcpServers.count { it.commonOptions.enable && it.id in assistant.mcpServers }
            ComposerToolRow(
                icon = HugeIcons.McpServer,
                title = stringResource(R.string.mcp_picker_title),
                subtitle = if (connecting) stringResource(R.string.mcp_picker_syncing) else null,
                status = selected.takeIf { it > 0 }?.toString(),
                onClick = { showMcpPicker = true },
            )
            if (showMcpPicker) {
                McpPickerSheet(
                    assistant = assistant,
                    servers = settings.mcpServers,
                    loading = connecting,
                    onUpdateAssistant = onUpdateAssistant,
                    onDismiss = { showMcpPicker = false },
                )
            }
        }

        GoogleToolsStatusRow(onNavigate = onDismiss)

        val modeAndLorebookCount = if (assistant.allowConversationPromptInjection) {
            conversation.modeInjectionIds.size + conversation.lorebookIds.size
        } else {
            assistant.modeInjectionIds.size + assistant.lorebookIds.size
        }
        val activeCount = assistant.quickMessageIds.size + modeAndLorebookCount + assistant.enabledSkills.size
        ComposerToolRow(
            icon = HugeIcons.Package,
            title = stringResource(R.string.assistant_page_tab_extensions),
            status = activeCount.takeIf { it > 0 }?.toString(),
            onClick = { onShowInjectionSheetChange(true) },
        )
        ComposerToolRow(
            icon = HugeIcons.Package01,
            title = stringResource(R.string.chat_page_compress_context),
            subtitle = stringResource(R.string.chat_page_compress_context_desc),
            status = conversation.messageNodes.size.takeIf { it > 0 }?.let {
                stringResource(R.string.chat_page_message_count, it)
            },
            onClick = { onShowCompressDialogChange(true) },
        )

        // Workspace CWD
        val boundWorkspace = remember(workspaces, assistant.workspaceId) {
            workspaces.find { it.id == assistant.workspaceId?.toString() }
        }
        if (boundWorkspace != null && boundWorkspace.shellStatus == WorkspaceShellStatus.READY.name) {
            var showCwdSheet by remember { mutableStateOf(false) }
            ComposerToolRow(
                icon = HugeIcons.Folder01,
                title = stringResource(R.string.assistant_page_workspace),
                subtitle = conversation.workspaceCwd ?: "/workspace",
                onClick = { showCwdSheet = true },
            )
            if (showCwdSheet) {
                WorkspaceCwdPickerSheet(
                    workspaceId = boundWorkspace.id,
                    currentCwd = conversation.workspaceCwd,
                    onSelectCwd = { newCwd ->
                        onUpdateConversation(conversation.copy(workspaceCwd = newCwd))
                    },
                    onDismiss = { showCwdSheet = false },
                )
            }
        }
        otherActions()
    }

    // Injection Bottom Sheet
    if (showInjectionSheet) {
        InjectionQuickConfigSheet(
            conversation = conversation,
            assistant = assistant,
            settings = settings,
            onUpdateAssistant = onUpdateAssistant,
            onUpdateConversation = onUpdateConversation,
            onDismiss = { onShowInjectionSheetChange(false) },
            onDismissAll = onDismiss,
        )
    }

    // Compress Context Dialog
    if (showCompressDialog) {
        CompressContextDialog(
            defaultTargetTokens = settings.getContextCompactionTargetTokens(
                settings.getCompactionContextLength(currentModel),
            ),
            onDismiss = {
            onShowCompressDialogChange(false)
            onDismiss()
        }, onConfirm = { additionalPrompt, targetTokens, keepRecentMessages ->
            onCompressContext(additionalPrompt, targetTokens, keepRecentMessages)
        })
    }
}

@Composable
private fun WorkspacePickerListItem(
    assistant: Assistant,
    conversation: Conversation,
    workspaces: List<WorkspaceEntity>,
    onUpdateAssistant: (Assistant) -> Unit,
    onUpdateConversation: (Conversation) -> Unit,
    onNavigateToDetail: (String) -> Unit,
    onNavigateToTerminal: (String) -> Unit,
    onNavigateToManage: () -> Unit,
) {
    var showSheet by remember { mutableStateOf(false) }
    val boundWorkspace = remember(workspaces, assistant.workspaceId) {
        workspaces.find { it.id == assistant.workspaceId?.toString() }
    }

    ListItem(
        leadingContent = {
            Icon(
                imageVector = HugeIcons.Codesandbox,
                contentDescription = stringResource(R.string.assistant_page_workspace),
            )
        },
        headlineContent = {
            Text(stringResource(R.string.assistant_page_workspace))
        },
        supportingContent = {
            Text(
                text = boundWorkspace?.name ?: stringResource(R.string.assistant_page_workspace_unbound),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        trailingContent = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (boundWorkspace != null) {
                    IconButton(onClick = { onNavigateToDetail(boundWorkspace.id) }) {
                        Icon(
                            imageVector = HugeIcons.Settings02,
                            contentDescription = stringResource(R.string.workspace_detail),
                        )
                    }
                    if (boundWorkspace.shellStatus != WorkspaceShellStatus.DISABLED.name) {
                        IconButton(onClick = { onNavigateToTerminal(boundWorkspace.id) }) {
                            Icon(
                                imageVector = HugeIcons.ComputerTerminal01,
                                contentDescription = stringResource(R.string.workspace_terminal),
                            )
                        }
                    }
                }
            }
        },
        colors = ListItemDefaults.colors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ),
        modifier = Modifier
            .clip(MaterialTheme.shapes.large)
            .clickable { showSheet = true },
    )

    if (showSheet) {
        WorkspaceSelectSheet(
            assistant = assistant,
            workspaces = workspaces,
            onSelect = { workspaceId ->
                val newId = workspaceId?.let { Uuid.parse(it) }
                if (newId != assistant.workspaceId) {
                    onUpdateAssistant(assistant.copy(workspaceId = newId))
                    if (conversation.workspaceCwd != null) {
                        onUpdateConversation(conversation.copy(workspaceCwd = null))
                    }
                }
                showSheet = false
            },
            onManage = {
                showSheet = false
                onNavigateToManage()
            },
            onDismiss = { showSheet = false },
        )
    }
}

@Composable
private fun InjectionQuickConfigSheet(
    conversation: Conversation,
    assistant: Assistant,
    settings: Settings,
    onUpdateAssistant: (Assistant) -> Unit,
    onUpdateConversation: (Conversation) -> Unit,
    onDismiss: () -> Unit,
    onDismissAll: () -> Unit,
) {
    val sheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden, enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded))
    val navController = LocalNavController.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.75f)
                .padding(horizontal = 16.dp),
        ) {
            GoogleToolsStatusRow(onNavigate = onDismissAll)
            ExtensionSelector(
                assistant = assistant,
                settings = settings,
                onUpdate = onUpdateAssistant,
                conversation = conversation,
                onUpdateConversation = onUpdateConversation,
                modifier = Modifier.weight(1f),
                onNavigateToQuickMessages = {
                    onDismissAll()
                    navController.navigate(Screen.QuickMessages)
                },
                onNavigateToPrompts = {
                    onDismissAll()
                    navController.navigate(Screen.Prompts)
                },
                onNavigateToSkills = {
                    onDismissAll()
                    navController.navigate(Screen.Skills)
                })

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun GoogleToolsStatusRow(onNavigate: () -> Unit) {
    val repository: GoogleAccountRepository = koinInject()
    val state by repository.state.collectAsStateWithLifecycle()
    val navigation = LocalNavController.current
    ComposerToolRow(
        icon = HugeIcons.Link01,
        title = stringResource(R.string.google_workspace_title),
        status = state.serviceStatusLabel(),
        onClick = {
            onNavigate()
            navigation.navigate(Screen.GoogleWorkspace)
        },
    )
}

@Composable
internal fun ComposerPanelLayout(
    onPickImage: () -> Unit,
    onTakePic: () -> Unit,
    onPickFile: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier.fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ComposerMediaTile(HugeIcons.Image02, stringResource(R.string.zeroflow_media_images), Modifier.weight(1f), onPickImage)
            ComposerMediaTile(HugeIcons.Camera01, stringResource(R.string.zeroflow_media_camera), Modifier.weight(1f), onTakePic)
            ComposerMediaTile(HugeIcons.Files02, stringResource(R.string.zeroflow_media_attachment), Modifier.weight(1f), onPickFile)
        }
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp), content = content)
    }
}

@Composable
private fun ComposerMediaTile(icon: ImageVector, title: String, modifier: Modifier, onClick: () -> Unit) {
    val colors = ZeroTheme.colors
    Column(
        modifier = modifier.clip(RoundedCornerShape(16.dp)).background(colors.surfaceElevated)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 72.dp).padding(horizontal = 4.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
    ) {
        Icon(icon, null, Modifier.size(20.dp), tint = colors.textPrimary)
        Text(title, style = MaterialTheme.typography.labelMedium, color = colors.textPrimary,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun ComposerToolRow(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    status: String? = null,
    showChevron: Boolean = true,
    onClick: () -> Unit,
) {
    val colors = ZeroTheme.colors
    Row(
        modifier = modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 52.dp).padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(icon, null, Modifier.size(20.dp), tint = colors.textSecondary)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary,
                maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        if (!status.isNullOrBlank()) {
            Text(status, modifier = Modifier.widthIn(max = 108.dp), style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (showChevron) Icon(HugeIcons.ArrowRight01, null, Modifier.size(16.dp), tint = colors.textSecondary)
    }
}

@Composable
private fun InputQuickConfigRows(
    model: Model?,
    settings: Settings,
    enableSearch: Boolean,
    onUpdateChatModel: (Model) -> Unit,
    onUpdateSearchMode: (SearchMode) -> Unit,
    onUpdateSearchService: (Int) -> Unit,
) {
    val modelListState = rememberModelListState(model?.id, settings.providers, ModelType.CHAT)
    ComposerToolRow(
        icon = HugeIcons.Brain02,
        title = stringResource(R.string.chat_page_input_model_label),
        status = modelListState.currentModel?.displayName ?: stringResource(R.string.model_list_select_model),
        onClick = modelListState::open,
    )
    ModelListSheet(state = modelListState, onSelect = onUpdateChatModel)

    var showSearchPicker by remember { mutableStateOf(false) }
    val currentService = settings.searchServices.getOrNull(settings.searchServiceSelected)
    val builtIn = model?.tools?.contains(BuiltInTools.Search) == true
    val status = when {
        builtIn -> stringResource(R.string.built_in_search_title)
        enableSearch && currentService != null -> currentService.displayName
        else -> stringResource(R.string.chat_page_input_search_off)
    }
    ComposerToolRow(
        icon = HugeIcons.Search01,
        title = stringResource(R.string.chat_page_input_search_label),
        status = status,
        onClick = { showSearchPicker = true },
    )
    SearchPickerSheet(
        visible = showSearchPicker,
        onDismiss = { showSearchPicker = false },
        enableSearch = enableSearch,
        settings = settings,
        onUpdateSearchMode = onUpdateSearchMode,
        onUpdateSearchService = onUpdateSearchService,
        model = model,
    )
}
