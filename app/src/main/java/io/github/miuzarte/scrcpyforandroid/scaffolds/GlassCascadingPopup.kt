package io.github.miuzarte.scrcpyforandroid.scaffolds

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.DropdownArrowEndAction
import top.yukonga.miuix.kmp.basic.DropdownEntry
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassDropdownPopup
import top.yukonga.miuix.kmp.glass.GlassPopupAnchor
import top.yukonga.miuix.kmp.glass.GlassPopupDefaults
import top.yukonga.miuix.kmp.glass.GlassPopupItem
import top.yukonga.miuix.kmp.glass.GlassPopupSizing
import top.yukonga.miuix.kmp.glass.GlassPopupVisuals
import top.yukonga.miuix.kmp.glass.GlassSecondaryPopup
import top.yukonga.miuix.kmp.glass.glassPopupAnchorValue
import top.yukonga.miuix.kmp.glass.rememberGlassPopupAnchor
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Next
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.layout.CascadingPopupDefaults
import top.yukonga.miuix.kmp.symbol.SymbolWeights
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.MiuixIndication
import top.yukonga.miuix.kmp.utils.MiuixPopupUtils.Companion.PopupLayout

/** 带多行说明的玻璃下拉设置行 */
@Composable
fun GlassTextDropdownPreference(
    title: String,
    summary: String?,
    entries: List<DropdownEntry>,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    renderInRootScaffold: Boolean = true,
    sizing: GlassPopupSizing = GlassPopupSizing(),
    visuals: GlassPopupVisuals = GlassPopupDefaults.visuals(),
    onExpandedChange: ((Boolean) -> Unit)? = null,
) {
    val haptic = LocalHapticFeedback.current
    val anchor = rememberGlassPopupAnchor()
    var expanded by remember { mutableStateOf(false) }
    var rowBounds by remember { mutableStateOf(Rect.Zero) }
    val currentOnExpandedChange by rememberUpdatedState(onExpandedChange)
    val nonEmptyEntries = remember(entries) { entries.filter { it.items.isNotEmpty() } }
    val actualEnabled = enabled && nonEmptyEntries.isNotEmpty()
    val selectedText =
        remember(nonEmptyEntries) {
            nonEmptyEntries.asSequence().flatMap { it.items }.firstOrNull { it.selected }?.text
        }
    val actionColor =
        if (actualEnabled) {
            MiuixTheme.colorScheme.onSurfaceVariantActions
        } else {
            MiuixTheme.colorScheme.disabledOnSecondaryVariant
        }
    BasicComponent(
        modifier =
            modifier.onGloballyPositioned { coordinates ->
                rowBounds = coordinates.boundsInWindow()
            },
        title = title,
        summary = summary,
        endActions = {
            Row(
                modifier = Modifier.glassPopupAnchorValue(anchor),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (!selectedText.isNullOrEmpty()) {
                    Text(
                        text = selectedText,
                        modifier = Modifier.padding(end = 8.dp),
                        fontSize = MiuixTheme.textStyles.body2.fontSize,
                        color = actionColor,
                    )
                }
                DropdownArrowEndAction(actionColor = actionColor)
            }
        },
        onClick = {
            if (actualEnabled) {
                expanded = !expanded
                if (expanded) haptic.performHapticFeedback(HapticFeedbackType.ContextClick)
                currentOnExpandedChange?.invoke(expanded)
            }
        },
        role = Role.DropdownList,
        holdDownState = expanded,
        enabled = actualEnabled,
    )
    GlassCascadingPopup(
        show = expanded && actualEnabled,
        onDismissRequest = {
            expanded = false
            currentOnExpandedChange?.invoke(false)
        },
        anchorBounds = rowBounds,
        anchor = anchor,
        entries = nonEmptyEntries,
        backdrop = backdrop,
        wrapSummaries = true,
        sizing = sizing,
        visuals = visuals,
        renderInRootScaffold = renderInRootScaffold,
    )
}

/**
 * 全屏操作菜单使用的玻璃级联弹层, 主菜单与二级菜单都绘制在玻璃表面上
 *
 * @param show 是否显示
 * @param onDismissRequest 点击外部或返回时请求关闭
 * @param anchorBounds 触发控件在窗口中的边界
 * @param entries 菜单分组
 * @param backdrop 背景采样, null 使用不透明回退
 * @param wrapSummaries 是否允许说明文本换行
 * @param onDismissFinished 退出动画结束后的回调
 */
@Composable
fun GlassCascadingPopup(
    show: Boolean,
    onDismissRequest: () -> Unit,
    anchorBounds: Rect,
    anchor: GlassPopupAnchor? = null,
    entries: List<DropdownEntry>,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
    wrapSummaries: Boolean = false,
    sizing: GlassPopupSizing = GlassPopupSizing(),
    visuals: GlassPopupVisuals = GlassPopupDefaults.visuals(),
    renderInRootScaffold: Boolean = true,
    collapseOnSelection: Boolean = true,
    onDismissFinished: (() -> Unit)? = null,
) {
    val groups = remember(entries) { entries.filter { it.items.isNotEmpty() } }
    val visible = remember { mutableStateOf(show) }
    if (show) {
        SideEffect { visible.value = true }
    }
    val currentOnDismissFinished by rememberUpdatedState(onDismissFinished)
    PopupLayout(
        visible = visible,
        enableWindowDim = false,
        enableBackHandler = false,
        enterTransition = EnterTransition.None,
        exitTransition = ExitTransition.None,
        renderInRootScaffold = renderInRootScaffold,
    ) {
        Box(modifier = Modifier.fillMaxSize().then(modifier)) {
            GlassCascadingPopupContent(
                show = show,
                groups = groups,
                anchorBounds = anchorBounds,
                anchor = anchor,
                backdrop = backdrop,
                wrapSummaries = wrapSummaries,
                sizing = sizing,
                visuals = visuals,
                collapseOnSelection = collapseOnSelection,
                onDismissRequest = onDismissRequest,
                onDismissFinished = {
                    visible.value = false
                    currentOnDismissFinished?.invoke()
                },
            )
        }
    }
}

@Composable
private fun BoxScope.GlassCascadingPopupContent(
    show: Boolean,
    groups: List<DropdownEntry>,
    anchorBounds: Rect,
    anchor: GlassPopupAnchor?,
    backdrop: Backdrop?,
    wrapSummaries: Boolean,
    sizing: GlassPopupSizing,
    visuals: GlassPopupVisuals,
    collapseOnSelection: Boolean,
    onDismissRequest: () -> Unit,
    onDismissFinished: () -> Unit,
) {
    var expandedPath by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var displayedItem by remember { mutableStateOf<DropdownItem?>(null) }
    var submenuPresent by remember { mutableStateOf(false) }
    var submenuAnchor by remember { mutableStateOf(Rect.Zero) }
    LaunchedEffect(show) {
        if (!show) expandedPath = null
    }
    val expandedItem = expandedPath?.let { path ->
        groups.getOrNull(path.first)?.items?.getOrNull(path.second)
    }
    LaunchedEffect(expandedItem) {
        if (expandedItem != null) displayedItem = expandedItem
    }
    val arrowTurn = CascadingPopupDefaults.arrowRotation(LocalLayoutDirection.current)
    val submenuArrow by
        animateFloatAsState(
            targetValue = if (show && expandedItem != null) arrowTurn else 0f,
            animationSpec = CascadingPopupDefaults.arrowSpring(expandedItem != null),
            label = "glassCascadingArrow",
        )
    val secondaryActive = expandedPath != null || submenuPresent
    val primaryLayer = rememberLayerBackdrop()
    val primaryBackdrop = if (secondaryActive && backdrop != null) primaryLayer else null
    val layeredBackdrop =
        remember(backdrop, primaryBackdrop) {
            if (backdrop != null && primaryBackdrop != null) {
                object : Backdrop {
                    override val isCoordinatesDependent: Boolean = true
                    override val offsetResidualX: Float
                        get() = backdrop.offsetResidualX

                    override val offsetResidualY: Float
                        get() = backdrop.offsetResidualY

                    override fun DrawScope.drawBackdrop(
                        density: Density,
                        coordinates: LayoutCoordinates?,
                        layerBlock: (GraphicsLayerScope.() -> Unit)?,
                        downscaleFactor: Float,
                    ) {
                        with(backdrop) { drawBackdrop(density, coordinates, layerBlock, downscaleFactor) }
                        with(primaryLayer) { drawBackdrop(density, coordinates, layerBlock, downscaleFactor) }
                    }
                }
            } else {
                backdrop
            }
        }

    Box(modifier = Modifier.matchParentSize().then(if (primaryBackdrop != null) Modifier.layerBackdrop(primaryLayer) else Modifier)) {
        GlassDropdownPopup(
            show = show,
            onDismissRequest = {
                expandedPath = null
                onDismissRequest()
            },
            anchorBounds = anchorBounds,
            anchor = anchor,
            backdrop = backdrop,
            sizing = sizing,
            visuals = visuals,
            onDismissFinished = onDismissFinished,
        ) {
            groups.forEachIndexed { groupIndex, entry ->
                entry.items.forEachIndexed { itemIndex, item ->
                    val children = item.children.orEmpty()
                    val hasChildren = children.isNotEmpty()
                    var rowBounds by remember(groupIndex, itemIndex) { mutableStateOf(Rect.Zero) }
                    val arrowRotation = {
                        val path = expandedPath
                        if (path?.first == groupIndex && path.second == itemIndex) submenuArrow else 0f
                    }
                    val onClick = {
                        if (hasChildren) {
                            if (show && !submenuPresent) {
                                submenuAnchor = rowBounds
                                displayedItem = item
                                expandedPath = groupIndex to itemIndex
                                submenuPresent = true
                            }
                        } else {
                            item.onClick?.invoke()
                            if (collapseOnSelection) onDismissRequest()
                        }
                    }
                    val modifier = Modifier.onGloballyPositioned { coordinates ->
                        if (!submenuPresent) rowBounds = coordinates.boundsInWindow()
                    }
                    if (wrapSummaries) {
                        GlassWrappingPopupItem(
                            item = item,
                            onClick = onClick,
                            modifier = modifier,
                            enabled = entry.enabled && item.enabled,
                            showArrow = hasChildren,
                            arrowRotation = arrowRotation,
                        )
                    } else {
                        GlassPopupItem(
                            item = item,
                            onClick = onClick,
                            modifier = modifier,
                            enabled = entry.enabled && item.enabled,
                            showArrow = hasChildren,
                            arrowRotation = arrowRotation,
                        )
                    }
                }
                if (groupIndex < groups.lastIndex) GlassPopupDivider()
            }
        }
    }

    if (secondaryActive) {
        Box(modifier = Modifier.matchParentSize()) {
            GlassSecondaryPopup(
                show = show && expandedPath != null,
                onDismissRequest = { expandedPath = null },
                anchorBounds = submenuAnchor,
                materialAnchor = anchor,
                backdrop = layeredBackdrop,
                sizing = sizing,
                visuals = visuals,
                onDismissFinished = {
                    submenuPresent = false
                    displayedItem = null
                },
            ) {
                displayedItem?.let { parent ->
                    GlassPopupItem(
                        item = parent,
                        showArrow = true,
                        arrowRotation = { submenuArrow },
                        enabled = true,
                        onClick = { expandedPath = null },
                    )
                    GlassPopupDivider()
                    parent.children.orEmpty().forEach { child ->
                        val onClick = {
                            child.onClick?.invoke()
                            if (collapseOnSelection) {
                                expandedPath = null
                                onDismissRequest()
                            }
                        }
                        if (wrapSummaries) {
                            GlassWrappingPopupItem(
                                item = child,
                                onClick = onClick,
                                enabled = parent.enabled && child.enabled,
                            )
                        } else {
                            GlassPopupItem(
                                item = child,
                                onClick = onClick,
                                enabled = parent.enabled && child.enabled,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GlassPopupDivider() {
    HorizontalDivider(
        modifier =
            Modifier.padding(
                horizontal = GlassPopupDefaults.DividerPaddingHorizontal,
                vertical = GlassPopupDefaults.DividerPaddingVertical,
            ),
        thickness = GlassPopupDefaults.DividerThickness,
    )
}

@Composable
private fun GlassWrappingPopupItem(
    item: DropdownItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = item.enabled,
    showArrow: Boolean = false,
    arrowRotation: () -> Float = { 0f },
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressedColor = GlassPopupDefaults.itemPressedColor()
    val indication =
        remember(pressedColor) {
            MiuixIndication(
                color = pressedColor.copy(alpha = 1f),
                pressAlpha = pressedColor.alpha,
            )
        }
    val contentColor = MiuixTheme.colorScheme.onSurfaceContainer
    val summaryColor = MiuixTheme.colorScheme.onSurfaceContainerVariant
    val selectedContentColor = MiuixTheme.colorScheme.primary
    val color =
        when {
            !enabled -> contentColor.copy(alpha = 0.4f)
            item.selected -> selectedContentColor
            else -> contentColor
        }
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = GlassPopupDefaults.ItemMinHeight)
                .padding(horizontal = GlassPopupDefaults.ItemPressInset)
                .clip(RoundedCornerShape(GlassPopupDefaults.ItemPressRadius))
                .selectable(
                    selected = item.selected,
                    enabled = enabled,
                    interactionSource = interactionSource,
                    indication = indication,
                ) {
                    onClick()
                }
                .padding(
                    horizontal = GlassPopupDefaults.ItemPaddingHorizontal - GlassPopupDefaults.ItemPressInset,
                    vertical = GlassPopupDefaults.ItemPaddingVertical,
                ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        item.icon?.let { icon ->
            CompositionLocalProvider(LocalContentColor provides color) {
                icon(
                    Modifier.sizeIn(
                            minWidth = GlassPopupDefaults.ItemIconSize,
                            minHeight = GlassPopupDefaults.ItemIconSize,
                        )
                        .padding(end = GlassPopupDefaults.ItemIconGap)
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.text,
                fontSize = MiuixTheme.textStyles.body1.fontSize,
                fontWeight = FontWeight.Medium,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            item.summary?.let { summary ->
                Text(
                    text = summary,
                    style = MiuixTheme.textStyles.body2,
                    color = summaryColor,
                )
            }
        }
        Icon(
            painter = rememberSymbolPainter(MiuixIcons.Symbol.Ok, weight = SymbolWeights.Max),
            contentDescription = null,
            modifier = Modifier.padding(start = GlassPopupDefaults.ItemIconGap).size(GlassPopupDefaults.ItemTickSize),
            tint = if (item.selected) selectedContentColor else Color.Transparent,
        )
        if (showArrow) {
            Icon(
                painter = rememberSymbolPainter(MiuixIcons.Symbol.Next),
                contentDescription = null,
                modifier =
                    Modifier.padding(start = GlassPopupDefaults.ItemIconGap)
                        .size(width = GlassPopupDefaults.ItemTickSize, height = GlassPopupDefaults.ItemArrowSize)
                        .graphicsLayer { rotationZ = arrowRotation() },
                tint = summaryColor,
            )
        }
    }
}
