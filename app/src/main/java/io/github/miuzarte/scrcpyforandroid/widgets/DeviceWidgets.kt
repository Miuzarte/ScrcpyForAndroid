package io.github.miuzarte.scrcpyforandroid.widgets

import android.view.KeyEvent
import android.view.MotionEvent
import android.view.Surface
import android.view.SurfaceHolder
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.miuzarte.scrcpyforandroid.NativeCoreFacade
import io.github.miuzarte.scrcpyforandroid.R
import io.github.miuzarte.scrcpyforandroid.VideoSurfaceRole
import io.github.miuzarte.scrcpyforandroid.constants.ScrcpyPresets
import io.github.miuzarte.scrcpyforandroid.constants.UiSpacing
import io.github.miuzarte.scrcpyforandroid.models.ConnectionTarget
import io.github.miuzarte.scrcpyforandroid.models.DeviceShortcut
import io.github.miuzarte.scrcpyforandroid.scaffolds.GlassArrowSlider
import io.github.miuzarte.scrcpyforandroid.scaffolds.SuperTextField
import io.github.miuzarte.scrcpyforandroid.scrcpy.Scrcpy
import io.github.miuzarte.scrcpyforandroid.scrcpy.Shared.Codec
import io.github.miuzarte.scrcpyforandroid.scrcpy.TouchEventHandler
import io.github.miuzarte.scrcpyforandroid.services.AppRuntime
import io.github.miuzarte.scrcpyforandroid.services.LocalInputService
import io.github.miuzarte.scrcpyforandroid.storage.ScrcpyOptions
import io.github.miuzarte.scrcpyforandroid.storage.Settings
import io.github.miuzarte.scrcpyforandroid.storage.Storage
import io.github.miuzarte.scrcpyforandroid.storage.Storage.scrcpyOptions
import io.github.miuzarte.scrcpyforandroid.ui.LocalPageBackdrop
import io.github.miuzarte.scrcpyforandroid.ui.confirm
import io.github.miuzarte.scrcpyforandroid.ui.contextClick
import kotlin.math.roundToInt
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import top.yukonga.miuix.kmp.basic.*
import top.yukonga.miuix.kmp.glass.*
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.AddCircle
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.FullScreen
import top.yukonga.miuix.kmp.icon.symbol.Link
import top.yukonga.miuix.kmp.icon.symbol.MoreConnections
import top.yukonga.miuix.kmp.icon.symbol.NoNetwork1
import top.yukonga.miuix.kmp.icon.symbol.Scan
import top.yukonga.miuix.kmp.icon.symbol.Wlan
import top.yukonga.miuix.kmp.preference.*
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme
import top.yukonga.miuix.kmp.theme.MiuixTheme.isDynamicColor
import top.yukonga.miuix.kmp.theme.MiuixTheme.textStyles
import top.yukonga.miuix.kmp.utils.PressFeedbackType

@Composable
internal fun StatusCard(
    // TODO: unused
    statusLine: String,
    adbConnected: Boolean,
    streaming: Boolean,
    sessionInfo: Scrcpy.Session.SessionInfo?,
    busyLabel: String?,
    connectedDeviceLabel: String,
) {
    val appSettings = Storage.appSettings
    val appSettingsBundle by appSettings.bundleState.collectAsState()
    val themeBaseIndex = appSettingsBundle.themeBaseIndex

    // 根据应用主题设置决定是否使用深色模式
    val isDarkTheme =
        when (themeBaseIndex) {
            0 -> isSystemInDarkTheme() // 跟随系统
            1 -> false // 浅色
            2 -> true // 深色
            else -> isSystemInDarkTheme()
        }

    val spec =
        when {
            streaming && sessionInfo != null -> {
                val streamCardColor =
                    when {
                        isDynamicColor -> colorScheme.secondaryContainer
                        isDarkTheme -> Color(0xFF1A3825)
                        else -> Color(0xFFDFFAE4)
                    }
                val streamTextColor =
                    when {
                        isDynamicColor -> colorScheme.onSecondaryContainer
                        isDarkTheme -> Color.White
                        else -> Color(0xFF111111)
                    }
                val streamIconColor =
                    if (isDynamicColor) {
                        colorScheme.primary.copy(alpha = 0.8f)
                    } else {
                        Color(0xFF36D167)
                    }
                StatusCardSpec(
                    big =
                        StatusBigCardSpec(
                            title = stringResource(R.string.device_status_mirroring),
                            subtitle = sessionInfo.deviceName,
                            containerColor = streamCardColor,
                            titleColor = streamTextColor,
                            subtitleColor = streamTextColor,
                            icon = MiuixIcons.Symbol.MoreConnections.toImageVector(),
                            iconTint = streamIconColor,
                        ),
                    firstSmall =
                        StatusSmallCardSpec(
                            stringResource(R.string.device_status_resolution),
                            "${sessionInfo.width}×${sessionInfo.height}",
                        ),
                    secondSmall =
                        StatusSmallCardSpec(
                            stringResource(R.string.device_status_codec),
                            sessionInfo.codec?.displayName ?: "null",
                        ),
                )
            }

            adbConnected ->
                StatusCardSpec(
                    big =
                        StatusBigCardSpec(
                            title = stringResource(R.string.device_status_adb_connected),
                            subtitle = connectedDeviceLabel,
                            containerColor = colorScheme.primaryContainer,
                            titleColor = colorScheme.onPrimaryContainer,
                            subtitleColor = colorScheme.onPrimaryContainer,
                            icon = MiuixIcons.Symbol.Wlan.toImageVector(),
                            iconTint = colorScheme.primary.copy(alpha = 0.6f),
                        ),
                    firstSmall =
                        StatusSmallCardSpec(
                            stringResource(R.string.device_status_current),
                            connectedDeviceLabel,
                        ),
                    secondSmall =
                        StatusSmallCardSpec(
                            stringResource(R.string.label_status),
                            stringResource(R.string.device_status_idle),
                        ),
                )

            else ->
                StatusCardSpec(
                    big =
                        StatusBigCardSpec(
                            title = stringResource(R.string.device_status_adb_disconnected),
                            subtitle = "",
                            containerColor = colorScheme.secondaryContainer,
                            titleColor = colorScheme.onSecondaryContainer,
                            subtitleColor = colorScheme.onSecondaryContainer,
                            icon = MiuixIcons.Symbol.NoNetwork1.toImageVector(),
                            iconTint = colorScheme.onSecondaryContainer.copy(alpha = 0.6f),
                        ),
                    firstSmall =
                        StatusSmallCardSpec(
                            stringResource(R.string.device_status_current),
                            "N/A",
                        ),
                    secondSmall =
                        StatusSmallCardSpec(
                            stringResource(R.string.label_status),
                            "N/A",
                        ),
                )
        }

    StatusCardLayout(spec = spec, busyLabel = busyLabel)
}

@Composable
internal fun PairingCard(
    busy: Boolean,
    autoDiscoverOnDialogOpen: Boolean,
    onDiscoverTarget: (suspend () -> Pair<String, Int>?)? = null,
    onPair: (host: String, port: String, code: String) -> Unit,
) {
    val haptic = LocalHapticFeedback.current

    val showPairDialog = remember { mutableStateOf(false) }
    val holdDownState = remember { mutableStateOf(false) }

    Card {
        ArrowPreference(
            title = stringResource(R.string.device_pairing_title),
            onClick = {
                haptic.contextClick()
                showPairDialog.value = true
                holdDownState.value = true
            },
            holdDownState = holdDownState.value,
            enabled = !busy,
        )
    }

    PairingDialog(
        showDialog = showPairDialog.value,
        enabled = !busy,
        autoDiscoverOnDialogOpen = autoDiscoverOnDialogOpen,
        onDiscoverTarget = onDiscoverTarget,
        onDismissRequest = { showPairDialog.value = false },
        onDismissFinished = { holdDownState.value = false },
    ) { host, port, code ->
        showPairDialog.value = false
        onPair(host, port, code)
    }
}

@Composable
internal fun PreviewCard(
    modifier: Modifier,
    sessionInfo: Scrcpy.Session.SessionInfo?,
    previewHeightDp: Int,
    onOpenFullscreen: () -> Unit,
    directControlEnabled: Boolean = false,
    onInjectTouch:
        (suspend (
            action: Int,
            pointerId: Long,
            x: Int,
            y: Int,
            pressure: Float,
            actionButton: Int,
            buttons: Int,
        ) -> Unit)? =
        null,
    onBackOrScreenOn: (suspend (action: Int) -> Unit)? = null,
    imeRequestToken: Int = 0,
    onImeCommitText: (suspend (String) -> Unit)? = null,
    onImeDeleteSurroundingText: (suspend (beforeLength: Int, afterLength: Int) -> Unit)? = null,
    onImeKeyEvent: (suspend (KeyEvent) -> Boolean)? = null,
    autoBringIntoView: Boolean = false,
    onAutoBringIntoViewConsumed: () -> Unit = {},
    onTouchActiveChanged: (Boolean) -> Unit = {},
) {
    val haptic = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()

    var previewControlsVisible by rememberSaveable { mutableStateOf(false) }
    var touchAreaSize by remember { mutableStateOf(IntSize.Zero) }
    val activePointerIds = remember { linkedSetOf<Int>() }
    val activePointerPositions = remember { linkedMapOf<Int, Offset>() }
    val activePointerDevicePositions = remember { linkedMapOf<Int, Pair<Int, Int>>() }
    val pointerLabels = remember { linkedMapOf<Int, Int>() }
    var nextPointerLabel by rememberSaveable { mutableIntStateOf(1) }
    val alpha by
        animateFloatAsState(
            if (previewControlsVisible) 1f else 0f,
            label = "preview-controls",
        )
    val bringIntoViewRequester = remember { BringIntoViewRequester() }

    LaunchedEffect(autoBringIntoView) {
        if (!autoBringIntoView) return@LaunchedEffect
        bringIntoViewRequester.bringIntoView()
        onAutoBringIntoViewConsumed()
    }

    val touchEventHandler =
        remember(
            directControlEnabled,
            sessionInfo,
            touchAreaSize,
            onInjectTouch,
            onBackOrScreenOn,
        ) {
            if (!directControlEnabled || sessionInfo == null || onInjectTouch == null) null
            else
                TouchEventHandler(
                    coroutineScope = coroutineScope,
                    session = sessionInfo,
                    touchAreaSize = touchAreaSize,
                    activePointerIds = activePointerIds,
                    activePointerPositions = activePointerPositions,
                    activePointerDevicePositions = activePointerDevicePositions,
                    pointerLabels = pointerLabels,
                    nextPointerLabel = nextPointerLabel,
                    mouseHoverEnabled = sessionInfo.mouseHover,
                    onInjectTouch = onInjectTouch,
                    onBackOrScreenOn = onBackOrScreenOn ?: {},
                    onActiveTouchCountChanged = {},
                    onActiveTouchDebugChanged = {},
                    onNextPointerLabelChanged = { nextPointerLabel = it },
                )
        }

    DisposableEffect(Unit) {
        onDispose {
            onTouchActiveChanged(false)
        }
    }

    Card(modifier = Modifier.bringIntoViewRequester(bringIntoViewRequester).then(modifier)) {
        Box(
            modifier =
                Modifier.fillMaxWidth()
                    .height(previewHeightDp.coerceAtLeast(120).dp)
                    .then(
                        if (directControlEnabled && touchEventHandler != null) {
                            Modifier.pointerInteropFilter { event ->
                                when (event.actionMasked) {
                                    MotionEvent.ACTION_DOWN -> onTouchActiveChanged(true)
                                    MotionEvent.ACTION_UP,
                                    MotionEvent.ACTION_CANCEL -> onTouchActiveChanged(false)
                                }
                                touchEventHandler.handleMotionEvent(event)
                            }
                        } else {
                            Modifier.pointerInput(sessionInfo) {
                                detectTapGestures(
                                    onTap = {
                                        previewControlsVisible = !previewControlsVisible
                                    }
                                )
                            }
                        }
                    )
                    .onSizeChanged { touchAreaSize = it }
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val sessionAspect =
                    if (sessionInfo == null || sessionInfo.height == 0) 16f / 9f
                    else sessionInfo.width.toFloat() / sessionInfo.height.toFloat()

                val containerAspect = maxWidth.value / maxHeight.value
                val fittedModifier =
                    if (sessionAspect > containerAspect) {
                        Modifier.fillMaxWidth().aspectRatio(sessionAspect)
                    } else {
                        Modifier.fillMaxHeight().aspectRatio(sessionAspect)
                    }

                Box(modifier = Modifier.align(Alignment.Center).then(fittedModifier)) {
                    ScrcpyVideoSurface(
                        modifier = Modifier.fillMaxSize(),
                        session = sessionInfo,
                        surfaceRole = VideoSurfaceRole.PREVIEW,
                        imeRequestToken = imeRequestToken,
                        onImeCommitText = onImeCommitText,
                        onImeDeleteSurroundingText = onImeDeleteSurroundingText,
                        onImeKeyEvent = onImeKeyEvent,
                    )
                }
            }

            if (sessionInfo != null) {
                Box(
                    modifier =
                        Modifier.align(Alignment.BottomEnd).padding(UiSpacing.ContentVertical)
                ) {
                    Button(
                        onClick = {
                            if (alpha > 0.1f) {
                                haptic.contextClick()
                                onOpenFullscreen()
                            }
                        },
                        modifier = Modifier.alpha(alpha),
                    ) {
                        Icon(
                            imageVector = MiuixIcons.Symbol.FullScreen.toImageVector(),
                            contentDescription = stringResource(R.string.cd_fullscreen),
                        )
                        Spacer(Modifier.width(UiSpacing.SectionTitleBottom))
                        Text(stringResource(R.string.button_fullscreen))
                    }
                }
            }
        }
    }
}

@Composable
internal fun VirtualButtonCard(
    modifier: Modifier = Modifier,
    busy: Boolean,
    outsideActions: List<VirtualButtonAction>,
    moreActions: List<VirtualButtonAction>,
    showText: Boolean,
    onAction: (VirtualButtonAction) -> Unit,
    passwordChildren: List<DropdownItem>? = null,
    popupBottomPadding: Dp = 0.dp,
) {
    val bar =
        remember(outsideActions, moreActions) {
            VirtualButtonBar(
                outside = outsideActions,
                more = moreActions,
            )
        }

    Card(modifier = modifier) {
        bar.Preview(
            enabled = true,
            showText = showText,
            onAction = { if (!busy) onAction(it) },
            passwordChildren = passwordChildren,
            popupBottomPadding = popupBottomPadding,
            modifier = Modifier.fillMaxWidth().padding(UiSpacing.ContentVertical),
        )
    }
}

@Composable
internal fun ConfigPanel(
    busy: Boolean,
    activeProfileId: String,
    activeBundle: ScrcpyOptions.Bundle,
    hideSimpleConfigItems: Boolean,
    audioForwardingSupported: Boolean,
    cameraMirroringSupported: Boolean,
    adbConnecting: Boolean,
    isQuickConnected: Boolean,
    advancedEndActionText: String,
    allAppsEndActionText: String,
    onOpenAllApps: () -> Unit,
    recentTasksEndActionText: String,
    onOpenRecentTasks: () -> Unit,
    onOpenAdvanced: () -> Unit,
    onStart: () -> Unit,
    onStop: () -> Unit,
    sessionInfo: Scrcpy.Session.SessionInfo?,
    onDisconnect: (() -> Unit)? = null,
    showFullscreenAction: Boolean = false,
    onOpenFullscreen: () -> Unit = {},
    reverseSideActions: Boolean = false,
) {
    val haptic = LocalHapticFeedback.current
    val taskScope = remember { CoroutineScope(SupervisorJob() + Dispatchers.IO) }

    val sessionStarted = sessionInfo != null

    val activeProfileIdLatest by rememberUpdatedState(activeProfileId)
    val activeBundleLatest by rememberUpdatedState(activeBundle)
    var soBundle by rememberSaveable(activeProfileId, activeBundle) { mutableStateOf(activeBundle) }
    val soBundleLatest by rememberUpdatedState(soBundle)
    LaunchedEffect(activeProfileId, activeBundle) {
        if (soBundle != activeBundle) soBundle = activeBundle
    }
    LaunchedEffect(soBundle) {
        delay(Settings.BUNDLE_SAVE_DELAY)
        if (soBundle != activeBundleLatest) {
            if (activeProfileIdLatest == ScrcpyOptions.GLOBAL_PROFILE_ID)
                scrcpyOptions.saveBundle(soBundle)
            else Storage.scrcpyProfiles.updateBundle(activeProfileIdLatest, soBundle)
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            taskScope.launch {
                if (activeProfileIdLatest == ScrcpyOptions.GLOBAL_PROFILE_ID)
                    scrcpyOptions.saveBundle(soBundleLatest)
                else Storage.scrcpyProfiles.updateBundle(activeProfileIdLatest, soBundleLatest)
            }
        }
    }

    val audioBitRateVisibility =
        rememberSaveable(soBundle) {
            soBundle.audio && (soBundle.audioCodec == "opus" || soBundle.audioCodec == "aac")
        }

    val audioCodecIndex =
        rememberSaveable(soBundle) {
            Codec.AUDIO.indexOfFirst { it.string == soBundle.audioCodec }.coerceAtLeast(0)
        }
    val audioCodecEntry =
        remember(audioCodecIndex) {
            DropdownEntry(
                Codec.AUDIO.mapIndexed { index, codec ->
                    DropdownItem(
                        text = codec.displayName,
                        selected = index == audioCodecIndex,
                        onClick = {
                            soBundle = soBundle.copy(audioCodec = codec.string)
                            if (codec == Codec.FLAC)
                                AppRuntime.snackbar(R.string.device_config_audio_codec_note)
                        },
                    )
                }
            )
        }

    val videoCodecIndex =
        rememberSaveable(soBundle) {
            Codec.VIDEO.indexOfFirst { it.string == soBundle.videoCodec }.coerceAtLeast(0)
        }
    val videoCodecEntry =
        remember(videoCodecIndex) {
            DropdownEntry(
                Codec.VIDEO.mapIndexed { index, codec ->
                    DropdownItem(
                        text = codec.displayName,
                        selected = index == videoCodecIndex,
                        onClick = {
                            soBundle = soBundle.copy(videoCodec = codec.string)
                            if (codec == Codec.AV1)
                                AppRuntime.snackbar(R.string.device_config_video_codec_note)
                        },
                    )
                }
            )
        }

    Card {
        if (!hideSimpleConfigItems) {
            SwitchPreference(
                title = stringResource(R.string.device_config_audio_forwarding),
                summary = stringResource(R.string.device_config_audio_forwarding_desc),
                checked = soBundle.audio,
                onCheckedChange = {
                    soBundle = soBundle.copy(audio = it)
                },
                enabled = !sessionStarted && audioForwardingSupported,
            )

            GlassDropdownPreference(
                backdrop = LocalPageBackdrop.current,
                title = stringResource(R.string.device_config_audio_codec),
                summary = "--audio-codec",
                entry = audioCodecEntry,
                enabled = !sessionStarted && soBundle.audio,
            )
            AnimatedVisibility(audioBitRateVisibility) {
                GlassArrowSlider(
                    title = stringResource(R.string.device_config_audio_bitrate),
                    summary = "--audio-bit-rate",
                    value =
                        ScrcpyPresets.AudioBitRate.indexOfOrNearest(soBundle.audioBitRate / 1000)
                            .toFloat(),
                    onValueChange = { value ->
                        val idx =
                            value.roundToInt().coerceIn(0, ScrcpyPresets.AudioBitRate.lastIndex)
                        soBundle =
                            soBundle.copy(audioBitRate = ScrcpyPresets.AudioBitRate[idx] * 1000)
                    },
                    valueRange = 0f..ScrcpyPresets.AudioBitRate.lastIndex.toFloat(),
                    steps = (ScrcpyPresets.AudioBitRate.size - 2).coerceAtLeast(0),
                    unit = "Kbps",
                    zeroStateText = stringResource(R.string.text_default),
                    displayText = (soBundle.audioBitRate / 1_000).toString(),
                    inputInitialValue =
                        if (soBundle.audioBitRate <= 0) ""
                        else (soBundle.audioBitRate / 1_000).toString(),
                    inputFilter = { it.filter(Char::isDigit) },
                    inputValueRange = 0f..UShort.MAX_VALUE.toFloat(),
                    onInputConfirm = { raw ->
                        raw.toIntOrNull()
                            ?.takeIf { it >= 0 }
                            ?.let { soBundle = soBundle.copy(audioBitRate = it * 1000) }
                    },
                    enabled = !sessionStarted,
                )
            }

            GlassDropdownPreference(
                backdrop = LocalPageBackdrop.current,
                title = stringResource(R.string.device_config_video_codec),
                summary = "--video-codec",
                entry = videoCodecEntry,
                enabled = !sessionStarted,
            )
            GlassArrowSlider(
                title = stringResource(R.string.device_config_video_bitrate),
                summary = "--video-bit-rate",
                value = soBundle.videoBitRate / 1_000_000f,
                onValueChange = { mbps ->
                    soBundle =
                        soBundle.copy(videoBitRate = (mbps * 10).roundToInt() * (1_000_000 / 10))
                },
                valueRange = 0f..40f,
                steps = 400 - 0 - 1,
                unit = "Mbps",
                zeroStateText = stringResource(R.string.text_default),
                displayFormatter = { "%.1f".format(it) },
                inputInitialValue =
                    if (soBundle.videoBitRate <= 0) ""
                    else "%.1f".format(soBundle.videoBitRate / 1_000_000f),
                inputFilter = { text ->
                    var dotUsed = false
                    text.filter { ch ->
                        when {
                            ch.isDigit() -> true
                            ch == '.' && !dotUsed -> {
                                dotUsed = true
                                true
                            }

                            else -> false
                        }
                    }
                },
                inputValueRange = 0f..UInt.MAX_VALUE.toFloat(),
                onInputConfirm = { raw ->
                    raw.toFloatOrNull()?.let { parsed ->
                        if (parsed >= 0f) {
                            soBundle =
                                soBundle.copy(videoBitRate = (parsed * 1_000_000f).roundToInt())
                        }
                    }
                },
                enabled = !sessionStarted,
            )
        }

        ArrowPreference(
            title =
                stringResource(
                    if (!hideSimpleConfigItems) R.string.device_config_more_params
                    else R.string.device_config_all_params
                ),
            summary = stringResource(R.string.device_config_all_scrcpy_params),
            endActions = {
                Text(
                    text = advancedEndActionText,
                    color = colorScheme.onSurfaceVariantActions,
                    fontSize = textStyles.body2.fontSize,
                )
            },
            onClick = {
                haptic.contextClick()
                onOpenAdvanced()
            },
            enabled = !sessionStarted,
        )

        ArrowPreference(
            title = stringResource(R.string.bottomsheet_all_apps),
            endActions = {
                Text(
                    text = allAppsEndActionText,
                    color = colorScheme.onSurfaceVariantActions,
                    fontSize = textStyles.body2.fontSize,
                )
            },
            onClick = {
                haptic.contextClick()
                onOpenAllApps()
            },
            enabled = !busy && !adbConnecting,
        )
        ArrowPreference(
            title = stringResource(R.string.bottomsheet_recent_tasks),
            endActions = {
                Text(
                    text = recentTasksEndActionText,
                    color = colorScheme.onSurfaceVariantActions,
                    fontSize = textStyles.body2.fontSize,
                )
            },
            onClick = {
                haptic.contextClick()
                onOpenRecentTasks()
            },
            enabled = !busy && !adbConnecting,
        )

        Row(
            modifier = Modifier.fillMaxWidth().padding(all = UiSpacing.ContentVertical),
            horizontalArrangement = Arrangement.spacedBy(UiSpacing.Medium),
        ) {
            val sideButtonWeight = 1f / 4f
            val mainButtonWeight =
                1f -
                    if (isQuickConnected || showFullscreenAction)
                        sideButtonWeight *
                            listOf(isQuickConnected, showFullscreenAction).count { it }
                    else 0f

            @Composable
            fun DisconnectButton() {
                if (isQuickConnected && onDisconnect != null)
                    TextButton(
                        text = stringResource(R.string.button_disconnect),
                        onClick = {
                            haptic.contextClick()
                            onDisconnect?.invoke()
                        },
                        modifier = Modifier.weight(sideButtonWeight),
                        enabled = !busy,
                    )
            }

            @Composable
            fun MainButton() {
                if (!sessionStarted)
                    TextButton(
                        text = stringResource(R.string.button_start),
                        onClick = {
                            haptic.contextClick()
                            onStart()
                        },
                        modifier = Modifier.weight(mainButtonWeight),
                        enabled = !busy,
                        colors = ButtonDefaults.textButtonColorsPrimary(),
                    )
                if (sessionStarted)
                    TextButton(
                        text = stringResource(R.string.button_stop),
                        onClick = {
                            haptic.contextClick()
                            onStop()
                        },
                        modifier = Modifier.weight(mainButtonWeight),
                        enabled = !busy,
                    )
            }

            @Composable
            fun FullscreenButton() {
                if (showFullscreenAction)
                    TextButton(
                        text = stringResource(R.string.button_fullscreen),
                        onClick = {
                            haptic.contextClick()
                            onOpenFullscreen()
                        },
                        modifier = Modifier.weight(sideButtonWeight),
                        enabled = !busy,
                    )
            }

            if (reverseSideActions) {
                FullscreenButton()
                MainButton()
                DisconnectButton()
            } else {
                DisconnectButton()
                MainButton()
                FullscreenButton()
            }
        }
    }
}

/**
 * PairingDialog
 *
 * Purpose:
 * - A small helper dialog UI that optionally performs an asynchronous discovery step
 *   (`onDiscoverTarget`) to pre-fill host/port fields.
 *
 * Behavior:
 * - Discovery runs on [Dispatchers.IO] to avoid blocking the UI and updates local `host`/`port`
 *   state on success.
 * - Input validation is simple (non-empty checks) and the final `onConfirm` callback receives
 *   trimmed values.
 */
@Composable
private fun PairingDialog(
    showDialog: Boolean,
    enabled: Boolean,
    autoDiscoverOnDialogOpen: Boolean,
    onDiscoverTarget: (suspend () -> Pair<String, Int>?)?,
    onDismissRequest: () -> Unit,
    onDismissFinished: () -> Unit,
    onConfirm: (host: String, port: String, code: String) -> Unit,
) {
    val haptic = LocalHapticFeedback.current

    var host by rememberSaveable(showDialog) { mutableStateOf("") }
    var port by rememberSaveable(showDialog) { mutableStateOf("") }
    var code by rememberSaveable(showDialog) { mutableStateOf("") }
    var discoveringPort by rememberSaveable(showDialog) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current

    suspend fun doDiscover() {
        if (!(enabled && onDiscoverTarget != null && !discoveringPort)) return
        discoveringPort = true
        val found = withContext(Dispatchers.IO) { onDiscoverTarget.invoke() }
        if (found != null) {
            host = found.first
            port = found.second.toString()
        }
        discoveringPort = false
    }

    LaunchedEffect(showDialog, autoDiscoverOnDialogOpen, onDiscoverTarget, enabled) {
        if (
            showDialog && autoDiscoverOnDialogOpen && onDiscoverTarget != null && !discoveringPort
        ) {
            doDiscover()
        }
    }

    GlassDialog(
        show = showDialog,
        backdrop = LocalPageBackdrop.current,
        title = stringResource(R.string.device_pairing_title),
        summary = stringResource(R.string.device_pairing_desc),
        onDismissRequest = {
            onDismissRequest()
        },
        onDismissFinished = {
            onDismissFinished()
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(UiSpacing.ContentVertical)) {
            GlassTextField(
                value = host,
                onValueChange = { host = it },
                label = stringResource(R.string.label_ip_address),
                singleLine = true,
                keyboardOptions =
                    KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Next,
                    ),
                keyboardActions =
                    KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Next) }),
                modifier = Modifier.fillMaxWidth(),
            )
            GlassTextField(
                value = port,
                onValueChange = { port = it.filter(Char::isDigit) },
                label = stringResource(R.string.label_port),
                singleLine = true,
                keyboardOptions =
                    KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Next,
                    ),
                keyboardActions =
                    KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Next) }),
                modifier = Modifier.fillMaxWidth(),
            )
            GlassTextField(
                value = code,
                onValueChange = { code = it },
                label = stringResource(R.string.label_wlan_pairing_code),
                singleLine = true,
                keyboardOptions =
                    KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done,
                    ),
                keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Spacer(Modifier.height(UiSpacing.ContentVertical * 2))

        Column(verticalArrangement = Arrangement.spacedBy(UiSpacing.ContentVertical)) {
            GlassDialogButton(
                onClick = {
                    haptic.contextClick()
                    if (enabled && onDiscoverTarget != null && !discoveringPort)
                        scope.launch { doDiscover() }
                },
                enabled = enabled && onDiscoverTarget != null && !discoveringPort,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text =
                        stringResource(
                            if (!discoveringPort) R.string.button_auto_discover
                            else R.string.button_discovering
                        ),
                    style = textStyles.button,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(UiSpacing.ContentHorizontal),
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
                        style = textStyles.button,
                    )
                }
                GlassDialogButton(
                    onClick = {
                        haptic.confirm()
                        onConfirm(host.trim(), port.trim(), code.trim())
                        onDismissRequest()
                    },
                    enabled =
                        enabled &&
                            host.trim().isNotBlank() &&
                            port.trim().isNotBlank() &&
                            code.trim().isNotBlank(),
                    modifier = Modifier.weight(1f),
                    role = GlassDialogButtonRole.Primary,
                ) {
                    Text(
                        text = stringResource(R.string.button_pair),
                        style = textStyles.button,
                    )
                }
            }
        }
    }
}

/**
 * ScrcpyVideoSurface
 *
 * Purpose:
 * - Hosts a `SurfaceView` and bridges its `Surface` to `nativeCore` for video rendering.
 * - Ensures only a single `Surface` instance is registered at any time under the stable
 *   `surfaceTag` ("video-main"). This reduces surface recreation bugs seen when preview/fullscreen
 *   used separate tags.
 *
 * Concurrency / lifecycle:
 * - `currentSurface` is only mutated on the UI thread via SurfaceHolder callbacks.
 * - Registration to `nativeCore` is triggered from a [LaunchedEffect] when both `session` and
 *   `currentSurface` are available. Unregistration happens in `surfaceDestroyed` and
 *   `DisposableEffect.onDispose` to guarantee cleanup even if the composable leaves composition.
 *
 * Reliability notes:
 * - Always release old surfaces before assigning new ones to avoid native renderer referencing
 *   stale surfaces.
 */
@Composable
fun ScrcpyVideoSurface(
    modifier: Modifier,
    session: Scrcpy.Session.SessionInfo?,
    surfaceRole: VideoSurfaceRole,
    imeRequestToken: Int = 0,
    onImeCommitText: (suspend (String) -> Unit)? = null,
    onImeDeleteSurroundingText: (suspend (beforeLength: Int, afterLength: Int) -> Unit)? = null,
    onImeKeyEvent: (suspend (KeyEvent) -> Boolean)? = null,
    gamepadCaptureEnabled: Boolean = false,
    onGamepadKeyEvent: ((KeyEvent) -> Boolean)? = null,
    onGamepadMotionEvent: ((MotionEvent) -> Boolean)? = null,
) {

    val taskScope = remember { CoroutineScope(SupervisorJob() + Dispatchers.IO) }
    val imeInputMutex = remember { Mutex() }

    val lifecycleOwner = LocalLifecycleOwner.current
    var isLifecycleStarted by
        remember(lifecycleOwner) {
            mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
        }
    var currentSurface by remember { mutableStateOf<Surface?>(null) }
    var surfaceSize by remember { mutableStateOf(IntSize.Zero) }
    var currentSurfaceView by remember { mutableStateOf<ScrcpyInputSurfaceView?>(null) }

    val latestSession by rememberUpdatedState(session)

    LaunchedEffect(session?.width, session?.height, currentSurfaceView) {
        val surfaceView = currentSurfaceView ?: return@LaunchedEffect
        val currentSession = session ?: return@LaunchedEffect

        if (currentSession.width > 0 && currentSession.height > 0) {
            surfaceView.holder.setFixedSize(currentSession.width, currentSession.height)
        }
    }

    LaunchedEffect(imeRequestToken, currentSurfaceView) {
        if (imeRequestToken == 0) return@LaunchedEffect
        val surfaceView = currentSurfaceView ?: return@LaunchedEffect
        surfaceView.setCommitTextEnabled(true)
        LocalInputService.showSoftKeyboard(surfaceView)
    }

    LaunchedEffect(gamepadCaptureEnabled, currentSurfaceView) {
        currentSurfaceView?.setGamepadCaptureEnabled(gamepadCaptureEnabled)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> isLifecycleStarted = true
                Lifecycle.Event.ON_STOP -> isLifecycleStarted = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val hasSession = session != null
    LaunchedEffect(hasSession, currentSurface, surfaceRole, isLifecycleStarted) {
        val surface = currentSurface
        if (!hasSession || surface == null || !isLifecycleStarted) return@LaunchedEffect
        try {
            snapshotFlow { surfaceSize }
                .filter { it.width > 0 && it.height > 0 }
                .collect { size ->
                    NativeCoreFacade.attachVideoSurface(
                        surface = surface,
                        width = size.width,
                        height = size.height,
                        role = surfaceRole,
                    )
                }
        } finally {
            withContext(NonCancellable) {
                NativeCoreFacade.detachVideoSurface(surface)
            }
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { context ->
            ScrcpyInputSurfaceView(context).apply {
                currentSurfaceView = this
                this.onGamepadKeyEvent = onGamepadKeyEvent
                this.onGamepadMotionEvent = onGamepadMotionEvent
                inputCallbacks =
                    object : ScrcpyInputSurfaceView.InputCallbacks {
                        override fun handleKeyEvent(event: KeyEvent): Boolean {
                            val handler = onImeKeyEvent ?: return false
                            taskScope.launch {
                                imeInputMutex.withLock {
                                    handler(event)
                                }
                            }
                            return true
                        }

                        override fun handleCommitText(text: CharSequence): Boolean {
                            val handler = onImeCommitText ?: return false
                            taskScope.launch {
                                imeInputMutex.withLock {
                                    handler(text.toString())
                                }
                            }
                            return true
                        }

                        override fun handleDeleteSurroundingText(
                            beforeLength: Int,
                            afterLength: Int,
                        ): Boolean {
                            val handler = onImeDeleteSurroundingText ?: return false
                            taskScope.launch {
                                imeInputMutex.withLock {
                                    handler(beforeLength, afterLength)
                                }
                            }
                            return true
                        }
                    }
                holder.addCallback(
                    object : SurfaceHolder.Callback {
                        override fun surfaceCreated(holder: SurfaceHolder) {
                            val newSurface = holder.surface
                            if (!newSurface.isValid) return
                            val activeSession = latestSession
                            if (
                                activeSession != null &&
                                    activeSession.width > 0 &&
                                    activeSession.height > 0
                            ) {
                                holder.setFixedSize(activeSession.width, activeSession.height)
                            }
                        }

                        override fun surfaceChanged(
                            holder: SurfaceHolder,
                            format: Int,
                            width: Int,
                            height: Int,
                        ) {
                            if (width <= 0 || height <= 0) return
                            if (!holder.surface.isValid) return
                            currentSurface = holder.surface
                            surfaceSize = IntSize(width, height)
                        }

                        override fun surfaceDestroyed(holder: SurfaceHolder) {
                            currentSurface = null
                            surfaceSize = IntSize.Zero
                        }
                    }
                )
            }
        },
        update = {},
    )
}

@Composable
internal fun DeviceTile(
    device: DeviceShortcut,
    isConnected: Boolean,
    actionEnabled: Boolean,
    actionInProgress: Boolean,
    editing: Boolean,
    connectedAddress: String? = null,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onAction: () -> Unit,
    onCancelAction: () -> Unit,
    onEditorSave: (DeviceShortcut) -> Unit,
    onEditorDelete: () -> Unit,
    onEditorCancel: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val scrcpyProfilesState by Storage.scrcpyProfiles.state.collectAsState()

    val draftState =
        remember(editing, device.id) {
            mutableStateOf(if (editing) device else null)
        }
    var draft by draftState
    var originalDraft by
        remember(editing, device.id) {
            mutableStateOf(if (editing) device else null)
        }
    val draftAddresses =
        remember(editing, device.id) {
            mutableStateListOf<String>().also {
                if (editing) it.addAll(device.addresses)
            }
        }

    fun buildDraftFromAddresses(base: DeviceShortcut? = draftState.value): DeviceShortcut? {
        val c = base ?: return null
        val cleaned = draftAddresses.map { it.trim().replace('：', ':') }.filter { it.isNotBlank() }
        return c.copy(addresses = cleaned.ifEmpty { listOf("") })
    }

    fun saveDraftIfChanged() {
        val updated = buildDraftFromAddresses() ?: return
        if (updated != device && updated.host.isNotBlank()) {
            onEditorSave(updated)
        }
    }

    LaunchedEffect(editing, draft) {
        if (!editing) return@LaunchedEffect
        delay(Settings.BUNDLE_SAVE_DELAY)
        saveDraftIfChanged()
    }

    // 关闭编辑器时补一次保存: 防抖窗口内点完成/收起编辑器会取消上面的协程, 最后一次输入就丢了
    DisposableEffect(editing, device.id) {
        onDispose {
            if (editing) saveDraftIfChanged()
        }
    }

    val currentDraft = draft ?: device
    val currentOriginalDraft = originalDraft ?: device
    val profileDropdownIndex =
        remember(currentDraft.scrcpyProfileId, scrcpyProfilesState.profiles) {
            scrcpyProfilesState.profiles
                .indexOfFirst { it.id == currentDraft.scrcpyProfileId }
                .coerceAtLeast(0)
        }
    val profileEntry =
        DropdownEntry(
            scrcpyProfilesState.profiles.mapIndexed { index, profile ->
                DropdownItem(
                    text = profile.name,
                    selected = index == profileDropdownIndex,
                    onClick = {
                        val deviceName = currentDraft.name.ifBlank { currentDraft.host }
                        draft = currentDraft.copy(scrcpyProfileId = profile.id)
                        AppRuntime.snackbar(
                            R.string.device_switched_profile,
                            deviceName,
                            profile.name,
                        )
                    },
                )
            }
        )

    Card(
        colors =
            CardDefaults.defaultColors(
                color =
                    if (isConnected) colorScheme.surfaceContainer
                    else colorScheme.surfaceContainer.copy(alpha = 0.6f)
            ),
        pressFeedbackType = if (!editing) PressFeedbackType.Sink else PressFeedbackType.None,
    ) {
        Row(
            modifier =
                Modifier.fillMaxWidth()
                    .then(
                        if (!isConnected)
                            Modifier.combinedClickable(
                                onClick = {
                                    haptic.contextClick()
                                    onClick()
                                },
                                onLongClick = onLongClick,
                            )
                        else Modifier
                    )
                    .padding(UiSpacing.PageItem),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // status dot
                Box(
                    modifier =
                        Modifier.size(8.dp)
                            .background(
                                color = if (isConnected) Color(0xFF44C74F) else colorScheme.outline,
                                shape = CircleShape,
                            )
                )
                Spacer(modifier = Modifier.width(UiSpacing.PageItem))
                // device name/address
                Column {
                    Text(
                        device.name.ifBlank { device.host },
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = colorScheme.onSurface,
                    )
                    Text(
                        connectedAddress ?: "${device.host}:${device.port}",
                        fontSize = 13.sp,
                        color = colorScheme.onSurfaceVariantSummary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (actionInProgress) {
                    CircularProgressIndicator(progress = null)
                    Spacer(Modifier.width(UiSpacing.Medium))
                    TextButton(
                        text = stringResource(R.string.button_cancel),
                        onClick = onCancelAction,
                        colors = ButtonDefaults.textButtonColors(),
                    )
                } else {
                    TextButton(
                        text =
                            stringResource(
                                if (!isConnected) R.string.button_connect
                                else R.string.button_disconnect
                            ),
                        onClick = onAction,
                        enabled = actionEnabled,
                        colors =
                            if (!isConnected && device.startScrcpyOnConnect)
                                ButtonDefaults.textButtonColorsPrimary()
                            else ButtonDefaults.textButtonColors(),
                    )
                }
            }
        }

        AnimatedVisibility(editing) {
            Column(
                modifier = Modifier.padding(vertical = UiSpacing.Large),
                verticalArrangement = Arrangement.spacedBy(UiSpacing.ContentVertical),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = UiSpacing.Large),
                    verticalArrangement = Arrangement.spacedBy(UiSpacing.ContentVertical),
                ) {
                    SuperTextField(
                        value = currentDraft.name,
                        onValueChange = { draft = currentDraft.copy(name = it) },
                        label = stringResource(R.string.label_device_name),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    draftAddresses.forEachIndexed { index, addr ->
                        SuperTextField(
                            value = addr,
                            onValueChange = {
                                draftAddresses[index] = it
                                draft = (draft ?: device).copy(addresses = draftAddresses.toList())
                            },
                            label = stringResource(R.string.label_ip_port),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            onFocusLost = {
                                draftAddresses[index] = draftAddresses[index].replace('：', ':')
                            },
                            trailingIcon = {
                                Row(modifier = Modifier.padding(end = UiSpacing.Medium)) {
                                    IconButton(
                                        onClick = {
                                            haptic.contextClick()
                                            draftAddresses.add(index + 1, "")
                                            draft =
                                                (draft ?: device).copy(
                                                    addresses = draftAddresses.toList()
                                                )
                                        }
                                    ) {
                                        Icon(
                                            imageVector =
                                                MiuixIcons.Symbol.AddCircle.toImageVector(),
                                            contentDescription =
                                                stringResource(R.string.cd_add_address),
                                        )
                                    }
                                    if (draftAddresses.size > 1) {
                                        IconButton(
                                            onClick = {
                                                haptic.contextClick()
                                                draftAddresses.removeAt(index)
                                                draft =
                                                    (draft ?: device).copy(
                                                        addresses = draftAddresses.toList()
                                                    )
                                            }
                                        ) {
                                            Icon(
                                                imageVector =
                                                    MiuixIcons.Symbol.Delete.toImageVector(),
                                                contentDescription =
                                                    stringResource(R.string.cd_delete_address),
                                            )
                                        }
                                    }
                                }
                            },
                        )
                    }
                    CheckboxPreference(
                        title = stringResource(R.string.device_config_start_immediately),
                        checkboxLocation = CheckboxLocation.End,
                        checked = currentDraft.startScrcpyOnConnect,
                        onCheckedChange = {
                            draft = currentDraft.copy(startScrcpyOnConnect = it)
                        },
                    )
                    AnimatedVisibility(currentDraft.startScrcpyOnConnect) {
                        CheckboxPreference(
                            title = stringResource(R.string.device_config_direct_fullscreen),
                            checkboxLocation = CheckboxLocation.End,
                            checked =
                                currentDraft.startScrcpyOnConnect &&
                                    currentDraft.openFullscreenOnStart,
                            enabled = currentDraft.startScrcpyOnConnect,
                            onCheckedChange = {
                                draft = currentDraft.copy(openFullscreenOnStart = it)
                            },
                        )
                    }
                    GlassDropdownPreference(
                        backdrop = LocalPageBackdrop.current,
                        title = stringResource(R.string.device_config_scrcpy_config),
                        entry = profileEntry,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = UiSpacing.Large),
                    horizontalArrangement = Arrangement.spacedBy(UiSpacing.ContentVertical),
                ) {
                    TextButton(
                        text = stringResource(R.string.button_cancel),
                        onClick = {
                            // 先把本地草稿退回原值, 否则关闭时的补保存会把已撤销的修改又写回去
                            draft = currentOriginalDraft
                            draftAddresses.clear()
                            draftAddresses.addAll(currentOriginalDraft.addresses)
                            onEditorSave(currentOriginalDraft)
                            onEditorCancel()
                        },
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        text = stringResource(R.string.button_delete),
                        onClick = onEditorDelete,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        text = stringResource(R.string.button_done),
                        onClick = onEditorCancel,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.textButtonColorsPrimary(),
                    )
                }
            }
        }
    }
}

@Composable
internal fun DeviceTileList(
    devices: List<DeviceShortcut>,
    isConnected: (DeviceShortcut) -> Boolean,
    actionEnabled: Boolean,
    actionInProgress: (DeviceShortcut) -> Boolean,
    editingDeviceId: String?,
    currentTarget: ConnectionTarget? = null,
    onClick: (DeviceShortcut) -> Unit,
    onLongClick: (DeviceShortcut) -> Unit,
    onAction: (DeviceShortcut) -> Unit,
    onCancelAction: (DeviceShortcut) -> Unit,
    onEditorSave: (DeviceShortcut, DeviceShortcut) -> Unit,
    onEditorDelete: (DeviceShortcut) -> Unit,
    onEditorCancel: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(UiSpacing.ContentVertical),
    ) {
        devices.forEach { device ->
            DeviceTile(
                device = device,
                isConnected = isConnected(device),
                actionEnabled = actionEnabled,
                actionInProgress = actionInProgress(device),
                editing = editingDeviceId == device.id,
                connectedAddress =
                    currentTarget?.let {
                        if (device.matchesAddress(it)) it.toString() else null
                    },
                onClick = { onClick(device) },
                onLongClick = { onLongClick(device) },
                onAction = { onAction(device) },
                onCancelAction = { onCancelAction(device) },
                onEditorSave = { updated -> onEditorSave(device, updated) },
                onEditorDelete = { onEditorDelete(device) },
                onEditorCancel = onEditorCancel,
            )
        }
    }
}

@Composable
internal fun QuickConnectCard(
    input: String,
    onValueChange: (String) -> Unit,
    onFocusLost: (() -> Unit)? = null,
    onConnect: () -> Unit,
    onCancelConnect: () -> Unit,
    onAddDevice: () -> Unit,
    onShowQrPairing: (() -> Unit)? = null,
    connecting: Boolean = false,
    enabled: Boolean = true,
) {
    val haptic = LocalHapticFeedback.current
    val focusManager = LocalFocusManager.current

    Card(
        colors = CardDefaults.defaultColors(color = colorScheme.primaryContainer),
        pressFeedbackType = if (enabled) PressFeedbackType.Tilt else PressFeedbackType.None,
        insideMargin = PaddingValues(UiSpacing.Content),
        onClick = haptic::contextClick,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(UiSpacing.ContentVertical)) {
            Row(
                modifier = Modifier.padding(horizontal = UiSpacing.Small),
                horizontalArrangement = Arrangement.spacedBy(UiSpacing.Medium),
            ) {
                Icon(
                    imageVector = MiuixIcons.Symbol.Link.toImageVector(),
                    contentDescription = stringResource(R.string.device_quick_connect_title),
                    tint = colorScheme.onPrimaryContainer,
                )
                Text(
                    stringResource(R.string.device_quick_connect_title),
                    fontWeight = FontWeight.Bold,
                    color = colorScheme.onPrimaryContainer,
                )
            }
            SuperTextField(
                value = input,
                onValueChange = onValueChange,
                label = "IP:PORT",
                enabled = enabled,
                useLabelAsPlaceholder = true,
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                onFocusLost = onFocusLost,
                trailingIcon =
                    onShowQrPairing?.let { onShowQr ->
                        {
                            Row(modifier = Modifier.padding(end = UiSpacing.Medium)) {
                                IconButton(
                                    onClick = {
                                        haptic.contextClick()
                                        focusManager.clearFocus()
                                        onShowQr()
                                    },
                                    enabled = enabled,
                                ) {
                                    Icon(
                                        imageVector = MiuixIcons.Symbol.Scan.toImageVector(),
                                        contentDescription =
                                            stringResource(R.string.cd_show_qr_pairing),
                                    )
                                }
                            }
                        }
                    },
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(UiSpacing.ContentHorizontal),
            ) {
                TextButton(
                    text = stringResource(R.string.button_add_device),
                    onClick = {
                        haptic.contextClick()
                        onAddDevice()
                    },
                    modifier = Modifier.weight(1f),
                    enabled = enabled,
                )
                if (connecting) {
                    TextButton(
                        text = stringResource(R.string.button_cancel),
                        onClick = onCancelConnect,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.textButtonColors(),
                    )
                } else {
                    TextButton(
                        text = stringResource(R.string.button_direct_connect),
                        onClick = {
                            haptic.confirm()
                            onConnect()
                        },
                        modifier = Modifier.weight(1f),
                        enabled = enabled,
                        colors = ButtonDefaults.textButtonColorsPrimary(),
                    )
                }
            }
        }
    }
}
