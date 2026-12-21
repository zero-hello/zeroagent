package me.rerere.zeroagent.ui.components.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import me.rerere.zeroagent.ui.motion.pressScale
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import me.rerere.zeroagent.ui.components.ui.ZeroAgentScaffold as Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastForEachIndexed
import me.rerere.zeroagent.ui.theme.CustomColors

private val CardGroupCorner = 28.dp
private val CardGroupInnerCorner = 0.dp

private data class CardGroupItem(
    val onClick: (() -> Unit)?,
    val stackTrailing: Boolean,
    val modifier: Modifier,
    val overlineContent: (@Composable () -> Unit)?,
    val headlineContent: @Composable () -> Unit,
    val supportingContent: (@Composable () -> Unit)?,
    val leadingContent: (@Composable () -> Unit)?,
    val trailingContent: (@Composable () -> Unit)?,
    val colors: ListItemColors?,
)

@DslMarker
private annotation class CardGroupDsl

@CardGroupDsl
interface CardGroupScope {
    fun item(
        onClick: (() -> Unit)? = null,
        modifier: Modifier = Modifier,
        overlineContent: (@Composable () -> Unit)? = null,
        supportingContent: (@Composable () -> Unit)? = null,
        leadingContent: (@Composable () -> Unit)? = null,
        trailingContent: (@Composable () -> Unit)? = null,
        colors: ListItemColors? = null,
        stackTrailing: Boolean = true,
        headlineContent: @Composable () -> Unit,
    )
}

private class CardGroupScopeImpl : CardGroupScope {
    val items = mutableListOf<CardGroupItem>()

    override fun item(
        onClick: (() -> Unit)?,
        modifier: Modifier,
        overlineContent: (@Composable () -> Unit)?,
        supportingContent: (@Composable () -> Unit)?,
        leadingContent: (@Composable () -> Unit)?,
        trailingContent: (@Composable () -> Unit)?,
        colors: ListItemColors?,
        stackTrailing: Boolean,
        headlineContent: @Composable () -> Unit,
    ) {
        items.add(
            CardGroupItem(
                onClick = onClick,
                stackTrailing = stackTrailing,
                modifier = modifier,
                overlineContent = overlineContent,
                headlineContent = headlineContent,
                supportingContent = supportingContent,
                leadingContent = leadingContent,
                trailingContent = trailingContent,
                colors = colors,
            )
        )
    }
}

@Composable
private fun CardGroupListItem(
    item: CardGroupItem,
    count: Int,
    index: Int,
) {
    val isFirst = index == 0
    val isLast = index == count - 1

    val interactionSource = remember { MutableInteractionSource() }

    val topCorner by animateDpAsState(
        targetValue = if (count == 1 || isFirst) CardGroupCorner else CardGroupInnerCorner,
        animationSpec = me.rerere.zeroagent.ui.designsystem.ZeroMotion.snappy(),
    )
    val bottomCorner by animateDpAsState(
        targetValue = if (count == 1 || isLast) CardGroupCorner else CardGroupInnerCorner,
        animationSpec = me.rerere.zeroagent.ui.designsystem.ZeroMotion.snappy(),
    )

    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val stacked = item.stackTrailing && stackCardGroupControls(maxWidth.value, LocalDensity.current.fontScale)

        val colors = item.colors ?: CustomColors.listItemColors
        ListItem(
            headlineContent = item.headlineContent,
            modifier = item.modifier
                .pressScale(interactionSource, item.onClick != null)
                .fillMaxWidth()
                .clip(
                    RoundedCornerShape(
                        topStart = safeCornerSize(topCorner.value).dp,
                        topEnd = safeCornerSize(topCorner.value).dp,
                        bottomStart = safeCornerSize(bottomCorner.value).dp,
                        bottomEnd = safeCornerSize(bottomCorner.value).dp,
                    )
                )
                .then(
                    if (item.onClick != null) {
                        Modifier.clickable(
                            interactionSource = interactionSource,
                            indication = LocalIndication.current,
                            onClick = item.onClick,
                        )
                    } else Modifier
                ),
            overlineContent = item.overlineContent,
            supportingContent = if (stacked && item.trailingContent != null) {
                { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { item.supportingContent?.invoke(); item.trailingContent.invoke() } }
            } else item.supportingContent,
            leadingContent = item.leadingContent,
            trailingContent = if (stacked) null else item.trailingContent,
            colors = colors,
        )
    }
}

@Composable
fun CardGroup(
    modifier: Modifier = Modifier,
    title: (@Composable () -> Unit)? = null,
    content: CardGroupScope.() -> Unit,
) {
    // Cache the scope across recompositions instead of allocating a fresh CardGroupScopeImpl
    // + N CardGroupItem records every time the parent recomposes. On dense pages (the
    // Local Tools toggle list has 30+ rows) the per-tap allocation churn raced the
    // Switch's 150ms thumb-slide for main-thread frames and animations dropped to a
    // visible <10 fps. Reusing the scope and clearing its items in place avoids the
    // churn without changing the public DSL.
    val scope = remember { CardGroupScopeImpl() }
    scope.items.clear()
    scope.content()

    Column(modifier = modifier) {
        if (title != null) {
            CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.primary) {
                ProvideTextStyle(MaterialTheme.typography.titleSmallEmphasized) {
                    Box(modifier = Modifier.padding(start = 4.dp, top = 8.dp, bottom = 8.dp)) {
                        title()
                    }
                }
            }
        }
        me.rerere.zeroagent.ui.designsystem.ZeroHairlineCard(Modifier.fillMaxWidth()) {
            val count = scope.items.size
            scope.items.fastForEachIndexed { index, item ->
                CardGroupListItem(item = item, count = count, index = index)
                if (index != count - 1) {
                    androidx.compose.material3.HorizontalDivider(color = me.rerere.zeroagent.ui.designsystem.ZeroTheme.colors.borderSubtle)
                }
            }
        }
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
private fun CardGroupPreview() {
    Scaffold(
        topBar = {
            LargeFlexibleTopAppBar(
                title = {
                    Text("Card Group")
                },
                colors = CustomColors.topBarColors,
            )
        },
        containerColor = CustomColors.topBarColors.containerColor,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
        ) {
            CardGroup(
                modifier = Modifier.padding(horizontal = 16.dp),
                title = { Text("About") },
            ) {
                item(
                    headlineContent = { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_first_item)) },
                )
                item(
                    headlineContent = { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_second_item)) },
                    supportingContent = { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_supporting_text)) },
                )
                item(
                    onClick = {},
                    headlineContent = { Text(androidx.compose.ui.res.stringResource(me.rerere.zeroagent.R.string.ui_third_item)) },
                    trailingContent = { Text("→") },
                )
            }
        }
    }
}
