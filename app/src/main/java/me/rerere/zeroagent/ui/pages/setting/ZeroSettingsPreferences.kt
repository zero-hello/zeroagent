package me.rerere.zeroagent.ui.pages.setting

import ui.feice.mochi.basic.MochiHorizontalDivider
import ui.feice.mochi.basic.MochiRadioButton
import ui.feice.mochi.shape.MochiCapsule
import app.zeroagent.mochi.mochiRoundedShape

import ui.feice.mochi.navigation.MochiTitleBar
import ui.feice.mochi.effect.glass.LocalMochiBackdrop

import android.text.format.Formatter
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import java.io.File
import java.nio.file.FileVisitResult
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.SimpleFileVisitor
import java.nio.file.attribute.BasicFileAttributes
import java.util.Locale
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.rerere.zeroagent.data.datastore.SettingsStore
import me.rerere.zeroagent.data.model.Assistant
import me.rerere.zeroagent.ui.components.ui.AgentAvatarContent
import org.koin.compose.koinInject
import kotlin.uuid.Uuid
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.rerere.zeroagent.R
import me.rerere.zeroagent.ui.components.nav.BackButton
import me.rerere.zeroagent.ui.mochi.RouteScaffold
import me.rerere.zeroagent.ui.mochi.ZeroIcons
import me.rerere.zeroagent.ui.mochi.AppPalette
import me.rerere.zeroagent.ui.hooks.rememberSharedPreferenceBoolean
import me.rerere.zeroagent.ui.theme.JetbrainsMono
import me.rerere.zeroagent.utils.ZeroAgentLanguagePolicy
import me.rerere.zeroagent.utils.ZeroAgentLocale

@Composable
fun SettingHomePage() {
    var useLastAgent by rememberSharedPreferenceBoolean("start_on_last_agent", false)
    val store = koinInject<SettingsStore>()
    val settings by store.settingsFlow.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    SettingHomeContent(useLastAgent, onSelect = { useLastAgent = it },
        agents = settings.assistants.filter(Assistant::isChatAgent), primary = settings.primaryChatAgentId,
        onPrimary = { id ->
            scope.launch {
                store.update { current ->
                    if (current.assistants.any { it.id == id && it.isChatAgent }) current.copy(primaryChatAgentId = id)
                    else current
                }
            }
        },
    )
}

@Composable
internal fun SettingHomeContent(
    useLastAgent: Boolean,
    onSelect: (Boolean) -> Unit,
    agents: List<Assistant> = emptyList(),
    primary: Uuid? = null,
    onPrimary: (Uuid) -> Unit = {},
) {
    SettingsDetail(stringResource(R.string.zero_settings_home)) {
        Row(
            SettingsGroup().selectableGroup().padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            listOf(true, false).forEach { last ->
                val selected = last == useLastAgent
                Column(
                    Modifier.weight(1f).clip(mochiRoundedShape(12.dp))
                        .selectable(selected = selected, role = Role.RadioButton, onClick = { onSelect(last) })
                        .padding(vertical = 12.dp, horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    HomePreview(last, selected)
                    Text(
                        stringResource(if (last) R.string.zero_settings_home_last else R.string.zero_settings_home_all),
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                    )
                    val colors = AppPalette.colors
                    Box(
                        Modifier.size(20.dp).clip(MochiCapsule)
                            .background(if (selected) colors.textPrimary else Color.Transparent)
                            .border(1.dp, if (selected) colors.textPrimary else colors.textMuted, MochiCapsule),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (selected) Icon(ZeroIcons.Check, null, Modifier.size(13.dp), tint = colors.background)
                    }
                }
            }
        }
        if (agents.isNotEmpty()) {
            Text(stringResource(R.string.zero_primary_agent_settings), style = MaterialTheme.typography.titleMedium)
            Column(SettingsGroup().selectableGroup().padding(12.dp)) {
                agents.forEach { agent ->
                    val selected = agent.id == primary
                    val name = agent.name.ifBlank { stringResource(R.string.app_name) }
                    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(mochiRoundedShape(12.dp))
                        .selectable(selected, role = Role.RadioButton, onClick = { onPrimary(agent.id) })
                        .padding(horizontal = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        AgentAvatarContent(name, agent.avatar, Modifier.size(32.dp))
                        Text(name, Modifier.weight(1f))
                        MochiRadioButton(selected, onClick = null)
                    }
                }
            }
        }
    }
}

@Composable
private fun HomePreview(last: Boolean, selected: Boolean) {
    val colors = AppPalette.colors
    Canvas(Modifier.widthIn(max = 96.dp).fillMaxWidth().aspectRatio(0.61f)) {
        val w = size.width
        val h = size.height
        fun line(x: Float, y: Float, width: Float, height: Float = 0.025f) {
            drawRoundRect(colors.textMuted, Offset(w * x, h * y), Size(w * width, h * height), CornerRadius(4.dp.toPx()))
        }
        val edge = if (selected) 1.5.dp.toPx() else 1.dp.toPx()
        drawRoundRect(
            if (selected) colors.textPrimary else colors.borderStrong.copy(alpha = 0.45f),
            Offset(edge / 2, edge / 2), Size(w - edge, h - edge), CornerRadius(12.dp.toPx()), style = Stroke(edge),
        )
        line(0.37f, 0.10f, 0.26f, 0.016f)
        repeat(3) { row ->
            val y = 0.28f + row * 0.15f
            if (last) {
                line(if (row == 1) 0.14f else 0.38f, y, if (row == 1) 0.58f else 0.49f, 0.064f)
            } else {
                drawCircle(colors.textMuted, w * 0.05f, Offset(w * 0.23f, h * y))
                line(0.36f, y - 0.02f, if (row == 1) 0.36f else 0.43f)
                line(0.36f, y + 0.022f, 0.30f, 0.012f)
            }
        }
        line(0.21f, 0.82f, 0.58f, 0.046f)
    }
}

@Composable
fun SettingLanguagePage() {
    val context = LocalContext.current
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    var selected by remember { mutableStateOf(ZeroAgentLocale.selectedTag(context)) }
    var failed by remember { mutableStateOf(false) }
    DisposableEffect(context, lifecycle) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) selected = ZeroAgentLocale.selectedTag(context)
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    SettingsDetail(stringResource(R.string.zeroagent_language)) {
        LanguageList(selected) { language ->
            failed = !ZeroAgentLocale.select(context, language)
            if (!failed) selected = language
        }
        if (failed) Text(stringResource(R.string.zeroagent6_language_failed), color = MaterialTheme.colorScheme.error)
    }
}

@Composable
internal fun LanguageList(selected: String, onSelect: (String) -> Unit) {
    val options = ZeroAgentLanguagePolicy.supportedTags
    Column(SettingsGroup().selectableGroup()) {
        options.forEachIndexed { index, tag ->
            val locale = Locale.forLanguageTag(tag)
            val name = when (tag) {
                "" -> stringResource(R.string.zeroagent_language_system)
                "zh-TW" -> "繁體中文（台灣）"
                "zh-HK" -> "繁體中文（香港）"
                "zh-CN" -> "简体中文"
                "en-US" -> "English (US)"
                "en-GB" -> "English (UK)"
                "pt-BR" -> "Português (Brasil)"
                "pt-PT" -> "Português (Portugal)"
                else -> locale.getDisplayLanguage(locale).replaceFirstChar { it.titlecase(locale) }
            }
            val translation = if (tag.isEmpty()) stringResource(R.string.zeroagent_language_hint)
                else locale.getDisplayName(androidx.compose.ui.platform.LocalConfiguration.current.locales[0])
            PreferenceChoice(name, tag == selected, onClick = { onSelect(tag) }, subtitle = translation)
            if (index != options.lastIndex) MochiHorizontalDivider(Modifier.padding(horizontal = 16.dp), color = AppPalette.colors.borderSubtle)
        }
    }
}

@Composable
private fun PreferenceChoice(
    name: String,
    selected: Boolean,
    onClick: () -> Unit,
    subtitle: String? = null,
    leading: (@Composable () -> Unit)? = null,
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading?.invoke()
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(name, fontWeight = FontWeight.SemiBold, fontSize = 15.5.sp)
            if (subtitle != null) Text(subtitle, color = AppPalette.colors.textSecondary, fontSize = 13.sp)
        }
        if (selected) Icon(ZeroIcons.Check, null, Modifier.size(19.dp), tint = AppPalette.colors.textPrimary)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SettingsDetail(title: String, content: @Composable ColumnScope.() -> Unit) {
    RouteScaffold(
        topBar = { MochiTitleBar(
            title = title,
            backdrop = LocalMochiBackdrop.current,
            navigationIcon = { BackButton() },
        ) },
    ) { insets ->
        Box(Modifier.fillMaxSize().padding(insets), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier.widthIn(max = 560.dp).fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                content = content,
            )
        }
    }
}

@Composable
internal fun SettingsGroup(): Modifier {
    val shape = mochiRoundedShape(22.dp)
    return Modifier.fillMaxWidth().clip(shape)
        .background(AppPalette.colors.surface).border(1.dp, AppPalette.colors.borderSubtle, shape)
}

internal class CachePreferenceState(
    val size: Long?,
    val clearing: Boolean,
    val error: Boolean,
    val clear: () -> Unit,
)

@Composable
internal fun rememberCachePreference(): CachePreferenceState {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var size by remember { mutableStateOf<Long?>(null) }
    var clearing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf(false) }
    LaunchedEffect(context) { size = withContext(Dispatchers.IO) { appCacheFiles(context.cacheDir).size } }
    return CachePreferenceState(size, clearing, error) {
        if (!clearing) {
            clearing = true
            error = false
            scope.launch {
                try {
                    val results = withContext(Dispatchers.IO) {
                        val cleared = appCacheFiles(context.cacheDir, clear = true)
                        val remaining = appCacheFiles(context.cacheDir)
                        cleared.failed to remaining.size
                    }
                    error = results.first
                    size = results.second
                } finally {
                    clearing = false
                }
            }
        }
    }
}

@Composable
internal fun CacheSize(size: Long?) {
    val context = LocalContext.current
    Text(
        if (size != null) Formatter.formatShortFileSize(context, size) else stringResource(R.string.calculating),
        fontFamily = JetbrainsMono,
        color = AppPalette.colors.textSecondary,
        style = MaterialTheme.typography.labelMedium,
    )
}

@Composable
internal fun ClearCacheDialog(clearing: Boolean, error: Boolean, onClose: () -> Unit, onConfirm: () -> Unit) {
    me.rerere.zeroagent.ui.mochi.ActionDialog(onDismissRequest = { if (!clearing) onClose() }) {
        val colors = AppPalette.colors
        Column(
            Modifier.fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(stringResource(R.string.doctor_fix_clear_cache), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(
                stringResource(if (error) R.string.zero_settings_cache_error else R.string.zero_settings_cache_desc),
                color = if (error) MaterialTheme.colorScheme.error else colors.textSecondary,
                style = MaterialTheme.typography.bodyMedium,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ui.feice.mochi.basic.MochiButton(onClick = onClose, enabled = !clearing, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.cancel)) }
                ui.feice.mochi.basic.MochiButton(onClick = onConfirm, enabled = !clearing, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.zero_settings_cache_confirm), color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

internal data class CacheResult(val size: Long = 0, val failed: Boolean = false)

internal fun appCacheFiles(cache: File, clear: Boolean = false): CacheResult {
    var size = 0L
    var failed = false
    val root = cache.toPath()
    try {
        if (!Files.isDirectory(root, java.nio.file.LinkOption.NOFOLLOW_LINKS)) return CacheResult()
        Files.walkFileTree(root, object : SimpleFileVisitor<Path>() {
            override fun visitFile(file: Path, attrs: BasicFileAttributes): FileVisitResult {
                if (attrs.isRegularFile) size += attrs.size()
                if (clear) delete(file)
                return FileVisitResult.CONTINUE
            }

            override fun visitFileFailed(file: Path, exc: java.io.IOException): FileVisitResult {
                failed = true
                return FileVisitResult.CONTINUE
            }

            override fun postVisitDirectory(dir: Path, exc: java.io.IOException?): FileVisitResult {
                if (exc != null) failed = true
                // Keep cache directories because other app services may hold their paths.
                return FileVisitResult.CONTINUE
            }

            private fun delete(file: Path) {
                try {
                    Files.deleteIfExists(file)
                } catch (_: java.io.IOException) {
                    failed = true
                }
            }
        })
    } catch (_: java.io.IOException) {
        failed = true
    } catch (_: SecurityException) {
        failed = true
    }
    return CacheResult(size, failed)
}
