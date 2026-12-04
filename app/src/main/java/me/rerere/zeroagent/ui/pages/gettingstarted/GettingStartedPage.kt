package me.rerere.zeroagent.ui.pages.gettingstarted

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.io.File
import java.io.IOException
import kotlin.math.hypot
import kotlin.uuid.Uuid
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import me.rerere.ai.provider.ProviderManager
import me.rerere.ai.provider.ProviderSetting
import me.rerere.locallm.LocalRuntime
import me.rerere.locallm.LocalRuntimePreferences
import me.rerere.zeroagent.R
import me.rerere.zeroagent.Screen
import me.rerere.zeroagent.data.datastore.SettingsStore
import me.rerere.zeroagent.data.provider.supportsPixelAICore
import me.rerere.zeroagent.ui.components.ui.ZeroAgentModalBottomSheet
import me.rerere.zeroagent.ui.context.LocalNavController
import me.rerere.zeroagent.ui.designsystem.ZeroIcons
import me.rerere.zeroagent.ui.hooks.readBooleanPreference
import me.rerere.zeroagent.ui.hooks.readStringPreference
import me.rerere.zeroagent.ui.hooks.writeBooleanPreference
import me.rerere.zeroagent.ui.hooks.writeStringPreference
import me.rerere.zeroagent.ui.pages.setting.AddButton
import me.rerere.zeroagent.ui.pages.setting.SettingProviderDetailPage
import me.rerere.zeroagent.ui.pages.setting.components.LocalModelDownloadContent
import me.rerere.zeroagent.ui.pages.setting.components.probeProviderConnection
import me.rerere.zeroagent.ui.theme.JetbrainsMono
import org.koin.compose.koinInject

private val Ground = Color(0xFF0B0B0B)
private val Surface = Color(0xFF141414)
private val Border = Color(0xFF2A2A2A)
private val Ink = Color(0xFFF5F5F5)
private val Secondary = Color(0xFFA0A0A0)
private val Runtimes = listOf(LocalRuntime.LiteRT, LocalRuntime.LlamaCpp)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GettingStartedPage() {
    val store = koinInject<SettingsStore>()
    val runtimePreferences = koinInject<LocalRuntimePreferences>()
    val providerManager = koinInject<ProviderManager>()
    val settings by store.settingsFlow.collectAsStateWithLifecycle()
    val nav = LocalNavController.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val localFiles = remember(runtimePreferences) {
        combine(
            runtimePreferences.installedModelsFlow(LocalRuntime.LiteRT),
            runtimePreferences.installedModelsFlow(LocalRuntime.LlamaCpp),
        ) { lite, llama ->
            withContext(Dispatchers.IO) {
                Runtimes.zip(listOf(lite, llama)).associate { (runtime, entries) ->
                    runtime to entries.filterValues { File(it).isFile }.keys
                }
            }
        }
    }
    val installed by localFiles.collectAsStateWithLifecycle(initialValue = emptyMap())
    var step by rememberSaveable {
        mutableStateOf(restoreOnboardingStep(context.readStringPreference(ONBOARDING_STEP_KEY)) ?: OnboardingStep.Welcome)
    }
    fun moveTo(next: OnboardingStep) {
        if (step == next) return
        context.writeStringPreference(ONBOARDING_STEP_KEY, next.name)
        step = next
    }
    var nickname by rememberSaveable { mutableStateOf(settings.displaySetting.userNickname) }
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    var local by rememberSaveable { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var saveFailed by remember { mutableStateOf(false) }
    var checkingConnection by remember { mutableStateOf(false) }
    var connectionFailed by remember { mutableStateOf(false) }
    val selectedId = selected?.let(Uuid::parse)
    val keyboard = LocalSoftwareKeyboardController.current
    val hasAICore = remember { supportsPixelAICore() }
    val models = remember(settings.providers, installed, hasAICore) { settings.onboardingModels(installed, hasAICore) }
    var openedLocalRuntime by rememberSaveable { mutableStateOf<String?>(null) }
    var openedCloudProvider by rememberSaveable { mutableStateOf<String?>(null) }
    val providers = settings.providers.filter { provider ->
        val isLocal = provider.onboardingRuntime() != null || provider is ProviderSetting.AICore
        isLocal == local && (provider !is ProviderSetting.AICore || hasAICore)
    }
    val back: () -> Unit = {
        if (!saving) moveTo(step.previous())
    }
    BackHandler(onBack = back)
    OnboardingScreen(
        step = step,
        nickname = nickname,
        onName = { nickname = it.take(80) },
        providers = providers,
        models = models,
        selected = selectedId,
        onSelect = {
            selected = it.toString()
            connectionFailed = false
        },
        local = local,
        onLocal = { local = it },
        onProvider = { id ->
            val provider = providers.firstOrNull { it.id == id }
            if (provider?.onboardingRuntime() != null) {
                openedLocalRuntime = id.toString().takeUnless { it == openedLocalRuntime }
            } else {
                openedCloudProvider = id.toString()
            }
        },
        expandedProviderId = openedLocalRuntime?.let(Uuid::parse),
        expandedProviderContent = { provider -> LocalModelDownloadContent(provider) },
        addProvider = {
            AddButton { provider ->
                scope.launch {
                    store.update { it.copy(providers = it.providers + provider) }
                    openedCloudProvider = provider.id.toString()
                }
            }
        },
        onNext = {
            if (!saving && step == OnboardingStep.Model && models.any { it.model.id == selectedId }) {
                val nameToSave = nickname
                saving = true
                saveFailed = false
                connectionFailed = false
                scope.launch {
                    try {
                        val latestInstalled = withContext(Dispatchers.IO) {
                            Runtimes.associateWith { runtime ->
                                runtimePreferences.installedModels(runtime).filterValues { File(it).isFile }.keys
                            }
                        }
                        val candidate = store.settingsFlowRaw.first()
                            .onboardingModels(latestInstalled, hasAICore).firstOrNull { it.model.id == selectedId }
                        val provider = candidate?.provider
                        if (candidate == null || provider == null) {
                            saveFailed = true
                            return@launch
                        }
                        val verifiedProvider = if (provider.onboardingRuntime() == null) {
                            checkingConnection = true
                            val connected = try {
                                withTimeoutOrNull(15_000) {
                                    probeProviderConnection(providerManager, provider, candidate.model).isNotBlank()
                                } == true
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (_: Exception) {
                                false
                            } finally {
                                checkingConnection = false
                            }
                            if (!connected) {
                                connectionFailed = true
                                return@launch
                            }
                            provider
                        } else null
                        val firstOnboarding = !context.readBooleanPreference(ONBOARDING_COMPLETED_KEY) &&
                            !context.readBooleanPreference(GETTING_STARTED_SEEN_KEY)
                        var accepted = false
                        store.update { current ->
                            val configured = completeOnboarding(
                                current, nameToSave, selectedId, latestInstalled, hasAICore,
                                validatedProvider = verifiedProvider, firstOnboarding = firstOnboarding,
                            )
                            accepted = configured != null
                            configured ?: current
                        }
                        if (accepted) moveTo(OnboardingStep.Ready) else saveFailed = true
                    } catch (_: IOException) {
                        saveFailed = true
                    } finally {
                        saving = false
                    }
                }
            } else if (!saving && step == OnboardingStep.Name && nickname.isNotBlank()) {
                val nameToSave = nickname.trim()
                keyboard?.hide()
                saveFailed = false
                saving = true
                scope.launch {
                    try {
                        store.update { it.copy(displaySetting = it.displaySetting.copy(userNickname = nameToSave)) }
                        moveTo(OnboardingStep.Model)
                    } catch (_: IOException) {
                        saveFailed = true
                    } finally {
                        saving = false
                    }
                }
            } else if (!saving) {
                val next = step.next(nickname)
                if (next != step) keyboard?.hide()
                moveTo(next)
            }
        },
        onBack = back,
        saving = saving,
        saveFailed = saveFailed,
        checkingConnection = checkingConnection,
        connectionFailed = connectionFailed,
        onFinished = {
            context.writeBooleanPreference(ONBOARDING_COMPLETED_KEY, true)
            context.writeStringPreference(ONBOARDING_STEP_KEY, null)
            nav.clearAndNavigate(Screen.AgentHub)
        },
    )
    openedCloudProvider?.let { provider ->
        val close = { openedCloudProvider = null }
        ZeroAgentModalBottomSheet(
            onDismissRequest = close,
            shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
            sheetState = rememberBottomSheetState(
                initialValue = SheetValue.Hidden,
                enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
            ),
        ) {
            Box(Modifier.fillMaxWidth().fillMaxHeight(0.91f).imePadding()) {
                SettingProviderDetailPage(id = Uuid.parse(provider), onClose = close)
            }
        }
    }
}

@Composable
internal fun OnboardingScreen(
    step: OnboardingStep,
    nickname: String,
    onName: (String) -> Unit,
    providers: List<ProviderSetting>,
    models: List<OnboardingModel>,
    selected: Uuid?,
    onSelect: (Uuid) -> Unit,
    local: Boolean,
    onLocal: (Boolean) -> Unit,
    onProvider: (Uuid) -> Unit,
    addProvider: @Composable () -> Unit,
    onNext: () -> Unit,
    onBack: () -> Unit,
    saving: Boolean,
    saveFailed: Boolean,
    onFinished: () -> Unit,
    checkingConnection: Boolean = false,
    connectionFailed: Boolean = false,
    welcomeAlignment: Alignment.Horizontal = Alignment.CenterHorizontally,
    welcomeCompact: Boolean = false,
    expandedProviderId: Uuid? = null,
    expandedProviderContent: @Composable ColumnScope.(ProviderSetting) -> Unit = {},
) {
    AnimatedContent(
        targetState = step,
        modifier = Modifier.fillMaxSize().background(Ground).systemBarsPadding().imePadding(),
        transitionSpec = { fadeIn(tween(270)) togetherWith fadeOut(tween(180)) },
        label = "Setup step",
    ) { current ->
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            if (current == OnboardingStep.Welcome || current == OnboardingStep.Ready) DotField()
            Column(Modifier.widthIn(max = 560.dp).fillMaxSize().padding(horizontal = 24.dp)) {
                if (current == OnboardingStep.Name || current == OnboardingStep.Model) {
                    OnboardingProgress(current.ordinal, onBack)
                }
                when (current) {
                    OnboardingStep.Welcome -> {
                        Column(
                            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                            horizontalAlignment = welcomeAlignment,
                            verticalArrangement = Arrangement.spacedBy(if (welcomeCompact) 10.dp else 24.dp, Alignment.CenterVertically),
                        ) {
                            FadeUp(0) { ZeroEmblem(Modifier.size(if (welcomeCompact) 56.dp else 80.dp)) }
                            FadeUp(120) {
                                Column(horizontalAlignment = welcomeAlignment, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    SetupTitle(stringResource(R.string.onboarding_welcome))
                                    SetupSubtitle(stringResource(R.string.onboarding_welcome_subtitle))
                                }
                            }
                        }
                        FadeUp(240) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                SetupButton(stringResource(R.string.onboarding_start), true, onNext)
                                Text(
                                    stringResource(R.string.onboarding_privacy),
                                    modifier = Modifier.padding(top = 16.dp, bottom = 20.dp),
                                    color = Secondary,
                                    textAlign = TextAlign.Center,
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                    }
                    OnboardingStep.Name -> {
                        Column(
                            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = 24.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            SetupTitle(stringResource(R.string.onboarding_name_title))
                            SetupSubtitle(stringResource(R.string.onboarding_name_subtitle))
                            NameField(nickname, onName, onNext)
                        }
                        Column(Modifier.padding(bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (saveFailed) SetupSubtitle(stringResource(R.string.onboarding_name_save_error))
                            SetupButton(stringResource(R.string.onboarding_continue), nickname.isNotBlank() && !saving, onNext)
                        }
                    }
                    OnboardingStep.Model -> {
                        val ready = models.any { it.model.id == selected }
                        LazyColumn(
                            Modifier.weight(1f).fillMaxWidth().padding(top = 20.dp, bottom = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            item("heading") {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    SetupTitle(stringResource(R.string.onboarding_model_title))
                                    SetupSubtitle(stringResource(R.string.onboarding_model_subtitle))
                                    ModelTabs(local, onLocal)
                                }
                            }
                            if (!local) item("add") {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(stringResource(R.string.setting_provider_page_add_provider), Modifier.weight(1f), color = Ink)
                                    addProvider()
                                }
                            }
                            items(providers, key = { "provider-${it.id}" }) { provider ->
                                Column {
                                    ProviderRow(provider.name, provider.enabled) { onProvider(provider.id) }
                                    if (provider.id == expandedProviderId) expandedProviderContent(provider)
                                }
                            }
                            if (models.isNotEmpty()) item("model-label") {
                                Text(stringResource(R.string.onboarding_default_model), color = Ink, fontWeight = FontWeight.SemiBold)
                            }
                            if (!ready) item("model-hint") {
                                val hint = if (models.isEmpty()) R.string.onboarding_model_connect else R.string.onboarding_model_select
                                SetupSubtitle(stringResource(hint))
                            }
                            items(models, key = { "model-${it.model.id}" }) { item ->
                                ModelRow(item, selected == item.model.id) { onSelect(item.model.id) }
                            }
                        }
                        Column(Modifier.padding(bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (connectionFailed) SetupSubtitle(stringResource(R.string.onboarding_model_connection_error))
                            else if (saveFailed) SetupSubtitle(stringResource(R.string.onboarding_model_save_error))
                            val label = if (checkingConnection) R.string.onboarding_model_checking_connection else R.string.onboarding_continue
                            SetupButton(stringResource(label), ready && !saving, onNext)
                        }
                    }
                    OnboardingStep.Ready -> ReadyScreen(nickname, onFinished)
                }
            }
        }
    }
}

@Composable
private fun NameField(nickname: String, onName: (String) -> Unit, onNext: () -> Unit) {
    OutlinedTextField(
        value = nickname,
        onValueChange = onName,
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp).heightIn(min = 56.dp),
        placeholder = { Text(stringResource(R.string.onboarding_name_placeholder)) },
        trailingIcon = if (nickname.isNotEmpty()) {{
            IconButton(onClick = { onName("") }) {
                Icon(
                    imageVector = ZeroIcons.Close,
                    contentDescription = stringResource(R.string.accessibility_clear_text),
                    tint = Secondary,
                )
            }
        }} else null,
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = Ink,
            unfocusedTextColor = Ink,
            focusedContainerColor = Surface,
            unfocusedContainerColor = Surface,
            focusedBorderColor = Color.White,
            unfocusedBorderColor = Border,
            focusedPlaceholderColor = Secondary,
            unfocusedPlaceholderColor = Secondary,
            cursorColor = Ink,
        ),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { if (nickname.isNotBlank()) onNext() }),
    )
}

@Composable
private fun ModelTabs(local: Boolean, onLocal: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clip(CircleShape).background(Surface).padding(4.dp).selectableGroup()) {
        listOf(false, true).forEach { isLocal ->
            Box(
                Modifier.weight(1f).heightIn(min = 48.dp).clip(CircleShape)
                    .background(if (local == isLocal) Border else Color.Transparent)
                    .selectable(selected = local == isLocal, role = Role.Tab, onClick = { onLocal(isLocal) })
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    stringResource(if (isLocal) R.string.onboarding_local_models else R.string.onboarding_cloud_providers),
                    color = if (local == isLocal) Ink else Secondary,
                    style = MaterialTheme.typography.labelLarge,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun ProviderRow(name: String, enabled: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(10.dp))
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 4.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(6.dp).background(if (enabled) Color(0xFF9FB48B) else Color(0xFF686868), CircleShape))
        Text(name, Modifier.weight(1f), color = Ink, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Chevron(false)
    }
}

@Composable
private fun ModelRow(item: OnboardingModel, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = Modifier.fillMaxWidth().clip(shape)
            .background(if (selected) Surface else Color.Transparent).border(1.dp, if (selected) Ink else Border, shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = 62.dp).padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(item.model.displayName.ifBlank { item.model.modelId }, color = Ink, style = MaterialTheme.typography.bodyLarge,
                maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(item.providerName, color = Secondary, style = MaterialTheme.typography.labelSmall)
            Text(item.model.modelId, color = Secondary, fontFamily = JetbrainsMono, fontSize = 11.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Box(Modifier.size(20.dp).border(1.dp, if (selected) Ink else Secondary, CircleShape), contentAlignment = Alignment.Center) {
            if (selected) Box(Modifier.size(8.dp).background(Ink, CircleShape))
        }
    }
}

@Composable
private fun OnboardingProgress(index: Int, onBack: () -> Unit) {
    val description = stringResource(R.string.onboarding_step, index)
    val backLabel = stringResource(R.string.onboarding_back)
    Box(Modifier.fillMaxWidth().height(56.dp)) {
        Box(
            Modifier.align(Alignment.CenterStart).size(48.dp).clip(CircleShape)
                .background(Surface).border(1.dp, Border, CircleShape)
                .semantics { contentDescription = backLabel }.clickable(role = Role.Button, onClick = onBack),
            contentAlignment = Alignment.Center,
        ) { Chevron(true, Ink) }
        Row(Modifier.align(Alignment.Center).semantics { contentDescription = description }, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            repeat(3) { part ->
                Box(Modifier.width(22.dp).height(3.dp).background(if (part == index - 1) Ink else Border, CircleShape))
            }
        }
    }
}

@Composable
private fun Chevron(left: Boolean, color: Color = Secondary) {
    Canvas(Modifier.size(16.dp)) {
        val a = if (left) 0.62f else 0.38f
        val b = if (left) 0.37f else 0.63f
        val path = Path().apply {
            moveTo(size.width * a, size.height * 0.23f)
            lineTo(size.width * b, size.height * 0.5f)
            lineTo(size.width * a, size.height * 0.77f)
        }
        drawPath(path, color, style = Stroke(1.75.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
private fun SetupTitle(title: String) {
    Text(title, color = Ink, fontSize = 28.sp, lineHeight = 35.sp, letterSpacing = (-0.4).sp, fontWeight = FontWeight.Bold)
}

@Composable
private fun SetupSubtitle(subtitle: String) {
    Text(subtitle, color = Secondary, fontSize = 14.sp, lineHeight = 21.sp)
}

@Composable
private fun SetupButton(label: String, enabled: Boolean, onClick: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.97f else 1f, label = "Setup action press")
    Button(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
            onClick()
        },
        enabled = enabled,
        modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp).scale(scale),
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.White,
            contentColor = Color.Black,
            disabledContainerColor = Color(0xFF1F1F1F),
            disabledContentColor = Color(0xFF888888),
        ),
        interactionSource = interactions,
    ) { Text(label, fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
}

@Composable
private fun FadeUp(wait: Int, content: @Composable () -> Unit) {
    val phase = remember { Animatable(0f) }
    LaunchedEffect(Unit) { phase.animateTo(1f, tween(420, delayMillis = wait, easing = FastOutSlowInEasing)) }
    Box(Modifier.graphicsLayer {
        alpha = phase.value
        translationY = (1f - phase.value) * 16.dp.toPx()
    }) { content() }
}

@Composable
private fun DotField() {
    val pulse = rememberInfiniteTransition(label = "Dot field").animateFloat(
        initialValue = 0.67f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(4200), repeatMode = RepeatMode.Reverse),
        label = "Dot field brightness",
    )
    Canvas(Modifier.fillMaxSize()) {
        val spacing = 12.dp.toPx()
        val focus = Offset(size.width / 2f, size.height * 0.37f)
        val limit = size.minDimension * 0.64f
        var y = spacing
        while (y < size.height * 0.7f) {
            var x = spacing / 2
            while (x < size.width) {
                val decay = (1f - hypot(x - focus.x, y - focus.y) / limit).coerceIn(0f, 1f)
                if (decay > 0f) drawCircle(Color.White.copy(alpha = decay * decay * pulse.value * 0.23f), 0.9.dp.toPx(), Offset(x, y))
                x += spacing
            }
            y += spacing
        }
    }
}

@Composable
private fun ZeroEmblem(modifier: Modifier) {
    Canvas(modifier) {
        val edge = size.width
        val arc = Path().apply {
            moveTo(edge * 0.26f, edge * 0.32f)
            cubicTo(edge * 0.37f, edge * 0.11f, edge * 0.69f, edge * 0.13f, edge * 0.77f, edge * 0.37f)
            cubicTo(edge * 0.85f, edge * 0.62f, edge * 0.68f, edge * 0.83f, edge * 0.48f, edge * 0.83f)
            cubicTo(edge * 0.28f, edge * 0.83f, edge * 0.15f, edge * 0.64f, edge * 0.22f, edge * 0.48f)
        }
        drawPath(arc, Ink, style = Stroke(edge * 0.061f, cap = StrokeCap.Round))
        drawLine(Ink, Offset(edge * 0.35f, edge * 0.66f), Offset(edge * 0.65f, edge * 0.34f), edge * 0.052f, StrokeCap.Round)
    }
}

@Composable
private fun ReadyScreen(nickname: String, onFinished: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    val ring = remember { Animatable(0f) }
    val check = remember { Animatable(0f) }
    val finish by rememberUpdatedState(onFinished)
    LaunchedEffect(Unit) {
        ring.animateTo(1f, tween(550, easing = FastOutSlowInEasing))
        check.animateTo(1f, tween(300))
        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
        delay(950)
        finish()
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = maxHeight),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Canvas(Modifier.size(72.dp)) {
                val line = 2.dp.toPx()
                drawArc(Ink, -90f, ring.value * 360f, false, style = Stroke(line, cap = StrokeCap.Round))
                val start = Offset(size.width * 0.27f, size.height * 0.51f)
                val corner = Offset(size.width * 0.43f, size.height * 0.66f)
                val end = Offset(size.width * 0.72f, size.height * 0.35f)
                if (check.value > 0f) {
                    val first = (check.value / 0.35f).coerceIn(0f, 1f)
                    val last = ((check.value - 0.35f) / 0.65f).coerceIn(0f, 1f)
                    drawLine(Ink, start, start + (corner - start) * first, line, StrokeCap.Round)
                    if (last > 0f) drawLine(Ink, corner, corner + (end - corner) * last, line, StrokeCap.Round)
                }
            }
            Spacer(Modifier.height(24.dp))
            FadeUp(750) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.onboarding_ready_title, nickname.trim()), color = Ink,
                        fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    SetupSubtitle(stringResource(R.string.onboarding_ready_subtitle))
                }
            }
        }
    }
}
