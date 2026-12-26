package me.rerere.zeroagent.ui.components.ui
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.list.MochiListRow
import me.rerere.zeroagent.ui.mochi.AnchoredActions

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Icon
import ui.feice.mochi.basic.MochiIconButton as IconButton
import me.rerere.zeroagent.ui.mochi.PreferenceField as OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import me.rerere.zeroagent.ui.mochi.ZeroIcons
import me.rerere.zeroagent.R
import me.rerere.zeroagent.ui.mochi.AppPalette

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

    AnchoredActions(
        expanded = expanded,
        onExpandedChange = { expanded = it },
        modifier = modifier,
        anchorEnabled = options.isNotEmpty(),
        anchor = { toggle ->
            MochiButton(
                onClick = toggle,
                enabled = options.isNotEmpty(),
                modifier = Modifier.fillMaxWidth(),
                style = MochiButtonStyle.Tonal,
            ) {
                leading()
                Text(optionToString(selectedOption), modifier = Modifier.weight(1f))
                trailing()
                Icon(if (expanded) ZeroIcons.Up else ZeroIcons.Down, stringResource(R.string.accessibility_expand_options))
            }
        },
    ) { _, _ ->
        options.forEach { option ->
            MochiListRow(
                title = optionToString(option),
                checked = option == selectedOption,
                leading = optionLeading?.let { leadingIcon -> { leadingIcon(option) } },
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
    AnchoredActions(
        expanded = expanded,
        onExpandedChange = { expanded = it },
        modifier = modifier,
        anchorEnabled = options.isNotEmpty(),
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
            MochiListRow(
                title = optionLabel,
                checked = optionLabel == value,
                onClick = { expanded = false; onOptionSelected(option) },
            )
        }
    }
}
