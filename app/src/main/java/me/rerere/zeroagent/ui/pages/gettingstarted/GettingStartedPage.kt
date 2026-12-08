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
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlin.math.hypot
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
    var avatar by remember(settings.displaySetting.userAvatar) { mutableStateOf(settings.displaySetting.userAvatar) }
    val notifications = context.getSystemService(android.app.NotificationManager::class.java)
    var notificationGranted by remember { mutableStateOf(notifications?.areNotificationsEnabled() == true) }
    var overlayGranted by remember { mutableStateOf(AndroidSettings.canDrawOverlays(context)) }
    fun refreshPermissions() {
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
    nickname: String = settings.displaySetting.userNickname,
    avatar: Avatar = settings.displaySetting.userAvatar,
    onNickname: (String) -> Unit = {},
    onAvatar: (Avatar) -> Unit = {},
    onOverlayPermission: () -> Unit = {},
    onRequestNotifications: () -> Unit = {},
    onProvider: (Uuid) -> Unit = {},
    addProvider: @Composable () -> Unit = {},
    onNext: () -> Unit = {},
    onSkip: () -> Unit = {},
    onPermissionsLater: () -> Unit = {},
) {
    val palette = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxSize().background(palette.background).systemBarsPadding().imePadding().padding(24.dp),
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
        Text(stringResource(heading), style = MaterialTheme.typography.headlineLarge)
        when (step) {
            0 -> Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.fillMaxWidth().height(100.dp), contentAlignment = Alignment.Center) {
                    DotField()
                    ZeroEmblem(Modifier.size(72.dp))
                }
                listOf(R.string.zero_setup_chat, R.string.zero_setup_tools, R.string.zero_setup_teams).forEach { label ->
                    SetupCard(stringResource(label))
                }
            }
            1 -> Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                EditableAgentAvatar(nickname, avatar, Modifier.size(84.dp), showLabel = true, onUpdate = onAvatar)
                OutlinedTextField(
                    value = nickname,
                    onValueChange = onNickname,
                    modifier = Modifier.fillMaxWidth(),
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
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                            .background(palette.surfaceContainer).padding(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        Text(stringResource(R.string.zero_setup_notifications), style = MaterialTheme.typography.bodyMedium)
                        if (notificationGranted) {
                            PermissionGranted()
                        } else if (canRequestNotifications) {
                            TextButton(onClick = onRequestNotifications) {
                                Text(stringResource(R.string.zero_setup_notifications_allow))
                            }
                        }
                    }
                    SetupCard(stringResource(R.string.zero_setup_files))
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                        .background(palette.surfaceContainer).padding(horizontal = 16.dp, vertical = 8.dp)) {
                        Text(stringResource(R.string.zero_setup_pip), style = MaterialTheme.typography.bodyMedium)
                        if (overlayGranted) PermissionGranted() else TextButton(onClick = onOverlayPermission) {
                            Text(stringResource(R.string.zero_setup_permission_settings))
                        }
                    }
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

@Composable
private fun SetupCard(text: String) {
    Text(
        text,
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer).padding(16.dp),
        style = MaterialTheme.typography.bodyMedium,
    )
}

@Composable
private fun DotField() {
    val pulse = rememberInfiniteTransition(label = "Dot field").animateFloat(
        initialValue = 0.67f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(4200), repeatMode = RepeatMode.Reverse),
        label = "Dot field brightness",
    )
    val ink = MaterialTheme.colorScheme.primary
    Canvas(Modifier.fillMaxSize()) {
        val spacing = 12.dp.toPx()
        val focus = Offset(size.width / 2f, size.height * 0.37f)
        val limit = size.minDimension * 0.64f
        var y = spacing
        while (y < size.height * 0.7f) {
            var x = spacing / 2
            while (x < size.width) {
                val decay = (1f - hypot(x - focus.x, y - focus.y) / limit).coerceIn(0f, 1f)
                if (decay > 0f) drawCircle(ink.copy(alpha = decay * decay * pulse.value * 0.23f), 0.9.dp.toPx(), Offset(x, y))
                x += spacing
            }
            y += spacing
        }
    }
}

@Composable
private fun ZeroEmblem(modifier: Modifier) {
    val ink = MaterialTheme.colorScheme.primary
    Canvas(modifier) {
        val edge = size.width
        val arc = Path().apply {
            moveTo(edge * 0.26f, edge * 0.32f)
            cubicTo(edge * 0.37f, edge * 0.11f, edge * 0.69f, edge * 0.13f, edge * 0.77f, edge * 0.37f)
            cubicTo(edge * 0.85f, edge * 0.62f, edge * 0.68f, edge * 0.83f, edge * 0.48f, edge * 0.83f)
            cubicTo(edge * 0.28f, edge * 0.83f, edge * 0.15f, edge * 0.64f, edge * 0.22f, edge * 0.48f)
        }
        drawPath(arc, ink, style = Stroke(edge * 0.061f, cap = StrokeCap.Round))
        drawLine(ink, Offset(edge * 0.35f, edge * 0.66f), Offset(edge * 0.65f, edge * 0.34f), edge * 0.052f, StrokeCap.Round)
    }
}
