package io.github.miuzarte.scrcpyforandroid.scaffolds

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.miuzarte.scrcpyforandroid.R
import io.github.miuzarte.scrcpyforandroid.miuix.GlassSpinnerPreference
import io.github.miuzarte.scrcpyforandroid.miuix.SpinnerEntry
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator

/**
 * [GlassSpinnerPreference] wrapper with fallback value display and loading state.
 *
 * When [dataLoaded] is false and [overrideEndActionValue] is set, the saved value is appended as a
 * synthetic item so it remains visible before the list is fetched. When [dataLoading] is true, a
 * stringResource(R.string.text_loading) entry with an [InfiniteProgressIndicator] icon is appended
 * at the end.
 */
@Composable
fun GlassSpinnerWithFallback(
    items: List<SpinnerEntry>,
    selectedIndex: Int,
    title: String,
    summary: String? = null,
    modifier: Modifier = Modifier,
    dataLoaded: Boolean = true,
    dataLoading: Boolean = false,
    overrideEndActionValue: String? = null,
    onExpandedChange: ((Boolean) -> Unit)? = null,
    onSelectedIndexChange: ((Int) -> Unit)? = null,
) {
    val fallbackActive = !dataLoaded && !overrideEndActionValue.isNullOrBlank()
    val fallbackIdx = items.size
    val textLoading = stringResource(R.string.text_loading)
    val effectiveItems =
        remember(items, dataLoading, fallbackActive, overrideEndActionValue) {
            buildList {
                addAll(items)
                if (fallbackActive) {
                    add(
                        SpinnerEntry(
                            title = overrideEndActionValue,
                            enabled = true, // 保持启用以显示蓝色而非灰色
                        )
                    )
                }
                if (dataLoading) {
                    add(
                        SpinnerEntry(
                            icon = { mod -> InfiniteProgressIndicator(mod) },
                            title = textLoading,
                            enabled = false,
                        )
                    )
                }
            }
        }
    val effectiveIndex = if (fallbackActive) fallbackIdx else selectedIndex

    GlassSpinnerPreference(
        items = effectiveItems,
        selectedIndex = effectiveIndex,
        title = title,
        modifier = modifier,
        summary = summary,
        onExpandedChange = onExpandedChange,
        onSelectedIndexChange = { idx ->
            if (dataLoading) return@GlassSpinnerPreference
            if (fallbackActive && idx >= fallbackIdx) return@GlassSpinnerPreference
            onSelectedIndexChange?.invoke(idx)
        },
    )
}
