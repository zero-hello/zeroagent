package app.zeroagent.mochi

import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import ui.feice.mochi.shape.MochiRoundedRectangle

/** Keep the vendor's concrete return type inside the library, including at JVM call sites. */
public fun mochiRoundedShape(radius: Dp): Shape = MochiRoundedRectangle(radius)
