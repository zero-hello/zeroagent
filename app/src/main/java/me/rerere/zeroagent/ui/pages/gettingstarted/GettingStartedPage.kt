package me.rerere.zeroagent.ui.pages.gettingstarted

import me.rerere.zeroagent.ui.designsystem.normalizeColorSpace
import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings as AndroidSettings
import androidx.activity.compose.BackHandler
import androidx.core.app.ActivityCompat
import androidx.compose.material3.OutlinedTextField
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import me.rerere.zeroagent.data.model.Avatar
import me.rerere.zeroagent.ui.components.ui.EditableAgentAvatar
import me.rerere.zeroagent.ui.hooks.readBooleanPreference
import me.rerere.zeroagent.utils.getActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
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
import me.rerere.zeroagent.ui.components.ui.ZeroFlowAvatar
import me.rerere.zeroagent.ui.designsystem.ZeroIcons
import me.rerere.zeroagent.ui.designsystem.ZeroTheme
import me.rerere.zeroagent.ui.designsystem.ZeroAccentBlue
import me.rerere.zeroagent.ui.designsystem.ZeroAccentMint
import me.rerere.zeroagent.ui.designsystem.ZeroAccentLavender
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
import me.rerere.zeroagent.ui.designsystem.ZeroMessageBlue
import me.rerere.zeroagent.ui.designsystem.ZeroOnAccentBlue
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
    var avatar by remember(settings.displaySetting.userAvatar) { mutableStateOf(settings.displaySetting.userAvatar.onboardingDefault()) }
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
        avatar = avatar,
        onNickname = { nickname = it.take(80) },
        onAvatar = { avatar = it },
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
                                userNickname = nickname.trim(), userAvatar = avatar,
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
    avatar: Avatar = settings.displaySetting.userAvatar.onboardingDefault(),
    onNickname: (String) -> Unit = {},
    onAvatar: (Avatar) -> Unit = {},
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
    val ground = if (step == 0) Modifier.drawWithCache {
        val light = Brush.radialGradient(listOf(ZeroAccentBlue.copy(alpha = .15f), palette.background).normalizeColorSpace(),
            center = Offset(size.width * .55f, size.height * .22f), radius = size.width * .84f)
        onDrawBehind { drawRect(light) }
    } else Modifier
    Column(
        Modifier.fillMaxSize().background(palette.background).then(ground).systemBarsPadding().imePadding().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            repeat(4) { index ->
                Box(Modifier.weight(1f).padding(end = 6.dp).height(4.dp).clip(CircleShape)
                    .background(if (index <= step) ZeroMessageBlue else palette.surfaceVariant))
            }
            if (step == 3) TextButton(enabled = !saving && !settings.init, onClick = { onSkip() }) {
                Text(stringResource(R.string.zero_setup_skip))
            }
        }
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
                WelcomeOrbit()
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(heading), style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.zero_setup_welcome_description), style = MaterialTheme.typography.bodyMedium,
                        color = palette.onSurfaceVariant)
                }
                WelcomeHighlight(0, ZeroIcons.Chat, ZeroAccentBlue, R.string.zero_setup_chat_title, R.string.zero_setup_chat)
                WelcomeHighlight(1, ZeroIcons.Tools, ZeroAccentMint, R.string.zero_setup_tools_title, R.string.zero_setup_tools)
                WelcomeHighlight(2, ZeroIcons.Robot, ZeroAccentLavender, R.string.zero_setup_teams_title, R.string.zero_setup_teams)
            }
            1 -> Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                EditableAgentAvatar(nickname, avatar, Modifier.size(132.dp), showLabel = true, onUpdate = onAvatar)
                TextButton(onClick = {
                    val current = (avatar as? Avatar.Character)?.index
                    onAvatar(Avatar.Character((0 until 24).filter { it != current }.random()))
                }) {
                    Icon(ZeroIcons.Refresh, null, Modifier.size(18.dp))
                    Text(stringResource(R.string.zero_setup_random_avatar), Modifier.padding(start = 6.dp))
                }
                OutlinedTextField(
                    value = nickname,
                    onValueChange = onNickname,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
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
            else -> LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(palette.surfaceContainer)
                            .clickable { onProvider(provider.id) }.padding(16.dp),
                    ) {
                        Text(provider.name, style = MaterialTheme.typography.titleMedium)
                        Text(status, color = palette.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        if (failed) Text(stringResource(R.string.zero_setup_error), color = palette.error)
        if (step == 2) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                TextButton(modifier = Modifier.weight(1f), onClick = onPermissionsLater) {
                    Text(stringResource(R.string.zero_setup_permissions_later))
                }
                Button(modifier = Modifier.weight(1f), enabled = !saving, onClick = onNext,
                    colors = ButtonDefaults.buttonColors(containerColor = ZeroMessageBlue, contentColor = ZeroOnAccentBlue)) {
                    Text(stringResource(R.string.zero_setup_continue))
                }
            }
        } else {
            Button(
                modifier = Modifier.fillMaxWidth(),
                enabled = !saving && when (step) {
                    1 -> nickname.isNotBlank()
                    3 -> settings.providers.any { settings.verifiedChatModel(it) != null }
                    else -> true
                },
                colors = ButtonDefaults.buttonColors(containerColor = ZeroMessageBlue, contentColor = ZeroOnAccentBlue),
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

private fun Modifier.onboardingScrollFade(
    background: Color,
    canScrollForward: () -> Boolean,
) = drawWithCache {
    val height = 14.dp.toPx().coerceAtMost(size.height)
    val top = size.height - height
    val fade = Brush.verticalGradient(listOf(background.copy(alpha = 0f), background).normalizeColorSpace(), top, size.height)
    onDrawWithContent {
        drawContent()
        if (canScrollForward() && height > 0f) {
            drawRect(fade, topLeft = Offset(0f, top), size = Size(size.width, height))
        }
    }
}

@Composable
private fun PermissionGranted() {
    Text(stringResource(R.string.zero_setup_permission_granted), color = me.rerere.zeroagent.ui.designsystem.ZeroAccentMint,
        modifier = Modifier.padding(vertical = 8.dp))
}

internal fun Avatar.onboardingDefault(): Avatar = if (this == Avatar.Dummy) Avatar.Character(8) else this

@Composable
private fun SetupPermission(icon: ImageVector, title: Int, granted: Boolean, request: (() -> Unit)?, action: Int) {
    val configuration = LocalConfiguration.current
    val compact = configuration.screenWidthDp / configuration.fontScale < 320f
    val actionContent: @Composable () -> Unit = {
        if (granted) PermissionGranted()
        else if (request != null) TextButton(onClick = request) { Text(stringResource(action)) }
    }
    val card = Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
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
    Box(Modifier.size(38.dp).background(tint.copy(alpha = .17f), RoundedCornerShape(13.dp)),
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
    val shape = RoundedCornerShape(18.dp)
    Row(Modifier.fillMaxWidth().graphicsLayer {
        translationY = (1f - entry.value) * 15.dp.toPx()
        alpha = .65f + .35f * entry.value.coerceIn(0f, 1f)
    }.background(MaterialTheme.colorScheme.surfaceContainer, shape)
        .border(1.dp, ZeroTheme.colors.borderSubtle, shape).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        OnboardingGlyph(icon, tint)
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(stringResource(title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(stringResource(description), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun WelcomeOrbit() {
    val motion = rememberInfiniteTransition(label = "Welcome orbit")
    val orbit by motion.animateFloat(0f, 360f, infiniteRepeatable(tween(15000, easing = androidx.compose.animation.core.LinearEasing)), label = "Orbit")
    val hover by motion.animateFloat(-1f, 1f, infiniteRepeatable(tween(1900), RepeatMode.Reverse), label = "Welcome character")
    val orbitColors = listOf(ZeroAccentMint, ZeroAccentBlue, ZeroAccentLavender, ZeroAccentMint)
    Box(Modifier.fillMaxWidth().height(166.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.fillMaxSize().drawWithCache {
            val ring = size.height * .42f
            val origin = Offset(size.width / 2f, size.height / 2f)
            val halo = Brush.radialGradient(listOf(ZeroAccentLavender.copy(alpha = .25f), Color.Transparent).normalizeColorSpace(),
                center = origin, radius = ring * 1.55f)
            val prism = Brush.sweepGradient(orbitColors.normalizeColorSpace(), origin)
            val stroke = Stroke(2.2.dp.toPx(), cap = StrokeCap.Round)
            val stars = listOf(Offset(.19f,.40f), Offset(.24f,.70f), Offset(.77f,.17f), Offset(.82f,.59f))
            onDrawBehind {
                drawCircle(halo, ring * 1.55f)
                drawCircle(prism, ring, style = stroke)
                drawCircle(prism, ring * 1.14f, alpha = .24f, style = Stroke(1.dp.toPx()))
                stars.forEachIndexed { i, point ->
                    drawCircle(orbitColors[i], if (i % 2 == 0) 2.3.dp.toPx() else 1.4.dp.toPx(),
                        Offset(point.x * size.width, point.y * size.height), alpha = .72f)
                }
                repeat(3) { i ->
                    val angle = (orbit + i * 120f) * (kotlin.math.PI.toFloat() / 180f)
                    drawCircle(orbitColors[i], 3.5.dp.toPx(), center + Offset(kotlin.math.cos(angle) * ring, kotlin.math.sin(angle) * ring))
                }
            }
        })
        ZeroFlowAvatar("ZeroAgent", Avatar.Character(8), Modifier.size(92.dp).graphicsLayer { translationY = hover * 5.dp.toPx() })
    }
}
