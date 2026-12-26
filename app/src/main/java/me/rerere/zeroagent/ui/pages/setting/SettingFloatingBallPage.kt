package me.rerere.zeroagent.ui.pages.setting

import ui.feice.mochi.basic.MochiRadioButton
import ui.feice.mochi.shape.MochiCapsule

import ui.feice.mochi.navigation.MochiTitleBar
import ui.feice.mochi.effect.glass.LocalMochiBackdrop
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiButtonDefaults



import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import me.rerere.zeroagent.ui.mochi.ActionDialog as AlertDialog
import ui.feice.mochi.basic.MochiButton as Button
import androidx.compose.material3.MaterialTheme
import me.rerere.zeroagent.ui.mochi.RouteScaffold as Scaffold
import ui.feice.mochi.basic.MochiSlider as Slider
import me.rerere.zeroagent.ui.components.ui.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.rerere.zeroagent.service.HaloBallView
import me.rerere.zeroagent.R
import me.rerere.zeroagent.service.FloatingBallService
import me.rerere.zeroagent.ui.components.nav.BackButton
import me.rerere.zeroagent.ui.components.ui.CardGroup
import me.rerere.zeroagent.ui.theme.CustomColors
import me.rerere.zeroagent.utils.plus
import org.koin.androidx.compose.koinViewModel
import java.io.File
import kotlin.math.roundToInt

/**
 * Settings for the always-available floating ball: master switch, the SYSTEM_ALERT_WINDOW grant
 * it depends on, how it looks (colour + icon) and a short explanation of the gestures.
 */
@Composable
fun SettingFloatingBallPage(vm: SettingVM = koinViewModel()) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by vm.settings.collectAsStateWithLifecycle()


    var overlayGranted by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    var showIdleDialog by remember { mutableStateOf(false) }
    var showIconDialog by remember { mutableStateOf(false) }
    var showColorDialog by remember { mutableStateOf(false) }
    // Draft so dragging the slider does not write DataStore on every frame; committed on release.
    var alphaDraft by remember(settings.floatingBallHiddenAlpha) {
        mutableStateOf(settings.floatingBallHiddenAlpha.toFloat())
    }
    // Same idea for the colour picker: edited locally, committed when the dialog is confirmed.
    var colorDraft by remember(showColorDialog) { mutableStateOf(settings.floatingBallColor) }

    val themePrimary = MaterialTheme.colorScheme.primary
    val ballColor = settings.floatingBallColor?.let { Color(it) } ?: themePrimary

    fun overlaySettingsIntent(): Intent =
        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION).apply {
            data = Uri.fromParts("package", context.packageName, null)
        }

    fun applyEnabled(enabled: Boolean) {
        vm.updateSettings { it.copy(floatingBallEnabled = enabled) }
        if (!enabled) {
            FloatingBallService.stop(context)
            return
        }
        if (Settings.canDrawOverlays(context)) {
            FloatingBallService.start(context)
        } else {
            // Can't show anything without the grant: send the user straight to it. Returning to
            // this page re-checks and starts the ball (see the resume observer below).
            context.startActivity(overlaySettingsIntent())
        }
    }

    // Copies the picked image next to the app's private files so the ball can render it later.
    val iconPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri: Uri? ->
        uri ?: return@rememberLauncherForActivityResult
        scope.launch {
            val target = FloatingBallService.iconFile(context)
            val copied = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        target.outputStream().use { output -> input.copyTo(output) }
                    } ?: error("Cannot open $uri")
                }.isSuccess
            }
            if (copied) {
                vm.updateSettings { it.copy(floatingBallIconPath = target.absolutePath) }
            }
        }
    }

    // Re-check the grant on resume (the user comes back from the system settings page) and, if
    // the switch is on, start the ball now that it can actually be shown.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, settings.floatingBallEnabled) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                overlayGranted = Settings.canDrawOverlays(context)
                if (overlayGranted && settings.floatingBallEnabled) {
                    FloatingBallService.start(context)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Scaffold(
        topBar = {
            MochiTitleBar(
                title = stringResource(R.string.setting_floating_ball_page_title),
                backdrop = LocalMochiBackdrop.current,
                navigationIcon = { BackButton() },
            )
        },

        containerColor = CustomColors.topBarColors.containerColor,
    ) { contentPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = contentPadding + PaddingValues(8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                CardGroup(modifier = Modifier.padding(horizontal = 8.dp)) {
                    item(
                        headlineContent = {
                            Text(stringResource(R.string.setting_floating_ball_enable_title))
                        },
                        supportingContent = {
                            Text(stringResource(R.string.setting_floating_ball_enable_desc))
                        },
                        trailingContent = {
                            Switch(
                                checked = settings.floatingBallEnabled,
                                onCheckedChange = { applyEnabled(it) },
                            )
                        },
                    )
                    item(
                        onClick = {
                            if (!overlayGranted) context.startActivity(overlaySettingsIntent())
                        },
                        headlineContent = {
                            Text(stringResource(R.string.setting_floating_ball_overlay_title))
                        },
                        supportingContent = {
                            Text(
                                stringResource(
                                    if (overlayGranted) {
                                        R.string.setting_floating_ball_overlay_granted
                                    } else {
                                        R.string.setting_floating_ball_overlay_required
                                    }
                                )
                            )
                        },
                        trailingContent = {
                            if (!overlayGranted) {
                                MochiButton(
                                    onClick = { context.startActivity(overlaySettingsIntent()) },
                                    style = MochiButtonStyle.Tonal,
                                    minHeight = MochiButtonDefaults.IconSizeSmall,
                                    contentPadding = MochiButtonDefaults.BarContentPadding,
                                ) {
                                    Text(stringResource(R.string.setting_floating_ball_overlay_grant))
                                }
                            }
                        },
                    )
                }
            }

            item {
                CardGroup(modifier = Modifier.padding(horizontal = 8.dp)) {
                    item(
                        onClick = { showIconDialog = true },
                        leadingContent = {
                            FloatingBallPreview(color = ballColor, iconPath = settings.floatingBallIconPath)
                        },
                        headlineContent = {
                            Text(stringResource(R.string.setting_floating_ball_icon_title))
                        },
                        supportingContent = {
                            Text(stringResource(R.string.setting_floating_ball_icon_desc))
                        },
                    )
                    item(
                        onClick = {
                            colorDraft = settings.floatingBallColor
                            showColorDialog = true
                        },
                        leadingContent = {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(MochiCapsule)
                                    .background(ballColor)
                            )
                        },
                        headlineContent = {
                            Text(stringResource(R.string.setting_floating_ball_color_title))
                        },
                        supportingContent = {
                            Text(
                                stringResource(
                                    if (settings.floatingBallColor == null) {
                                        R.string.setting_floating_ball_color_follow_theme
                                    } else {
                                        R.string.setting_floating_ball_color_custom
                                    }
                                )
                            )
                        },
                        trailingContent = {
                            MochiButton(
                                onClick = {
                                    colorDraft = settings.floatingBallColor
                                    showColorDialog = true
                                },
                                style = MochiButtonStyle.Tonal,
                                minHeight = MochiButtonDefaults.IconSizeSmall,
                                contentPadding = MochiButtonDefaults.BarContentPadding,
                            ) {
                                Text(stringResource(R.string.setting_floating_ball_change))
                            }
                        },
                    )
                }
            }

            item {
                CardGroup(modifier = Modifier.padding(horizontal = 8.dp)) {
                    item(
                        headlineContent = {
                            Text(stringResource(R.string.setting_floating_ball_gestures_title))
                        },
                        supportingContent = {
                            Text(stringResource(R.string.setting_floating_ball_gestures_desc))
                        },
                    )
                    item(
                        headlineContent = {
                            Text(stringResource(R.string.quick_chat_look_screen))
                        },
                        supportingContent = {
                            Text(stringResource(R.string.setting_floating_ball_screen_action_hint))
                        },
                    )
                    item(
                        headlineContent = {
                            Text(stringResource(R.string.setting_floating_ball_voice_title))
                        },
                        supportingContent = {
                            Text(stringResource(R.string.setting_floating_ball_asr_hint))
                        },
                    )
                }
            }

            item {
                CardGroup(modifier = Modifier.padding(horizontal = 8.dp)) {
                    item(
                        onClick = { showIdleDialog = true },
                        headlineContent = {
                            Text(stringResource(R.string.setting_floating_ball_idle_title))
                        },
                        supportingContent = {
                            Text(stringResource(R.string.setting_floating_ball_idle_desc))
                        },
                        trailingContent = {
                            MochiButton(
                                onClick = { showIdleDialog = true },
                                style = MochiButtonStyle.Tonal,
                                minHeight = MochiButtonDefaults.IconSizeSmall,
                                contentPadding = MochiButtonDefaults.BarContentPadding,
                            ) {
                                Text(idleSecondsLabel(settings.floatingBallIdleSeconds))
                            }
                        },
                    )
                    item(
                        headlineContent = {
                            Text(stringResource(R.string.setting_floating_ball_alpha_title))
                        },
                        supportingContent = {
                            Column {
                                Text(stringResource(R.string.setting_floating_ball_alpha_desc))
                                Slider(
                                    value = alphaDraft,
                                    onValueChange = { alphaDraft = it },
                                    onValueChangeFinished = {
                                        vm.updateSettings {
                                            it.copy(floatingBallHiddenAlpha = alphaDraft.roundToInt())
                                        }
                                    },
                                    valueRange = 20f..100f,
                                    steps = 7,
                                )
                            }
                        },
                        trailingContent = {
                            Text("${alphaDraft.roundToInt()}%")
                        },
                    )
                }
            }

            item {
                Text(
                    text = stringResource(R.string.setting_floating_ball_notes),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
        }
    }

    if (showIconDialog) {
        AlertDialog(
            onDismissRequest = { showIconDialog = false },
            title = { Text(stringResource(R.string.setting_floating_ball_icon_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            showIconDialog = false
                            iconPicker.launch("image/*")
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.setting_floating_ball_icon_pick))
                    }
                    if (settings.floatingBallIconPath.isNotBlank()) {
                        Button(
                            onClick = {
                                showIconDialog = false
                                val target = FloatingBallService.iconFile(context)
                                scope.launch {
                                    withContext(Dispatchers.IO) { runCatching { target.delete() } }
                                    vm.updateSettings { it.copy(floatingBallIconPath = "") }
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(stringResource(R.string.setting_floating_ball_icon_reset))
                        }
                    }
                }
            },
            confirmButton = {
                MochiButton(
                    onClick = { showIconDialog = false },
                    style = MochiButtonStyle.Tonal,
                    minHeight = MochiButtonDefaults.IconSizeSmall,
                    contentPadding = MochiButtonDefaults.BarContentPadding,
                ) {
                    Text(stringResource(android.R.string.cancel))
                }
            },
        )
    }

    if (showColorDialog) {
        val custom = colorDraft != null
        AlertDialog(
            onDismissRequest = { showColorDialog = false },
            title = { Text(stringResource(R.string.setting_floating_ball_color_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { colorDraft = null },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MochiRadioButton(selected = !custom, onClick = { colorDraft = null })
                        Text(stringResource(R.string.setting_floating_ball_color_follow_theme))
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (colorDraft == null) colorDraft = themePrimary.toArgb()
                            },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MochiRadioButton(
                            selected = custom,
                            onClick = { if (colorDraft == null) colorDraft = themePrimary.toArgb() },
                        )
                        Text(stringResource(R.string.setting_floating_ball_color_custom))
                    }
                    colorDraft?.let { draft ->
                        me.rerere.zeroagent.ui.mochi.ZeroColorPicker(
                            color = Color(draft),
                            onColorChange = { colorDraft = it.toArgb() },
                        )
                    }
                }
            },
            confirmButton = {
                MochiButton(
                    onClick = {
                        val value = colorDraft
                        vm.updateSettings { it.copy(floatingBallColor = value) }
                        showColorDialog = false
                    },
                    style = MochiButtonStyle.Tonal,
                    minHeight = MochiButtonDefaults.IconSizeSmall,
                    contentPadding = MochiButtonDefaults.BarContentPadding,
                ) {
                    Text(stringResource(android.R.string.ok))
                }
            },
            dismissButton = {
                MochiButton(
                    onClick = { showColorDialog = false },
                    style = MochiButtonStyle.Tonal,
                    minHeight = MochiButtonDefaults.IconSizeSmall,
                    contentPadding = MochiButtonDefaults.BarContentPadding,
                ) {
                    Text(stringResource(android.R.string.cancel))
                }
            },
        )
    }

    if (showIdleDialog) {
        AlertDialog(
            onDismissRequest = { showIdleDialog = false },
            title = { Text(stringResource(R.string.setting_floating_ball_idle_title)) },
            text = {
                Column {
                    IDLE_SECONDS_OPTIONS.forEach { option ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    vm.updateSettings {
                                        it.copy(floatingBallIdleSeconds = option)
                                    }
                                    showIdleDialog = false
                                },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            MochiRadioButton(
                                selected = settings.floatingBallIdleSeconds == option,
                                onClick = {
                                    vm.updateSettings {
                                        it.copy(floatingBallIdleSeconds = option)
                                    }
                                    showIdleDialog = false
                                },
                            )
                            Text(idleSecondsLabel(option))
                        }
                    }
                }
            },
            confirmButton = {
                MochiButton(
                    onClick = { showIdleDialog = false },
                    style = MochiButtonStyle.Tonal,
                    minHeight = MochiButtonDefaults.IconSizeSmall,
                    contentPadding = MochiButtonDefaults.BarContentPadding,
                ) {
                    Text(stringResource(android.R.string.ok))
                }
            },
        )
    }
}

/**
 * Miniature of the ball, so the appearance rows show what the user is about to get: a halo ring
 * in the theme / picked colour, or the picked image cropped into the circle. Mirrors the ring
 * geometry [me.rerere.zeroagent.service.HaloBallView] draws (the glow and the working-state orbit
 * only show on the real overlay).
 */
@Composable
private fun FloatingBallPreview(
    color: Color,
    iconPath: String,
    size: Dp = 36.dp,
) {
    Box(modifier = Modifier.size(size)) {
        if (iconPath.isNotBlank()) {
            AsyncImage(
                model = File(iconPath),
                contentDescription = null,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(MochiCapsule),
                contentScale = ContentScale.Crop,
            )
        } else {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val half = this.size.minDimension / 2f
                drawCircle(
                    color = color,
                    radius = half * HaloBallView.RING_RADIUS_FRACTION,
                    style = Stroke(width = half * HaloBallView.STROKE_FRACTION),
                )
            }
        }
    }
}

/** `0` disables the auto-tuck; anything else is a wait, in seconds. */
private val IDLE_SECONDS_OPTIONS = listOf(0, 2, 3, 5, 10)

@Composable
private fun idleSecondsLabel(seconds: Int): String =
    if (seconds <= 0) {
        stringResource(R.string.setting_floating_ball_idle_off)
    } else {
        stringResource(R.string.setting_floating_ball_idle_seconds, seconds)
    }
