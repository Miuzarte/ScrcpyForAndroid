package io.github.miuzarte.scrcpyforandroid.scaffolds

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.miuzarte.scrcpyforandroid.R
import io.github.miuzarte.scrcpyforandroid.ui.LocalPageBackdrop
import top.yukonga.miuix.kmp.basic.DropdownEntry
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.glass.GlassPopupDefaults
import top.yukonga.miuix.kmp.glass.GlassPopupSizing

/**
 * A [GlassDropdownPreference] wrapper with fallback value display and loading state.
 *
 * When [dataLoaded] is false and [overrideEndActionValue] is set, the saved value is appended as a
 * synthetic item so it remains visible before the list is fetched. When [dataLoading] is true, a
 * stringResource(R.string.text_loading) entry with an [InfiniteProgressIndicator] icon is appended
 * at the end.
 */
@Composable
fun GlassDropdownWithFallback(
    entry: DropdownEntry,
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
    val baseItems = entry.items
    val fallbackActive = !dataLoaded && !overrideEndActionValue.isNullOrBlank()
    val fallbackIdx = baseItems.size
    val textLoading = stringResource(R.string.text_loading)
    val effectiveItems =
        remember(baseItems, dataLoading, fallbackActive, overrideEndActionValue) {
            buildList {
                addAll(baseItems)
                if (fallbackActive) {
                    add(
                        DropdownItem(
                            text = overrideEndActionValue,
                            enabled = true, // 保持启用以显示蓝色而非灰色
                        )
                    )
                }
                if (dataLoading) {
                    add(
                        DropdownItem(
                            icon = { mod -> InfiniteProgressIndicator(mod) },
                            text = textLoading,
                            enabled = false,
                        )
                    )
                }
            }
        }
    val effectiveIndex = if (fallbackActive) fallbackIdx else selectedIndex

    var resizeTick by remember { mutableStateOf(false) }
    // 动态列表变化时改变 sizing, 绕过 Miuix 的 intrinsic 尺寸缓存并重新测量
    LaunchedEffect(effectiveItems) { resizeTick = !resizeTick }
    val popupSizing =
        remember(resizeTick) {
            GlassPopupSizing(
                maxHeight = GlassPopupDefaults.MaxHeight + if (resizeTick) 1.dp else 0.dp
            )
        }

    val currentOnSelectedIndexChange by rememberUpdatedState(onSelectedIndexChange)
    val selectedEntry =
        remember(effectiveItems, effectiveIndex, dataLoading, fallbackActive, fallbackIdx) {
            DropdownEntry(
                items =
                    effectiveItems.mapIndexed { index, item ->
                        item.copy(
                            selected = index == effectiveIndex,
                            onClick = {
                                if (!dataLoading && !(fallbackActive && index >= fallbackIdx)) {
                                    currentOnSelectedIndexChange?.invoke(index)
                                }
                            },
                        )
                    },
                enabled = entry.enabled,
            )
        }

    GlassDropdownPreference(
        entries = remember(selectedEntry) { listOf(selectedEntry) },
        title = title,
        backdrop = LocalPageBackdrop.current,
        modifier = modifier,
        summary = summary,
        sizing = popupSizing,
        onExpandedChange = onExpandedChange,
    )
}
