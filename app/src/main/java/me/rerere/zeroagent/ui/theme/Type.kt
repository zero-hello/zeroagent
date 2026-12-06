package me.rerere.zeroagent.ui.theme

import android.content.Context
import android.graphics.Typeface
import android.graphics.fonts.Font as PlatformFont
import android.graphics.fonts.FontFamily as PlatformFamily
import android.graphics.fonts.FontStyle as PlatformStyle
import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.AndroidFont
import androidx.compose.ui.text.font.FontLoadingStrategy
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import me.rerere.zeroagent.R

/** Select Manrope for Latin glyphs, then the bundled CJK family and Android's system fonts. */
@OptIn(ExperimentalTextApi::class)
val ZeroAgentFontFamily = FontFamily(listOf(400, 500, 600, 700).map(::ZeroBundledFont))

@OptIn(ExperimentalTextApi::class)
private class ZeroBundledFont(private val weightValue: Int) : AndroidFont(
    loadingStrategy = FontLoadingStrategy.Blocking,
    typefaceLoader = Loader,
) {
    override val weight = FontWeight(weightValue)
    override val style = FontStyle.Normal

    private object Loader : TypefaceLoader {
        override fun loadBlocking(context: Context, font: AndroidFont): Typeface {
            val weight = (font as ZeroBundledFont).weightValue
            return runCatching {
                fun family(resource: Int): PlatformFamily = PlatformFamily.Builder(
                    PlatformFont.Builder(context.resources, resource)
                        .setFontVariationSettings("'wght' $weight")
                        .setWeight(weight)
                        .build(),
                ).build()
                Typeface.CustomFallbackBuilder(family(R.font.manrope))
                    .addCustomFallback(family(R.font.noto_sans_tc))
                    .setSystemFallback("sans-serif")
                    .setStyle(PlatformStyle(weight, PlatformStyle.FONT_SLANT_UPRIGHT))
                    .build()
            }.getOrElse { Typeface.create(Typeface.SANS_SERIF, weight, false) }
        }

        override suspend fun awaitLoad(context: Context, font: AndroidFont): Typeface = loadBlocking(context, font)
    }
}

private val base = Typography()
private val fontFamily = ZeroAgentFontFamily

val Typography = Typography(
    displayLarge = base.displayLarge.copy(fontFamily = fontFamily, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp),
    displayLargeEmphasized = base.displayLargeEmphasized.copy(fontFamily = fontFamily),
    displayMedium = base.displayMedium.copy(fontFamily = fontFamily, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp),
    displayMediumEmphasized = base.displayMediumEmphasized.copy(fontFamily = fontFamily),
    displaySmall = base.displaySmall.copy(fontFamily = fontFamily, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp),
    displaySmallEmphasized = base.displaySmallEmphasized.copy(fontFamily = fontFamily),
    headlineLarge = base.headlineLarge.copy(fontFamily = fontFamily, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp),
    headlineLargeEmphasized = base.headlineLargeEmphasized.copy(fontFamily = fontFamily),
    headlineMedium = base.headlineMedium.copy(fontFamily = fontFamily, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp),
    headlineMediumEmphasized = base.headlineMediumEmphasized.copy(fontFamily = fontFamily),
    headlineSmall = base.headlineSmall.copy(fontFamily = fontFamily, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp),
    headlineSmallEmphasized = base.headlineSmallEmphasized.copy(fontFamily = fontFamily),
    titleLarge = base.titleLarge.copy(fontFamily = fontFamily, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp),
    titleLargeEmphasized = base.titleLargeEmphasized.copy(fontFamily = fontFamily),
    titleMedium = base.titleMedium.copy(fontFamily = fontFamily, fontWeight = FontWeight.SemiBold),
    titleMediumEmphasized = base.titleMediumEmphasized.copy(fontFamily = fontFamily),
    titleSmall = base.titleSmall.copy(fontFamily = fontFamily, fontWeight = FontWeight.SemiBold),
    titleSmallEmphasized = base.titleSmallEmphasized.copy(fontFamily = fontFamily),
    bodyLarge = base.bodyLarge.copy(fontFamily = fontFamily, lineHeight = 26.sp),
    bodyLargeEmphasized = base.bodyLargeEmphasized.copy(fontFamily = fontFamily),
    bodyMedium = base.bodyMedium.copy(fontFamily = fontFamily, lineHeight = 22.sp),
    bodyMediumEmphasized = base.bodyMediumEmphasized.copy(fontFamily = fontFamily),
    bodySmall = base.bodySmall.copy(fontFamily = fontFamily),
    bodySmallEmphasized = base.bodySmallEmphasized.copy(fontFamily = fontFamily),
    labelLarge = base.labelLarge.copy(fontFamily = fontFamily, fontWeight = FontWeight.SemiBold),
    labelLargeEmphasized = base.labelLargeEmphasized.copy(fontFamily = fontFamily),
    labelMedium = base.labelMedium.copy(fontFamily = fontFamily, fontFeatureSettings = "tnum"),
    labelMediumEmphasized = base.labelMediumEmphasized.copy(fontFamily = fontFamily),
    labelSmall = base.labelSmall.copy(fontFamily = fontFamily, fontFeatureSettings = "tnum"),
    labelSmallEmphasized = base.labelSmallEmphasized.copy(fontFamily = fontFamily),
)

@OptIn(ExperimentalTextApi::class)
val JetbrainsMono = FontFamily(
    Font(
        resId = R.font.jetbrains_mono,
        variationSettings = FontVariation.Settings(
            FontVariation.weight(FontWeight.Normal.weight),
        )
    )
)
