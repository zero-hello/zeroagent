package me.rerere.zeroagent.ui.pages.extensions.workspace
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyRow
import ui.feice.mochi.basic.MochiChip
import ui.feice.mochi.basic.MochiSurface
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiButtonDefaults
import me.rerere.zeroagent.ui.mochi.AppStyle



import android.graphics.Typeface
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.imeAnimationTarget
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import me.rerere.zeroagent.ui.mochi.ActionDialog as AlertDialog
import ui.feice.mochi.basic.MochiIconButton as IconButton
import androidx.compose.material3.MaterialTheme
import me.rerere.zeroagent.ui.mochi.RouteScaffold as Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.layout.onSizeChanged
import me.rerere.zeroagent.ui.mochi.RouteLayers
import me.rerere.zeroagent.ui.mochi.ActionDock
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import me.rerere.zeroagent.ui.mochi.AppPalette
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.res.ResourcesCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.termux.terminal.TerminalSession
import com.termux.view.TerminalView
import me.rerere.zeroagent.R
import me.rerere.zeroagent.ui.components.nav.BackButton
import org.koin.compose.koinInject

@Composable
fun WorkspaceTerminalPage(id: String) {
    AppStyle(isDark = true) { AndroidTerminalPageContent(id) }
}

@Composable
private fun AndroidTerminalPageContent(@Suppress("UNUSED_PARAMETER") id: String) {
    val sessionManager: WorkspaceTerminalSessionManager = koinInject()
    val root = me.rerere.zeroagent.data.terminal.AndroidShellEnvironment.SESSION_KEY
    val terminalStateFlow = remember(root, sessionManager) {
        sessionManager.observeWorkspace(root)
    }
    val terminalState by terminalStateFlow.collectAsStateWithLifecycle(
        initialValue = WorkspaceTerminalTabsState(),
    )
    var pendingCloseTabId by remember(root) { mutableStateOf<Long?>(null) }
    val context = LocalContext.current
    val preferences = remember(context) { context.getSharedPreferences("terminal_ui", android.content.Context.MODE_PRIVATE) }
    var fontSize by remember { mutableStateOf(preferences.getFloat("font_sp", 14f).coerceIn(8f, 32f)) }
    val resize: (Float) -> Unit = { value ->
        fontSize = value.coerceIn(8f, 32f)
        preferences.edit().putFloat("font_sp", fontSize).apply()
    }

    LaunchedEffect(root) { sessionManager.ensureSession(root) }

    Scaffold { innerPadding ->
        WorkspaceTerminalContent(
            root = root,
            state = terminalState,
            contentPadding = innerPadding,
            onCreateTab = { sessionManager.createTab(root) },
            onSelectTab = { tabId ->
                sessionManager.selectTab(root, tabId)
            },
            onCloseTab = { tabId ->
                pendingCloseTabId = tabId
            },
            onInterruptTab = { tabId -> sessionManager.interruptTab(root, tabId) },
            fontSize = fontSize,
            onResize = resize,
        )
    }

    val pendingCloseTab = terminalState.tabs.firstOrNull { it.id == pendingCloseTabId }
    if (pendingCloseTab != null) {
        AlertDialog(
            onDismissRequest = { pendingCloseTabId = null },
            title = {
                Text(
                    stringResource(
                        R.string.workspace_terminal_close_confirm_title,
                        pendingCloseTab.number,
                    ),
                )
            },
            text = {
                Text(stringResource(R.string.workspace_terminal_close_confirm_message))
            },
            confirmButton = {
                MochiButton(
                    onClick = {
                        sessionManager.closeTab(root, pendingCloseTab.id)
                        pendingCloseTabId = null
                    },
                    style = MochiButtonStyle.Tonal,
                    minHeight = MochiButtonDefaults.IconSizeSmall,
                    contentPadding = MochiButtonDefaults.BarContentPadding,
                ) {
                    Text(stringResource(R.string.workspace_terminal_close))
                }
            },
            dismissButton = {
                MochiButton(
                    onClick = { pendingCloseTabId = null },
                    style = MochiButtonStyle.Tonal,
                    minHeight = MochiButtonDefaults.IconSizeSmall,
                    contentPadding = MochiButtonDefaults.BarContentPadding,
                ) {
                    Text(stringResource(R.string.common_cancel))
                }
            },
        )
    }
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun WorkspaceTerminalContent(
    root: String?,
    state: WorkspaceTerminalTabsState,
    contentPadding: PaddingValues,
    onCreateTab: () -> Unit,
    onSelectTab: (Long) -> Unit,
    onCloseTab: (Long) -> Unit,
    onInterruptTab: (Long) -> Unit,
    fontSize: Float,
    onResize: (Float) -> Unit,
) {
    val selectedIndex = state.tabs.indexOfFirst { it.id == state.selectedTabId }
        .takeIf { it >= 0 }
        ?: 0
    val selectedTab = state.tabs.getOrNull(selectedIndex)

    MochiSurface(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding)
            .consumeWindowInsets(contentPadding)
            // Resize to the final IME height at animation start so the toolbar moves immediately
            // and terminal rows stay stable instead of sending a SIGWINCH for every frame.
            .windowInsetsPadding(WindowInsets.imeAnimationTarget),
        color = AppPalette.colors.background, shape = androidx.compose.ui.graphics.RectangleShape) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .background(MaterialTheme.colorScheme.surface),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BackButton()
                Box(modifier = Modifier.weight(1f)) {
                    if (selectedTab != null) {
                        val tabScroll = rememberLazyListState()
                        LaunchedEffect(selectedTab.id, selectedIndex) { tabScroll.scrollToItem(selectedIndex) }
                        LazyRow(state = tabScroll, verticalAlignment = Alignment.CenterVertically) {
                            items(state.tabs, key = { it.id }) { tab ->
                                val isSelected = selectedTab.id == tab.id
                                val tabTitle = tab.title ?: stringResource(R.string.workspace_terminal_tab, tab.number)
                                val closeDescription = stringResource(R.string.workspace_terminal_close_tab, tab.number)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    MochiChip(
                                        label = tabTitle,
                                        selected = isSelected,
                                        onClick = { onSelectTab(tab.id) },
                                        modifier = Modifier.widthIn(min = 96.dp, max = 200.dp)
                                            .semantics { contentDescription = tabTitle },
                                    )
                                    IconButton(
                                        onClick = { onCloseTab(tab.id) },
                                        modifier = Modifier.size(48.dp).semantics { contentDescription = closeDescription },
                                    ) { Text(text = "×", fontSize = 18.sp) }
                                }
                            }
                        }
                    }
                }
                val newTabDescription = stringResource(R.string.workspace_terminal_new_tab)
                IconButton(
                    onClick = onCreateTab,
                    enabled = root != null && !state.isCreating,
                    modifier = Modifier
                        .size(48.dp)
                        .semantics { contentDescription = newTabDescription },
                ) {
                    Text(text = "+", fontSize = 24.sp)
                }
            }
            MochiSurface(color = MaterialTheme.colorScheme.surfaceContainer, shape = androidx.compose.ui.graphics.RectangleShape) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = if (selectedTab?.root == true) "Root · #" else "Android · $",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.widthIn(max = 360.dp),
                    )
                    MochiButton(
                        onClick = { selectedTab?.let { onInterruptTab(it.id) } },
                        enabled = selectedTab != null && !selectedTab.finished,
                        style = MochiButtonStyle.Tonal,
                        minHeight = MochiButtonDefaults.IconSizeSmall,
                        contentPadding = MochiButtonDefaults.BarContentPadding,
                    ) { Text(stringResource(R.string.embedded_terminal_interrupt)) }
                    MochiButton(
                        onClick = { onResize(fontSize - 1) },
                        enabled = fontSize > 8f,
                        modifier = Modifier.semantics { contentDescription = "縮小終端機文字" },
                        style = MochiButtonStyle.Tonal,
                        minHeight = MochiButtonDefaults.IconSizeSmall,
                        contentPadding = MochiButtonDefaults.BarContentPadding,
                    ) { Text("A−") }
                    Text("${fontSize.toInt()} sp", style = MaterialTheme.typography.labelMedium)
                    MochiButton(
                        onClick = { onResize(fontSize + 1) },
                        enabled = fontSize < 32f,
                        modifier = Modifier.semantics { contentDescription = "放大終端機文字" },
                        style = MochiButtonStyle.Tonal,
                        minHeight = MochiButtonDefaults.IconSizeSmall,
                        contentPadding = MochiButtonDefaults.BarContentPadding,
                    ) { Text("A+") }
                }
            }
            if (selectedTab != null) {
                WorkspaceTerminalTabContent(
                    tab = selectedTab,
                    fontSize = fontSize,
                    onResize = onResize,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                )
            } else {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = when {
                            root == null || state.isCreating || state.readiness == WorkspaceTerminalReadiness.Loading -> {
                                stringResource(R.string.workspace_terminal_loading)
                            }
                            state.readiness == WorkspaceTerminalReadiness.NotInstalled -> {
                                stringResource(R.string.embedded_terminal_not_ready)
                            }
                            state.readiness == WorkspaceTerminalReadiness.Failed -> {
                                state.error ?: stringResource(R.string.embedded_terminal_start_failed)
                            }
                            else -> stringResource(R.string.workspace_terminal_no_tabs)
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (state.readiness == WorkspaceTerminalReadiness.Failed || state.readiness == WorkspaceTerminalReadiness.NotInstalled) {
                        MochiButton(
                            onClick = onCreateTab,
                            style = MochiButtonStyle.Tonal,
                            minHeight = MochiButtonDefaults.IconSizeSmall,
                            contentPadding = MochiButtonDefaults.BarContentPadding,
                        ) {
                            Text(stringResource(R.string.embedded_terminal_retry))
                        }
                    }
                    }
                }
            }
        }
    }
}

@Composable
private fun WorkspaceTerminalTabContent(
    tab: WorkspaceTerminalTab,
    fontSize: Float,
    onResize: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val terminalTextSizePx = with(LocalDensity.current) { fontSize.sp.roundToPx() }
    val terminalTypeface = remember(context) {
        ResourcesCompat.getFont(context, R.font.jetbrains_mono) ?: Typeface.MONOSPACE
    }
    var controlDown by remember(tab.id) { mutableStateOf(false) }
    var altDown by remember(tab.id) { mutableStateOf(false) }
    val latestScale = androidx.compose.runtime.rememberUpdatedState<(Float) -> Unit> { scale -> onResize((fontSize * scale).coerceIn(8f, 32f)) }
    val viewClient = remember(tab.id) {
        WorkspaceTerminalViewClient(context) { latestScale.value(it) }
    }
    viewClient.controlDown = controlDown
    viewClient.altDown = altDown

    DisposableEffect(tab.id, viewClient) {
        onDispose {
            if (tab.client.terminalView === viewClient.terminalView) {
                tab.client.terminalView = null
            }
            viewClient.terminalView = null
        }
    }

    val terminalBackground = AppPalette.colors.background.toArgb()
    var keysHeight by remember { mutableStateOf(76.dp) }
    val keysDensity = androidx.compose.ui.platform.LocalDensity.current
    // Reserve the actual key height so resizing the terminal never hides the cursor.
    RouteLayers(modifier = modifier, sampledContent = {
        Box(Modifier.fillMaxSize().background(AppPalette.colors.background).padding(bottom = keysHeight)) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { viewContext ->
                    TerminalView(viewContext, null).apply {
                        setBackgroundColor(terminalBackground)
                        isFocusable = true
                        isFocusableInTouchMode = true
                        setTextSize(terminalTextSizePx)
                        setTypeface(terminalTypeface)
                        setTerminalViewClient(viewClient)
                        attachSession(tab.session)
                        tag = tab.id
                        tab.client.terminalView = this
                        viewClient.terminalView = this
                        post {
                            viewClient.focusAndShowKeyboard()
                        }
                    }
                },
                update = { terminalView ->
                    terminalView.isFocusable = true
                    terminalView.isFocusableInTouchMode = true
                    terminalView.setTextSize(terminalTextSizePx)
                    terminalView.setTypeface(terminalTypeface)
                    terminalView.setTerminalViewClient(viewClient)
                    tab.client.terminalView = terminalView
                    viewClient.terminalView = terminalView
                    if (terminalView.tag != tab.id) {
                        terminalView.attachSession(tab.session)
                        terminalView.tag = tab.id
                    }
                    terminalView.onScreenUpdated()
                },
            )
            if (tab.finished) {
                Text(
                    text = stringResource(R.string.workspace_terminal_exited),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(12.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = AppPalette.colors.textPrimary,
                )
            }
        }
    }, overlayContent = {
        ActionDock(
            Modifier.align(Alignment.BottomCenter).onSizeChanged { keysHeight = with(keysDensity) { it.height.toDp() } },
        ) {
            TerminalExtraKeysBar(
                controlDown = controlDown,
                altDown = altDown,
                onControlToggle = { controlDown = !controlDown },
                onAltToggle = { altDown = !altDown },
                onSendText = { tab.session.writeText(it) },
            )
        }
    })
}

@Composable
private fun TerminalExtraKeysBar(
    controlDown: Boolean,
    altDown: Boolean,
    onControlToggle: () -> Unit,
    onAltToggle: () -> Unit,
    onSendText: (String) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TerminalExtraKey("ESC") { onSendText("\u001B") }
        TerminalExtraKey("TAB") { onSendText("\t") }
        TerminalExtraKey("INFO") { onSendText("sysinfo\n") }
        TerminalExtraKey("CTRL", selected = controlDown, onClick = onControlToggle)
        TerminalExtraKey("ALT", selected = altDown, onClick = onAltToggle)
        TerminalExtraKey("-") { onSendText("-") }
        TerminalExtraKey("/") { onSendText("/") }
        TerminalExtraKey("|") { onSendText("|") }
        TerminalExtraKey("←") { onSendText("\u001B[D") }
        TerminalExtraKey("↓") { onSendText("\u001B[B") }
        TerminalExtraKey("↑") { onSendText("\u001B[A") }
        TerminalExtraKey("→") { onSendText("\u001B[C") }
        TerminalExtraKey("HOME") { onSendText("\u001B[H") }
        TerminalExtraKey("END") { onSendText("\u001B[F") }
    }
}

@Composable
private fun TerminalExtraKey(
    label: String,
    selected: Boolean = false,
    onClick: () -> Unit,
) {
    MochiButton(
        style = if (selected) MochiButtonStyle.Filled else MochiButtonStyle.Tonal,
        onClick = onClick,
        modifier = Modifier.heightIn(min = 48.dp).semantics { this.selected = selected },
        minHeight = MochiButtonDefaults.IconSizeSmall,
        contentPadding = MochiButtonDefaults.BarContentPadding,
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium)
    }
}

private fun TerminalSession.writeText(text: String) {
    val bytes = text.toByteArray()
    write(bytes, 0, bytes.size)
}
