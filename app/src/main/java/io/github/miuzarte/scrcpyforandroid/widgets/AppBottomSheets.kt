package io.github.miuzarte.scrcpyforandroid.widgets

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.miuzarte.scrcpyforandroid.R
import io.github.miuzarte.scrcpyforandroid.constants.UiSpacing
import io.github.miuzarte.scrcpyforandroid.ui.AppGlassIconButton
import io.github.miuzarte.scrcpyforandroid.ui.LocalPageBackdrop
import top.yukonga.miuix.kmp.basic.*
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.icon.symbol.Store
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme
import top.yukonga.miuix.kmp.theme.MiuixTheme.textStyles
import top.yukonga.miuix.kmp.icon.symbol.Security1
import top.yukonga.miuix.kmp.icon.symbol.Refresh

data class AppListEntry(
    val key: String,
    val title: String,
    val summary: String? = null,
    val system: Boolean? = null,
    val onClick: () -> Unit,
)

@Composable
fun AppListBottomSheet(
    show: Boolean,
    title: String,
    loadingText: String,
    emptyText: String,
    entries: List<AppListEntry>,
    refreshBusy: Boolean,
    onDismissRequest: () -> Unit,
    onRefresh: () -> Unit,
) {
    GlassBottomSheet(
        show = show,
        backdrop = LocalPageBackdrop.current,
        title = title,
        onDismissRequest = onDismissRequest,
        endAction = {
            val refreshDescription = stringResource(R.string.cd_refresh, title)
            AppGlassIconButton(
                onClick = onRefresh,
                contentDescription = refreshDescription,
                enabled = !refreshBusy,
            ) {
                Icon(
                    imageVector = MiuixIcons.Symbol.Refresh.toImageVector(),
                    contentDescription = refreshDescription,
                    tint = colorScheme.onSurface.copy(alpha = if (refreshBusy) 0.38f else 1f),
                )
            }
        },
    ) {
        when {
            entries.isEmpty() && refreshBusy -> {
                Text(
                    text = loadingText,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(UiSpacing.Large),
                    textAlign = TextAlign.Center,
                )
            }

            entries.isEmpty() -> {
                Text(
                    text = emptyText,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(UiSpacing.Large),
                    textAlign = TextAlign.Center,
                )
            }

            else -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(2f / 3f),
                ) {
                    items(items = entries, key = { it.key }) { entry ->
                        AppListBottomSheetItem(
                            entry = entry,
                            spinnerColors = DropdownDefaults.dropdownColors(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AppListBottomSheetItem(
    entry: AppListEntry,
    spinnerColors: DropdownColors,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = entry.onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector =
                    if (entry.system == true) MiuixIcons.Symbol.Security1.toImageVector()
                    else MiuixIcons.Symbol.Store.toImageVector(),
                contentDescription = entry.title.ifBlank { entry.summary ?: "" },
                modifier = Modifier
                    .sizeIn(minWidth = 26.dp, minHeight = 26.dp)
                    .padding(end = 12.dp),
            )
            Column {
                Text(
                    text = entry.title,
                    fontSize = textStyles.body1.fontSize,
                    color = spinnerColors.contentColor,
                )
                entry.summary?.let {
                    Text(
                        text = it,
                        fontSize = textStyles.body2.fontSize,
                        color = spinnerColors.summaryColor,
                    )
                }
            }
        }
    }
}
