package me.rerere.zeroagent.ui.pages.home

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import me.rerere.zeroagent.R
import me.rerere.zeroagent.ui.components.nav.BackButton
import me.rerere.zeroagent.ui.designsystem.ZeroIcons

private enum class LauncherMark(val isDark: Boolean, @param:DrawableRes val drawable: Int) {
    Dark1(true, R.drawable.launcher_zero_dark1),
    Dark2(true, R.drawable.launcher_zero_dark2),
    Dark3(true, R.drawable.launcher_zero_dark3),
    Light1(false, R.drawable.launcher_zero_light1),
    Light2(false, R.drawable.launcher_zero_light2),
    Light3(false, R.drawable.launcher_zero_light3),
    Dark4(true, R.drawable.launcher_zero_dark4),
    Dark5(true, R.drawable.launcher_zero_dark5),
    Light4(false, R.drawable.launcher_zero_light4),
    Light5(false, R.drawable.launcher_zero_light5);

    fun component(context: Context) = ComponentName(context.packageName, "me.rerere.zeroagent.Launcher$name")
}

private fun selectedLauncherMark(context: Context): LauncherMark {
    val manager = context.packageManager
    return LauncherMark.entries.firstOrNull {
        manager.getComponentEnabledSetting(it.component(context)) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED
    } ?: LauncherMark.Dark1
}

private fun applyLauncherMark(context: Context, new: LauncherMark) {
    val pm = context.packageManager
    val flags = PackageManager.DONT_KILL_APP
    fun state(mark: LauncherMark) = if (mark == new) PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        else PackageManager.COMPONENT_ENABLED_STATE_DISABLED
    if (Build.VERSION.SDK_INT >= 33) {
        pm.setComponentEnabledSettings(LauncherMark.entries.map { mark ->
            PackageManager.ComponentEnabledSetting(mark.component(context), state(mark), flags)
        })
    } else {
        // Keep at least one launcher activity enabled on Android 12 and 12L.
        pm.setComponentEnabledSetting(new.component(context), state(new), flags)
        LauncherMark.entries.filterNot { it == new }.forEach { mark ->
            pm.setComponentEnabledSetting(mark.component(context), state(mark), flags)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LauncherIconPage() {
    val context = LocalContext.current
    var applied by remember(context) { mutableStateOf(selectedLauncherMark(context)) }
    var selected by remember { mutableStateOf(applied) }
    var dark by remember { mutableStateOf(applied.isDark) }
    var failed by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    Scaffold(
        topBar = { CenterAlignedTopAppBar(title = { Text(stringResource(R.string.agent_hub_app_icon)) }, navigationIcon = { BackButton() }) },
        bottomBar = {
            Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 24.dp, vertical = 12.dp)) {
                if (failed) Text(stringResource(R.string.agent_hub_save_error), color = colors.error)
                Button(modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp), enabled = selected != applied, onClick = {
                    failed = runCatching { applyLauncherMark(context, selected) }.isFailure
                    if (!failed) applied = selected
                }) { Text(stringResource(R.string.agent_hub_apply)) }
            }
        },
    ) { insets ->
        Column(Modifier.padding(insets).fillMaxWidth().padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                listOf(false, true).forEachIndexed { index, tone ->
                    SegmentedButton(selected = dark == tone, onClick = { dark = tone },
                        shape = SegmentedButtonDefaults.itemShape(index, count = 2)) {
                        Text(stringResource(if (tone) R.string.agent_hub_dark else R.string.agent_hub_light))
                    }
                }
            }
            LazyVerticalGrid(columns = GridCells.Fixed(3), horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(LauncherMark.entries.filter { it.isDark == dark }, key = { it.name }) { mark ->
                    val chosen = selected == mark
                    val shape = RoundedCornerShape(18.dp)
                    Surface(shape = shape, border = BorderStroke(1.dp, if (chosen) colors.onSurface else colors.outlineVariant),
                        color = colors.surfaceContainer, modifier = Modifier.clip(shape).selectable(chosen, role = Role.RadioButton) {
                            selected = mark
                        }) {
                        Box(Modifier.aspectRatio(1f).padding(8.dp), contentAlignment = Alignment.Center) {
                            Icon(painterResource(mark.drawable), stringResource(R.string.agent_hub_app_icon) + " ${mark.name.last()}",
                                Modifier.fillMaxSize(.76f), tint = Color.Unspecified)
                            if (chosen) Surface(Modifier.align(Alignment.BottomEnd).size(22.dp), shape = CircleShape,
                                color = colors.onSurface, contentColor = colors.surface) {
                                Box(contentAlignment = Alignment.Center) { Icon(ZeroIcons.Check, null, Modifier.size(14.dp)) }
                            }
                        }
                    }
                }
            }
        }
    }
}
