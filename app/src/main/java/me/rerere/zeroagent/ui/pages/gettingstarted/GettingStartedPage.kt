package me.rerere.zeroagent.ui.pages.gettingstarted

import me.rerere.zeroagent.ui.mochi.PreferenceField
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiButtonDefaults
import app.zeroagent.mochi.mochiRoundedShape


import me.rerere.zeroagent.ui.mochi.normalizeColorSpace
import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings as AndroidSettings
import androidx.activity.compose.BackHandler
import androidx.core.app.ActivityCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import me.rerere.zeroagent.ui.components.ui.UserContactAvatar
import me.rerere.zeroagent.ui.hooks.readBooleanPreference
import me.rerere.zeroagent.utils.getActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.border
import androidx.compose.material3.Icon
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.core.content.ContextCompat
import android.content.pm.PackageManager
import me.rerere.zeroagent.ui.mochi.ZeroAgentMark
import androidx.compose.ui.text.style.TextAlign
import me.rerere.zeroagent.ui.mochi.ZeroIcons
import me.rerere.zeroagent.ui.mochi.AppPalette
import me.rerere.zeroagent.ui.mochi.ZeroAccentBlue
import me.rerere.zeroagent.ui.mochi.ZeroAccentMint
import me.rerere.zeroagent.ui.mochi.ZeroAccentLavender
import kotlinx.coroutines.delay
import kotlin.uuid.Uuid
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import me.rerere.zeroagent.R
import me.rerere.zeroagent.Screen
import me.rerere.zeroagent.data.datastore.Settings
import me.rerere.zeroagent.data.datastore.SettingsStore
import me.rerere.zeroagent.data.datastore.prepareInitialAgent
import me.rerere.zeroagent.data.datastore.verifiedChatModel
import me.rerere.zeroagent.data.repository.ConversationRepository
import me.rerere.zeroagent.data.repository.ensurePrimaryAgentChat
import me.rerere.zeroagent.ui.context.LocalNavController
import me.rerere.zeroagent.ui.mochi.ZeroMessageBlue
import me.rerere.zeroagent.ui.mochi.ZeroOnAccentBlue
import me.rerere.zeroagent.ui.hooks.readStringPreference
import me.rerere.zeroagent.ui.hooks.writeBooleanPreference
import me.rerere.zeroagent.ui.hooks.writeStringPreference
import me.rerere.zeroagent.ui.pages.setting.AddButton
import org.koin.compose.koinInject


@Composable
fun GettingStartedPage() {
    val store = koinInject<SettingsStore>()
    val conversations = koinInject<ConversationRepository>()
    val settings by store.settingsFlow.collectAsStateWithLifecycle()
    val nav = LocalNavController.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var step by rememberSaveable {
        mutableStateOf(restoreOnboardingStep(context.readStringPreference(ONBOARDING_STEP_KEY))?.uiIndex ?: 0)
    }
    var saving by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var nickname by rememberSaveable { mutableStateOf(settings.displaySetting.userNickname) }
    val notifications = context.getSystemService(android.app.NotificationManager::class.java)
    var notificationGranted by remember { mutableStateOf(notifications?.areNotificationsEnabled() == true) }
    var overlayGranted by remember { mutableStateOf(AndroidSettings.canDrawOverlays(context)) }
    fun hasMicrophone() = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    var microphoneGranted by remember { mutableStateOf(hasMicrophone()) }
    fun refreshPermissions() {
        microphoneGranted = hasMicrophone()
        notificationGranted = notifications?.areNotificationsEnabled() == true
        overlayGranted = AndroidSettings.canDrawOverlays(context)
    }
    val permissionRequest = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { refreshPermissions() }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { refreshPermissions() }
    val appUri = Uri.fromParts("package", context.packageName, null)
    fun openSettings(intent: Intent) {
        try {
            context.startActivity(intent)
        } catch (_: android.content.ActivityNotFoundException) {
            context.startActivity(Intent(AndroidSettings.ACTION_APPLICATION_DETAILS_SETTINGS, appUri))
        }
    }
    fun moveTo(destination: Int) {
        context.writeStringPreference(ONBOARDING_STEP_KEY, listOf("Welcome", "Name", "Permissions", "Providers")[destination])
        step = destination
    }
    fun finish(requireVerified: Boolean) {
        if (saving || settings.init) return
        saving = true
        failed = false
        scope.launch {
            try {
                var agentId: Uuid? = null
                store.update { current ->
                    if (requireVerified && current.providers.none { current.verifiedChatModel(it) != null }) {
                        return@update current
                    }
                    current.prepareInitialAgent().also { agentId = it.primaryChatAgentId }
                }
                val savedAgent = agentId
                if (savedAgent == null) {
                    failed = true
                    return@launch
                }
                val conversation = conversations.ensurePrimaryAgentChat(store, savedAgent)
                context.writeBooleanPreference(ONBOARDING_COMPLETED_KEY, true)
                context.writeStringPreference(ONBOARDING_STEP_KEY, null)
                nav.clearAndNavigate(Screen.AgentHub)
                nav.navigate(Screen.Chat(conversation.id.toString()))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                failed = true
            } finally {
                saving = false
            }
        }
    }
    BackHandler { if (!saving && step > 0) moveTo(step - 1) }
    ThreeStepOnboarding(
        step = step,
        settings = settings,
        saving = saving,
        failed = failed,
        canRequestNotifications = !notificationGranted,
        notificationGranted = notificationGranted,
        overlayGranted = overlayGranted,
        microphoneGranted = microphoneGranted,
        onMicrophonePermission = {
            val permission = Manifest.permission.RECORD_AUDIO
            val requestedKey = "onboarding_microphone_requested"
            if (!context.readBooleanPreference(requestedKey, false) ||
                context.getActivity()?.let { ActivityCompat.shouldShowRequestPermissionRationale(it, permission) } == true
            ) {
                context.writeBooleanPreference(requestedKey, true)
                permissionRequest.launch(permission)
            } else openSettings(Intent(AndroidSettings.ACTION_APPLICATION_DETAILS_SETTINGS, appUri))
        },
        nickname = nickname,
        onNickname = { nickname = it.take(80) },
        onRequestNotifications = {
            val permission = Manifest.permission.POST_NOTIFICATIONS
            val canPrompt = Build.VERSION.SDK_INT >= 33 && (
                !context.readBooleanPreference("onboarding_notifications_requested", false) ||
                    context.getActivity()?.let { ActivityCompat.shouldShowRequestPermissionRationale(it, permission) } == true
                )
            if (canPrompt) {
                context.writeBooleanPreference("onboarding_notifications_requested", true)
                permissionRequest.launch(permission)
            } else {
                openSettings(Intent(AndroidSettings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(AndroidSettings.EXTRA_APP_PACKAGE, context.packageName))
            }
        },
        onOverlayPermission = { openSettings(Intent(AndroidSettings.ACTION_MANAGE_OVERLAY_PERMISSION, appUri)) },
        onProvider = { nav.navigate(Screen.SettingProviderDetail(it.toString())) },
        addProvider = {
            AddButton { provider ->
                scope.launch {
                    store.update { it.copy(providers = it.providers + provider.copyProvider(enabled = false)) }
                    nav.navigate(Screen.SettingProviderDetail(provider.id.toString()))
                }
            }
        },
        onNext = {
            when (step) {
                1 -> if (!saving && nickname.isNotBlank()) {
                    saving = true
                    failed = false
                    scope.launch {
                        try {
                            store.update { current -> current.copy(displaySetting = current.displaySetting.copy(
                                userNickname = nickname.trim(),
                            )) }
                            moveTo(2)
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            failed = true
                        } finally {
                            saving = false
                        }
                    }
                }
                3 -> finish(true)
                else -> moveTo(step + 1)
            }
        },
        onSkip = { finish(false) },
        onPermissionsLater = { moveTo(3) },
    )
}

@Composable
internal fun ThreeStepOnboarding(
    step: Int,
    settings: Settings,
    saving: Boolean = false,
    failed: Boolean = false,
    canRequestNotifications: Boolean = false,
    notificationGranted: Boolean = false,
    overlayGranted: Boolean = false,
    microphoneGranted: Boolean = false,
    nickname: String = settings.displaySetting.userNickname,
    onNickname: (String) -> Unit = {},
    onOverlayPermission: () -> Unit = {},
    onMicrophonePermission: () -> Unit = {},
    onRequestNotifications: () -> Unit = {},
    onProvider: (Uuid) -> Unit = {},
    addProvider: @Composable () -> Unit = {},
    onNext: () -> Unit = {},
    onSkip: () -> Unit = {},
    onPermissionsLater: () -> Unit = {},
) {
    val palette = MaterialTheme.colorScheme
    val banners = me.rerere.zeroagent.ui.components.ui.LocalSetupNotices.current
    val bannerHeight = with(androidx.compose.ui.platform.LocalDensity.current) {
        (banners?.values?.sum() ?: 0).toDp()
    }
    Column(
        Modifier.fillMaxSize().background(palette.background).systemBarsPadding().imePadding()
            .padding(top = bannerHeight).padding(horizontal = 24.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (step == 3) MochiButton(
            modifier = Modifier.align(Alignment.End),
            enabled = !saving && !settings.init,
            onClick = onSkip,
            style = MochiButtonStyle.Tonal,
            minHeight = MochiButtonDefaults.IconSizeSmall,
            contentPadding = MochiButtonDefaults.BarContentPadding,
        ) { Text(stringResource(R.string.zero_setup_skip)) }
        val heading = when (step) {
            0 -> R.string.zero_setup_welcome
            1 -> R.string.zero_setup_profile
            2 -> R.string.zero_setup_permissions
            else -> R.string.zero_setup_providers
        }
        if (step != 0) Text(stringResource(heading), style = MaterialTheme.typography.headlineLarge)
        when (step) {
            0 -> Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(top = 24.dp, bottom = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    ZeroAgentMark(Modifier.size(104.dp))
                    Text(stringResource(heading), modifier = Modifier.padding(top = 24.dp),
                        style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center)
                    Text(stringResource(R.string.zero_setup_welcome_description), modifier = Modifier.padding(top = 6.dp),
                        style = MaterialTheme.typography.bodyMedium, color = palette.onSurfaceVariant,
                        textAlign = TextAlign.Center)
                }
                WelcomeHighlight(0, ZeroIcons.Chat, ZeroAccentBlue, R.string.zero_setup_chat_title, R.string.zero_setup_chat)
                WelcomeHighlight(1, ZeroIcons.Tools, ZeroAccentMint, R.string.zero_setup_tools_title, R.string.zero_setup_tools)
                WelcomeHighlight(2, ZeroIcons.Puzzle, ZeroAccentLavender, R.string.zero_setup_teams_title, R.string.zero_setup_teams)
            }
            1 -> Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                UserContactAvatar(Modifier.padding(vertical = 20.dp).size(120.dp), editable = true)
                PreferenceField(
                    value = nickname,
                    onValueChange = onNickname,
                    modifier = Modifier.fillMaxWidth(),
                    shape = mochiRoundedShape(24.dp),
                    label = { Text(stringResource(R.string.agent_hub_name)) },
                    singleLine = true,
                )
            }
            2 -> {
                val scroll = rememberScrollState()
                Column(
                    Modifier.weight(1f).onboardingScrollFade(palette.background) { scroll.canScrollForward }
                        .verticalScroll(scroll).padding(bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SetupPermission(ZeroIcons.Bell, R.string.zero_setup_notifications, notificationGranted,
                        onRequestNotifications.takeIf { canRequestNotifications }, R.string.zero_setup_notifications_allow)
                    SetupPermission(ZeroIcons.Video, R.string.zero_setup_pip, overlayGranted,
                        onOverlayPermission, R.string.zero_setup_permission_settings)
                    SetupPermission(ZeroIcons.Mic, R.string.zero_setup_microphone, microphoneGranted,
                        onMicrophonePermission, R.string.zero_setup_allow_permission)
                }
            }
            else -> {
                val list = androidx.compose.foundation.lazy.rememberLazyListState()
                LazyColumn(Modifier.weight(1f).onboardingScrollFade(palette.background, { list.canScrollBackward }) { list.canScrollForward },
                    state = list, contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    addProvider()
                }
                items(settings.providers, key = { it.id.toString() }, contentType = { "provider" }) { provider ->
                    val model = settings.verifiedChatModel(provider)
                    val latency = settings.verifiedProviderModels[provider.id]?.latencyMs
                    val status = if (model != null && latency != null) {
                        stringResource(R.string.provider_reply_success, model.displayName, latency)
                    } else stringResource(R.string.zero_setup_unverified)
                    Column(
                        Modifier.fillMaxWidth().clip(mochiRoundedShape(20.dp)).background(palette.surfaceContainer)
                            .clickable { onProvider(provider.id) }.padding(16.dp),
                    ) {
                        Text(provider.name, style = MaterialTheme.typography.titleMedium)
                        Text(status, color = palette.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            }
        }
        if (failed) Text(stringResource(R.string.zero_setup_error), color = palette.error)
        if (step == 2) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                MochiButton(
                    modifier = Modifier.weight(1f),
                    onClick = onPermissionsLater,
                    style = MochiButtonStyle.Tonal,
                    minHeight = MochiButtonDefaults.IconSizeSmall,
                    contentPadding = MochiButtonDefaults.BarContentPadding,
                ) {
                    Text(stringResource(R.string.zero_setup_permissions_later))
                }
                MochiButton(
                    style = MochiButtonStyle.Filled,
                    modifier = Modifier.weight(1f),
                    enabled = !saving,
                    onClick = onNext,
                ) {
                    Text(stringResource(R.string.zero_setup_continue))
                }
            }
        } else {
            MochiButton(
                style = MochiButtonStyle.Filled,
                modifier = Modifier.fillMaxWidth(),
                enabled = !saving && when (step) {
                    1 -> nickname.isNotBlank()
                    3 -> settings.providers.any { settings.verifiedChatModel(it) != null }
                    else -> true
                },
                onClick = onNext,
            ) {
                Text(stringResource(when (step) {
                    0 -> R.string.zero_setup_start
                    1 -> R.string.zero_setup_continue
                    else -> R.string.zero_setup_start_chat
                }))
            }
        }
    }
}

internal fun Modifier.onboardingScrollFade(
    background: Color,
    canScrollBackward: () -> Boolean = { false },
    canScrollForward: () -> Boolean,
) = drawWithCache {
    val height = 14.dp.toPx().coerceAtMost(size.height)
    val top = size.height - height
    val head = Brush.verticalGradient(listOf(background, background.copy(alpha = 0f)).normalizeColorSpace(), 0f, height)
    val fade = Brush.verticalGradient(listOf(background.copy(alpha = 0f), background).normalizeColorSpace(), top, size.height)
    onDrawWithContent {
        drawContent()
        if (canScrollBackward() && height > 0f) drawRect(head, size = Size(size.width, height))
        if (canScrollForward() && height > 0f) {
            drawRect(fade, topLeft = Offset(0f, top), size = Size(size.width, height))
        }
    }
}

@Composable
private fun PermissionGranted() {
    Text(stringResource(R.string.zero_setup_permission_granted), color = me.rerere.zeroagent.ui.mochi.ZeroAccentMint,
        modifier = Modifier.padding(vertical = 8.dp))
}

@Composable
private fun SetupPermission(icon: ImageVector, title: Int, granted: Boolean, request: (() -> Unit)?, action: Int) {
    val configuration = LocalConfiguration.current
    val compact = configuration.screenWidthDp / configuration.fontScale < 320f
    val actionContent: @Composable () -> Unit = {
        if (granted) PermissionGranted()
        else if (request != null) MochiButton(
            onClick = request,
            style = MochiButtonStyle.Tonal,
            minHeight = MochiButtonDefaults.IconSizeSmall,
            contentPadding = MochiButtonDefaults.BarContentPadding,
        ) { Text(stringResource(action)) }
    }
    val card = Modifier.fillMaxWidth().clip(mochiRoundedShape(20.dp))
        .background(MaterialTheme.colorScheme.surfaceContainer).padding(horizontal = 12.dp, vertical = 8.dp)
    if (compact) {
        Column(card) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                OnboardingGlyph(icon, if (granted) ZeroAccentMint else ZeroAccentBlue)
                Text(stringResource(title), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            }
            Box(Modifier.align(Alignment.End)) { actionContent() }
        }
    } else {
        Row(card, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OnboardingGlyph(icon, if (granted) ZeroAccentMint else ZeroAccentBlue)
            Text(stringResource(title), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            actionContent()
        }
    }
}

@Composable
private fun OnboardingGlyph(icon: ImageVector, tint: Color) {
    Box(Modifier.size(38.dp).background(tint.copy(alpha = .17f), mochiRoundedShape(13.dp)),
        contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(22.dp), tint = tint)
    }
}

@Composable
private fun WelcomeHighlight(index: Int, icon: ImageVector, tint: Color, title: Int, description: Int) {
    val entry = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(index) {
        delay(45L * index)
        entry.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = .82f, stiffness = 370f))
    }
    val shape = mochiRoundedShape(18.dp)
    Row(Modifier.fillMaxWidth().graphicsLayer {
        translationY = (1f - entry.value) * 15.dp.toPx()
        alpha = .65f + .35f * entry.value.coerceIn(0f, 1f)
    }.background(MaterialTheme.colorScheme.surfaceContainer, shape)
        .border(1.dp, AppPalette.colors.borderSubtle, shape).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        OnboardingGlyph(icon, tint)
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(stringResource(title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(stringResource(description), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
