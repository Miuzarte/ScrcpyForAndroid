package io.github.miuzarte.scrcpyforandroid.pages

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.unit.dp
import io.github.miuzarte.scrcpyforandroid.constants.UiSpacing
import io.github.miuzarte.scrcpyforandroid.scaffolds.LazyColumn
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.glass.GlassSearchOverlay
import top.yukonga.miuix.kmp.glass.GlassSearchOverlayDefaults
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

internal enum class ScrcpyOptionsSection {
    Preview,
    General,
    Codecs,
    VideoSource,
    AudioSource,
    Encoders,
    DisplayExtras,
    StartApp,
    NewDisplay,
    Crop,
    LogLevel,
}

internal data class ScrcpyOptionSearchEntry(
    val id: String,
    val title: String,
    val summary: String,
    val section: ScrcpyOptionsSection,
)

internal data class ScrcpyOptionsSearchRequest(
    val serial: Long,
    val entry: ScrcpyOptionSearchEntry,
)

@Stable
internal class ScrcpyOptionsSearchState {
    var entries by mutableStateOf(emptyList<ScrcpyOptionSearchEntry>())
    var request by mutableStateOf<ScrcpyOptionsSearchRequest?>(null)
    var highlightedEntryId by mutableStateOf<String?>(null)
    private var serial = 0L

    fun navigateTo(entry: ScrcpyOptionSearchEntry) {
        highlightedEntryId = null
        serial += 1
        request = ScrcpyOptionsSearchRequest(serial, entry)
    }

    fun highlight(entryId: String?) {
        highlightedEntryId = entryId
    }
}

@Composable
internal fun searchAnchorModifier(
    requester: BringIntoViewRequester,
    highlighted: Boolean,
): Modifier {
    val primary = MiuixTheme.colorScheme.primary
    val highlightColor by
        animateColorAsState(
            targetValue = primary.copy(alpha = if (highlighted) 0.18f else 0f),
            animationSpec = tween(durationMillis = if (highlighted) 180 else 420),
            label = "searchAnchorHighlight",
        )
    return Modifier.bringIntoViewRequester(requester).drawBehind {
        if (highlightColor.alpha > 0f) {
            drawRect(color = highlightColor)
        }
    }
}

internal fun scrcpyOptionsSections(videoSource: String): List<ScrcpyOptionsSection> = buildList {
    add(ScrcpyOptionsSection.Preview)
    add(ScrcpyOptionsSection.General)
    add(ScrcpyOptionsSection.Codecs)
    add(ScrcpyOptionsSection.VideoSource)
    add(ScrcpyOptionsSection.AudioSource)
    add(ScrcpyOptionsSection.Encoders)
    if (videoSource == "display") {
        add(ScrcpyOptionsSection.DisplayExtras)
        add(ScrcpyOptionsSection.StartApp)
        add(ScrcpyOptionsSection.NewDisplay)
        add(ScrcpyOptionsSection.Crop)
    }
    add(ScrcpyOptionsSection.LogLevel)
}

internal fun filterScrcpyOptionSearchEntries(
    entries: List<ScrcpyOptionSearchEntry>,
    query: String,
): List<ScrcpyOptionSearchEntry> {
    val keyword = query.trim()
    if (keyword.isEmpty()) return emptyList()
    return entries.filter { entry ->
        entry.title.contains(keyword, ignoreCase = true) || entry.summary.contains(keyword, ignoreCase = true)
    }
}

@Composable
internal fun ScrcpyOptionSearchOverlay(
    expanded: Boolean,
    entries: List<ScrcpyOptionSearchEntry>,
    label: String,
    blurEnabled: Boolean,
    onDismissRequest: () -> Unit,
    onResultClick: (ScrcpyOptionSearchEntry) -> Unit,
) {
    val queryState = rememberTextFieldState()
    val listState = rememberLazyListState()
    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val resultsTopPadding =
        topInset +
            UiSpacing.MediumLarge +
            GlassSearchOverlayDefaults.BarHeight +
            GlassSearchOverlayDefaults.VerticalPadding * 2 +
            UiSpacing.PageVertical

    GlassSearchOverlay(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        label = label,
        scrollOffset = {
            if (listState.firstVisibleItemIndex > 0) Float.MAX_VALUE else listState.firstVisibleItemScrollOffset.toFloat()
        },
        searchTopPadding = { UiSpacing.MediumLarge },
        blurEnabled = blurEnabled,
        searchIcon = MiuixIcons.Symbol.Search.toImageVector(),
        closeIcon = MiuixIcons.Symbol.Close1.toImageVector(),
        queryState = queryState,
    ) { query ->
        val results =
            remember(entries, query) {
                filterScrcpyOptionSearchEntries(entries, query)
            }
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding =
                PaddingValues(
                    top = resultsTopPadding,
                    bottom = UiSpacing.PageBottom,
                ),
            itemSpacing = 0.dp,
            horizontalPadding = 0.dp,
            verticalPadding = 0.dp,
            clearFocusOnTap = false,
            limitLandscapeWidth = false,
            imePadding = false,
        ) {
            items(results, key = { it.id }) { entry ->
                Card(
                    modifier =
                        Modifier.fillMaxWidth()
                            .padding(
                                horizontal = UiSpacing.PageHorizontal,
                                vertical = 4.dp,
                            )
                ) {
                    BasicComponent(
                        title = entry.title,
                        summary = entry.summary,
                        onClick = { onResultClick(entry) },
                    )
                }
            }
        }
    }
}
