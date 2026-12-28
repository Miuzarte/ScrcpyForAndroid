package io.github.miuzarte.scrcpyforandroid.scaffolds

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.miuzarte.scrcpyforandroid.constants.UiSpacing
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

@Composable
fun LazyColumn(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    scrollBehavior: ScrollBehavior? = null,
    state: LazyListState = rememberLazyListState(),
    itemSpacing: Dp = UiSpacing.PageItem,
    horizontalPadding: Dp = UiSpacing.PageHorizontal,
    verticalPadding: Dp = UiSpacing.PageVertical,
    bottomInnerPadding: Dp? = null,
    clearFocusOnTap: Boolean = true,
    limitLandscapeWidth: Boolean = true,
    landscapeMaxWidth: Dp = 640.dp,
    imePadding: Boolean = true,
    overScrollEnabled: Boolean = true,
    scrollEndHapticEnabled: Boolean = true,
    content: LazyListScope.() -> Unit,
) {
    val layoutDirection = LocalLayoutDirection.current
    val focusManager = LocalFocusManager.current
    val onOverscrollChanged =
        remember(scrollBehavior) {
            scrollBehavior?.let { behavior ->
                { offset: Float -> behavior.state.overscrollOffset = offset }
            }
        }
    LaunchedEffect(state, scrollBehavior) {
        if (scrollBehavior == null) return@LaunchedEffect
        snapshotFlow {
            state.firstVisibleItemIndex == 0 && state.firstVisibleItemScrollOffset == 0
        }
            .collect { atTop ->
                if (atTop) scrollBehavior.state.contentOffset = 0f
            }
    }

    val mergedContentPadding =
        PaddingValues(
            start = contentPadding.calculateLeftPadding(layoutDirection) + horizontalPadding,
            top = contentPadding.calculateTopPadding() + verticalPadding,
            end = contentPadding.calculateRightPadding(layoutDirection) + horizontalPadding,
            bottom = contentPadding.calculateBottomPadding() + verticalPadding,
        )

    BoxWithConstraints(
        modifier =
            modifier
                .fillMaxSize()
                .then(if (imePadding) Modifier.imePadding().consumeWindowInsets(WindowInsets.ime) else Modifier)
                .then(
                    if (clearFocusOnTap)
                        Modifier.pointerInput(Unit) {
                            detectTapGestures(onTap = { focusManager.clearFocus() })
                        }
                    else Modifier
                )
    ) {
        val contentWidthModifier =
            if (limitLandscapeWidth && maxWidth > maxHeight) Modifier.widthIn(max = landscapeMaxWidth) else Modifier.fillMaxWidth()

        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier =
                    contentWidthModifier
                        .fillMaxSize()
                        .then(if (overScrollEnabled) Modifier.overScrollVertical(onOffsetChanged = onOverscrollChanged) else Modifier)
                        .then(if (scrollEndHapticEnabled) Modifier.scrollEndHaptic() else Modifier)
                        .then(if (scrollBehavior != null) Modifier.nestedScroll(scrollBehavior.nestedScrollConnection) else Modifier),
                state = state,
                contentPadding = mergedContentPadding,
                verticalArrangement = Arrangement.spacedBy(itemSpacing),
            ) {
                content()
                bottomInnerPadding?.let { padding ->
                    (padding - itemSpacing).takeIf { it > 0.dp }?.let { item { Spacer(Modifier.height(it)) } }
                }
            }
        }
    }
}

/** Returns the scroll offset consumed by [GlassBottomSheet] for a lazily loaded sheet list. */
fun LazyListState.sheetScrollOffset(): Float = if (firstVisibleItemIndex > 0) Float.MAX_VALUE else firstVisibleItemScrollOffset.toFloat()
