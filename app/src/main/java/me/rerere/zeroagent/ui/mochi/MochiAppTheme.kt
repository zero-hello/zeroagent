package me.rerere.zeroagent.ui.mochi

import androidx.compose.runtime.*
import androidx.compose.foundation.layout.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import ui.feice.mochi.theme.MochiTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import ui.feice.mochi.theme.ColorSchemeMode
import ui.feice.mochi.theme.ThemeController
import ui.feice.mochi.theme.MochiMaterials
import ui.feice.mochi.theme.MochiGlass
import ui.feice.mochi.theme.MochiGlassStyle
import ui.feice.mochi.theme.mochiGlassMaterials

// The non-Compose overlay service also needs stable foreground/status colours at startup.

@Immutable
data class BrandColors(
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

private val light = BrandColors(
    Color(0xFFF2F4F8), Color(0xFFF6F7FA), Color(0xFFE3E6EC),
    Color(0xFF1E222B), Color(0xFF515966), Color(0xFF606979),
    Color(0x141E222B), Color(0xFF778293), Color(0xFF1965BF),
    Color(0xFFD2E4F9), Color(0xFF9F2727), Color(0xFFF8DDDE), Color(0xFF246341),
    positiveStatusInk = Color(0xFF166534), positiveStatusFill = Color(0x2E16A34A),
    negativeStatusInk = Color(0xFF991B1B), negativeStatusFill = Color(0x2EDC2626),
    surfacePressed = Color(0xFFD9DDE6),
)
private val dark = BrandColors(
    Color(0xFF14171D), Color(0xFF232730), Color(0xFF2B303B),
    Color(0xFFEAECEF), Color(0xFFAEB6C4), Color(0xFF9AA1AE),
    Color(0x17EAECEF), Color(0xFF676E7C), Color(0xFF82B8FF),
    Color(0xFF263D58), ZeroStatusRed, Color(0xFF45292F), Color(0xFFA6C8A9),
    positiveStatusInk = Color(0xFF4ADE80), positiveStatusFill = Color(0x2E16A34A),
    negativeStatusInk = Color(0xFFF87171), negativeStatusFill = Color(0x2EDC2626),
    surfacePressed = Color(0xFF343A47),
)

object AppPalette {
    internal val palette = compositionLocalOf { dark }
    internal fun paletteFor(isDark: Boolean): BrandColors = if (isDark) dark else light

    val qrInk: Color get() = light.textPrimary
    val qrPaper: Color get() = light.surface
    val scrim: Color get() = light.textPrimary
    val colors: BrandColors
        @Composable @ReadOnlyComposable get() = palette.current

}

@Composable
internal fun AppStyle(isDark: Boolean, dynamicColor: Boolean = false, glass: Boolean = true, content: @Composable () -> Unit) {
    val controller = remember(isDark, dynamicColor) {
        val mode = when {
            dynamicColor && isDark -> ColorSchemeMode.MonetDark
            dynamicColor -> ColorSchemeMode.MonetLight
            isDark -> ColorSchemeMode.Dark
            else -> ColorSchemeMode.Light
        }
        ThemeController(mode, keyColor = ZeroAccentBlue)
    }
    val materials = remember(glass) {
        if (glass) mochiGlassMaterials(glass = MochiGlass(style = MochiGlassStyle.Frosted)) else MochiMaterials()
    }
    val appearance = rememberZeroAppearance()
    PreloadZeroFeedback(appearance.soundEnabled)
    MochiTheme(controller = controller, materials = materials, systemBarAppearance = false) {
        val c = MochiTheme.colorScheme
        val t = MochiTheme.textStyles
        // Feed the same tokens to existing rich text, AndroidX adaptive panes and markdown.
        val androidColors = remember(c) {
            (if (c.isDark) androidx.compose.material3.darkColorScheme() else androidx.compose.material3.lightColorScheme()).copy(
                primary = c.primary,
                onPrimary = c.onPrimary,
                primaryContainer = c.primaryContainer,
                onPrimaryContainer = c.onPrimaryContainer,
                secondary = c.secondary,
                onSecondary = c.onSecondary,
                secondaryContainer = c.secondaryContainer,
                onSecondaryContainer = c.onSecondaryContainer,
                tertiary = c.tertiary,
                onTertiary = c.onTertiary,
                tertiaryContainer = c.tertiaryContainer,
                onTertiaryContainer = c.onTertiaryContainer,
                background = c.background,
                onBackground = c.onBackground,
                surface = c.surface,
                onSurface = c.onSurface,
                surfaceVariant = c.surfaceVariant,
                onSurfaceVariant = c.onSurfaceVariant,
                surfaceTint = c.surfaceTint,
                inverseSurface = c.inverseSurface,
                inverseOnSurface = c.inverseOnSurface,
                inversePrimary = c.inversePrimary,
                error = c.error,
                onError = c.onError,
                errorContainer = c.errorContainer,
                onErrorContainer = c.onErrorContainer,
                outline = c.outline,
                outlineVariant = c.outlineVariant,
                scrim = c.scrim,
                surfaceBright = c.surfaceBright,
                surfaceDim = c.surfaceDim,
                surfaceContainerLowest = c.surfaceContainerLowest,
                surfaceContainerLow = c.surfaceContainerLow,
                surfaceContainer = c.surfaceContainer,
                surfaceContainerHigh = c.surfaceContainerHigh,
                surfaceContainerHighest = c.surfaceContainerHighest,
            )
        }
        val typography = remember(t) { Typography(
            displayLarge = t.displayLarge,
            displayMedium = t.displayMedium,
            displaySmall = t.displaySmall,
            headlineLarge = t.headlineLarge,
            headlineMedium = t.headlineMedium,
            headlineSmall = t.headlineSmall,
            titleLarge = t.titleLarge,
            titleMedium = t.titleMedium,
            titleSmall = t.titleSmall,
            bodyLarge = t.bodyLarge,
            bodyMedium = t.bodyMedium,
            bodySmall = t.bodySmall,
            labelLarge = t.labelLarge,
            labelMedium = t.labelMedium,
            labelSmall = t.labelSmall,
        ) }
        val colors = remember(c) { AppPalette.paletteFor(c.isDark).copy(
            background = c.background, surface = c.surfaceContainerLow, surfaceElevated = c.surfaceContainerHigh,
            textPrimary = c.onSurface, textSecondary = c.onSurfaceVariant, textMuted = c.onSurfaceVariant,
            accentOlive = c.primary, accentOliveSubtle = c.primaryContainer, borderSubtle = c.outlineVariant,
            borderStrong = c.outline, destructive = c.error, destructiveSubtle = c.errorContainer,
            negativeStatusInk = c.error, negativeStatusFill = c.errorContainer, surfacePressed = c.surfaceContainerHighest,
        ) }
        MaterialTheme(colorScheme = androidColors, typography = typography) {
            CompositionLocalProvider(
                AppPalette.palette provides colors,
                androidx.compose.material3.LocalContentColor provides c.onSurface,
                LocalTextSelectionColors provides TextSelectionColors(c.primary, c.primary.copy(alpha = .25f)),
                content = content,
            )
        }
    }
}
