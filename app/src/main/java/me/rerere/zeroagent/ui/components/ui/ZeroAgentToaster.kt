package me.rerere.zeroagent.ui.components.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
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
import me.rerere.hugeicons.HugeIcons
import me.rerere.hugeicons.stroke.Cancel01
import me.rerere.zeroagent.R
import me.rerere.zeroagent.ui.designsystem.ZeroTheme

@Composable
internal fun ZeroAgentToaster(state: ToasterState, darkTheme: Boolean) {
    val density = LocalDensity.current
    val colors = ZeroTheme.colors
    val bottomInset = WindowInsets.safeDrawing.union(WindowInsets.ime).getBottom(density)
    val bottomPadding = with(density) { bottomInset.toDp() } + 12.dp
    Toaster(
        state = state,
        darkTheme = darkTheme,
        richColors = false,
        alignment = Alignment.BottomCenter,
        containerPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = bottomPadding),
        contentPadding = { PaddingValues(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp) },
        background = { SolidColor(if (it.type == ToastType.Error) colors.destructiveSubtle else colors.surfaceElevated) },
        border = { BorderStroke(1.dp, colors.borderSubtle) },
        contentColor = { if (it.type == ToastType.Error) colors.destructive else colors.textPrimary },
        actionSlot = { toast ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ToasterDefaults.actionSlot(toast)
                IconButton(onClick = { state.dismiss(toast.id) }) {
                    Icon(
                        imageVector = HugeIcons.Cancel01,
                        contentDescription = stringResource(R.string.quick_chat_close),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        },
    )
}
