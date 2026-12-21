package io.github.miuzarte.scrcpyforandroid.pages

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.miuzarte.scrcpyforandroid.R
import io.github.miuzarte.scrcpyforandroid.constants.UiSpacing
import io.github.miuzarte.scrcpyforandroid.models.DeviceShortcuts
import io.github.miuzarte.scrcpyforandroid.scaffolds.ReorderableList
import io.github.miuzarte.scrcpyforandroid.storage.Settings
import io.github.miuzarte.scrcpyforandroid.storage.Storage.quickDevices
import io.github.miuzarte.scrcpyforandroid.ui.LocalPageBackdrop
import kotlinx.coroutines.*
import top.yukonga.miuix.kmp.glass.GlassBottomSheet

@Composable
fun ReorderDevicesScreen(
    show: Boolean,
    onDismissRequest: () -> Unit,
) {
    val taskScope = remember { CoroutineScope(SupervisorJob() + Dispatchers.IO) }

    val qdBundleShared by quickDevices.bundleState.collectAsState()
    val qdBundleSharedLatest by rememberUpdatedState(qdBundleShared)
    var qdBundle by rememberSaveable(qdBundleShared) { mutableStateOf(qdBundleShared) }
    val qdBundleLatest by rememberUpdatedState(qdBundle)
    LaunchedEffect(qdBundleShared) {
        if (qdBundle != qdBundleShared) {
            qdBundle = qdBundleShared
        }
    }
    LaunchedEffect(qdBundle) {
        delay(Settings.BUNDLE_SAVE_DELAY)
        if (qdBundle != qdBundleSharedLatest) {
            quickDevices.saveBundle(qdBundle)
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            taskScope.launch {
                quickDevices.saveBundle(qdBundleLatest)
            }
        }
    }

    var savedShortcuts by remember {
        mutableStateOf(DeviceShortcuts.unmarshalFrom(qdBundle.quickDevicesList))
    }
    LaunchedEffect(qdBundle.quickDevicesList) {
        savedShortcuts = DeviceShortcuts.unmarshalFrom(qdBundle.quickDevicesList)
    }
    LaunchedEffect(savedShortcuts) {
        val serialized = savedShortcuts.marshalToString()
        if (serialized != qdBundle.quickDevicesList) {
            qdBundle = qdBundle.copy(quickDevicesList = serialized)
        }
    }

    GlassBottomSheet(
        show = show,
        backdrop = LocalPageBackdrop.current,
        progressiveBlur = true,
        title = stringResource(R.string.reorder_devices_title),
        onDismissRequest = onDismissRequest,
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(innerPadding)) {
            ReorderableList(
                    glass = true,
                    itemsProvider = {
                        savedShortcuts.map { device ->
                            ReorderableList.Item(
                                id = device.id,
                                title = device.name.ifBlank { device.host },
                                subtitle = "${device.host}:${device.port}",
                            )
                        }
                    },
                    onSettle = { fromIndex, toIndex ->
                        savedShortcuts = savedShortcuts.move(fromIndex, toIndex)
                    },
                )
                .invoke()
            Spacer(Modifier.height(UiSpacing.SheetBottom))
        }
    }
}
