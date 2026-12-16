package me.rerere.zeroagent.ui.designsystem

import io.github.neoruaa.glasmio.core.LocalGlassColors
import io.github.neoruaa.glasmio.core.defaultGlassColors
import me.rerere.zeroagent.ui.designsystem.glass.LocalZeroToastSources
import me.rerere.zeroagent.ui.designsystem.glass.ZeroToastSources
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.node.invalidateDraw
import kotlinx.coroutines.launch
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.unit.dp
import me.rerere.zeroagent.ui.theme.Typography as ZeroFlowTypography

@Immutable
data class ZeroColors(
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val borderSubtle: Color,
    val borderStrong: Color,
    val accentOlive: Color,
    val accentOliveSubtle: Color,
    val destructive: Color,
    val destructiveSubtle: Color,
    val diffAdded: Color,
    val positiveStatusInk: Color,
    val positiveStatusFill: Color,
    val negativeStatusInk: Color,
    val negativeStatusFill: Color,
    val surfacePressed: Color,
)

internal val ZeroAccentBlue = Color(0xFF2F8CFF)
internal val ZeroMessageBlue = Color(0xFF1A65C4)
internal val ZeroOnAccentBlue = Color(0xFFF4F7FB)
internal val ZeroStatusRed = Color(0xFFF25757)
internal val ZeroAccentMint = Color(0xFF34C769)
internal val ZeroAccentLavender = Color(0xFFA78BFA)

private val light = ZeroColors(
    Color(0xFFF2F4F8), Color(0xFFF6F7FA), Color(0xFFE3E6EC),
    Color(0xFF1E222B), Color(0xFF515966), Color(0xFF606979),
    Color(0x141E222B), Color(0xFF778293), Color(0xFF1965BF),
    Color(0xFFD2E4F9), Color(0xFF9F2727), Color(0xFFF8DDDE), Color(0xFF246341),
    positiveStatusInk = Color(0xFF166534), positiveStatusFill = Color(0x2E16A34A),
    negativeStatusInk = Color(0xFF991B1B), negativeStatusFill = Color(0x2EDC2626),
    surfacePressed = Color(0xFFD9DDE6),
)
private val dark = ZeroColors(
    Color(0xFF14171D), Color(0xFF232730), Color(0xFF2B303B),
    Color(0xFFEAECEF), Color(0xFFAEB6C4), Color(0xFF9AA1AE),
    Color(0x17EAECEF), Color(0xFF676E7C), Color(0xFF82B8FF),
    Color(0xFF263D58), ZeroStatusRed, Color(0xFF45292F), Color(0xFFA6C8A9),
    positiveStatusInk = Color(0xFF4ADE80), positiveStatusFill = Color(0x2E16A34A),
    negativeStatusInk = Color(0xFFF87171), negativeStatusFill = Color(0x2EDC2626),
    surfacePressed = Color(0xFF343A47),
)

object ZeroTheme {
    private val palette = compositionLocalOf { dark }
    internal fun paletteFor(isDark: Boolean): ZeroColors = if (isDark) dark else light

    val qrInk: Color get() = light.textPrimary
    val qrPaper: Color get() = light.surface
    val scrim: Color get() = light.textPrimary
    val colors: ZeroColors
        @Composable @ReadOnlyComposable get() = palette.current

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    fun Provide(isDark: Boolean, dynamicColor: Boolean = false, content: @Composable () -> Unit) {
        // Change the foreground and its surface together; interpolating only the surface
        // temporarily places dark ink on a dark surface when switching to the light theme.
        val context = LocalContext.current
        val configuration = LocalConfiguration.current
        // Restrict wallpaper tint to small accents, preserving the checked neutral surfaces.
        val colors = remember(isDark, context, configuration, dynamicColor) {
            val base = paletteFor(isDark)
            if (!dynamicColor || android.os.Build.VERSION.SDK_INT < 31) base else {
                val system = if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
                val accent = lerp(base.accentOlive, system.primary, .26f)
                val surfaceY = base.surface.luminance() + .05f
                val accentY = accent.luminance() + .05f
                if (maxOf(surfaceY, accentY) / minOf(surfaceY, accentY) >= 4.5f) {
                    base.copy(accentOlive = accent, accentOliveSubtle = lerp(base.accentOliveSubtle, system.primaryContainer, .14f))
                } else base
            }
        }
        val scheme = remember(colors, isDark) { colors.asMaterialColors(isDark) }
        val appearance = rememberZeroAppearance()
        PreloadZeroFeedback(appearance.soundEnabled)
        MaterialTheme(colorScheme = scheme, typography = ZeroFlowTypography, shapes = zeroShapes) {
            CompositionLocalProvider(
                palette provides colors,
                LocalGlassColors provides remember(isDark, colors) {
                    defaultGlassColors(isDark, colors.accentOlive).copy(
                        content = colors.textPrimary,
                        secondaryContent = colors.textSecondary,
                        tertiaryContent = colors.textMuted,
                        groupedBackground = colors.background,
                        elevatedBackground = colors.surfaceElevated,
                        separator = colors.borderSubtle,
                        destructive = colors.destructive,
                    )
                },
                LocalZeroToastSources provides (LocalZeroToastSources.current ?: remember { ZeroToastSources() }),
                LocalContentColor provides colors.textPrimary,
                LocalTextSelectionColors provides TextSelectionColors(colors.accentOlive, colors.accentOlive.copy(alpha = .25f)),
                LocalTonalElevationEnabled provides false,
                LocalRippleConfiguration provides null,
                LocalIndication provides remember(colors.textPrimary) { ZeroIndication(colors.textPrimary) },
                content = content,
            )
        }
    }
}

private fun ZeroColors.asMaterialColors(isDark: Boolean): ColorScheme {
    val base = if (isDark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = textPrimary, onPrimary = background,
        primaryContainer = surfaceElevated, onPrimaryContainer = textPrimary,
        secondary = textSecondary, onSecondary = background,
        secondaryContainer = surfaceElevated, onSecondaryContainer = textPrimary,
        tertiary = textSecondary, onTertiary = background,
        tertiaryContainer = surfaceElevated, onTertiaryContainer = textPrimary,
        background = background, onBackground = textPrimary,
        surface = surface, onSurface = textPrimary, surfaceTint = surface,
        surfaceVariant = surfaceElevated, onSurfaceVariant = textSecondary,
        surfaceDim = background, surfaceBright = surface,
        surfaceContainerLowest = background, surfaceContainerLow = surface,
        surfaceContainer = surface, surfaceContainerHigh = surfaceElevated,
        surfaceContainerHighest = surfaceElevated,
        inverseSurface = textPrimary, inverseOnSurface = background, inversePrimary = background,
        outline = textMuted, outlineVariant = borderSubtle,
        error = destructive, onError = background,
        errorContainer = destructiveSubtle, onErrorContainer = destructive,
    )
}

private val zeroShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp), small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(14.dp), large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(20.dp),
)

private data class ZeroIndication(private val ink: Color) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = object : Modifier.Node(), DrawModifierNode {
        private val presses = mutableSetOf<PressInteraction.Press>()
        private val focuses = mutableSetOf<FocusInteraction.Focus>()

        override fun onAttach() {
            coroutineScope.launch {
                interactionSource.interactions.collect { event ->
                    when (event) {
                        is PressInteraction.Press -> presses.add(event)
                        is PressInteraction.Release -> presses.remove(event.press)
                        is PressInteraction.Cancel -> presses.remove(event.press)
                        is FocusInteraction.Focus -> focuses.add(event)
                        is FocusInteraction.Unfocus -> focuses.remove(event.focus)
                        else -> Unit
                    }
                    invalidateDraw()
                }
            }
        }

        override fun onDetach() {
            presses.clear()
            focuses.clear()
        }

        override fun ContentDrawScope.draw() {
            if (presses.isEmpty()) drawContent() else scale(.985f) { this@draw.drawContent() }
            val radius = CornerRadius(8.dp.toPx())
            if (focuses.isNotEmpty()) drawRoundRect(ink.copy(alpha = .55f), cornerRadius = radius, style = Stroke(1.dp.toPx()))
        }
    }
}