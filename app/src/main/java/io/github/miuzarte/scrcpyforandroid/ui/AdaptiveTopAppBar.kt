package io.github.miuzarte.scrcpyforandroid.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import io.github.miuzarte.scrcpyforandroid.storage.AppSettings
import top.yukonga.miuix.kmp.basic.DropdownEntry
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassIconDropdownMenu
import top.yukonga.miuix.kmp.glass.GlassPopupAnchor
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults
import top.yukonga.miuix.kmp.glass.glassPopupAnchor
import top.yukonga.miuix.kmp.glass.glassPopupAnchorContent
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.menu.OverlayIconDropdownMenu
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme

/** 列表已滚过顶栏或处于越界下拉状态时返回 `true` */
@Composable
internal fun rememberContentScrolled(scrollBehavior: ScrollBehavior?): Boolean {
    val contentScrolled by
        remember(scrollBehavior) {
            derivedStateOf {
                scrollBehavior?.state?.let {
                    it.contentOffset < -1f || it.overscrollOffset < -1f
                } ?: false
            }
        }
    return contentScrolled
}

@Composable
fun AdaptiveTopAppBar(
    title: String,
    modifier: Modifier = Modifier,
    scrollBehavior: ScrollBehavior? = null,
    color: Color = colorScheme.surface,
    titleColor: Color = colorScheme.onSurface,
    titleAlpha: () -> Float = { titleColor.alpha },
    compact: Boolean = false,
    expandable: Boolean = true,
    defaultWindowInsetsPadding: Boolean = true,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    bottomContent: @Composable () -> Unit = {},
) {
    val spacedActions: @Composable RowScope.() -> Unit = {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            actions()
        }
    }
    if (LocalTopAppBarStyle.current == AppSettings.TopAppBarStyle.GLASS) {
        val backdrop = LocalTopAppBarBackdrop.current
        val surfaceColor = colorScheme.surface
        val bandBrush = remember(surfaceColor) { GlassTopAppBarDefaults.bandBrush(surfaceColor) }
        val contentScrolled = rememberContentScrolled(scrollBehavior)
        GlassTopAppBar(
            title = title,
            isContentScrolled = contentScrolled,
            modifier = modifier,
            expandable = expandable && !compact,
            progressiveBlur = LocalEnableBlur.current,
            backdrop = backdrop,
            scrollBehavior = scrollBehavior,
            bandBrush = bandBrush,
            bandOverhang = GlassTopAppBarDefaults.BandOverhang,
            stroke = if (compact) null else GlassTopAppBarDefaults.buttonStroke(),
            defaultWindowInsetsPadding = defaultWindowInsetsPadding,
            titleAlpha = titleAlpha,
            navigationIcon = navigationIcon,
            actions = spacedActions,
            bottomContent = bottomContent,
        )
    } else if (compact) {
        SmallTopAppBar(
            title = title,
            modifier = modifier,
            color = color,
            titleColor = titleColor,
            scrollBehavior = scrollBehavior,
            defaultWindowInsetsPadding = defaultWindowInsetsPadding,
            navigationIcon = navigationIcon,
            actions = spacedActions,
            bottomContent = bottomContent,
        )
    } else {
        TopAppBar(
            title = title,
            modifier = modifier,
            expandable = expandable,
            color = color,
            titleColor = titleColor,
            scrollBehavior = scrollBehavior,
            defaultWindowInsetsPadding = defaultWindowInsetsPadding,
            navigationIcon = navigationIcon,
            actions = spacedActions,
            bottomContent = bottomContent,
        )
    }
}

@Composable
fun AdaptiveBackButton(
    onClick: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    imageVector: ImageVector = MiuixIcons.Symbol.ChevronBackward.toImageVector(),
) {
    if (LocalTopAppBarStyle.current == AppSettings.TopAppBarStyle.GLASS) {
        AppGlassIconButton(
            onClick = onClick,
            contentDescription = contentDescription,
            modifier = modifier,
            enabled = enabled,
        ) {
            Icon(
                imageVector = imageVector,
                contentDescription = contentDescription,
                modifier = Modifier.size(24.dp),
                tint = colorScheme.onSurface.copy(alpha = if (enabled) 1f else 0.38f),
            )
        }
    } else {
        IconButton(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
        ) {
            Icon(
                imageVector = imageVector,
                contentDescription = contentDescription,
            )
        }
    }
}

@Composable
fun AdaptiveTopAppBarIconButton(
    onClick: () -> Unit,
    imageVector: ImageVector,
    contentDescription: String,
    modifier: Modifier = Modifier,
) {
    if (LocalTopAppBarStyle.current == AppSettings.TopAppBarStyle.GLASS) {
        GlassIconButton(
            onClick = onClick,
            modifier = modifier,
        ) {
            Icon(
                imageVector = imageVector,
                contentDescription = contentDescription,
                modifier = Modifier.size(28.dp),
            )
        }
    } else {
        IconButton(
            onClick = onClick,
            modifier = modifier,
        ) {
            Icon(
                imageVector = imageVector,
                contentDescription = contentDescription,
            )
        }
    }
}

@Composable
fun AdaptiveTopAppBarMenuButton(
    entries: List<DropdownEntry>,
    anchor: GlassPopupAnchor,
    onClick: () -> Unit,
    imageVector: ImageVector,
    contentDescription: String,
    modifier: Modifier = Modifier,
) {
    if (LocalTopAppBarStyle.current == AppSettings.TopAppBarStyle.GLASS) {
        GlassIconButton(
            onClick = onClick,
            modifier =
                modifier.glassPopupAnchor(
                    anchor = anchor,
                    cornerRadius = GlassTopAppBarDefaults.ButtonSize / 2,
                    floating = true,
                ),
        ) {
            Icon(
                imageVector = imageVector,
                contentDescription = contentDescription,
                modifier = Modifier.size(28.dp).glassPopupAnchorContent(anchor),
            )
        }
    } else {
        OverlayIconDropdownMenu(
            entries = entries,
            modifier = modifier,
        ) {
            Icon(
                imageVector = imageVector,
                contentDescription = contentDescription,
            )
        }
    }
}

@Composable
fun BoxScope.AdaptiveTopAppBarMenuHost(
    show: Boolean,
    onDismissRequest: () -> Unit,
    anchor: GlassPopupAnchor,
    entries: List<DropdownEntry>,
    imageVector: ImageVector,
    contentDescription: String,
    backdrop: Backdrop?,
) {
    if (LocalTopAppBarStyle.current != AppSettings.TopAppBarStyle.GLASS) return
    GlassIconDropdownMenu(
        show = show,
        onDismissRequest = onDismissRequest,
        anchor = anchor,
        anchorContent = {
            Icon(
                imageVector = imageVector,
                contentDescription = contentDescription,
                modifier = Modifier.size(28.dp),
            )
        },
        entries = entries,
        backdrop = backdrop,
    )
}
