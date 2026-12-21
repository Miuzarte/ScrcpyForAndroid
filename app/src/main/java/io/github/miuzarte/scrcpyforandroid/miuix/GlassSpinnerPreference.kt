package io.github.miuzarte.scrcpyforandroid.miuix

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.miuzarte.scrcpyforandroid.ui.LocalPageBackdrop
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.BasicComponentColors
import top.yukonga.miuix.kmp.basic.BasicComponentDefaults
import top.yukonga.miuix.kmp.basic.DropdownArrowEndAction
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassDropdownPopup
import top.yukonga.miuix.kmp.glass.GlassPopupDefaults
import top.yukonga.miuix.kmp.glass.GlassPopupItem
import top.yukonga.miuix.kmp.glass.GlassPopupSizing
import top.yukonga.miuix.kmp.glass.glassPopupAnchorValue
import top.yukonga.miuix.kmp.glass.rememberGlassPopupAnchor
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.symbol.SymbolWeights
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.MiuixIndication
import top.yukonga.miuix.kmp.utils.MiuixPopupUtils.Companion.PopupLayout

@Composable
fun GlassSpinnerPreference(
    items: List<SpinnerEntry>,
    selectedIndex: Int,
    title: String,
    modifier: Modifier = Modifier,
    titleColor: BasicComponentColors = BasicComponentDefaults.titleColor(),
    summary: String? = null,
    summaryColor: BasicComponentColors = BasicComponentDefaults.summaryColor(),
    startAction: @Composable (() -> Unit)? = null,
    bottomAction: (@Composable () -> Unit)? = null,
    insideMargin: PaddingValues = BasicComponentDefaults.InsideMargin,
    enabled: Boolean = true,
    showValue: Boolean = true,
    renderInRootScaffold: Boolean = true,
    onExpandedChange: ((Boolean) -> Unit)? = null,
    onSelectedIndexChange: ((Int) -> Unit)? = null,
) {
    val haptic = LocalHapticFeedback.current
    val backdrop = LocalPageBackdrop.current
    var expanded by rememberSaveable { mutableStateOf(false) }
    val mounted = remember { mutableStateOf(false) }
    var resizeTick by remember { mutableStateOf(false) }
    val anchor = rememberGlassPopupAnchor()
    var rowBounds by remember { mutableStateOf(Rect.Zero) }
    val actualEnabled = enabled && items.isNotEmpty()
    val currentOnExpandedChange by rememberUpdatedState(onExpandedChange)
    val currentOnSelectedIndexChange by rememberUpdatedState(onSelectedIndexChange)

    fun setExpanded(next: Boolean) {
        if (expanded == next) return
        expanded = next
        if (next) mounted.value = true
        currentOnExpandedChange?.invoke(next)
    }

    LaunchedEffect(expanded) {
        if (expanded) {
            mounted.value = true
        } else if (mounted.value) {
            delay(400)
            mounted.value = false
        }
    }

    LaunchedEffect(actualEnabled) {
        if (!actualEnabled) setExpanded(false)
    }

    // 动态列表变化时改变 sizing, 绕过 Miuix 的 intrinsic 尺寸缓存并重新测量
    LaunchedEffect(items) {
        resizeTick = !resizeTick
    }
    val popupSizing =
        remember(resizeTick) {
            GlassPopupSizing(
                maxHeight = GlassPopupDefaults.MaxHeight + if (resizeTick) 1.dp else 0.dp
            )
        }

    val actionColor =
        if (actualEnabled) {
            MiuixTheme.colorScheme.onSurfaceVariantActions
        } else {
            MiuixTheme.colorScheme.disabledOnSecondaryVariant
        }

    BasicComponent(
        modifier = modifier.onGloballyPositioned { rowBounds = it.boundsInWindow() },
        title = title,
        titleColor = titleColor,
        summary = summary,
        summaryColor = summaryColor,
        startAction = startAction,
        endActions = {
            Row(
                modifier = Modifier.glassPopupAnchorValue(anchor),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (showValue && items.isNotEmpty()) {
                    Text(
                        text = items.getOrNull(selectedIndex)?.title ?: "",
                        modifier =
                            Modifier.padding(end = 8.dp)
                                .align(Alignment.CenterVertically)
                                .weight(1f, fill = false),
                        fontSize = MiuixTheme.textStyles.body2.fontSize,
                        color = actionColor,
                        textAlign = TextAlign.End,
                    )
                }
                DropdownArrowEndAction(actionColor = actionColor)
            }
        },
        bottomAction = bottomAction,
        insideMargin = insideMargin,
        onClick = {
            if (actualEnabled) {
                haptic.performHapticFeedback(HapticFeedbackType.ContextClick)
                setExpanded(!expanded)
            }
        },
        holdDownState = mounted.value,
        enabled = actualEnabled,
    )

    if (!mounted.value) return

    PopupLayout(
        visible = mounted,
        enableWindowDim = false,
        enableBackHandler = false,
        enterTransition = EnterTransition.None,
        exitTransition = ExitTransition.None,
        renderInRootScaffold = renderInRootScaffold,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            GlassDropdownPopup(
                show = expanded && actualEnabled,
                onDismissRequest = { setExpanded(false) },
                anchorBounds = rowBounds,
                backdrop = backdrop,
                anchor = anchor,
                sizing = popupSizing,
            ) {
                items.forEachIndexed { index, entry ->
                    if (entry.icon != null) {
                        SpinnerEntryItem(
                            entry = entry,
                            selected = selectedIndex == index,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                setExpanded(false)
                                currentOnSelectedIndexChange?.invoke(index)
                            },
                        )
                    } else {
                        GlassPopupItem(
                            text = entry.title.orEmpty(),
                            summary = entry.summary,
                            enabled = entry.enabled,
                            selected = selectedIndex == index,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                setExpanded(false)
                                currentOnSelectedIndexChange?.invoke(index)
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SpinnerEntryItem(
    entry: SpinnerEntry,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val pressedColor = GlassPopupDefaults.itemPressedColor()
    val interactionSource = remember { MutableInteractionSource() }
    val itemIndication =
        remember(pressedColor) {
            MiuixIndication(
                color = pressedColor.copy(alpha = 1f),
                pressAlpha = pressedColor.alpha,
            )
        }
    val color =
        when {
            !entry.enabled -> MiuixTheme.colorScheme.onSurfaceContainer.copy(alpha = 0.4f)
            selected -> MiuixTheme.colorScheme.primary
            else -> MiuixTheme.colorScheme.onSurfaceContainer
        }
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .heightIn(min = GlassPopupDefaults.ItemMinHeight)
                .padding(horizontal = GlassPopupDefaults.ItemPressInset)
                .squircleClip(GlassPopupDefaults.ItemPressRadius)
                .selectable(
                    selected = selected,
                    enabled = entry.enabled,
                    interactionSource = interactionSource,
                    indication = itemIndication,
                ) {
                    onClick()
                }
                .padding(
                    horizontal =
                        GlassPopupDefaults.ItemPaddingHorizontal -
                            GlassPopupDefaults.ItemPressInset,
                    vertical = GlassPopupDefaults.ItemPaddingVertical,
                ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CompositionLocalProvider(LocalContentColor provides color) {
            entry.icon?.invoke(
                Modifier.sizeIn(
                        minWidth = GlassPopupDefaults.ItemIconSize,
                        minHeight = GlassPopupDefaults.ItemIconSize,
                    )
                    .padding(end = GlassPopupDefaults.ItemIconGap)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = entry.title.orEmpty(),
                fontSize = MiuixTheme.textStyles.body1.fontSize,
                fontWeight = FontWeight.Medium,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            entry.summary?.let {
                Text(
                    text = it,
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceContainerVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Icon(
            painter = rememberSymbolPainter(MiuixIcons.Symbol.Ok, weight = SymbolWeights.Max),
            contentDescription = null,
            modifier =
                Modifier.padding(start = GlassPopupDefaults.ItemIconGap)
                    .size(GlassPopupDefaults.ItemTickSize),
            tint = if (selected) MiuixTheme.colorScheme.primary else Color.Transparent,
        )
    }
}
