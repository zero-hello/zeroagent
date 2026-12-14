package me.rerere.zeroagent.ui.components.ui

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.kyant.capsule.ContinuousRoundedRectangle
import me.rerere.zeroagent.ui.designsystem.normalizeColorSpace

private const val BookSize = 240f
private const val CoverWidth = 202.8f
private const val TabWidth = 37.2f
private const val TabHeight = 60f
private val PortraitInk = Color(0xFF8F8B82)
private val PortraitCenter = Offset(104.4f, 120f)

private class IndexTab(val top: Color, val middle: Color, val bottom: Color, val shadow: Color)

private val indexTabs = listOf(
    IndexTab(Color(0xFFCECCC6), Color(0xFFC3C0B9), Color(0xFFB2AFA8), Color(0xFF9B9890)),
    IndexTab(Color(0xFF69CBF4), Color(0xFF46B5EB), Color(0xFF309CD8), Color(0xFF237CAD)),
    IndexTab(Color(0xFFF8A742), Color(0xFFEB8723), Color(0xFFD36B11), Color(0xFFA95009)),
    IndexTab(Color(0xFF63D166), Color(0xFF41BA48), Color(0xFF2FA038), Color(0xFF227D2A)),
)

/** The user's fixed contact book. Legacy avatar selections are retained only in stored settings. */
@Composable
internal fun UserContactAvatar(modifier: Modifier = Modifier, contentDescription: String? = null) {
    val accessible = if (contentDescription.isNullOrBlank()) modifier else modifier.semantics {
        role = Role.Image
        this.contentDescription = contentDescription
    }
    Spacer(accessible.aspectRatio(1f).drawWithCache {
        // Build the continuous outline in the same 240-unit space as the artwork, then scale once.
        val bounds = Size(BookSize, BookSize)
        val outline = ContinuousRoundedRectangle(54.dp).createOutline(bounds, LayoutDirection.Ltr, Density(1f))
        val coverClip = when (outline) {
            is Outline.Generic -> outline.path
            is Outline.Rounded -> Path().apply { addRoundRect(outline.roundRect) }
            is Outline.Rectangle -> Path().apply { addRect(outline.rect) }
        }
        val portraitClip = Path().apply { addOval(Rect(PortraitCenter, 69.6f)) }
        val cover = Brush.verticalGradient(
            listOf(Color(0xFFDBD8D1), Color(0xFFD6D3CB), Color(0xFFCFCBC2)).normalizeColorSpace(),
            endY = BookSize,
        )
        val pages = indexTabs.mapIndexed { index, tab ->
            Brush.verticalGradient(
                listOf(tab.top, tab.middle, tab.bottom).normalizeColorSpace(),
                startY = index * TabHeight,
                endY = (index + 1) * TabHeight,
            )
        }
        val shadows = indexTabs.map { tab ->
            Brush.horizontalGradient(
                listOf(tab.shadow, tab.shadow.copy(alpha = 0f)).normalizeColorSpace(),
                startX = CoverWidth,
                endX = CoverWidth + 12f,
            )
        }
        val ring = Stroke(width = 7.2f)
        val factor = size.minDimension / BookSize
        onDrawBehind {
            withTransform({
                translate((size.width - size.minDimension) / 2f, (size.height - size.minDimension) / 2f)
                scale(factor, factor, pivot = Offset.Zero)
            }) {
                clipPath(coverClip) {
                    drawRect(cover, size = bounds)
                    for (index in pages.indices) {
                        val corner = Offset(CoverWidth, index * TabHeight)
                        drawRect(pages[index], corner, Size(TabWidth, TabHeight))
                        drawRect(shadows[index], corner, Size(12f, TabHeight))
                        if (index != 0) {
                            drawRect(Color(0x5C352F28), Offset(CoverWidth, corner.y - 0.75f), Size(TabWidth, 1.5f))
                            drawRect(Color(0x66FFF9EE), Offset(CoverWidth, corner.y + 0.75f), Size(TabWidth, 1f))
                        }
                    }
                    drawRect(Color(0x47373026), Offset(CoverWidth, 0f), Size(2.4f, BookSize))
                    drawCircle(PortraitInk, 26.9f, Offset(104.4f, 103.2f))
                    clipPath(portraitClip) {
                        drawOval(PortraitInk, Offset(104.4f - 50.4f, 186f - 43.2f), Size(100.8f, 86.4f))
                    }
                    drawCircle(PortraitInk, 73.2f, PortraitCenter, style = ring)
                }
            }
        }
    })
}
