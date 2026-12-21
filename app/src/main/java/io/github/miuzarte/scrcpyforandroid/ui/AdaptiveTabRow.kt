package io.github.miuzarte.scrcpyforandroid.ui

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.miuzarte.scrcpyforandroid.constants.UiSpacing
import io.github.miuzarte.scrcpyforandroid.storage.AppSettings
import top.yukonga.miuix.kmp.basic.TabRow
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassScrollableTabRow
import top.yukonga.miuix.kmp.glass.GlassTabRow

@Composable
fun AdaptiveTabRow(
    tabs: List<String>,
    selectedIndex: Int,
    onTabSelected: (Int) -> Unit,
    backdrop: Backdrop?,
    surfaceAlpha: Float = 1f,
    modifier: Modifier = Modifier,
    minTabWidth: Dp = 96.dp,
    maxTabWidth: Dp = 192.dp,
    itemSpacing: Dp = UiSpacing.Medium,
) {
    if (LocalTopAppBarStyle.current != AppSettings.TopAppBarStyle.GLASS) {
        TabRow(
            tabs = tabs,
            selectedTabIndex = selectedIndex,
            onTabSelected = onTabSelected,
            modifier = modifier,
            minWidth = minTabWidth,
            maxWidth = maxTabWidth,
            itemSpacing = itemSpacing,
        )
        return
    }

    BoxWithConstraints(modifier = Modifier.fillMaxWidth().then(modifier)) {
        val requiredWidth = minTabWidth * tabs.size + itemSpacing * (tabs.size - 1).coerceAtLeast(0)
        if (requiredWidth <= maxWidth) {
            GlassTabRow(
                tabs = tabs,
                selectedIndex = selectedIndex,
                onSelect = onTabSelected,
                backdrop = backdrop,
                surfaceAlpha = surfaceAlpha,
                modifier = Modifier.fillMaxWidth(),
                tabGap = itemSpacing,
            )
        } else {
            GlassScrollableTabRow(
                tabs = tabs,
                selectedIndex = selectedIndex,
                onSelect = onTabSelected,
                backdrop = backdrop,
                surfaceAlpha = surfaceAlpha,
                modifier = Modifier.fillMaxWidth(),
                tabGap = itemSpacing,
                minTabWidth = minTabWidth,
            )
        }
    }
}
