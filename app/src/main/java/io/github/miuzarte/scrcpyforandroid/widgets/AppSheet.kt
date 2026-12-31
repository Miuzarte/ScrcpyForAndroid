package io.github.miuzarte.scrcpyforandroid.widgets

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.miuzarte.scrcpyforandroid.R
import io.github.miuzarte.scrcpyforandroid.constants.UiSpacing
import io.github.miuzarte.scrcpyforandroid.scaffolds.LazyColumn
import io.github.miuzarte.scrcpyforandroid.scaffolds.sheetScrollOffset
import io.github.miuzarte.scrcpyforandroid.scrcpy.Scrcpy
import io.github.miuzarte.scrcpyforandroid.ui.AppGlassIconButton
import io.github.miuzarte.scrcpyforandroid.ui.LocalPageBackdrop
import io.github.miuzarte.scrcpyforandroid.ui.contextClick
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.glass.GlassSearchOverlayDefaults
import top.yukonga.miuix.kmp.glass.glassShadow
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Clear
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.icon.symbol.SecurityBolt
import top.yukonga.miuix.kmp.icon.symbol.Store
import top.yukonga.miuix.kmp.material.GlassShadows
import top.yukonga.miuix.kmp.material.GlassShape
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme
import top.yukonga.miuix.kmp.theme.MiuixTheme.textStyles

/**
 * A row shown by [AppSheet].
 *
 * @param key Stable identity used by the lazy list and search matching.
 * @param title Primary text.
 * @param summary Optional secondary text.
 * @param system Whether the app is a system app; selects the icon when [showIcon] is true.
 * @param selected Whether the row is the current selection in a selectable list.
 * @param selectable Whether the row uses radio semantics instead of a plain click.
 * @param enabled Whether the row accepts clicks.
 * @param showIcon Whether to draw the app icon.
 * @param searchable Whether search filters this row. Rows with false stay visible while searching.
 * @param onClick Action invoked after the sheet requests dismissal.
 */
data class AppSheetEntry(
    val key: String,
    val title: String,
    val summary: String? = null,
    val system: Boolean? = null,
    val selected: Boolean = false,
    val selectable: Boolean = false,
    val enabled: Boolean = true,
    val showIcon: Boolean = true,
    val searchable: Boolean = true,
    val onClick: () -> Unit,
)

/**
 * Builds an [AppSheetEntry] for an app package.
 *
 * A missing label falls back to the package name as the title and omits the summary, matching the recent tasks list. A present label shows
 * the package name as the summary.
 */
fun appSheetEntry(
    packageName: String,
    app: Scrcpy.AppInfo?,
    key: String = packageName,
    selected: Boolean = false,
    selectable: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
): AppSheetEntry {
    val label = app?.label
    return AppSheetEntry(
        key = key,
        title = label?.takeIf { it.isNotBlank() } ?: packageName,
        summary = if (label != null) packageName else null,
        system = app?.system,
        selected = selected,
        selectable = selectable,
        enabled = enabled,
        onClick = onClick,
    )
}

/**
 * A glass app picker sheet with a search field and an optional refresh action.
 *
 * Entries whose [AppSheetEntry.searchable] is false stay visible while a query is active. A click triggers haptic feedback, requests
 * dismissal and then invokes the entry's [AppSheetEntry.onClick].
 *
 * @param show Whether the sheet is shown.
 * @param title Sheet title.
 * @param entries Rows listed in the sheet.
 * @param loadingText Text shown while [loading] is true.
 * @param emptyText Text shown when [entries] is empty and no query is active.
 * @param onDismissRequest Called when the sheet requests dismissal.
 * @param heightFraction Fraction of the available sheet height used by the list, in (0, 1].
 * @param loading Whether the entry data is loading.
 * @param onRefresh Optional refresh action; when null the header has no refresh button.
 * @param refreshBusy Whether the refresh action is busy.
 * @param onDismissFinished Called after the hide animation finishes.
 */
@Composable
fun AppSheet(
    show: Boolean,
    title: String,
    entries: List<AppSheetEntry>,
    loadingText: String,
    emptyText: String,
    onDismissRequest: () -> Unit,
    heightFraction: Float = 2f / 3f,
    loading: Boolean = false,
    onRefresh: (() -> Unit)? = null,
    refreshBusy: Boolean = false,
    onDismissFinished: (() -> Unit)? = null,
) {
    val haptic = LocalHapticFeedback.current
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val queryState = rememberTextFieldState()
    val listState = rememberLazyListState()

    LaunchedEffect(show) {
        if (!show) {
            queryState.clearText()
            focusManager.clearFocus()
            keyboard?.hide()
        }
    }

    val keyword = queryState.text.toString().trim()
    val queryActive = keyword.isNotEmpty()
    val visibleEntries =
        remember(entries, keyword) {
            if (keyword.isEmpty()) {
                entries
            } else {
                entries.filter { entry ->
                    !entry.searchable ||
                        entry.title.contains(keyword, ignoreCase = true) ||
                        entry.summary?.contains(keyword, ignoreCase = true) == true
                }
            }
        }
    val hasSearchableMatch = visibleEntries.any { it.searchable }

    GlassBottomSheet(
        show = show,
        backdrop = LocalPageBackdrop.current,
        progressiveBlur = true,
        title = title,
        onDismissRequest = onDismissRequest,
        onDismissFinished = onDismissFinished,
        scrollOffset = { listState.sheetScrollOffset() },
        endAction =
            onRefresh?.let { refresh ->
                {
                    val refreshDescription = stringResource(R.string.cd_refresh, title)
                    AppGlassIconButton(
                        onClick = refresh,
                        contentDescription = refreshDescription,
                        enabled = !refreshBusy,
                    ) {
                        Icon(
                            imageVector = MiuixIcons.Symbol.Refresh.toImageVector(),
                            contentDescription = refreshDescription,
                            tint = colorScheme.onSurface.copy(alpha = if (refreshBusy) 0.38f else 1f),
                        )
                    }
                }
            },
        headerBottomContent = {
            AppSheetSearchField(
                state = queryState,
                modifier = Modifier.fillMaxWidth(),
                label = stringResource(R.string.scrcpyopt_search_apps),
            )
        },
    ) { innerPadding ->
        val navigationBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxWidth().fillMaxHeight(heightFraction),
            contentPadding =
                PaddingValues(
                    top = innerPadding.calculateTopPadding() + UiSpacing.PageVertical,
                    bottom = innerPadding.calculateBottomPadding() + navigationBarBottom + UiSpacing.SheetBottom,
                ),
            itemSpacing = 0.dp,
            horizontalPadding = 0.dp,
            verticalPadding = 0.dp,
            limitLandscapeWidth = false,
            imePadding = false,
        ) {
            if (visibleEntries.isEmpty() && loading) {
                item(key = "loading_centered") {
                    AppSheetMessage(text = loadingText)
                }
            } else {
                items(items = visibleEntries, key = { it.key }) { entry ->
                    AppSheetItem(
                        entry = entry,
                        onClick = {
                            haptic.contextClick()
                            onDismissRequest()
                            entry.onClick()
                        },
                    )
                }
                if (loading) {
                    item(key = "loading_row") {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(modifier = Modifier.padding(end = 12.dp), contentAlignment = Alignment.Center) {
                                InfiniteProgressIndicator(modifier = Modifier.size(24.dp))
                            }
                            Text(
                                text = loadingText,
                                fontSize = textStyles.body1.fontSize,
                                color = colorScheme.onSurface,
                            )
                        }
                    }
                } else if (queryActive && !hasSearchableMatch) {
                    item(key = "no_match") {
                        AppSheetMessage(text = stringResource(R.string.scrcpyopt_search_apps_no_result))
                    }
                } else if (!queryActive && visibleEntries.isEmpty()) {
                    item(key = "empty") {
                        AppSheetMessage(text = emptyText)
                    }
                }
            }
        }
    }
}

@Composable
private fun AppSheetMessage(text: String) {
    Text(
        text = text,
        style = textStyles.body1,
        color = colorScheme.onSurfaceVariantSummary,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(UiSpacing.Large),
    )
}

@Composable
private fun AppSheetItem(
    entry: AppSheetEntry,
    onClick: () -> Unit,
) {
    val titleColor =
        when {
            !entry.enabled -> colorScheme.disabledOnSecondaryVariant
            entry.selected -> colorScheme.primary
            else -> colorScheme.onSurface
        }
    val summaryColor =
        when {
            !entry.enabled -> colorScheme.disabledOnSecondaryVariant
            entry.selected -> colorScheme.primary
            else -> colorScheme.onSurfaceVariantSummary
        }
    val interactionModifier =
        if (entry.selectable) {
            Modifier.selectable(
                selected = entry.selected,
                enabled = entry.enabled,
                role = Role.RadioButton,
                onClick = onClick,
            )
        } else {
            Modifier.clickable(enabled = entry.enabled, onClick = onClick)
        }
    Row(
        modifier = Modifier.fillMaxWidth().then(interactionModifier).padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (entry.showIcon) {
            Box(modifier = Modifier.padding(end = 12.dp), contentAlignment = Alignment.Center) {
                Icon(
                    imageVector =
                        if (entry.system == true) MiuixIcons.Symbol.SecurityBolt.toImageVector()
                        else MiuixIcons.Symbol.Store.toImageVector(),
                    contentDescription = entry.title.ifBlank { entry.summary ?: "" },
                    modifier = Modifier.size(26.dp),
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = entry.title,
                fontSize = textStyles.body1.fontSize,
                fontWeight = FontWeight.Medium,
                color = titleColor,
            )
            entry.summary?.let {
                Text(
                    text = it,
                    fontSize = textStyles.body2.fontSize,
                    color = summaryColor,
                )
            }
        }
        if (entry.selected) {
            Icon(
                imageVector = MiuixIcons.Symbol.Ok.toImageVector(),
                contentDescription = null,
                tint = colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/** Capsule search field matching the glass search overlay input. */
@Composable
private fun AppSheetSearchField(
    state: TextFieldState,
    label: String,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val keyboard = LocalSoftwareKeyboardController.current
    val searchShape = GlassShape(GlassSearchOverlayDefaults.BarHeight / 2)
    BasicTextField(
        state = state,
        lineLimits = TextFieldLineLimits.SingleLine,
        textStyle = textStyles.body1.copy(color = colorScheme.onSurface),
        cursorBrush = SolidColor(colorScheme.primary),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        onKeyboardAction = { keyboard?.hide() },
        modifier = modifier.height(GlassSearchOverlayDefaults.BarHeight),
        decorator = { field ->
            Row(
                modifier =
                    Modifier.fillMaxSize()
                        .glassShadow(searchShape, GlassShadows.Float, 1f)
                        .background(colorScheme.surfaceContainerHigh, CircleShape)
                        .border(1.dp, colorScheme.outline.copy(alpha = 0.6f), CircleShape)
                        .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = MiuixIcons.Symbol.Search.toImageVector(),
                    contentDescription = null,
                    tint = colorScheme.onSurfaceContainerHigh,
                )
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (state.text.isEmpty()) {
                        Text(
                            text = label,
                            style = textStyles.body1,
                            color = colorScheme.onSurfaceContainerHigh,
                        )
                    }
                    field()
                }
                if (state.text.isNotEmpty()) {
                    IconButton(
                        onClick = {
                            haptic.contextClick()
                            state.clearText()
                        },
                        modifier = Modifier.size(32.dp),
                        minWidth = 32.dp,
                        minHeight = 32.dp,
                    ) {
                        Icon(
                            imageVector = MiuixIcons.Symbol.Clear.toImageVector(),
                            contentDescription = stringResource(R.string.cd_clear),
                            modifier = Modifier.size(20.dp),
                            tint = colorScheme.onSurfaceContainerHigh,
                        )
                    }
                }
            }
        },
    )
}
