package me.rerere.zeroagent.ui.designsystem

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.ScaleFactor
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import me.rerere.zeroagent.R

private val MarkSquircle = GenericShape { size, _ ->
    val w = size.width
    val h = size.height
    moveTo(.5f * w, 0f)
    cubicTo(.95f * w, 0f, w, .05f * h, w, .5f * h)
    cubicTo(w, .95f * h, .95f * w, h, .5f * w, h)
    cubicTo(.05f * w, h, 0f, .95f * h, 0f, .5f * h)
    cubicTo(0f, .05f * h, .05f * w, 0f, .5f * w, 0f)
    close()
}

// Match the launcher's visible 72dp window within the 108dp adaptive foreground.
private object MarkScale : ContentScale {
    override fun computeScaleFactor(srcSize: Size, dstSize: Size): ScaleFactor {
        val scale = dstSize.minDimension / srcSize.minDimension * (108f / 72f)
        return ScaleFactor(scale, scale)
    }
}

@Composable
fun ZeroAgentMark(modifier: Modifier, contentDescription: String? = null) {
    Image(
        painter = painterResource(R.drawable.zeroagent_foreground),
        contentDescription = contentDescription,
        modifier = modifier.background(colorResource(R.color.zeroagent_cobalt), MarkSquircle),
        contentScale = MarkScale,
    )
}
