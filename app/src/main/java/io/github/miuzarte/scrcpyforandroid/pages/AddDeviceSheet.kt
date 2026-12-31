package io.github.miuzarte.scrcpyforandroid.pages

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.miuzarte.scrcpyforandroid.R
import io.github.miuzarte.scrcpyforandroid.constants.UiSpacing
import io.github.miuzarte.scrcpyforandroid.models.AdbMdnsServiceType
import io.github.miuzarte.scrcpyforandroid.models.DeviceAddress
import io.github.miuzarte.scrcpyforandroid.nativecore.MdnsServiceInstance
import io.github.miuzarte.scrcpyforandroid.scaffolds.LazyColumn
import io.github.miuzarte.scrcpyforandroid.services.AppRuntime
import io.github.miuzarte.scrcpyforandroid.ui.LocalPageBackdrop
import io.github.miuzarte.scrcpyforandroid.ui.confirm
import io.github.miuzarte.scrcpyforandroid.ui.contextClick
import io.github.miuzarte.scrcpyforandroid.widgets.QrPairingPage
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.glass.GlassBottomSheetDefaults
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.GlassTabRow
import top.yukonga.miuix.kmp.glass.GlassTabRowDefaults
import top.yukonga.miuix.kmp.glass.GlassTextField
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PressFeedbackType

private const val PAGE_MDNS = 0
private const val PAGE_PAIRING_CODE = 1
private const val PAGE_QR = 2

/**
 * Add-device drawer with three pages: discovered mDNS services, pairing-code pairing and QR pairing.
 *
 * Tapping a connect service adds or connects the device. Tapping a pairing service switches to the pairing-code page with its service name
 * filled in. A manual address dialog is available below the service list.
 */
@Composable
internal fun AddDeviceSheet(
    show: Boolean,
    viewModel: DeviceTabViewModel,
    onDismiss: () -> Unit,
) {
    val backdrop = LocalPageBackdrop.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val pagerState = rememberPagerState(initialPage = PAGE_MDNS, pageCount = { 3 })
    val pairingAddressState = rememberTextFieldState()
    val pairingCodeState = rememberTextFieldState()
    var pageResetComplete by remember { mutableStateOf(false) }
    var showManualAddDialog by remember { mutableStateOf(false) }

    val mdnsServices by viewModel.mdnsServices.collectAsState()
    val busy by viewModel.busy.collectAsState()
    val adbConnecting by viewModel.adbConnecting.collectAsState()
    val dismissSheet: () -> Unit = {
        showManualAddDialog = false
        onDismiss()
    }

    LaunchedEffect(show) {
        if (show) {
            pageResetComplete = false
            pagerState.scrollToPage(PAGE_MDNS)
            viewModel.startMdnsScan()
            pageResetComplete = true
        } else {
            pageResetComplete = false
            showManualAddDialog = false
            viewModel.stopMdnsScan()
            viewModel.cancelQrPairing()
        }
    }

    LaunchedEffect(show, pagerState.currentPage, busy, adbConnecting, pageResetComplete) {
        if (!show || !pageResetComplete) return@LaunchedEffect
        if (pagerState.currentPage == PAGE_QR) {
            val state = viewModel.qrPairingState.value
            if (!busy && !adbConnecting && !state.visible && !state.completed) viewModel.startQrPairing()
        } else {
            val state = viewModel.qrPairingState.value
            if (state.visible || state.completed) viewModel.cancelQrPairing()
        }
    }

    GlassBottomSheet(
        show = show,
        backdrop = backdrop,
        progressiveBlur = true,
        title = stringResource(R.string.add_device_title),
        onDismissRequest = dismissSheet,
        insideMargin = DpSize(0.dp, 0.dp),
        headerBottomContent = {
            GlassTabRow(
                tabs =
                    listOf(
                        stringResource(R.string.add_device_tab_mdns),
                        stringResource(R.string.add_device_tab_pairing_code),
                        stringResource(R.string.add_device_tab_qr),
                    ),
                selectedIndex = pagerState.currentPage,
                onSelect = { index ->
                    haptic.contextClick()
                    scope.launch { pagerState.animateScrollToPage(index) }
                },
                backdrop = backdrop,
                modifier =
                    Modifier.fillMaxWidth()
                        .padding(
                            start = GlassBottomSheetDefaults.InsideMargin.width,
                            end = GlassBottomSheetDefaults.InsideMargin.width,
                            bottom = UiSpacing.ContentVertical,
                        ),
                colors = GlassTabRowDefaults.primaryColors(),
            )
        },
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxWidth().fillMaxHeight(0.9f).padding(innerPadding)) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentPadding = PaddingValues(horizontal = GlassBottomSheetDefaults.InsideMargin.width),
                pageSpacing = GlassBottomSheetDefaults.InsideMargin.width * 2,
            ) { page ->
                when (page) {
                    PAGE_MDNS ->
                        MdnsServicesPage(
                            services = mdnsServices,
                            onConnectServiceClick = { service ->
                                haptic.contextClick()
                                val added = viewModel.onMdnsConnectServiceClick(service)
                                if (added) {
                                    AppRuntime.snackbar(R.string.device_added, service.address.toDeviceString())
                                }
                                dismissSheet()
                            },
                            onPairingServiceClick = { service ->
                                haptic.contextClick()
                                pairingAddressState.setTextAndPlaceCursorAtEnd(service.address.toDeviceString())
                                pairingCodeState.setTextAndPlaceCursorAtEnd("")
                                scope.launch { pagerState.animateScrollToPage(PAGE_PAIRING_CODE) }
                            },
                            onManualAddClick = {
                                haptic.contextClick()
                                showManualAddDialog = true
                            },
                        )
                    PAGE_PAIRING_CODE ->
                        PairingCodePage(
                            addressState = pairingAddressState,
                            codeState = pairingCodeState,
                            busy = busy,
                            onPair = {
                                haptic.confirm()
                                viewModel.onPair(pairingAddressState.text.toString(), pairingCodeState.text.toString())
                            },
                        )
                    else -> {
                        val qrState by viewModel.qrPairingState.collectAsState()
                        QrPairingPage(
                            state = qrState,
                            onRestart = {
                                haptic.contextClick()
                                viewModel.startQrPairing()
                            },
                        )
                    }
                }
            }
        }
    }

    if (showManualAddDialog) {
        ManualAddDeviceDialog(
            onDismissRequest = { showManualAddDialog = false },
            onConfirm = { addressText ->
                val added = viewModel.addManualDevice(addressText)
                if (added) {
                    AppRuntime.snackbar(R.string.device_added, DeviceAddress.parse(addressText)?.toDeviceString() ?: addressText)
                }
                dismissSheet()
            },
        )
    }
}

@Composable
private fun MdnsServicesPage(
    services: List<MdnsServiceInstance>,
    onConnectServiceClick: (MdnsServiceInstance) -> Unit,
    onPairingServiceClick: (MdnsServiceInstance) -> Unit,
    onManualAddClick: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = UiSpacing.ContentVertical),
        itemSpacing = UiSpacing.ContentVertical,
        horizontalPadding = 0.dp,
        verticalPadding = 0.dp,
        limitLandscapeWidth = false,
        imePadding = false,
    ) {
        item(key = "mdns_status") {
            Text(
                text = stringResource(R.string.add_device_mdns_searching),
                style = MiuixTheme.textStyles.body1,
                color = MiuixTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        items(services, key = { "${it.serviceType.serviceType}:${it.instanceName.lowercase()}" }) { service ->
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    when (service.serviceType) {
                        AdbMdnsServiceType.Connect -> onConnectServiceClick(service)
                        AdbMdnsServiceType.Pairing -> onPairingServiceClick(service)
                    }
                },
                pressFeedbackType = PressFeedbackType.Sink,
                insideMargin = PaddingValues(UiSpacing.Content),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(UiSpacing.Tiny)) {
                    Text(
                        text = service.instanceName,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = MiuixTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = service.serviceType.serviceType,
                        fontSize = 13.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = service.endpoints.firstOrNull()?.toString().orEmpty(),
                        fontSize = 13.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        item(key = "manual_add") {
            GlassDialogButton(
                onClick = onManualAddClick,
                modifier = Modifier.fillMaxWidth(),
                role = GlassDialogButtonRole.Primary,
            ) {
                Text(
                    text = stringResource(R.string.button_manual_add),
                    style = MiuixTheme.textStyles.button,
                )
            }
        }
    }
}

@Composable
private fun ManualAddDeviceDialog(
    onDismissRequest: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val addressState = rememberTextFieldState()
    val input = addressState.text.toString()
    val parsed = DeviceAddress.parse(input)
    val valid =
        parsed != null &&
            parsed !is DeviceAddress.Usb &&
            (parsed !is DeviceAddress.Mdns || parsed.serviceType == AdbMdnsServiceType.Connect)

    GlassDialog(
        show = true,
        backdrop = LocalPageBackdrop.current,
        title = stringResource(R.string.manual_add_device_title),
        onDismissRequest = onDismissRequest,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(UiSpacing.ContentVertical)) {
            GlassTextField(
                state = addressState,
                modifier = Modifier.fillMaxWidth(),
                label = stringResource(R.string.label_device_address),
                useLabelAsPlaceholder = true,
            )
            if (input.isNotBlank() && !valid) {
                Text(
                    text = stringResource(R.string.invalid_device_address),
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(UiSpacing.PageItem),
            ) {
                GlassDialogButton(
                    onClick = {
                        haptic.contextClick()
                        onDismissRequest()
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = stringResource(R.string.button_cancel),
                        style = MiuixTheme.textStyles.button,
                    )
                }
                GlassDialogButton(
                    onClick = {
                        haptic.confirm()
                        onConfirm(input)
                    },
                    modifier = Modifier.weight(1f),
                    enabled = valid,
                    role = GlassDialogButtonRole.Primary,
                ) {
                    Text(
                        text = stringResource(R.string.button_confirm),
                        style = MiuixTheme.textStyles.button,
                    )
                }
            }
        }
    }
}

@Composable
private fun PairingCodePage(
    addressState: TextFieldState,
    codeState: TextFieldState,
    busy: Boolean,
    onPair: () -> Unit,
) {
    val address = addressState.text.toString()
    val code = codeState.text.toString()

    Column(
        modifier = Modifier.fillMaxSize().padding(vertical = UiSpacing.Content),
        verticalArrangement = Arrangement.spacedBy(UiSpacing.ContentVertical),
    ) {
        Text(
            text = stringResource(R.string.device_pairing_desc),
            style = MiuixTheme.textStyles.body1,
            color = MiuixTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        GlassTextField(
            state = addressState,
            modifier = Modifier.fillMaxWidth(),
            label = stringResource(R.string.label_device_address),
            useLabelAsPlaceholder = true,
        )
        GlassTextField(
            state = codeState,
            modifier = Modifier.fillMaxWidth(),
            label = stringResource(R.string.label_wlan_pairing_code),
            useLabelAsPlaceholder = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
        GlassDialogButton(
            onClick = onPair,
            modifier = Modifier.fillMaxWidth(),
            enabled = !busy && address.isNotBlank() && code.isNotBlank(),
            role = GlassDialogButtonRole.Primary,
        ) {
            Text(
                text = stringResource(R.string.button_pair),
                style = MiuixTheme.textStyles.button,
            )
        }
    }
}
