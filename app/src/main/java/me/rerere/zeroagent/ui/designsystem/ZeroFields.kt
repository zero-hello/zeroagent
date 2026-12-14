package me.rerere.zeroagent.ui.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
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
import io.github.neoruaa.glasmio.glass.render.backdrops.rememberCanvasBackdrop
import io.github.neoruaa.glasmio.ui.GlasmioSlider
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import me.rerere.zeroagent.ui.designsystem.glass.ZeroGlassSurface

@Composable
private fun zeroTextFieldColors(): TextFieldColors {
    val c = ZeroTheme.colors
    return OutlinedTextFieldDefaults.colors(
        focusedContainerColor = c.surface, unfocusedContainerColor = c.surface,
        focusedBorderColor = c.borderStrong, unfocusedBorderColor = c.borderSubtle,
        focusedLabelColor = c.textPrimary, unfocusedLabelColor = c.textSecondary,
        cursorColor = c.accentOlive,
    )
}

@Composable
fun ZeroTextField(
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
    shape: Shape = MaterialTheme.shapes.medium, colors: TextFieldColors = zeroTextFieldColors(),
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
    OutlinedTextField(
        value = editor,
        onValueChange = { next ->
            if (next.text != editor.text) unapplied = next.text != lastSubmitted
            editor = next
            if (!debouncePersistence) submit()
        },
        modifier = modifier.onFocusChanged { state ->
            if (focused && !state.isFocused) submit()
            focused = state.isFocused
        },
        enabled = enabled, readOnly = readOnly, textStyle = textStyle, label = label,
        placeholder = placeholder, leadingIcon = leadingIcon, trailingIcon = trailingIcon,
        prefix = prefix, suffix = suffix, supportingText = supportingText, isError = isError,
        visualTransformation = visualTransformation, keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions, singleLine = singleLine, maxLines = maxLines,
        minLines = minLines, interactionSource = interactionSource, shape = shape, colors = colors,
    )
}

@Composable
fun ZeroTextField(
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
    shape: Shape = MaterialTheme.shapes.medium, colors: TextFieldColors = zeroTextFieldColors(),
) = OutlinedTextField(value, onValueChange, modifier, enabled = enabled, readOnly = readOnly,
    textStyle = textStyle, label = label, placeholder = placeholder, leadingIcon = leadingIcon, trailingIcon = trailingIcon,
    prefix = prefix, suffix = suffix, supportingText = supportingText, isError = isError,
    visualTransformation = visualTransformation, keyboardOptions = keyboardOptions, keyboardActions = keyboardActions,
    singleLine = singleLine, maxLines = maxLines, minLines = minLines, interactionSource = interactionSource,
    shape = shape, colors = colors)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ZeroSlider(
    value: Float, onValueChange: (Float) -> Unit, modifier: Modifier = Modifier,
    enabled: Boolean = true, valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0, onValueChangeFinished: (() -> Unit)? = null,
    colors: SliderColors = SliderDefaults.colors(), interactionSource: MutableInteractionSource? = null,
) {
    val feedback = rememberZeroFeedback()
    val backdrop = rememberCanvasBackdrop(ZeroTheme.colors.surface)
    val range = valueRange.endInclusive - valueRange.start
    require(steps >= 0)
    fun snap(input: Float): Float {
        if (steps == 0) return input
        val intervals = steps + 1
        val fraction = ((input - valueRange.start) / range).coerceIn(0f, 1f)
        return valueRange.start + (fraction * intervals).roundToInt() * range / intervals
    }
    var current by remember(valueRange, steps) { mutableFloatStateOf(value) }
    var dragging by remember(valueRange, steps) { mutableStateOf(false) }
    GlasmioSlider(
        modifier = modifier.heightIn(min = 48.dp),
        value = if (dragging) current else value,
        valueRange = valueRange,
        enabled = enabled,
        backdrop = backdrop,
        onValueChange = { raw ->
            val next = snap(raw)
            if (steps > 0 && next != (if (dragging) current else value)) feedback(ZeroFeedbackEvent.Step)
            current = next
            dragging = true
            onValueChange(next)
        },
        onValueChangeFinished = {
            dragging = false
            onValueChangeFinished?.invoke()
        },
    )
}

@Composable
fun ZeroProgressIndicator(
    modifier: Modifier = Modifier, color: Color = ZeroTheme.colors.accentOlive,
    strokeWidth: Dp = 2.dp, trackColor: Color = ZeroTheme.colors.borderSubtle,
    strokeCap: StrokeCap = StrokeCap.Round,
) = CircularProgressIndicator(modifier, color, strokeWidth, trackColor, strokeCap)

@Composable
fun ZeroProgressIndicator(
    progress: () -> Float, modifier: Modifier = Modifier, color: Color = ZeroTheme.colors.accentOlive,
    strokeWidth: Dp = 2.dp, trackColor: Color = ZeroTheme.colors.borderSubtle,
    strokeCap: StrokeCap = StrokeCap.Round,
) = CircularProgressIndicator(progress, modifier, color, strokeWidth, trackColor, strokeCap)

@Composable
fun ZeroToast(data: SnackbarData, modifier: Modifier = Modifier) {
    val c = ZeroTheme.colors
    ZeroGlassSurface(modifier, castShadow = true) {
        Snackbar(data, shape = CircleShape, containerColor = Color.Transparent,
            contentColor = c.textPrimary, actionColor = c.textPrimary,
            actionContentColor = c.textPrimary, dismissActionContentColor = c.textSecondary)
    }
}

@Composable
fun ZeroTextField(
    state: androidx.compose.foundation.text.input.TextFieldState,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    placeholder: (@Composable () -> Unit)? = null,
    lineLimits: androidx.compose.foundation.text.input.TextFieldLineLimits = androidx.compose.foundation.text.input.TextFieldLineLimits.Default,
    textStyle: TextStyle = LocalTextStyle.current,
) = OutlinedTextField(state = state, modifier = modifier, enabled = enabled, readOnly = readOnly,
    placeholder = placeholder, lineLimits = lineLimits, textStyle = textStyle,
    shape = MaterialTheme.shapes.medium, colors = zeroTextFieldColors())

enum class ZeroToastTone { Neutral, Success, Error }

@Composable
fun ZeroToast(
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
    tone: ZeroToastTone = ZeroToastTone.Neutral,
    content: @Composable () -> Unit,
) {
    val colors = ZeroTheme.colors
    ZeroGlassSurface(modifier, castShadow = true) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val dot = when (tone) {
                ZeroToastTone.Neutral -> colors.textSecondary
                ZeroToastTone.Success -> colors.accentOlive
                ZeroToastTone.Error -> colors.destructive
            }
            Box(Modifier.size(6.dp).background(dot, CircleShape))
            Box(Modifier.weight(1f)) { content() }
            action?.invoke()
        }
    }
}
