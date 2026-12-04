package me.rerere.zeroagent.ui.components.message.tools

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import me.rerere.zeroagent.ui.designsystem.ZeroIcons
import me.rerere.zeroagent.R
import me.rerere.zeroagent.data.ai.ContextCompactionPresentation

/** Renders automatic context compression as an informative, non-interactive tool step. */
internal object ContextCompactionToolUI : ToolUIRenderer {
    override val toolName: String = ContextCompactionPresentation.TOOL_NAME

    override fun icon(context: ToolUIContext): ImageVector = ZeroIcons.Sparkle

    @Composable
    override fun title(context: ToolUIContext): String =
        stringResource(R.string.setting_model_page_prompt_compress)
}
