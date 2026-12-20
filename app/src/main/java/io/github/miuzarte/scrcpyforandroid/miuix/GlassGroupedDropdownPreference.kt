package io.github.miuzarte.scrcpyforandroid.miuix

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.BasicComponentColors
import top.yukonga.miuix.kmp.basic.BasicComponentDefaults
import top.yukonga.miuix.kmp.basic.DropdownArrowEndAction
import top.yukonga.miuix.kmp.basic.DropdownEntry
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassDropdownPopup
import top.yukonga.miuix.kmp.glass.GlassPopupDefaults
import top.yukonga.miuix.kmp.glass.GlassPopupItem
import top.yukonga.miuix.kmp.glass.GlassPopupSizing
import top.yukonga.miuix.kmp.glass.GlassPopupVisuals
import top.yukonga.miuix.kmp.glass.glassPopupAnchorValue
import top.yukonga.miuix.kmp.glass.rememberGlassPopupAnchor
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.MiuixPopupUtils.Companion.PopupLayout

/**
 * A glass dropdown preference whose popup renders multiple groups separated by dividers.
 *
 * @param entries Groups of options. Every non-empty group is shown in the same popup.
 * @param title Preference title.
 * @param backdrop Page backdrop; `null` uses an opaque popup fill.
 * @param summary Supporting text shown below the title.
 * @param enabled Whether the preference can open the popup.
 * @param showValue Whether to show the selected values beside the trailing arrow.
 * @param renderInRootScaffold Whether the outermost Scaffold hosts the popup.
 * @param titleColor Enabled and disabled title colors.
 * @param summaryColor Enabled and disabled summary colors.
 * @param startAction Optional leading content.
 * @param bottomAction Optional content below the row.
 * @param insideMargin Row padding.
 * @param sizing Popup size limits and window margin.
 * @param visuals Popup material, stroke, shadow and fallback color.
 * @param dismissOnClick Whether clicking an item closes the popup; receives the non-empty group
 *   index and item index.
 * @param onExpandedChange Called when the popup opens or closes.
 */
@Composable
fun GlassGroupedDropdownPreference(
    entries: List<DropdownEntry>,
    title: String,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
    summary: String? = null,
    enabled: Boolean = true,
    showValue: Boolean = true,
    renderInRootScaffold: Boolean = true,
    titleColor: BasicComponentColors = BasicComponentDefaults.titleColor(),
    summaryColor: BasicComponentColors = BasicComponentDefaults.summaryColor(),
    startAction: @Composable (() -> Unit)? = null,
    bottomAction: (@Composable () -> Unit)? = null,
    insideMargin: PaddingValues = BasicComponentDefaults.InsideMargin,
    sizing: GlassPopupSizing = GlassPopupSizing(),
    visuals: GlassPopupVisuals = GlassPopupDefaults.visuals(),
    dismissOnClick: (groupIndex: Int, itemIndex: Int) -> Boolean = { _, _ -> true },
    onExpandedChange: ((Boolean) -> Unit)? = null,
) {
    var expanded by remember { mutableStateOf(false) }
    val mounted = remember { mutableStateOf(false) }
    val anchor = rememberGlassPopupAnchor()
    var rowBounds by remember { mutableStateOf(Rect.Zero) }
    val nonEmptyEntries = remember(entries) { entries.filter { it.items.isNotEmpty() } }
    val hasEntries = nonEmptyEntries.isNotEmpty()
    val actualEnabled = enabled && hasEntries
    val selectedValueText =
        remember(nonEmptyEntries) {
            nonEmptyEntries
                .asSequence()
                .flatMap { group -> group.items }
                .filter { it.selected }
                .map { it.text }
                .filter { it.isNotBlank() }
                .joinToString("\n")
                .ifBlank { null }
        }
    val currentOnExpandedChange by rememberUpdatedState(onExpandedChange)
    val haptic = LocalHapticFeedback.current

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
                if (showValue && hasEntries && !selectedValueText.isNullOrBlank()) {
                    Text(
                        text = selectedValueText,
                        modifier = Modifier.padding(end = 8.dp),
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
            val show = expanded && actualEnabled
            GlassDropdownPopup(
                show = show,
                onDismissRequest = { setExpanded(false) },
                anchorBounds = rowBounds,
                backdrop = backdrop,
                anchor = anchor,
                sizing = sizing,
                visuals = visuals,
            ) {
                nonEmptyEntries.forEachIndexed { groupIndex, entry ->
                    entry.items.forEachIndexed { itemIndex, item ->
                        GlassPopupItem(
                            text = item.text,
                            summary = item.summary,
                            enabled = entry.enabled && item.enabled,
                            selected = item.selected,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                if (dismissOnClick(groupIndex, itemIndex)) {
                                    setExpanded(false)
                                }
                                item.onClick?.invoke()
                            },
                        )
                    }
                    if (groupIndex < nonEmptyEntries.lastIndex) {
                        HorizontalDivider(
                            modifier =
                                Modifier.padding(
                                    horizontal = GlassPopupDefaults.DividerPaddingHorizontal,
                                    vertical = GlassPopupDefaults.DividerPaddingVertical,
                                ),
                            thickness = GlassPopupDefaults.DividerThickness,
                        )
                    }
                }
            }
        }
    }
}
