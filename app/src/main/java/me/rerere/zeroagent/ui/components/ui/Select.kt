package me.rerere.zeroagent.ui.components.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Icon
import me.rerere.zeroagent.ui.designsystem.ZeroIconButton as IconButton
import me.rerere.zeroagent.ui.designsystem.ZeroTextField as OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import me.rerere.zeroagent.ui.designsystem.ZeroIcons
import me.rerere.zeroagent.R
import io.github.neoruaa.glasmio.ui.GlasmioButton
import io.github.neoruaa.glasmio.ui.GlasmioMenu
import io.github.neoruaa.glasmio.ui.GlasmioMenuItem
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberCanvasBackdrop
import me.rerere.zeroagent.ui.designsystem.ZeroTheme

@Composable
fun <T> Select(
    options: List<T>,
    selectedOption: T,
    onOptionSelected: (T) -> Unit,
    modifier: Modifier = Modifier,
    optionToString: @Composable (T) -> String = { it.toString() },
    optionLeading: @Composable ((T) -> Unit)? = null,
    leading: @Composable () -> Unit = {},
    trailing: @Composable () -> Unit = {}
) {
    var expanded by remember { mutableStateOf(false) }

    GlasmioMenu(
        expanded = expanded, onExpandedChange = { expanded = it }, modifier = modifier,
        itemCount = options.size, anchorEnabled = options.isNotEmpty(),
        backdrop = rememberCanvasBackdrop(ZeroTheme.colors.surfaceElevated),
        keepAnchorVisible = true, morphFromAnchor = false, exportChildBackdrop = false,
        anchor = { toggle ->
            GlasmioButton(onClick = toggle, enabled = options.isNotEmpty(), modifier = Modifier.fillMaxWidth()) {
                leading()
                Text(optionToString(selectedOption), modifier = Modifier.weight(1f))
                trailing()
                Icon(if (expanded) ZeroIcons.Up else ZeroIcons.Down, stringResource(R.string.accessibility_expand_options))
            }
        },
    ) { _, _ ->
        options.forEach { option ->
            GlasmioMenuItem(
                title = optionToString(option), checked = option == selectedOption,
                icon = optionLeading?.let { leadingIcon -> { leadingIcon(option) } },
                onClick = { expanded = false; onOptionSelected(option) },
            )
        }
    }
}

@Composable
fun <T> SelectTextField(
    value: String,
    options: List<T>,
    onOptionSelected: (T) -> Unit,
    modifier: Modifier = Modifier,
    onValueChange: (String) -> Unit = {},
    readOnly: Boolean = false,
    label: @Composable (() -> Unit)? = null,
    placeholder: @Composable (() -> Unit)? = null,
    optionToString: @Composable (T) -> String = { it.toString() },
) {
    var expanded by remember { mutableStateOf(false) }
    GlasmioMenu(
        expanded = expanded, onExpandedChange = { expanded = it }, modifier = modifier,
        itemCount = options.size, anchorEnabled = options.isNotEmpty(),
        backdrop = rememberCanvasBackdrop(ZeroTheme.colors.surfaceElevated),
        keepAnchorVisible = true, morphFromAnchor = false, exportChildBackdrop = false,
        anchor = { toggle ->
            Box {
                OutlinedTextField(
                    value = value,
                    onValueChange = onValueChange,
                    readOnly = readOnly,
                    label = label,
                    placeholder = placeholder,
                    modifier = Modifier
                        .fillMaxWidth(),
                    trailingIcon = {
                        IconButton(onClick = { toggle() }) {
                            Icon(
                                imageVector = if (expanded) ZeroIcons.Up else ZeroIcons.Down,
                                contentDescription = stringResource(R.string.accessibility_expand_options)
                            )
                        }
                    }
                )

                // 只读时整个输入框都可点击展开, 且不会抢焦点弹出输入法
                if (readOnly) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { toggle() }
                    )
                }
            }
        },
    ) { _, _ ->
        options.forEach { option ->
            val optionLabel = optionToString(option)
            GlasmioMenuItem(
                title = optionLabel, checked = optionLabel == value,
                onClick = { expanded = false; onOptionSelected(option) },
            )
        }
    }
}
