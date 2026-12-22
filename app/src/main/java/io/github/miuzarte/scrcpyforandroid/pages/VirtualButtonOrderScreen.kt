package io.github.miuzarte.scrcpyforandroid.pages

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import io.github.miuzarte.scrcpyforandroid.R
import io.github.miuzarte.scrcpyforandroid.constants.UiSpacing
import io.github.miuzarte.scrcpyforandroid.scaffolds.LazyColumn
import io.github.miuzarte.scrcpyforandroid.scaffolds.ReorderableList
import io.github.miuzarte.scrcpyforandroid.scaffolds.ReorderableListCard
import io.github.miuzarte.scrcpyforandroid.storage.Settings
import io.github.miuzarte.scrcpyforandroid.storage.Storage.appSettings
import io.github.miuzarte.scrcpyforandroid.ui.AdaptiveBackButton
import io.github.miuzarte.scrcpyforandroid.ui.AdaptiveTopAppBar
import io.github.miuzarte.scrcpyforandroid.ui.BlurredBar
import io.github.miuzarte.scrcpyforandroid.ui.LocalEnableBlur
import io.github.miuzarte.scrcpyforandroid.ui.confirm
import io.github.miuzarte.scrcpyforandroid.ui.contextClick
import io.github.miuzarte.scrcpyforandroid.ui.longPress
import io.github.miuzarte.scrcpyforandroid.ui.rememberBlurBackdrop
import io.github.miuzarte.scrcpyforandroid.ui.segmentTick
import io.github.miuzarte.scrcpyforandroid.widgets.VirtualButtonAction
import io.github.miuzarte.scrcpyforandroid.widgets.VirtualButtonActions
import kotlinx.coroutines.*
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
import top.yukonga.miuix.kmp.basic.*
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme

@Composable
internal fun VirtualButtonOrderScreen(scrollBehavior: ScrollBehavior) {
    val haptic = LocalHapticFeedback.current
    val navigator = LocalRootNavigator.current
    val blurBackdrop = rememberBlurBackdrop(LocalEnableBlur.current)
    val blurActive = blurBackdrop != null

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            BlurredBar(backdrop = blurBackdrop) {
                AdaptiveTopAppBar(
                    title = stringResource(R.string.vb_order_title),
                    color = if (blurActive) Color.Transparent else colorScheme.surface,
                    navigationIcon = {
                        AdaptiveBackButton(
                            onClick = {
                                haptic.contextClick()
                                navigator.pop()
                            },
                            contentDescription = stringResource(R.string.cd_back),
                        )
                    },
                    scrollBehavior = scrollBehavior,
                )
            }
        },
    ) { pagePadding ->
        Box(modifier = if (blurActive) Modifier.layerBackdrop(blurBackdrop) else Modifier) {
            VirtualButtonOrderPage(
                contentPadding = pagePadding,
                scrollBehavior = scrollBehavior,
            )
        }
    }
}

@Composable
internal fun VirtualButtonOrderPage(
    contentPadding: PaddingValues,
    scrollBehavior: ScrollBehavior,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val taskScope = remember { CoroutineScope(SupervisorJob() + Dispatchers.IO) }

    val asBundleShared by appSettings.bundleState.collectAsState()
    val asBundleSharedLatest by rememberUpdatedState(asBundleShared)
    var asBundle by rememberSaveable(asBundleShared) { mutableStateOf(asBundleShared) }
    val asBundleLatest by rememberUpdatedState(asBundle)
    LaunchedEffect(asBundleShared) {
        if (asBundle != asBundleShared) asBundle = asBundleShared
    }
    LaunchedEffect(asBundle) {
        delay(Settings.BUNDLE_SAVE_DELAY)
        if (asBundle != asBundleSharedLatest) appSettings.saveBundle(asBundle)
    }
    DisposableEffect(Unit) {
        onDispose {
            taskScope.launch {
                appSettings.saveBundle(asBundleLatest)
            }
        }
    }

    var buttonItems by
        remember(asBundle.virtualButtonsLayout) {
            mutableStateOf(VirtualButtonActions.parseStoredLayout(asBundle.virtualButtonsLayout))
        }
    val listState = rememberLazyListState()
    val textExternal = stringResource(R.string.vb_order_display_external)
    val textMoreMenu = stringResource(R.string.vb_order_display_more_menu)
    val reorderState =
        rememberReorderableLazyListState(
            lazyListState = listState,
            scrollThresholdPadding = PaddingValues(top = contentPadding.calculateTopPadding()),
        ) { from, to ->
            val fromIndex = buttonItems.indexOfFirst { it.action.id == from.key }
            val toIndex = buttonItems.indexOfFirst { it.action.id == to.key }
            if (fromIndex >= 0 && toIndex >= 0 && fromIndex != toIndex) {
                buttonItems = buttonItems.toMutableList().apply { add(toIndex, removeAt(fromIndex)) }
                haptic.segmentTick()
            }
        }

    LazyColumn(
        contentPadding = contentPadding,
        scrollBehavior = scrollBehavior,
        state = listState,
        itemSpacing = UiSpacing.Medium,
        bottomInnerPadding = UiSpacing.PageBottom,
    ) {
        item {
            Card {
                SwitchPreference(
                    title = stringResource(R.string.vb_order_button_text),
                    summary = stringResource(R.string.vb_order_hint),
                    checked = asBundle.previewVirtualButtonShowText,
                    onCheckedChange = {
                        asBundle = asBundle.copy(previewVirtualButtonShowText = it)
                    },
                )
            }
        }

        item { Spacer(Modifier.height(UiSpacing.Large)) }

        items(items = buttonItems, key = { it.action.id }) { item ->
            val action = item.action
            val actionTitle = context.getString(action.titleResId)
            ReorderableItem(
                state = reorderState,
                key = action.id,
                modifier = Modifier.fillMaxWidth(),
            ) {
                ReorderableListCard(
                    item =
                        ReorderableList.Item(
                            id = action.id,
                            icon = action.icon,
                            title = if (action.keycode == null) actionTitle else "$actionTitle (${action.keycode})",
                            subtitle = if (item.showOutside) textExternal else textMoreMenu,
                            endActions =
                                listOf(
                                    ReorderableList.EndAction.Checkbox(
                                        checked = item.showOutside,
                                        enabled = action != VirtualButtonAction.MORE,
                                        onClick = {
                                            val checked = !item.showOutside
                                            buttonItems = buttonItems.map { current ->
                                                if (current.action.id == action.id) current.copy(showOutside = checked) else current
                                            }
                                            asBundle =
                                                asBundle.copy(virtualButtonsLayout = VirtualButtonActions.encodeStoredLayout(buttonItems))
                                        },
                                    )
                                ),
                        ),
                    modifier = Modifier.fillMaxWidth(),
                    onHandleClick = haptic::contextClick,
                    dragHandleModifier =
                        Modifier.draggableHandle(
                            onDragStarted = { haptic.longPress() },
                            onDragStopped = {
                                haptic.confirm()
                                asBundle = asBundle.copy(virtualButtonsLayout = VirtualButtonActions.encodeStoredLayout(buttonItems))
                            },
                        ),
                )
            }
        }
    }
}
