package me.rerere.zeroagent.ui.components.ui

import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.foundation.BorderStroke
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import com.kyant.capsule.ContinuousRoundedRectangle
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.Role
import io.github.neoruaa.glasmio.glass.rememberCrossWindowBackdrop
import me.rerere.zeroagent.ui.designsystem.glass.LocalZeroGlassBackdrop
import me.rerere.zeroagent.ui.designsystem.glass.LocalZeroToastSources
import me.rerere.zeroagent.ui.designsystem.glass.GlassRole
import me.rerere.zeroagent.ui.designsystem.glass.ZeroGlassSurface
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.dokar.sonner.ToastType
import com.dokar.sonner.Toaster
import com.dokar.sonner.ToasterDefaults
import com.dokar.sonner.ToasterState
import me.rerere.zeroagent.ui.designsystem.ZeroIcons
import me.rerere.zeroagent.R
import me.rerere.zeroagent.ui.designsystem.ZeroTheme

internal val LocalSetupNotices = staticCompositionLocalOf<SnapshotStateMap<Any, Int>?> { null }

@Composable
internal fun ZeroAgentToaster(state: ToasterState, darkTheme: Boolean) {
    val density = LocalDensity.current
    val colors = ZeroTheme.colors
    val topInset = WindowInsets.safeDrawing.getTop(density)
    val setupNotices = LocalSetupNotices.current
    val topPadding = with(density) { topInset.toDp() } + if (setupNotices != null) 0.dp else 80.dp
    val owner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    androidx.compose.runtime.LaunchedEffect(state, owner) {
        owner.lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
            TopNotice.attachHost()
            try {
                for (notice in TopNotice.queue) state.show(notice.first, duration = notice.second)
            } finally { TopNotice.detachHost() }
        }
    }
    Toaster(
        state = state,
        darkTheme = darkTheme,
        richColors = false,
        alignment = Alignment.TopCenter,
        containerPadding = PaddingValues(start = 12.dp, end = 12.dp, top = topPadding),
        contentPadding = { PaddingValues(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp) },
        background = { SolidColor(colors.surfaceElevated.copy(alpha = .99f)) },
        border = { BorderStroke(0.dp, Color.Transparent) },
        elevation = 0.dp,
        shape = { ContinuousRoundedRectangle(24.dp) },
        toastBox = { toast, content ->
            val notice = androidx.compose.runtime.remember(toast.id) { Any() }
            DisposableEffect(setupNotices, notice) {
                onDispose { setupNotices?.remove(notice) }
            }
            val measure = if (setupNotices != null) Modifier.onSizeChanged {
                setupNotices[notice] = it.height
            } else Modifier
            Box(measure.dismissUp { state.dismiss(toast.id) }) { content() }
        },
        contentColor = { if (it.type == ToastType.Error) colors.destructive else colors.textPrimary },
        actionSlot = { toast ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ToasterDefaults.actionSlot(toast)
                Box(
                    Modifier.size(48.dp).clickable(
                        interactionSource = null, indication = null, role = Role.Button,
                        onClick = { state.dismiss(toast.id) },
                    ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = ZeroIcons.Close,
                        contentDescription = stringResource(R.string.quick_chat_close),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        },
    )
}
