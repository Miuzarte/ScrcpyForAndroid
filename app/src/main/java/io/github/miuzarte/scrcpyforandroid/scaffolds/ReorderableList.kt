package io.github.miuzarte.scrcpyforandroid.scaffolds

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import io.github.miuzarte.scrcpyforandroid.R
import io.github.miuzarte.scrcpyforandroid.constants.UiSpacing
import io.github.miuzarte.scrcpyforandroid.ui.confirm
import io.github.miuzarte.scrcpyforandroid.ui.contextClick
import io.github.miuzarte.scrcpyforandroid.ui.longPress
import io.github.miuzarte.scrcpyforandroid.ui.segmentTick
import sh.calvin.reorderable.ReorderableColumn
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Checkbox
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.DrawerListHandle
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme

class ReorderableList(
    private val itemsProvider: () -> List<Item>,
    private val onSettle: (fromIndex: Int, toIndex: Int) -> Unit = { _, _ -> },
    private val modifier: Modifier = Modifier,
    private val glass: Boolean = false,
) {
    sealed interface EndAction {
        data class Icon(
            val icon: ImageVector,
            val contentDescription: String,
            val onClick: () -> Unit,
        ) : EndAction

        data class Checkbox(
            val checked: Boolean,
            val enabled: Boolean = true,
            val onClick: () -> Unit,
        ) : EndAction
    }

    data class Item(
        val id: String,
        val icon: ImageVector? = null,
        val title: String,
        val subtitle: String,
        val onClick: (() -> Unit)? = null,
        val dragEnabled: Boolean = true,
        val endActions: List<EndAction> = emptyList(),
    )

    @Composable
    operator fun invoke() {
        val haptic = LocalHapticFeedback.current
        val items = itemsProvider()
        ReorderableColumn(
            list = items,
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(UiSpacing.Medium),
            onSettle = onSettle,
            onMove = haptic::segmentTick,
        ) { _, item, _ ->
            key(item.id) {
                ReorderableItem {
                    ReorderableListCard(
                        item = item,
                        modifier = Modifier.fillMaxWidth(),
                        glass = glass,
                        onHandleClick = haptic::contextClick,
                        dragHandleModifier =
                            Modifier.draggableHandle(
                                onDragStarted = { haptic.longPress() },
                                onDragStopped = { haptic.confirm() },
                            ),
                    )
                }
            }
        }
    }
}

/** 常规列表与懒加载列表共用的列方向可拖拽卡片布局 */
@Composable
internal fun ReorderableListCard(
    item: ReorderableList.Item,
    modifier: Modifier = Modifier,
    glass: Boolean = false,
    onHandleClick: () -> Unit = {},
    dragHandleModifier: Modifier = Modifier,
) {
    ReorderableCard(glass = glass, modifier = modifier) {
        Row(
            modifier =
                Modifier.fillMaxWidth()
                    .height(IntrinsicSize.Min)
                    .padding(
                        horizontal = UiSpacing.CardTitle,
                        vertical = UiSpacing.MediumLarge,
                    ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier =
                    Modifier.weight(1f)
                        .fillMaxHeight()
                        .then(
                            if (item.onClick != null) {
                                Modifier.clickable(onClick = item.onClick)
                            } else {
                                Modifier
                            }
                        ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(UiSpacing.MediumLarge),
            ) {
                if (item.icon != null)
                    Icon(
                        item.icon,
                        contentDescription = item.title,
                    )
                Column {
                    Text(
                        text = item.title,
                        color = colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (item.subtitle.isNotBlank())
                        Text(
                            text = item.subtitle,
                            color = colorScheme.onSurfaceVariantSummary,
                            fontSize = 13.sp,
                        )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(UiSpacing.Small),
            ) {
                item.endActions.forEach { action ->
                    EndActionView(
                        action = action,
                        fallbackContentDescription = item.title,
                    )
                }
                if (item.dragEnabled) {
                    IconButton(
                        onClick = onHandleClick,
                        modifier = dragHandleModifier,
                    ) {
                        Icon(
                            imageVector = MiuixIcons.Symbol.DrawerListHandle.toImageVector(),
                            contentDescription = stringResource(R.string.cd_drag_sort),
                            tint = colorScheme.onSurfaceVariantSummary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReorderableCard(
    glass: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (glass) {
        GlassCard(modifier = modifier, content = content)
    } else {
        Card(modifier = modifier, content = content)
    }
}

@Composable
private fun EndActionView(
    action: ReorderableList.EndAction,
    fallbackContentDescription: String,
) {
    when (action) {
        is ReorderableList.EndAction.Checkbox ->
            Checkbox(
                state = if (action.checked) ToggleableState.On else ToggleableState.Off,
                onClick = action.onClick,
                enabled = action.enabled,
            )

        is ReorderableList.EndAction.Icon ->
            IconButton(onClick = action.onClick) {
                Icon(
                    action.icon,
                    contentDescription =
                        action.contentDescription.ifBlank {
                            fallbackContentDescription
                        },
                    tint = colorScheme.onSurfaceVariantSummary,
                )
            }
    }
}
