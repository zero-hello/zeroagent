package me.rerere.zeroagent.ui.mochi

import ui.feice.mochi.shape.MochiCapsule

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.basic.*
import kotlinx.coroutines.delay

@Composable
private fun inputColors(): TextFieldColors {
    val c = AppPalette.colors
    return OutlinedTextFieldDefaults.colors(
        focusedContainerColor = c.surface, unfocusedContainerColor = c.surface,
        focusedBorderColor = c.borderStrong, unfocusedBorderColor = c.borderSubtle,
        focusedLabelColor = c.textPrimary, unfocusedLabelColor = c.textSecondary,
        cursorColor = c.accentOlive,
    )
}


@Composable
fun PreferenceField(
    value: String, onValueChange: (String) -> Unit, modifier: Modifier = Modifier,
    enabled: Boolean = true, readOnly: Boolean = false, textStyle: TextStyle = LocalTextStyle.current,
    label: (@Composable () -> Unit)? = null, placeholder: (@Composable () -> Unit)? = null,
    leadingIcon: (@Composable () -> Unit)? = null, trailingIcon: (@Composable () -> Unit)? = null,
    prefix: (@Composable () -> Unit)? = null, suffix: (@Composable () -> Unit)? = null,
    supportingText: (@Composable () -> Unit)? = null, isError: Boolean = false,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    singleLine: Boolean = false, maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE, minLines: Int = 1,
    interactionSource: MutableInteractionSource? = null,
    shape: Shape = MochiTheme.shapes.medium, colors: TextFieldColors = inputColors(),
    debouncePersistence: Boolean = false,
) {
    var editor by remember { mutableStateOf(TextFieldValue(value)) }
    var focused by remember { mutableStateOf(false) }
    var unapplied by remember { mutableStateOf(false) }
    var lastSubmitted by remember { mutableStateOf(value) }
    val persist by rememberUpdatedState(onValueChange)

    fun submit() {
        if (!unapplied || editor.text == lastSubmitted) return
        lastSubmitted = editor.text
        unapplied = false
        persist(editor.text)
    }

    LaunchedEffect(value) {
        if ((!focused || readOnly) && !unapplied && value != editor.text) {
            editor = TextFieldValue(value, TextRange(editor.selection.end.coerceIn(0, value.length)))
            lastSubmitted = value
        }
    }
    LaunchedEffect(editor.text, editor.composition, debouncePersistence) {
        if (debouncePersistence && editor.composition == null && unapplied) {
            delay(220)
            submit()
        }
    }
    DisposableEffect(Unit) { onDispose { if (editor.composition == null) submit() } }
    val edit: (TextFieldValue) -> Unit = { next ->
            if (next.text != editor.text) unapplied = next.text != lastSubmitted
            editor = next
            if (!debouncePersistence) submit()
    }
    val fieldModifier = modifier.onFocusChanged { state ->
            if (focused && !state.isFocused) submit()
            focused = state.isFocused
    }
    // Preserve the selection and composing span when persistence is delayed.
    if (readOnly || debouncePersistence || interactionSource != null ||
        (visualTransformation != VisualTransformation.None && visualTransformation !is androidx.compose.ui.text.input.PasswordVisualTransformation)) {
        PreferenceField(value = editor, onValueChange = edit, modifier = fieldModifier, enabled = enabled,
            readOnly = readOnly, textStyle = textStyle, label = label, placeholder = placeholder,
            leadingIcon = leadingIcon, trailingIcon = trailingIcon, prefix = prefix, suffix = suffix,
            supportingText = supportingText, isError = isError, visualTransformation = visualTransformation,
            keyboardOptions = keyboardOptions, keyboardActions = keyboardActions, singleLine = singleLine,
            maxLines = maxLines, minLines = minLines, interactionSource = interactionSource, shape = shape, colors = colors)
        return
    }
    Column(modifier) {
        ProvideTextStyle(MochiTheme.textStyles.labelLarge) { label?.invoke() }
        val leading: (@Composable () -> Unit)? = if (leadingIcon == null && prefix == null) null else { { Row { leadingIcon?.invoke(); prefix?.invoke() } } }
        val trailing: (@Composable () -> Unit)? = if (trailingIcon == null && suffix == null) null else { { Row { suffix?.invoke(); trailingIcon?.invoke() } } }
        Box {
            MochiTextField(value = value, onValueChange = onValueChange, enabled = enabled,
                modifier = Modifier.fillMaxWidth().heightIn(min = if (singleLine) 48.dp else 24.dp + 24.dp * minLines),
                secure = visualTransformation is androidx.compose.ui.text.input.PasswordVisualTransformation,
                singleLine = singleLine, maxLines = maxLines, clearButton = false, textStyle = textStyle,
                keyboardOptions = keyboardOptions, keyboardActions = keyboardActions,
                leading = leading, trailing = trailing, error = if (isError) "" else null)
            if (value.isEmpty() && placeholder != null) Box(Modifier.align(Alignment.CenterStart).padding(
                start = if (leading == null) 16.dp else 52.dp, end = if (trailing == null) 16.dp else 52.dp)) {
                CompositionLocalProvider(LocalContentColor provides MochiTheme.colorScheme.onSurfaceVariant) { placeholder() }
            }
        }
        if (supportingText != null) CompositionLocalProvider(LocalContentColor provides
            if (isError) MochiTheme.colorScheme.error else MochiTheme.colorScheme.onSurfaceVariant) {
            ProvideTextStyle(MochiTheme.textStyles.bodySmall, supportingText)
        }
    }
}

@Composable
fun PreferenceField(
    value: TextFieldValue, onValueChange: (TextFieldValue) -> Unit, modifier: Modifier = Modifier,
    enabled: Boolean = true, readOnly: Boolean = false, textStyle: TextStyle = LocalTextStyle.current,
    label: (@Composable () -> Unit)? = null, placeholder: (@Composable () -> Unit)? = null,
    leadingIcon: (@Composable () -> Unit)? = null, trailingIcon: (@Composable () -> Unit)? = null,
    prefix: (@Composable () -> Unit)? = null, suffix: (@Composable () -> Unit)? = null,
    supportingText: (@Composable () -> Unit)? = null, isError: Boolean = false,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    singleLine: Boolean = false, maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE, minLines: Int = 1,
    interactionSource: MutableInteractionSource? = null,
    shape: Shape = MochiTheme.shapes.medium, colors: TextFieldColors = inputColors(),
) {
    Column(modifier) {
        label?.invoke()
        MochiSurface(shape = MochiTheme.shapes.medium, color = MochiTheme.colorScheme.surfaceContainerHigh) {
            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                leadingIcon?.invoke(); prefix?.invoke()
                androidx.compose.foundation.text.BasicTextField(
                    value = value, onValueChange = onValueChange, modifier = Modifier.weight(1f),
                    enabled = enabled, readOnly = readOnly, textStyle = textStyle.copy(color = LocalContentColor.current),
                    visualTransformation = visualTransformation, keyboardOptions = keyboardOptions,
                    keyboardActions = keyboardActions, singleLine = singleLine, maxLines = maxLines,
                    minLines = minLines, interactionSource = interactionSource,
                    decorationBox = { input -> Box { if (value.text.isEmpty()) placeholder?.invoke(); input() } },
                )
                suffix?.invoke(); trailingIcon?.invoke()
            }
        }
        supportingText?.invoke()
    }
}

@Composable
fun ProgressIndicator(
    modifier: Modifier = Modifier, color: Color = AppPalette.colors.accentOlive,
    strokeWidth: Dp = 2.dp, trackColor: Color = AppPalette.colors.borderSubtle,
    strokeCap: StrokeCap = StrokeCap.Round,
) = MochiActivityIndicator(modifier = modifier, color = color)

@Composable
fun ProgressIndicator(
    progress: () -> Float, modifier: Modifier = Modifier, color: Color = AppPalette.colors.accentOlive,
    strokeWidth: Dp = 2.dp, trackColor: Color = AppPalette.colors.borderSubtle,
    strokeCap: StrokeCap = StrokeCap.Round,
) = MochiProgressRing(progress(), modifier = modifier, color = color, strokeWidth = strokeWidth, trackColor = trackColor)

@Composable
fun Notice(data: SnackbarData, modifier: Modifier = Modifier) {
    // Keep the host's original timeout and action result, including indefinite undo prompts.
    val notice = data.visuals
    Notice(modifier = modifier, action = {
        Row(verticalAlignment = Alignment.CenterVertically) {
            notice.actionLabel?.let { action ->
                MochiButton(
                    onClick = data::performAction,
                    style = MochiButtonStyle.Tonal,
                    minHeight = MochiButtonDefaults.IconSizeSmall,
                    contentPadding = MochiButtonDefaults.BarContentPadding,
                ) { androidx.compose.material3.Text(action) }
            }
            if (notice.withDismissAction) {
                MochiIconButton(onClick = data::dismiss) {
                    androidx.compose.material3.Icon(
                        ZeroIcons.Close,
                        androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.cancel),
                    )
                }
            }
        }
    }) {
        androidx.compose.material3.Text(notice.message, color = AppPalette.colors.textPrimary)
    }
}

@Composable
fun PreferenceField(
    state: androidx.compose.foundation.text.input.TextFieldState,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    placeholder: (@Composable () -> Unit)? = null,
    lineLimits: androidx.compose.foundation.text.input.TextFieldLineLimits = androidx.compose.foundation.text.input.TextFieldLineLimits.Default,
    textStyle: TextStyle = LocalTextStyle.current,
) {
    MochiSurface(modifier, shape = MochiTheme.shapes.medium) {
        Box(Modifier.padding(12.dp)) {
            if (state.text.isEmpty()) placeholder?.invoke()
            androidx.compose.foundation.text.BasicTextField(state, enabled = enabled, readOnly = readOnly,
                lineLimits = lineLimits, textStyle = textStyle.copy(color = LocalContentColor.current))
        }
    }
}
enum class NoticeTone { Neutral, Success, Error }

@Composable
fun Notice(
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
    tone: NoticeTone = NoticeTone.Neutral,
    content: @Composable () -> Unit,
) {
    val colors = AppPalette.colors
    RoutePanel(modifier) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val dot = when (tone) {
                NoticeTone.Neutral -> colors.textSecondary
                NoticeTone.Success -> colors.accentOlive
                NoticeTone.Error -> colors.destructive
            }
            Box(Modifier.size(6.dp).background(dot, MochiCapsule))
            Box(Modifier.weight(1f)) { content() }
            action?.invoke()
        }
    }
}
