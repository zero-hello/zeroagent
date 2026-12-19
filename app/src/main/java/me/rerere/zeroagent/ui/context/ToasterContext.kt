package me.rerere.zeroagent.ui.context

import androidx.compose.runtime.staticCompositionLocalOf
import me.rerere.zeroagent.ui.components.ui.ToasterState

val LocalToaster = staticCompositionLocalOf<ToasterState> { error("Not provided") }
