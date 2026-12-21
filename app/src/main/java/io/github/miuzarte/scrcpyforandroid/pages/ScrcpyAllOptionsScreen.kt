package io.github.miuzarte.scrcpyforandroid.pages

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.miuzarte.scrcpyforandroid.R
import io.github.miuzarte.scrcpyforandroid.constants.ScrcpyPresets
import io.github.miuzarte.scrcpyforandroid.constants.UiSpacing
import io.github.miuzarte.scrcpyforandroid.models.DeviceShortcuts
import io.github.miuzarte.scrcpyforandroid.models.ScrcpyOptions.Crop
import io.github.miuzarte.scrcpyforandroid.models.ScrcpyOptions.NewDisplay
import io.github.miuzarte.scrcpyforandroid.scaffolds.*
import io.github.miuzarte.scrcpyforandroid.scaffolds.GlassDropdownWithFallback
import io.github.miuzarte.scrcpyforandroid.scrcpy.ClientOptions
import io.github.miuzarte.scrcpyforandroid.scrcpy.Scrcpy
import io.github.miuzarte.scrcpyforandroid.scrcpy.Shared.*
import io.github.miuzarte.scrcpyforandroid.services.AppRuntime
import io.github.miuzarte.scrcpyforandroid.storage.ScrcpyOptions
import io.github.miuzarte.scrcpyforandroid.storage.ScrcpyProfiles
import io.github.miuzarte.scrcpyforandroid.storage.Settings
import io.github.miuzarte.scrcpyforandroid.storage.Storage.quickDevices
import io.github.miuzarte.scrcpyforandroid.storage.Storage.scrcpyOptions
import io.github.miuzarte.scrcpyforandroid.storage.Storage.scrcpyProfiles
import io.github.miuzarte.scrcpyforandroid.ui.*
import io.github.miuzarte.scrcpyforandroid.ui.LocalPageBackdrop
import io.github.miuzarte.scrcpyforandroid.widgets.RecordPreferences
import kotlin.math.roundToInt
import kotlinx.coroutines.*
import top.yukonga.miuix.kmp.basic.*
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.glass.*
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.Edit
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.icon.symbol.Security1
import top.yukonga.miuix.kmp.icon.symbol.Store
import top.yukonga.miuix.kmp.icon.symbol.Tune
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme
import top.yukonga.miuix.kmp.theme.MiuixTheme.textStyles

private const val SEARCH_TARGET_HIGHLIGHT_DURATION_MS = 1_400L

@Composable
internal fun ScrcpyAllOptionsScreen(
    scrollBehavior: ScrollBehavior,
    scrcpy: Scrcpy,
) {
    val haptic = LocalHapticFeedback.current
    val navigator = LocalRootNavigator.current
    val blurBackdrop = rememberBlurBackdrop(LocalEnableBlur.current)
    val blurActive = blurBackdrop != null
    val scope = rememberCoroutineScope()
    var showManageProfilesSheet by rememberSaveable { mutableStateOf(false) }
    var searchExpanded by rememberSaveable { mutableStateOf(false) }
    val searchState = remember { ScrcpyOptionsSearchState() }
    val qdBundleShared by quickDevices.bundleState.collectAsState()
    val soBundleShared by scrcpyOptions.bundleState.collectAsState()
    val scrcpyProfilesState by scrcpyProfiles.state.collectAsState()
    val initialSelectedProfileId = remember {
        // 直接读 session 级状态, 不依赖快捷设备
        AppRuntime.currentConnectionProfileId.value
    }
    val selectedProfileIdState =
        rememberSaveable(initialSelectedProfileId) {
            mutableStateOf(initialSelectedProfileId)
        }
    var selectedProfileId by selectedProfileIdState
    val soBundleState =
        rememberSaveable(selectedProfileId, soBundleShared, scrcpyProfilesState) {
            mutableStateOf(
                if (selectedProfileId == ScrcpyOptions.GLOBAL_PROFILE_ID) soBundleShared
                else
                    scrcpyProfilesState.profiles.firstOrNull { it.id == selectedProfileId }?.bundle
                        ?: soBundleShared
            )
        }
    val lastValidSoBundleState =
        rememberSaveable(selectedProfileId) {
            mutableStateOf(soBundleState.value)
        }
    val profileTabs =
        remember(scrcpyProfilesState.profiles) {
            scrcpyProfilesState.profiles.map { it.name }
        }
    val profileIds =
        remember(scrcpyProfilesState.profiles) {
            scrcpyProfilesState.profiles.map { it.id }
        }
    val selectedProfileIndex =
        remember(selectedProfileId, profileIds) {
            profileIds.indexOf(selectedProfileId).coerceAtLeast(0)
        }
    val currentConnectedDeviceName =
        remember(qdBundleShared.quickDevicesList) {
            val currentTarget = AppRuntime.currentConnectionTarget
            if (currentTarget == null) null
            else {
                // 优先使用连接信息中的真实设备型号 (USB 连接的 host 是 VID/PID, 不适合展示)
                val info = AppRuntime.currentConnectedDevice
                info
                    ?.let {
                        if (info.serial.isNotBlank()) "${info.model} (${info.serial})"
                        else info.model
                    }
                    ?.takeIf { it.isNotBlank() }
                    ?: DeviceShortcuts.unmarshalFrom(qdBundleShared.quickDevicesList)
                        .get(currentTarget.host, currentTarget.port)
                        ?.name
                        ?.ifBlank { currentTarget.host }
                    ?: currentTarget.host
            }
        }
    var activeProfileDialog by rememberSaveable { mutableStateOf<ProfileDialogMode?>(null) }
    var profileDialogTargetId by rememberSaveable { mutableStateOf<String?>(null) }
    var profileDialogInput by rememberSaveable { mutableStateOf("") }
    var profileDialogCopySourceId by rememberSaveable { mutableStateOf<String?>(null) }
    var deletingProfileId by rememberSaveable { mutableStateOf<String?>(null) }
    suspend fun saveBundleForProfile(profileId: String, bundle: ScrcpyOptions.Bundle) {
        if (profileId == ScrcpyOptions.GLOBAL_PROFILE_ID) scrcpyOptions.saveBundle(bundle)
        else scrcpyProfiles.updateBundle(profileId, bundle)
    }

    suspend fun rebindDeletedProfileReferences(profileId: String) {
        val shortcuts = DeviceShortcuts.unmarshalFrom(qdBundleShared.quickDevicesList)
        val updated =
            shortcuts.copy(
                devices =
                    shortcuts.map { device ->
                        if (device.scrcpyProfileId == profileId)
                            device.copy(scrcpyProfileId = ScrcpyOptions.GLOBAL_PROFILE_ID)
                        else device
                    }
            )
        if (updated != shortcuts) {
            quickDevices.updateBundle { bundle ->
                bundle.copy(quickDevicesList = updated.marshalToString())
            }
        }
    }

    suspend fun bindCurrentConnectedDevice(profileId: String) {
        val target = AppRuntime.currentConnectionTarget ?: return
        val shortcuts = DeviceShortcuts.unmarshalFrom(qdBundleShared.quickDevicesList)
        val device = shortcuts.firstOrNull { it.matchesAddress(target) }
        val updated =
            if (device != null)
                shortcuts.update(
                    id = device.id,
                    scrcpyProfileId = profileId,
                )
            else shortcuts
        if (updated != shortcuts) {
            quickDevices.updateBundle { bundle ->
                bundle.copy(quickDevicesList = updated.marshalToString())
            }
        }
    }

    val textGlobal = stringResource(R.string.text_global)
    val onProfileTabSelected: (Int) -> Unit = { index ->
        val nextProfileId = profileIds.getOrNull(index)
        if (nextProfileId != null && nextProfileId != selectedProfileId) {
            haptic.contextClick()
            scope.launch {
                saveBundleForProfile(selectedProfileId, soBundleState.value)
                bindCurrentConnectedDevice(nextProfileId)
                AppRuntime.currentConnectionProfileId.value = nextProfileId
                selectedProfileId = nextProfileId
                val profileName = profileTabs.getOrElse(index) { textGlobal }
                currentConnectedDeviceName?.let { deviceName ->
                    AppRuntime.snackbar(
                        R.string.device_switched_profile,
                        deviceName,
                        profileName,
                    )
                }
            }
        }
    }

    CompositionLocalProvider(LocalPageBackdrop provides blurBackdrop) {
        Box(modifier = Modifier.fillMaxSize()) {
            Scaffold(
                topBar = {
                    BlurredBar(backdrop = blurBackdrop) {
                        AdaptiveTopAppBar(
                            title = stringResource(R.string.scrcpyopt_title),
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
                            actions = {
                                AdaptiveTopAppBarIconButton(
                                    onClick = {
                                        haptic.contextClick()
                                        searchExpanded = true
                                    },
                                    imageVector = MiuixIcons.Symbol.Search.toImageVector(),
                                    contentDescription =
                                        stringResource(R.string.scrcpyopt_cd_search),
                                )
                                AdaptiveTopAppBarIconButton(
                                    onClick = {
                                        haptic.contextClick()
                                        showManageProfilesSheet = true
                                    },
                                    imageVector = MiuixIcons.Symbol.Tune.toImageVector(),
                                    contentDescription =
                                        stringResource(R.string.scrcpyopt_cd_profile_manage),
                                )
                            },
                            scrollBehavior = scrollBehavior,
                            bottomContent = {
                                AdaptiveTabRow(
                                    tabs = profileTabs,
                                    selectedIndex = selectedProfileIndex,
                                    onTabSelected = onProfileTabSelected,
                                    backdrop = LocalTopAppBarBackdrop.current,
                                    modifier =
                                        Modifier.padding(bottom = UiSpacing.PageHorizontal)
                                            .padding(horizontal = UiSpacing.PageVertical),
                                    minTabWidth = 96.dp,
                                    maxTabWidth = 192.dp,
                                    itemSpacing = UiSpacing.Medium,
                                )
                            },
                        )
                    }
                },
                snackbarHost = { AppRuntime.snackbarHostState?.let { SnackbarHost(it) } },
            ) { contentPadding ->
                Box(modifier = if (blurActive) Modifier.layerBackdrop(blurBackdrop) else Modifier) {
                    ScrcpyAllOptionsPage(
                        contentPadding = contentPadding,
                        scrollBehavior = scrollBehavior,
                        scrcpy = scrcpy,
                        soBundleShared = soBundleShared,
                        scrcpyProfilesState = scrcpyProfilesState,
                        selectedProfileIdState = selectedProfileIdState,
                        soBundleState = soBundleState,
                        lastValidSoBundleState = lastValidSoBundleState,
                        onSaveBundleForProfile = ::saveBundleForProfile,
                        searchState = searchState,
                    )
                }

                ProfileNameDialog(
                    mode = activeProfileDialog,
                    initialInput = profileDialogInput,
                    profiles = scrcpyProfilesState.profiles,
                    initialCopySourceProfileId = profileDialogCopySourceId,
                    onDismissRequest = {
                        activeProfileDialog = null
                        profileDialogTargetId = null
                    },
                ) { input, copySourceProfileId ->
                    scope.launch {
                        when (activeProfileDialog) {
                            ProfileDialogMode.Create -> {
                                saveBundleForProfile(selectedProfileId, soBundleState.value)
                                val copySourceBundle =
                                    when (copySourceProfileId) {
                                        null -> ScrcpyOptions.defaultBundle()
                                        selectedProfileId -> soBundleState.value
                                        ScrcpyOptions.GLOBAL_PROFILE_ID -> soBundleShared
                                        else ->
                                            scrcpyProfilesState.profiles
                                                .firstOrNull { it.id == copySourceProfileId }
                                                ?.bundle ?: soBundleShared
                                    }
                                val created =
                                    scrcpyProfiles.createProfile(
                                        requestedName = input,
                                        bundle = copySourceBundle,
                                    )
                                selectedProfileId = created.id
                                bindCurrentConnectedDevice(created.id)
                                AppRuntime.currentConnectionProfileId.value = created.id
                            }

                            ProfileDialogMode.Rename -> {
                                val profileId = profileDialogTargetId ?: return@launch
                                scrcpyProfiles.renameProfile(
                                    id = profileId,
                                    requestedName = input,
                                )
                            }

                            null -> Unit
                        }
                        profileDialogTargetId = null
                        profileDialogCopySourceId = selectedProfileId
                        activeProfileDialog = null
                    }
                }

                val textNewProfile = stringResource(R.string.scrcpyopt_new_profile)
                ManageProfilesSheet(
                    show = showManageProfilesSheet,
                    profiles = scrcpyProfilesState.profiles,
                    selectedProfileId = selectedProfileId,
                    onDismissRequest = { showManageProfilesSheet = false },
                    onCreateProfile = {
                        profileDialogTargetId = null
                        profileDialogInput = textNewProfile
                        profileDialogCopySourceId = selectedProfileId
                        activeProfileDialog = ProfileDialogMode.Create
                    },
                    onRenameProfile = { profileId ->
                        profileDialogTargetId = profileId
                        profileDialogInput =
                            scrcpyProfilesState.profiles
                                .firstOrNull { it.id == profileId }
                                ?.name
                                .orEmpty()
                        activeProfileDialog = ProfileDialogMode.Rename
                    },
                    onDeleteProfile = { profileId ->
                        deletingProfileId = profileId
                    },
                    onMoveProfile = { fromIndex, toIndex ->
                        scope.launch {
                            scrcpyProfiles.moveProfile(fromIndex, toIndex)
                        }
                    },
                )

                DeleteProfileDialog(
                    show = deletingProfileId != null,
                    profileName =
                        scrcpyProfilesState.profiles
                            .firstOrNull { it.id == deletingProfileId }
                            ?.name
                            .orEmpty(),
                    onDismissRequest = { deletingProfileId = null },
                ) {
                    scope.launch {
                        val profileId = deletingProfileId ?: return@launch
                        val deleted = scrcpyProfiles.deleteProfile(profileId)
                        if (deleted) {
                            rebindDeletedProfileReferences(profileId)
                            if (selectedProfileId == profileId) {
                                selectedProfileId = ScrcpyOptions.GLOBAL_PROFILE_ID
                                AppRuntime.currentConnectionProfileId.value =
                                    ScrcpyOptions.GLOBAL_PROFILE_ID
                            }
                        }
                        deletingProfileId = null
                    }
                }
            }
            ScrcpyOptionSearchOverlay(
                expanded = searchExpanded,
                entries = searchState.entries,
                label = stringResource(R.string.scrcpyopt_cd_search),
                blurEnabled = blurActive,
                onDismissRequest = { searchExpanded = false },
                onResultClick = { entry ->
                    searchExpanded = false
                    searchState.navigateTo(entry)
                },
            )
        }
    }
}

@Composable
internal fun ScrcpyAllOptionsPage(
    contentPadding: PaddingValues,
    scrollBehavior: ScrollBehavior,
    scrcpy: Scrcpy,
    soBundleShared: ScrcpyOptions.Bundle,
    scrcpyProfilesState: ScrcpyProfiles.State,
    selectedProfileIdState: MutableState<String>,
    soBundleState: MutableState<ScrcpyOptions.Bundle>,
    lastValidSoBundleState: MutableState<ScrcpyOptions.Bundle>,
    onSaveBundleForProfile: suspend (String, ScrcpyOptions.Bundle) -> Unit,
    searchState: ScrcpyOptionsSearchState,
) {
    val focusManager = LocalFocusManager.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val taskScope = remember { CoroutineScope(Dispatchers.IO + SupervisorJob()) }

    val refreshBusy by scrcpy.listings.refreshBusyState.collectAsState()
    val listRefreshVersion by scrcpy.listings.refreshVersionState.collectAsState()

    var selectedProfileId by selectedProfileIdState
    val selectedProfileIdLatest by rememberUpdatedState(selectedProfileId)
    var soBundle by soBundleState
    var lastValidSoBundle by lastValidSoBundleState
    val soBundleLatest by rememberUpdatedState(soBundle)
    fun resolveProfileBundle(profileId: String): ScrcpyOptions.Bundle {
        if (profileId == ScrcpyOptions.GLOBAL_PROFILE_ID) return soBundleShared
        return scrcpyProfilesState.profiles.firstOrNull { it.id == profileId }?.bundle
            ?: soBundleShared
    }

    LaunchedEffect(selectedProfileId, soBundleShared, scrcpyProfilesState) {
        val bundle = resolveProfileBundle(selectedProfileId)
        if (soBundle != bundle) {
            soBundle = bundle
        }
        lastValidSoBundle = bundle
    }
    LaunchedEffect(soBundle) {
        delay(Settings.BUNDLE_SAVE_DELAY)
        val currentProfileId = selectedProfileIdLatest
        val savedBundle = resolveProfileBundle(currentProfileId)
        if (soBundle != savedBundle) {
            onSaveBundleForProfile(currentProfileId, soBundle)
        }
    }
    val listState =
        rememberSaveable(saver = LazyListState.Saver) {
            LazyListState()
        }

    val audioCodecIndex =
        rememberSaveable(soBundle.audioCodec) {
            Codec.AUDIO.indexOfFirst { it.string == soBundle.audioCodec }.coerceAtLeast(0)
        }
    val audioCodecEntry =
        remember(audioCodecIndex) {
            DropdownEntry(
                Codec.AUDIO.mapIndexed { index, codec ->
                    DropdownItem(
                        text = codec.displayName,
                        selected = index == audioCodecIndex,
                        onClick = { soBundle = soBundle.copy(audioCodec = codec.string) },
                    )
                }
            )
        }

    val videoCodecIndex =
        rememberSaveable(soBundle.videoCodec) {
            Codec.VIDEO.indexOfFirst { it.string == soBundle.videoCodec }.coerceAtLeast(0)
        }
    val videoCodecEntry =
        remember(videoCodecIndex) {
            DropdownEntry(
                Codec.VIDEO.mapIndexed { index, codec ->
                    DropdownItem(
                        text = codec.displayName,
                        selected = index == videoCodecIndex,
                        onClick = { soBundle = soBundle.copy(videoCodec = codec.string) },
                    )
                }
            )
        }

    val videoSourceIndex =
        rememberSaveable(soBundle.videoSource) {
            VideoSource.entries.indexOfFirst { it.string == soBundle.videoSource }.coerceAtLeast(0)
        }
    val videoSourceEntry =
        remember(videoSourceIndex) {
            DropdownEntry(
                VideoSource.entries.mapIndexed { index, source ->
                    DropdownItem(
                        text = source.string,
                        selected = index == videoSourceIndex,
                        onClick = { soBundle = soBundle.copy(videoSource = source.string) },
                    )
                }
            )
        }

    val captureOrientation =
        remember(soBundle.captureOrientation) {
            Orientation.entries.getOrNull(soBundle.captureOrientation) ?: Orientation.ORIENT_0
        }
    val captureFlipLabel = stringResource(R.string.scrcpyopt_capture_orientation_flip)

    val textAuto = stringResource(R.string.text_auto)
    val textDefault = stringResource(R.string.text_default)
    val textNone = stringResource(R.string.text_none)
    val textCustom = stringResource(R.string.text_custom)

    val displays = scrcpy.listings.displays
    val displayEntry =
        remember(textDefault, displays, listRefreshVersion) {
            DropdownEntry(
                buildList {
                    add(DropdownItem(text = textDefault))
                    displays.forEach { display ->
                        add(
                            DropdownItem(
                                text = "${display.id} (${display.width}x${display.height})"
                            )
                        )
                    }
                }
            )
        }
    val displayDropdownIndex =
        rememberSaveable(
            soBundle.displayId,
            displays,
            listRefreshVersion,
        ) {
            (displays.indexOfFirst { it.id == soBundle.displayId } + 1).coerceAtLeast(0)
        }
    val displayOverrideEndActionValue =
        remember(
            displays,
            listRefreshVersion,
            soBundle.displayId,
        ) {
            if (displays.isEmpty() && soBundle.displayId >= 0) soBundle.displayId.toString()
            else null
        }

    val cameras = scrcpy.listings.cameras
    val cameraEntry =
        remember(textDefault, cameras, listRefreshVersion) {
            DropdownEntry(
                buildList {
                    add(DropdownItem(text = textDefault))
                    cameras.forEach { info ->
                        add(
                            DropdownItem(
                                text =
                                    buildString {
                                        append(info.id)
                                        append(" (")
                                        append(info.facing.string)
                                        if (info.activeSize.isNotBlank()) {
                                            append(", ")
                                            append(info.activeSize)
                                        }
                                        append(')')
                                    }
                            )
                        )
                    }
                }
            )
        }
    val cameraDropdownIndex =
        rememberSaveable(
            soBundle.cameraId,
            cameras,
            listRefreshVersion,
        ) {
            (cameras.indexOfFirst { it.id == soBundle.cameraId } + 1).coerceAtLeast(0)
        }
    val cameraOverrideEndActionValue =
        remember(
            cameras,
            listRefreshVersion,
            soBundle.cameraId,
        ) {
            if (cameras.isEmpty() && soBundle.cameraId.isNotBlank()) soBundle.cameraId else null
        }

    val cameraFacingIndex =
        rememberSaveable(soBundle.cameraFacing) {
            if (soBundle.cameraFacing.isEmpty()) 0
            else
                CameraFacing.entries
                    .indexOfFirst { it.string == soBundle.cameraFacing }
                    .takeIf { it > 0 } ?: 0
        }
    val cameraFacingEntry =
        remember(cameraFacingIndex, textDefault) {
            DropdownEntry(
                buildList {
                    add(
                        DropdownItem(
                            text = textDefault,
                            selected = cameraFacingIndex == 0,
                            onClick = { soBundle = soBundle.copy(cameraFacing = "") },
                        )
                    )
                    CameraFacing.entries.drop(1).forEachIndexed { itemIndex, facing ->
                        val index = itemIndex + 1
                        add(
                            DropdownItem(
                                text = facing.string,
                                selected = index == cameraFacingIndex,
                                onClick = {
                                    soBundle = soBundle.copy(cameraFacing = facing.string)
                                },
                            )
                        )
                    }
                }
            )
        }

    var cameraSizeCustomInput by
        rememberSaveable(soBundle.cameraSizeCustom) {
            mutableStateOf(soBundle.cameraSizeCustom)
        }

    val cameraSizes = scrcpy.listings.cameraSizes
    val cameraSizeEntry =
        remember(textDefault, textCustom, cameraSizes, listRefreshVersion) {
            DropdownEntry(
                buildList {
                    add(DropdownItem(text = textDefault))
                    add(DropdownItem(text = textCustom))
                    cameraSizes.forEach { add(DropdownItem(text = it)) }
                }
            )
        }
    val cameraSizeDropdownIndex =
        rememberSaveable(
            soBundle.cameraSize,
            soBundle.cameraSizeCustom,
            soBundle.cameraSizeUseCustom,
            cameraSizes,
            listRefreshVersion,
        ) {
            when {
                soBundle.cameraSizeUseCustom -> 1
                soBundle.cameraSize.isEmpty() -> 0
                soBundle.cameraSize in cameraSizes -> cameraSizes.indexOf(soBundle.cameraSize) + 2

                else -> 0
            }
        }
    val cameraSizeOverrideEndActionValue =
        remember(
            cameraSizes,
            listRefreshVersion,
            soBundle.cameraSize,
            soBundle.cameraSizeCustom,
            soBundle.cameraSizeUseCustom,
        ) {
            when {
                cameraSizes.isNotEmpty() -> null
                soBundle.cameraSizeUseCustom && soBundle.cameraSizeCustom.isNotBlank() ->
                    soBundle.cameraSizeCustom
                soBundle.cameraSize.isNotBlank() -> soBundle.cameraSize
                else -> null
            }
        }

    var cameraArInput by
        rememberSaveable(soBundle.cameraAr) {
            mutableStateOf(soBundle.cameraAr)
        }
    var cameraZoomInput by
        rememberSaveable(soBundle.cameraZoom) {
            mutableStateOf(soBundle.cameraZoom)
        }

    val cameraFpsPresetIndex =
        rememberSaveable(soBundle.cameraFps) {
            ScrcpyPresets.CameraFps.indexOfOrNearest(soBundle.cameraFps)
        }

    val screenOffTimeoutPresetIndex =
        rememberSaveable(soBundle.screenOffTimeout) {
            ScrcpyPresets.ScreenOffTimeout.indexOfOrNearest(
                Tick(soBundle.screenOffTimeout).sec.toInt().coerceAtLeast(0)
            )
        }

    val audioSourceIndex =
        rememberSaveable(soBundle.audioSource) {
            AudioSource.entries.indexOfFirst { it.string == soBundle.audioSource }.coerceAtLeast(0)
        }
    val audioSourceEntry =
        remember(audioSourceIndex) {
            DropdownEntry(
                AudioSource.entries.mapIndexed { index, source ->
                    DropdownItem(
                        text = source.string,
                        selected = index == audioSourceIndex,
                        onClick = { soBundle = soBundle.copy(audioSource = source.string) },
                    )
                }
            )
        }

    val keyInjectModeTextDefaultMixed = stringResource(R.string.scrcpyopt_default_mixed)
    val keyInjectModeTextPreferText = stringResource(R.string.scrcpyopt_prefer_text)
    val keyInjectModeTextRawKeyEvent = stringResource(R.string.scrcpyopt_raw_key_events)
    val keyInjectModeIndex =
        rememberSaveable(soBundle.keyInjectMode) {
            when (soBundle.keyInjectMode) {
                ClientOptions.KeyInjectMode.PREFER_TEXT.string -> 1
                ClientOptions.KeyInjectMode.RAW.string -> 2
                else -> 0
            }
        }
    val keyInjectModeEntry =
        remember(
            keyInjectModeIndex,
            keyInjectModeTextDefaultMixed,
            keyInjectModeTextPreferText,
            keyInjectModeTextRawKeyEvent,
        ) {
            DropdownEntry(
                listOf(
                        keyInjectModeTextDefaultMixed,
                        keyInjectModeTextPreferText,
                        keyInjectModeTextRawKeyEvent,
                    )
                    .mapIndexed { index, text ->
                        DropdownItem(
                            text = text,
                            selected = index == keyInjectModeIndex,
                            onClick = {
                                soBundle =
                                    soBundle.copy(
                                        keyInjectMode =
                                            when (index) {
                                                1 -> ClientOptions.KeyInjectMode.PREFER_TEXT.string
                                                2 -> ClientOptions.KeyInjectMode.RAW.string
                                                else -> ClientOptions.KeyInjectMode.MIXED.string
                                            }
                                    )
                            },
                        )
                    }
            )
        }
    val keyInjectModeSummary =
        when (keyInjectModeIndex) {
            1 -> "--prefer-text"
            2 -> "--raw-key-events"
            else -> keyInjectModeTextDefaultMixed
        }

    val minSizeAlignmentPresetIndex =
        rememberSaveable(soBundle.minSizeAlignment) {
            ScrcpyPresets.MinSizeAlignment.indexOfOrNearest(soBundle.minSizeAlignment)
        }

    val maxSizePresetIndex =
        rememberSaveable(soBundle.maxSize) {
            ScrcpyPresets.MaxSize.indexOfOrNearest(soBundle.maxSize)
        }

    val maxFpsPresetIndex =
        rememberSaveable(soBundle.maxFps) {
            ScrcpyPresets.MaxFPS.indexOfOrNearest(soBundle.maxFps.toIntOrNull() ?: 0)
        }

    var videoCodecOptionsInput by
        rememberSaveable(soBundle.videoCodecOptions) {
            mutableStateOf(soBundle.videoCodecOptions)
        }

    var audioCodecOptionsInput by
        rememberSaveable(soBundle.audioCodecOptions) {
            mutableStateOf(soBundle.audioCodecOptions)
        }

    val videoEncoders = scrcpy.listings.videoEncoders
    val videoEncoderEntry by
        remember(textAuto, videoEncoders, listRefreshVersion) {
            derivedStateOf {
                DropdownEntry(
                    buildList {
                        add(DropdownItem(text = textAuto))
                        videoEncoders.forEach { info ->
                            add(DropdownItem(text = info.id, summary = info.type.s))
                        }
                    }
                )
            }
        }
    val videoEncoderIndex =
        rememberSaveable(
            soBundle.videoEncoder,
            videoEncoders,
            listRefreshVersion,
        ) {
            (videoEncoders.indexOfFirst { it.id == soBundle.videoEncoder } + 1).coerceAtLeast(0)
        }
    val videoEncoderOverrideEndActionValue =
        remember(
            videoEncoders,
            listRefreshVersion,
            soBundle.videoEncoder,
        ) {
            if (videoEncoders.isEmpty() && soBundle.videoEncoder.isNotBlank()) soBundle.videoEncoder
            else null
        }

    val audioEncoders = scrcpy.listings.audioEncoders
    val audioEncoderEntry by
        remember(audioEncoders, listRefreshVersion) {
            derivedStateOf {
                DropdownEntry(
                    buildList {
                        add(DropdownItem(text = textAuto))
                        audioEncoders.forEach { info ->
                            add(DropdownItem(text = info.id, summary = info.type.s))
                        }
                    }
                )
            }
        }
    val audioEncoderIndex =
        rememberSaveable(
            soBundle.audioEncoder,
            audioEncoders,
            listRefreshVersion,
        ) {
            (audioEncoders.indexOfFirst { it.id == soBundle.audioEncoder } + 1).coerceAtLeast(0)
        }
    val audioEncoderOverrideEndActionValue =
        remember(
            audioEncoders,
            listRefreshVersion,
            soBundle.audioEncoder,
        ) {
            if (audioEncoders.isEmpty() && soBundle.audioEncoder.isNotBlank()) soBundle.audioEncoder
            else null
        }

    val displayImePolicyIndex =
        rememberSaveable(soBundle.displayImePolicy) {
            if (soBundle.displayImePolicy.isEmpty()) 0
            else
                DisplayImePolicy.entries
                    .indexOfFirst { it.string == soBundle.displayImePolicy }
                    .takeIf { it > 0 } ?: 0
        }
    val displayImePolicyEntry =
        remember(displayImePolicyIndex, textDefault) {
            DropdownEntry(
                buildList {
                    add(
                        DropdownItem(
                            text = textDefault,
                            selected = displayImePolicyIndex == 0,
                            onClick = { soBundle = soBundle.copy(displayImePolicy = "") },
                        )
                    )
                    DisplayImePolicy.entries.drop(1).forEachIndexed { itemIndex, policy ->
                        val index = itemIndex + 1
                        add(
                            DropdownItem(
                                text = policy.string,
                                selected = index == displayImePolicyIndex,
                                onClick = {
                                    soBundle = soBundle.copy(displayImePolicy = policy.string)
                                },
                            )
                        )
                    }
                }
            )
        }

    val apps =
        remember(scrcpy.listings.apps, listRefreshVersion) {
            scrcpy.listings.apps
        }
    val appEntry by
        remember(apps, listRefreshVersion) {
            derivedStateOf {
                DropdownEntry(
                    buildList {
                        add(DropdownItem(text = textNone))
                        add(DropdownItem(text = textCustom))
                        apps.forEach { app ->
                            add(
                                DropdownItem(
                                    icon =
                                        app.system?.let { system ->
                                            {
                                                Icon(
                                                    imageVector =
                                                        if (system)
                                                            MiuixIcons.Symbol.Security1
                                                                .toImageVector()
                                                        else
                                                            MiuixIcons.Symbol.Store.toImageVector(),
                                                    contentDescription =
                                                        app.label ?: app.packageName,
                                                    modifier =
                                                        Modifier.padding(
                                                            end = UiSpacing.ContentVertical
                                                        ),
                                                )
                                            }
                                        },
                                    text = app.label?.takeIf { it.isNotBlank() } ?: app.packageName,
                                    summary = app.packageName,
                                )
                            )
                        }
                    }
                )
            }
        }
    val appDropdownIndex =
        rememberSaveable(
            soBundle.startApp,
            soBundle.startAppCustom,
            soBundle.startAppUseCustom,
            apps,
            listRefreshVersion,
        ) {
            when {
                soBundle.startAppUseCustom -> 1
                soBundle.startApp.isEmpty() -> 0
                apps.any { it.packageName == soBundle.startApp } ->
                    apps.indexOfFirst { it.packageName == soBundle.startApp } + 2

                else -> 0
            }
        }
    val startAppOverrideEndActionValue =
        remember(
            apps,
            listRefreshVersion,
            soBundle.startApp,
        ) {
            if (apps.isEmpty() && soBundle.startApp.isNotBlank()) soBundle.startApp else null
        }

    var startAppCustomInput by
        rememberSaveable(soBundle.startAppCustom) {
            mutableStateOf(soBundle.startAppCustom)
        }

    // [<width>x<height>][/<dpi>]
    val (ndWidth, ndHeight, ndDpi) =
        remember(soBundle.newDisplay) {
            NewDisplay.parseFrom(soBundle.newDisplay)
        }
    var newDisplayWidthInput by
        rememberSaveable(soBundle.newDisplay) {
            mutableStateOf(ndWidth?.toString() ?: "")
        }
    var newDisplayHeightInput by
        rememberSaveable(soBundle.newDisplay) {
            mutableStateOf(ndHeight?.toString() ?: "")
        }
    var newDisplayDpiInput by
        rememberSaveable(soBundle.newDisplay) {
            mutableStateOf(ndDpi?.toString() ?: "")
        }
    val newDisplayWidthBlank =
        remember(newDisplayWidthInput) {
            newDisplayWidthInput.trim().isEmpty()
        }
    val newDisplayHeightBlank =
        remember(newDisplayHeightInput) {
            newDisplayHeightInput.trim().isEmpty()
        }
    val newDisplayAllBlank =
        remember(newDisplayWidthBlank, newDisplayHeightBlank, newDisplayDpiInput) {
            newDisplayWidthBlank && newDisplayHeightBlank && newDisplayDpiInput.trim().isEmpty()
        }

    // width:height:x:y
    val (cWidth, cHeight, cX, cY) =
        remember(soBundle.crop) {
            Crop.parseFrom(soBundle.crop)
        }
    var cropWidthInput by
        rememberSaveable(soBundle.crop) {
            mutableStateOf(cWidth?.toString() ?: "")
        }
    var cropHeightInput by
        rememberSaveable(soBundle.crop) {
            mutableStateOf(cHeight?.toString() ?: "")
        }
    var cropXInput by
        rememberSaveable(soBundle.crop) {
            mutableStateOf(cX?.toString() ?: "")
        }
    var cropYInput by
        rememberSaveable(soBundle.crop) {
            mutableStateOf(cY?.toString() ?: "")
        }
    val draftSnapshotState =
        rememberUpdatedState(
            OptionDraftSnapshot(
                videoSource = soBundle.videoSource,
                cameraSizeCustom = cameraSizeCustomInput,
                cameraSizeUseCustom = soBundle.cameraSizeUseCustom,
                cameraSizes = cameraSizes,
                cameraAr = cameraArInput,
                cameraZoom = cameraZoomInput,
                videoCodecOptions = videoCodecOptionsInput,
                audioCodecOptions = audioCodecOptionsInput,
                startAppCustom = startAppCustomInput,
                startAppUseCustom = soBundle.startAppUseCustom,
                appPackages = apps.map { it.packageName },
                newDisplayWidth = newDisplayWidthInput,
                newDisplayHeight = newDisplayHeightInput,
                newDisplayDpi = newDisplayDpiInput,
                cropWidth = cropWidthInput,
                cropHeight = cropHeightInput,
                cropX = cropXInput,
                cropY = cropYInput,
            )
        )

    val logLevelIndex =
        rememberSaveable(soBundle.logLevel) {
            LogLevel.entries.indexOfFirst { it.string == soBundle.logLevel }.coerceAtLeast(0)
        }
    val logLevelEntry =
        remember(logLevelIndex) {
            DropdownEntry(
                LogLevel.entries.mapIndexed { index, level ->
                    DropdownItem(
                        text = level.string,
                        selected = index == logLevelIndex,
                        onClick = { soBundle = soBundle.copy(logLevel = level.string) },
                    )
                }
            )
        }

    val visibleOptionSections =
        remember(soBundle.videoSource) {
            scrcpyOptionsSections(soBundle.videoSource)
        }
    fun searchEntry(
        id: String,
        titleResId: Int,
        summary: String,
        section: ScrcpyOptionsSection,
    ) =
        ScrcpyOptionSearchEntry(
            id = id,
            title = resources.getString(titleResId),
            summary = summary,
            section = section,
        )
    val searchEntries = buildList {
        add(
            searchEntry(
                "turn_screen_off",
                R.string.scrcpyopt_turn_screen_off,
                "--turn-screen-off",
                ScrcpyOptionsSection.General,
            )
        )
        add(
            searchEntry(
                "no_control",
                R.string.scrcpyopt_no_control,
                "--no-control",
                ScrcpyOptionsSection.General,
            )
        )
        add(
            searchEntry(
                "no_video",
                R.string.scrcpyopt_no_video,
                "--no-video",
                ScrcpyOptionsSection.General,
            )
        )
        add(
            searchEntry(
                "no_video_playback",
                R.string.scrcpyopt_no_video_playback,
                "--no-video-playback",
                ScrcpyOptionsSection.General,
            )
        )
        add(
            searchEntry(
                "no_audio",
                R.string.scrcpyopt_no_audio,
                "--no-audio",
                ScrcpyOptionsSection.General,
            )
        )
        add(
            searchEntry(
                "no_audio_playback",
                R.string.scrcpyopt_no_audio_playback,
                "--no-audio-playback",
                ScrcpyOptionsSection.General,
            )
        )
        add(
            searchEntry(
                "screen_off_timeout",
                R.string.scrcpyopt_screen_off_timeout,
                "--screen-off-timeout",
                ScrcpyOptionsSection.General,
            )
        )
        add(
            searchEntry(
                "no_power_on",
                R.string.scrcpyopt_no_power_on,
                "--no-power-on",
                ScrcpyOptionsSection.General,
            )
        )
        add(
            searchEntry(
                "power_off_on_close",
                R.string.scrcpyopt_power_off_on_close,
                "--power-off-on-close",
                ScrcpyOptionsSection.General,
            )
        )
        add(
            searchEntry(
                "stay_awake",
                R.string.scrcpyopt_stay_awake,
                "--stay-awake",
                ScrcpyOptionsSection.General,
            )
        )
        add(
            searchEntry(
                "keep_active",
                R.string.scrcpyopt_keep_active,
                "--keep-active",
                ScrcpyOptionsSection.General,
            )
        )
        add(
            searchEntry(
                "show_touches",
                R.string.scrcpyopt_show_touches,
                "--show-touches",
                ScrcpyOptionsSection.General,
            )
        )
        add(
            searchEntry(
                "fullscreen",
                R.string.scrcpyopt_fullscreen,
                "--fullscreen",
                ScrcpyOptionsSection.General,
            )
        )
        add(
            searchEntry(
                "disable_screensaver",
                R.string.scrcpyopt_disable_screensaver,
                "--disable-screensaver",
                ScrcpyOptionsSection.General,
            )
        )
        add(searchEntry("record", R.string.record_title, "--record", ScrcpyOptionsSection.General))
        add(
            searchEntry(
                "record_format",
                R.string.record_format,
                "--record-format",
                ScrcpyOptionsSection.General,
            )
        )
        add(
            searchEntry(
                "kill_adb_on_close",
                R.string.scrcpyopt_kill_adb_on_close,
                "--kill-adb-on-close",
                ScrcpyOptionsSection.General,
            )
        )

        add(
            searchEntry(
                "audio_codec",
                R.string.scrcpyopt_audio_codec,
                "--audio-codec",
                ScrcpyOptionsSection.Codecs,
            )
        )
        add(
            searchEntry(
                "audio_bitrate",
                R.string.scrcpyopt_audio_bitrate,
                "--audio-bit-rate",
                ScrcpyOptionsSection.Codecs,
            )
        )
        add(
            searchEntry(
                "video_codec",
                R.string.scrcpyopt_video_codec,
                "--video-codec",
                ScrcpyOptionsSection.Codecs,
            )
        )
        add(
            searchEntry(
                "video_bitrate",
                R.string.scrcpyopt_video_bitrate,
                "--video-bit-rate",
                ScrcpyOptionsSection.Codecs,
            )
        )

        add(
            searchEntry(
                "video_source",
                R.string.scrcpyopt_video_source,
                "--video-source",
                ScrcpyOptionsSection.VideoSource,
            )
        )
        add(
            searchEntry(
                "capture_orientation",
                R.string.scrcpyopt_capture_orientation,
                "--capture-orientation",
                ScrcpyOptionsSection.VideoSource,
            )
        )
        if (soBundle.videoSource == "display") {
            add(
                searchEntry(
                    "display_id",
                    R.string.scrcpyopt_display_id,
                    "--display-id",
                    ScrcpyOptionsSection.VideoSource,
                )
            )
            add(
                searchEntry(
                    "min_size_alignment",
                    R.string.scrcpyopt_min_size_alignment,
                    "--min-size-alignment",
                    ScrcpyOptionsSection.VideoSource,
                )
            )
            add(
                searchEntry(
                    "max_size",
                    R.string.scrcpyopt_max_size,
                    "--max-size",
                    ScrcpyOptionsSection.VideoSource,
                )
            )
            add(
                searchEntry(
                    "max_fps",
                    R.string.scrcpyopt_max_fps,
                    "--max-fps",
                    ScrcpyOptionsSection.VideoSource,
                )
            )
        }
        if (soBundle.videoSource == "camera") {
            add(
                searchEntry(
                    "camera_id",
                    R.string.scrcpyopt_camera_id,
                    "--camera-id",
                    ScrcpyOptionsSection.VideoSource,
                )
            )
            add(
                searchEntry(
                    "camera_facing",
                    R.string.scrcpyopt_camera_facing,
                    "--camera-facing",
                    ScrcpyOptionsSection.VideoSource,
                )
            )
            add(
                searchEntry(
                    "camera_size",
                    R.string.scrcpyopt_camera_size,
                    "--camera-size",
                    ScrcpyOptionsSection.VideoSource,
                )
            )
            add(
                searchEntry(
                    "camera_fps",
                    R.string.scrcpyopt_camera_fps,
                    "--camera-fps",
                    ScrcpyOptionsSection.VideoSource,
                )
            )
            add(
                searchEntry(
                    "camera_high_speed",
                    R.string.scrcpyopt_camera_high_speed,
                    "--camera-high-speed",
                    ScrcpyOptionsSection.VideoSource,
                )
            )
            add(
                searchEntry(
                    "camera_torch",
                    R.string.scrcpyopt_camera_torch,
                    "--camera-torch",
                    ScrcpyOptionsSection.VideoSource,
                )
            )
        }

        add(
            searchEntry(
                "audio_source",
                R.string.scrcpyopt_audio_source,
                "--audio-source",
                ScrcpyOptionsSection.AudioSource,
            )
        )
        add(
            searchEntry(
                "audio_dup",
                R.string.scrcpyopt_audio_dup,
                "--audio-dup",
                ScrcpyOptionsSection.AudioSource,
            )
        )
        add(
            searchEntry(
                "require_audio",
                R.string.scrcpyopt_require_audio,
                "--require-audio",
                ScrcpyOptionsSection.AudioSource,
            )
        )

        add(
            searchEntry(
                "video_encoder",
                R.string.scrcpyopt_video_encoder,
                "--video-encoder",
                ScrcpyOptionsSection.Encoders,
            )
        )
        add(
            searchEntry(
                "audio_encoder",
                R.string.scrcpyopt_audio_encoder,
                "--audio-encoder",
                ScrcpyOptionsSection.Encoders,
            )
        )

        if (soBundle.videoSource == "display") {
            add(
                searchEntry(
                    "ime_display_policy",
                    R.string.scrcpyopt_ime_display_policy,
                    "--display-ime-policy",
                    ScrcpyOptionsSection.DisplayExtras,
                )
            )
            add(
                searchEntry(
                    "no_vd_destroy_content",
                    R.string.scrcpyopt_no_vd_destroy_content,
                    "--no-vd-destroy-content",
                    ScrcpyOptionsSection.DisplayExtras,
                )
            )
            add(
                searchEntry(
                    "no_vd_decorations",
                    R.string.scrcpyopt_no_vd_decorations,
                    "--no-vd-system-decorations",
                    ScrcpyOptionsSection.DisplayExtras,
                )
            )
            add(
                searchEntry(
                    "no_downsize_on_error",
                    R.string.scrcpyopt_no_downsize_on_error,
                    "--no-downsize-on-error",
                    ScrcpyOptionsSection.DisplayExtras,
                )
            )
            add(
                searchEntry(
                    "legacy_paste",
                    R.string.scrcpyopt_legacy_paste,
                    "--legacy-paste",
                    ScrcpyOptionsSection.DisplayExtras,
                )
            )
            add(
                searchEntry(
                    "key_inject_mode",
                    R.string.scrcpyopt_key_inject_mode,
                    keyInjectModeSummary,
                    ScrcpyOptionsSection.DisplayExtras,
                )
            )
            add(
                searchEntry(
                    "no_key_repeat",
                    R.string.scrcpyopt_no_key_repeat,
                    "--no-key-repeat",
                    ScrcpyOptionsSection.DisplayExtras,
                )
            )
            add(
                searchEntry(
                    "no_clipboard_autosync",
                    R.string.scrcpyopt_no_clipboard_autosync,
                    "--no-clipboard-autosync",
                    ScrcpyOptionsSection.DisplayExtras,
                )
            )
            add(
                searchEntry(
                    "no_mouse_hover",
                    R.string.scrcpyopt_no_mouse_hover,
                    "--no-mouse-hover",
                    ScrcpyOptionsSection.DisplayExtras,
                )
            )
            add(
                searchEntry(
                    "gamepad",
                    R.string.scrcpyopt_gamepad,
                    "--gamepad=uhid",
                    ScrcpyOptionsSection.DisplayExtras,
                )
            )
            add(
                searchEntry(
                    "no_cleanup",
                    R.string.scrcpyopt_no_cleanup,
                    "--no-cleanup",
                    ScrcpyOptionsSection.DisplayExtras,
                )
            )
            add(
                searchEntry(
                    "flex_display",
                    R.string.scrcpyopt_flex_display,
                    "--flex-display",
                    ScrcpyOptionsSection.DisplayExtras,
                )
            )
            add(
                searchEntry(
                    "ignore_video_encoder_constraints",
                    R.string.scrcpyopt_ignore_video_encoder_constraints,
                    "--ignore-video-encoder-constraints",
                    ScrcpyOptionsSection.DisplayExtras,
                )
            )
            add(
                searchEntry(
                    "start_app",
                    R.string.scrcpyopt_start_app,
                    "--start-app",
                    ScrcpyOptionsSection.StartApp,
                )
            )
        }

        add(
            searchEntry(
                "log_level",
                R.string.scrcpyopt_log_level,
                "--verbosity",
                ScrcpyOptionsSection.LogLevel,
            )
        )
    }
    SideEffect {
        searchState.entries = searchEntries
    }
    val searchRequesterById =
        remember(searchEntries.map { it.id }) {
            searchEntries.associate { entry ->
                entry.id to BringIntoViewRequester()
            }
        }
    fun searchRequester(id: String): BringIntoViewRequester = searchRequesterById.getValue(id)
    LaunchedEffect(searchState.request) {
        val request = searchState.request ?: return@LaunchedEffect
        delay(400)
        val entryId = request.entry.id
        val itemIndex = visibleOptionSections.indexOf(request.entry.section)
        // 分区已可见时跳过整项滚动, 让 bringIntoView 只做必要调整
        if (
            itemIndex >= 0 && listState.layoutInfo.visibleItemsInfo.none { it.index == itemIndex }
        ) {
            listState.animateScrollToItem(itemIndex)
        }
        searchRequesterById[entryId]?.bringIntoView()
        searchState.highlight(entryId)
        delay(SEARCH_TARGET_HIGHLIGHT_DURATION_MS)
        if (searchState.highlightedEntryId == entryId) {
            searchState.highlight(null)
        }
    }

    var serverParamsPreview by rememberSaveable { mutableStateOf("") }
    // 监听选项变化, 自动更新预览
    LaunchedEffect(soBundle) {
        val clientOptions = scrcpyOptions.toClientOptions(soBundle).fix()

        try {
            clientOptions.validate()
        } catch (e: IllegalArgumentException) {
            if (soBundle != lastValidSoBundle) {
                AppRuntime.snackbar(
                    R.string.scrcpyopt_invalid_options,
                    e.message ?: e.javaClass.simpleName,
                )
                soBundle = lastValidSoBundle
            }
            return@LaunchedEffect
        }

        lastValidSoBundle = soBundle

        serverParamsPreview =
            clientOptions
                .toServerParams(0u)
                .toList(preview = true)
                // improve readability using hard line breaks
                .joinToString("\n")
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = contentPadding,
            scrollBehavior = scrollBehavior,
            state = listState,
            bottomInnerPadding = UiSpacing.PageBottom,
        ) {
            item(key = ScrcpyOptionsSection.Preview.name) {
                Card {
                    TextField(
                        value = serverParamsPreview,
                        onValueChange = {},
                        readOnly = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            item(key = ScrcpyOptionsSection.General.name) {
                Card {
                    SwitchPreference(
                        title = stringResource(R.string.scrcpyopt_turn_screen_off),
                        modifier =
                            searchAnchorModifier(
                                searchRequester("turn_screen_off"),
                                searchState.highlightedEntryId == "turn_screen_off",
                            ),
                        summary = "--turn-screen-off",
                        checked = soBundle.turnScreenOff,
                        onCheckedChange = {
                            soBundle = soBundle.copy(turnScreenOff = it)
                            if (it)
                                AppRuntime.snackbar(
                                    // github.com/Genymobile/scrcpy/issues/3376
                                    // github.com/Genymobile/scrcpy/issues/4587
                                    // github.com/Genymobile/scrcpy/issues/5676
                                    R.string.scrcpyopt_turn_screen_off_note
                                )
                        },
                    )
                    SwitchPreference(
                        title = stringResource(R.string.scrcpyopt_no_control),
                        modifier =
                            searchAnchorModifier(
                                searchRequester("no_control"),
                                searchState.highlightedEntryId == "no_control",
                            ),
                        summary = "--no-control",
                        checked = !soBundle.control,
                        onCheckedChange = {
                            soBundle = soBundle.copy(control = !it)
                        },
                    )
                    SwitchPreference(
                        title = stringResource(R.string.scrcpyopt_no_video),
                        modifier =
                            searchAnchorModifier(
                                searchRequester("no_video"),
                                searchState.highlightedEntryId == "no_video",
                            ),
                        summary = "--no-video",
                        checked = !soBundle.video,
                        onCheckedChange = {
                            soBundle = soBundle.copy(video = !it)
                        },
                    )
                    SwitchPreference(
                        title = stringResource(R.string.scrcpyopt_no_video_playback),
                        modifier =
                            searchAnchorModifier(
                                searchRequester("no_video_playback"),
                                searchState.highlightedEntryId == "no_video_playback",
                            ),
                        summary = "--no-video-playback",
                        checked = !soBundle.videoPlayback,
                        onCheckedChange = {
                            soBundle = soBundle.copy(videoPlayback = !it)
                        },
                        enabled = soBundle.video,
                    )
                    SwitchPreference(
                        title = stringResource(R.string.scrcpyopt_no_audio),
                        modifier =
                            searchAnchorModifier(
                                searchRequester("no_audio"),
                                searchState.highlightedEntryId == "no_audio",
                            ),
                        summary = "--no-audio",
                        checked = !soBundle.audio,
                        onCheckedChange = {
                            soBundle = soBundle.copy(audio = !it)
                        },
                    )
                    SwitchPreference(
                        title = stringResource(R.string.scrcpyopt_no_audio_playback),
                        modifier =
                            searchAnchorModifier(
                                searchRequester("no_audio_playback"),
                                searchState.highlightedEntryId == "no_audio_playback",
                            ),
                        summary = "--no-audio-playback",
                        checked = !soBundle.audioPlayback,
                        onCheckedChange = {
                            soBundle = soBundle.copy(audioPlayback = !it)
                        },
                        enabled = soBundle.audio,
                    )
                    GlassArrowSlider(
                        title = stringResource(R.string.scrcpyopt_screen_off_timeout),
                        modifier =
                            searchAnchorModifier(
                                searchRequester("screen_off_timeout"),
                                searchState.highlightedEntryId == "screen_off_timeout",
                            ),
                        summary = "--screen-off-timeout",
                        value = screenOffTimeoutPresetIndex.toFloat(),
                        onValueChange = { value ->
                            val idx =
                                value
                                    .roundToInt()
                                    .coerceIn(0, ScrcpyPresets.ScreenOffTimeout.lastIndex)
                            soBundle =
                                soBundle.copy(
                                    screenOffTimeout =
                                        ScrcpyPresets.ScreenOffTimeout[idx].takeIf { it > 0 }
                                            ?.toLong()
                                            ?.let(Tick::fromSec)
                                            ?.value ?: -1
                                )
                        },
                        valueRange = 0f..ScrcpyPresets.ScreenOffTimeout.lastIndex.toFloat(),
                        steps = (ScrcpyPresets.ScreenOffTimeout.size - 2).coerceAtLeast(0),
                        unit = "s",
                        zeroStateText = stringResource(R.string.scrcpyopt_dont_modify),
                        showKeyPoints = true,
                        keyPoints = ScrcpyPresets.ScreenOffTimeout.indices.map { it.toFloat() },
                        displayText = Tick(soBundle.screenOffTimeout).sec.toString(),
                        inputInitialValue =
                            if (soBundle.screenOffTimeout <= 0) ""
                            else Tick(soBundle.screenOffTimeout).sec.toString(),
                        inputFilter = { it.filter(Char::isDigit) },
                        inputValueRange = 0f..86400f,
                        onInputConfirm = {
                            soBundle =
                                soBundle.copy(
                                    screenOffTimeout =
                                        it.toLongOrNull()
                                            ?.takeIf { value -> value > 0 }
                                            ?.let(Tick::fromSec)
                                            ?.value ?: -1
                                )
                        },
                    )
                    SwitchPreference(
                        title = stringResource(R.string.scrcpyopt_no_power_on),
                        modifier =
                            searchAnchorModifier(
                                searchRequester("no_power_on"),
                                searchState.highlightedEntryId == "no_power_on",
                            ),
                        summary = "--no-power-on",
                        checked = !soBundle.powerOn,
                        onCheckedChange = {
                            soBundle = soBundle.copy(powerOn = !it)
                        },
                    )
                    SwitchPreference(
                        title = stringResource(R.string.scrcpyopt_power_off_on_close),
                        modifier =
                            searchAnchorModifier(
                                searchRequester("power_off_on_close"),
                                searchState.highlightedEntryId == "power_off_on_close",
                            ),
                        summary = "--power-off-on-close",
                        checked = soBundle.powerOffOnClose,
                        onCheckedChange = {
                            soBundle = soBundle.copy(powerOffOnClose = it)
                        },
                    )
                    SwitchPreference(
                        title = stringResource(R.string.scrcpyopt_stay_awake),
                        modifier =
                            searchAnchorModifier(
                                searchRequester("stay_awake"),
                                searchState.highlightedEntryId == "stay_awake",
                            ),
                        summary = "--stay-awake",
                        checked = soBundle.stayAwake,
                        onCheckedChange = {
                            soBundle = soBundle.copy(stayAwake = it)
                        },
                    )
                    SwitchPreference(
                        title = stringResource(R.string.scrcpyopt_keep_active),
                        modifier =
                            searchAnchorModifier(
                                searchRequester("keep_active"),
                                searchState.highlightedEntryId == "keep_active",
                            ),
                        summary = "--keep-active",
                        checked = soBundle.keepActive,
                        onCheckedChange = {
                            soBundle = soBundle.copy(keepActive = it)
                        },
                    )
                    SwitchPreference(
                        title = stringResource(R.string.scrcpyopt_show_touches),
                        modifier =
                            searchAnchorModifier(
                                searchRequester("show_touches"),
                                searchState.highlightedEntryId == "show_touches",
                            ),
                        summary = "--show-touches",
                        checked = soBundle.showTouches,
                        onCheckedChange = {
                            soBundle = soBundle.copy(showTouches = it)
                        },
                    )
                    SwitchPreference(
                        title = stringResource(R.string.scrcpyopt_fullscreen),
                        modifier =
                            searchAnchorModifier(
                                searchRequester("fullscreen"),
                                searchState.highlightedEntryId == "fullscreen",
                            ),
                        summary = "--fullscreen",
                        checked = soBundle.fullscreen,
                        onCheckedChange = {
                            soBundle = soBundle.copy(fullscreen = it)
                        },
                    )
                    SwitchPreference(
                        title = stringResource(R.string.scrcpyopt_disable_screensaver),
                        modifier =
                            searchAnchorModifier(
                                searchRequester("disable_screensaver"),
                                searchState.highlightedEntryId == "disable_screensaver",
                            ),
                        summary = "--disable-screensaver",
                        checked = soBundle.disableScreensaver,
                        onCheckedChange = {
                            soBundle = soBundle.copy(disableScreensaver = it)
                            if (it) AppRuntime.snackbar(R.string.scrcpyopt_disable_screensaver_note)
                        },
                    )
                    Box(
                        modifier =
                            Modifier.fillMaxWidth()
                                .then(
                                    searchAnchorModifier(
                                        requester = searchRequester("record"),
                                        highlighted =
                                            searchState.highlightedEntryId == "record" ||
                                                searchState.highlightedEntryId == "record_format",
                                    )
                                )
                                .bringIntoViewRequester(searchRequester("record_format"))
                    ) {
                        RecordPreferences(
                            profileId = selectedProfileId,
                            recordFilenameTemplate = soBundle.recordFilename,
                            recordFormat = soBundle.recordFormat,
                            enabled = true,
                            onRecordFormatChange = {
                                soBundle = soBundle.copy(recordFormat = it)
                            },
                        )
                    }
                    SwitchPreference(
                        title = stringResource(R.string.scrcpyopt_kill_adb_on_close),
                        modifier =
                            searchAnchorModifier(
                                searchRequester("kill_adb_on_close"),
                                searchState.highlightedEntryId == "kill_adb_on_close",
                            ),
                        summary = "--kill-adb-on-close",
                        checked = soBundle.killAdbOnClose,
                        onCheckedChange = {
                            soBundle = soBundle.copy(killAdbOnClose = it)
                        },
                    )
                }
            }

            item(key = ScrcpyOptionsSection.Codecs.name) {
                Card {
                    GlassDropdownPreference(
                        backdrop = LocalPageBackdrop.current,
                        title = stringResource(R.string.scrcpyopt_audio_codec),
                        modifier =
                            searchAnchorModifier(
                                searchRequester("audio_codec"),
                                searchState.highlightedEntryId == "audio_codec",
                            ),
                        summary = "--audio-codec",
                        entry = audioCodecEntry,
                    )
                    GlassArrowSlider(
                        title = stringResource(R.string.scrcpyopt_audio_bitrate),
                        modifier =
                            searchAnchorModifier(
                                searchRequester("audio_bitrate"),
                                searchState.highlightedEntryId == "audio_bitrate",
                            ),
                        summary = "--audio-bit-rate",
                        value =
                            ScrcpyPresets.AudioBitRate.indexOfOrNearest(
                                    soBundle.audioBitRate / 1000
                                )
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
                                ?.let {
                                    soBundle = soBundle.copy(audioBitRate = it * 1000)
                                }
                        },
                    )

                    GlassDropdownPreference(
                        backdrop = LocalPageBackdrop.current,
                        title = stringResource(R.string.scrcpyopt_video_codec),
                        modifier =
                            searchAnchorModifier(
                                searchRequester("video_codec"),
                                searchState.highlightedEntryId == "video_codec",
                            ),
                        summary = "--video-codec",
                        entry = videoCodecEntry,
                    )
                    GlassArrowSlider(
                        title = stringResource(R.string.scrcpyopt_video_bitrate),
                        modifier =
                            searchAnchorModifier(
                                searchRequester("video_bitrate"),
                                searchState.highlightedEntryId == "video_bitrate",
                            ),
                        summary = "--video-bit-rate",
                        value = soBundle.videoBitRate / 1_000_000f,
                        onValueChange = { mbps ->
                            soBundle =
                                soBundle.copy(
                                    videoBitRate = (mbps * 10).roundToInt() * (1_000_000 / 10)
                                )
                        },
                        valueRange = 0f..40f,
                        steps = 400 - 1,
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
                                        soBundle.copy(
                                            videoBitRate = (parsed * 1_000_000f).roundToInt()
                                        )
                                }
                            }
                        },
                    )
                }
            }

            item(key = ScrcpyOptionsSection.VideoSource.name) {
                Card {
                    GlassDropdownPreference(
                        backdrop = LocalPageBackdrop.current,
                        title = stringResource(R.string.scrcpyopt_video_source),
                        modifier =
                            searchAnchorModifier(
                                searchRequester("video_source"),
                                searchState.highlightedEntryId == "video_source",
                            ),
                        summary = "--video-source",
                        entry = videoSourceEntry,
                    )
                    val captureOrientationEntries =
                        listOf(
                            DropdownEntry(
                                items =
                                    listOf(
                                        DropdownItem(
                                            text = captureFlipLabel,
                                            selected = captureOrientation.isMirror(),
                                            onClick = {
                                                soBundle =
                                                    soBundle.copy(
                                                        captureOrientation =
                                                            captureOrientation.ordinal xor 4
                                                    )
                                            },
                                        )
                                    )
                            ),
                            DropdownEntry(
                                items =
                                    Orientation.entries.take(4).map { direction ->
                                        DropdownItem(
                                            text = direction.string,
                                            selected =
                                                captureOrientation.getRotation() == direction,
                                            onClick = {
                                                val mirrorBit =
                                                    if (captureOrientation.isMirror()) 4 else 0
                                                soBundle =
                                                    soBundle.copy(
                                                        captureOrientation =
                                                            direction.ordinal or mirrorBit
                                                    )
                                            },
                                        )
                                    }
                            ),
                        )
                    GlassDropdownPreference(
                        backdrop = LocalPageBackdrop.current,
                        title = stringResource(R.string.scrcpyopt_capture_orientation),
                        modifier =
                            searchAnchorModifier(
                                searchRequester("capture_orientation"),
                                searchState.highlightedEntryId == "capture_orientation",
                            ),
                        summary = "--capture-orientation",
                        entries = captureOrientationEntries,
                        collapseOnSelection = false,
                    )
                    AnimatedVisibility(soBundle.videoSource == "display") {
                        Column {
                            GlassDropdownWithFallback(
                                title = stringResource(R.string.scrcpyopt_display_id),
                                modifier =
                                    searchAnchorModifier(
                                        searchRequester("display_id"),
                                        searchState.highlightedEntryId == "display_id",
                                    ),
                                summary = "--display-id",
                                entry = displayEntry,
                                selectedIndex = displayDropdownIndex,
                                dataLoaded = displays.isNotEmpty(),
                                dataLoading = refreshBusy,
                                overrideEndActionValue = displayOverrideEndActionValue,
                                onExpandedChange = { expanded ->
                                    if (expanded && displays.isEmpty()) {
                                        scope.launch {
                                            AppRuntime.snackbar(R.string.text_fetching)
                                            try {
                                                withContext(Dispatchers.IO) {
                                                    scrcpy.listings.getDisplays(
                                                        forceRefresh = false
                                                    )
                                                }
                                                AppRuntime.snackbar(R.string.text_fetch_success)
                                            } catch (e: Exception) {
                                                AppRuntime.snackbar(
                                                    R.string.text_fetch_failed,
                                                    e.message ?: "",
                                                )
                                            }
                                        }
                                    }
                                },
                                onSelectedIndexChange = {
                                    soBundle =
                                        soBundle.copy(
                                            displayId = if (it == 0) -1 else displays[it - 1].id
                                        )
                                },
                            )
                            GlassArrowSlider(
                                title = stringResource(R.string.scrcpyopt_min_size_alignment),
                                modifier =
                                    searchAnchorModifier(
                                        searchRequester("min_size_alignment"),
                                        searchState.highlightedEntryId == "min_size_alignment",
                                    ),
                                summary = "--min-size-alignment",
                                value = minSizeAlignmentPresetIndex.toFloat(),
                                onValueChange = {
                                    val idx =
                                        it.roundToInt()
                                            .coerceIn(0, ScrcpyPresets.MinSizeAlignment.lastIndex)
                                    soBundle =
                                        soBundle.copy(
                                            minSizeAlignment = ScrcpyPresets.MinSizeAlignment[idx]
                                        )
                                },
                                valueRange = 0f..ScrcpyPresets.MinSizeAlignment.lastIndex.toFloat(),
                                steps = (ScrcpyPresets.MinSizeAlignment.size - 2).coerceAtLeast(0),
                                showKeyPoints = true,
                                keyPoints =
                                    ScrcpyPresets.MinSizeAlignment.indices.map { it.toFloat() },
                                displayText = soBundle.minSizeAlignment.toString(),
                                inputInitialValue =
                                    soBundle.minSizeAlignment.takeIf { it != 1 }?.toString() ?: "",
                                inputFilter = { it.filter(Char::isDigit) },
                                inputValueRange = 1f..16f,
                                onInputConfirm = { raw ->
                                    val parsed = raw.toIntOrNull() ?: return@GlassArrowSlider
                                    if (parsed and (parsed - 1) != 0) {
                                        AppRuntime.snackbar(
                                            R.string.scrcpyopt_min_size_alignment_invalid
                                        )
                                        return@GlassArrowSlider
                                    }
                                    soBundle = soBundle.copy(minSizeAlignment = parsed)
                                },
                            )
                            GlassArrowSlider(
                                title = stringResource(R.string.scrcpyopt_max_size),
                                modifier =
                                    searchAnchorModifier(
                                        searchRequester("max_size"),
                                        searchState.highlightedEntryId == "max_size",
                                    ),
                                summary = "--max-size",
                                value = maxSizePresetIndex.toFloat(),
                                onValueChange = {
                                    val idx =
                                        it.roundToInt().coerceIn(0, ScrcpyPresets.MaxSize.lastIndex)
                                    soBundle = soBundle.copy(maxSize = ScrcpyPresets.MaxSize[idx])
                                },
                                valueRange = 0f..ScrcpyPresets.MaxSize.lastIndex.toFloat(),
                                steps = (ScrcpyPresets.MaxSize.size - 2).coerceAtLeast(0),
                                unit = "px",
                                zeroStateText = stringResource(R.string.text_off),
                                showUnitWhenZeroState = false,
                                showKeyPoints = true,
                                keyPoints = ScrcpyPresets.MaxSize.indices.map { it.toFloat() },
                                displayText = soBundle.maxSize.toString(),
                                inputInitialValue =
                                    soBundle.maxSize.takeIf { it != 0 }?.toString() ?: "",
                                inputFilter = { it.filter(Char::isDigit) },
                                inputValueRange = 0f..UInt.MAX_VALUE.toFloat(),
                                onInputConfirm = {
                                    soBundle =
                                        soBundle.copy(maxSize = it.toIntOrNull() ?: run { 0 })
                                },
                            )
                            GlassArrowSlider(
                                title = stringResource(R.string.scrcpyopt_max_fps),
                                modifier =
                                    searchAnchorModifier(
                                        searchRequester("max_fps"),
                                        searchState.highlightedEntryId == "max_fps",
                                    ),
                                summary = "--max-fps",
                                value = maxFpsPresetIndex.toFloat(),
                                onValueChange = { value ->
                                    val idx =
                                        value
                                            .roundToInt()
                                            .coerceIn(0, ScrcpyPresets.MaxFPS.lastIndex)
                                    soBundle =
                                        soBundle.copy(
                                            maxFps =
                                                if (idx == 0) ""
                                                else ScrcpyPresets.MaxFPS[idx].toString()
                                        )
                                },
                                valueRange = 0f..ScrcpyPresets.MaxFPS.lastIndex.toFloat(),
                                steps = (ScrcpyPresets.MaxFPS.size - 2).coerceAtLeast(0),
                                unit = "fps",
                                zeroStateText = stringResource(R.string.text_off),
                                showUnitWhenZeroState = false,
                                showKeyPoints = true,
                                keyPoints = ScrcpyPresets.MaxFPS.indices.map { it.toFloat() },
                                displayText = soBundle.maxFps,
                                inputInitialValue = soBundle.maxFps,
                                inputFilter = { it.filter(Char::isDigit) },
                                inputValueRange = 0f..UShort.MAX_VALUE.toFloat(),
                                onInputConfirm = {
                                    soBundle = soBundle.copy(maxFps = it)
                                },
                            )
                        }
                    }
                    AnimatedVisibility(soBundle.videoSource == "camera") {
                        Column {
                            GlassDropdownWithFallback(
                                title = stringResource(R.string.scrcpyopt_camera_id),
                                modifier =
                                    searchAnchorModifier(
                                        searchRequester("camera_id"),
                                        searchState.highlightedEntryId == "camera_id",
                                    ),
                                summary = "--camera-id",
                                entry = cameraEntry,
                                selectedIndex = cameraDropdownIndex,
                                dataLoaded = cameras.isNotEmpty(),
                                dataLoading = refreshBusy,
                                overrideEndActionValue = cameraOverrideEndActionValue,
                                onExpandedChange = { expanded ->
                                    if (expanded && cameras.isEmpty()) {
                                        scope.launch {
                                            AppRuntime.snackbar(R.string.text_fetching)
                                            try {
                                                withContext(Dispatchers.IO) {
                                                    scrcpy.listings.getCameras(forceRefresh = false)
                                                }
                                                AppRuntime.snackbar(R.string.text_fetch_success)
                                            } catch (e: Exception) {
                                                AppRuntime.snackbar(
                                                    R.string.text_fetch_failed,
                                                    e.message ?: "",
                                                )
                                            }
                                        }
                                    }
                                },
                                onSelectedIndexChange = {
                                    soBundle =
                                        soBundle.copy(
                                            cameraId = if (it == 0) "" else cameras[it - 1].id
                                        )
                                },
                            )
                            GlassDropdownPreference(
                                backdrop = LocalPageBackdrop.current,
                                title = stringResource(R.string.scrcpyopt_camera_facing),
                                modifier =
                                    searchAnchorModifier(
                                        searchRequester("camera_facing"),
                                        searchState.highlightedEntryId == "camera_facing",
                                    ),
                                summary = "--camera-facing",
                                entry = cameraFacingEntry,
                            )
                            GlassDropdownWithFallback(
                                title = stringResource(R.string.scrcpyopt_camera_size),
                                modifier =
                                    searchAnchorModifier(
                                        searchRequester("camera_size"),
                                        searchState.highlightedEntryId == "camera_size",
                                    ),
                                summary = "--camera-size",
                                entry = cameraSizeEntry,
                                selectedIndex = cameraSizeDropdownIndex,
                                dataLoaded = cameraSizes.isNotEmpty(),
                                dataLoading = refreshBusy,
                                overrideEndActionValue = cameraSizeOverrideEndActionValue,
                                onExpandedChange = { expanded ->
                                    if (expanded && cameraSizes.isEmpty()) {
                                        scope.launch {
                                            AppRuntime.snackbar(R.string.text_fetching)
                                            try {
                                                withContext(Dispatchers.IO) {
                                                    scrcpy.listings.getCameraSizes(
                                                        forceRefresh = false
                                                    )
                                                }
                                                AppRuntime.snackbar(R.string.text_fetch_success)
                                            } catch (e: Exception) {
                                                AppRuntime.snackbar(
                                                    R.string.text_fetch_failed,
                                                    e.message ?: "",
                                                )
                                            }
                                        }
                                    }
                                },
                                onSelectedIndexChange = {
                                    when (it) {
                                        0 -> {
                                            // "自动"
                                            soBundle =
                                                soBundle.copy(
                                                    cameraSize = "",
                                                    cameraSizeUseCustom = false,
                                                )
                                            cameraSizeCustomInput = ""
                                        }

                                        1 -> {
                                            // "自定义" - 进入自定义输入模式
                                            soBundle = soBundle.copy(cameraSizeUseCustom = true)
                                            cameraSizeCustomInput = ""
                                        }

                                        else -> {
                                            // 选择列表中的实际分辨率
                                            val selectedCameraSize = cameraSizes[it - 2]
                                            soBundle =
                                                soBundle.copy(
                                                    cameraSize = selectedCameraSize,
                                                    cameraSizeUseCustom = false,
                                                )
                                            cameraSizeCustomInput = ""
                                        }
                                    }
                                },
                            )
                            // 只在选择"自定义"时显示输入框
                            AnimatedVisibility(soBundle.cameraSizeUseCustom) {
                                SuperTextField(
                                    value = cameraSizeCustomInput,
                                    onValueChange = { cameraSizeCustomInput = it },
                                    onFocusLost = {
                                        soBundle =
                                            if (cameraSizeCustomInput in cameraSizes) {
                                                // 输入的值存在于列表中, 取消自定义输入
                                                soBundle.copy(
                                                    cameraSize = cameraSizeCustomInput,
                                                    cameraSizeUseCustom = false,
                                                )
                                            } else {
                                                soBundle.copy(
                                                    cameraSizeCustom = cameraSizeCustomInput
                                                )
                                            }
                                    },
                                    label = "--camera-size",
                                    useLabelAsPlaceholder = true,
                                    singleLine = true,
                                    modifier =
                                        Modifier.fillMaxWidth().padding(all = UiSpacing.Large),
                                )
                            }
                            SuperTextField(
                                value = cameraArInput,
                                onValueChange = { cameraArInput = it },
                                onFocusLost = {
                                    soBundle = soBundle.copy(cameraAr = cameraArInput)
                                },
                                label = "--camera-ar",
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().padding(all = UiSpacing.Large),
                            )
                            SuperTextField(
                                value = cameraZoomInput,
                                onValueChange = { cameraZoomInput = it },
                                onFocusLost = {
                                    soBundle = soBundle.copy(cameraZoom = cameraZoomInput)
                                },
                                label = "--camera-zoom",
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().padding(all = UiSpacing.Large),
                            )
                            GlassArrowSlider(
                                title = stringResource(R.string.scrcpyopt_camera_fps),
                                modifier =
                                    searchAnchorModifier(
                                        searchRequester("camera_fps"),
                                        searchState.highlightedEntryId == "camera_fps",
                                    ),
                                summary = "--camera-fps",
                                value = cameraFpsPresetIndex.toFloat(),
                                onValueChange = { value ->
                                    val idx =
                                        value
                                            .roundToInt()
                                            .coerceIn(0, ScrcpyPresets.CameraFps.lastIndex)
                                    soBundle =
                                        soBundle.copy(cameraFps = ScrcpyPresets.CameraFps[idx])
                                },
                                valueRange = 0f..ScrcpyPresets.CameraFps.lastIndex.toFloat(),
                                steps = (ScrcpyPresets.CameraFps.size - 2).coerceAtLeast(0),
                                unit = "fps",
                                zeroStateText = stringResource(R.string.text_default),
                                showKeyPoints = true,
                                keyPoints = ScrcpyPresets.CameraFps.indices.map { it.toFloat() },
                                displayText = soBundle.cameraFps.toString(),
                                inputInitialValue =
                                    if (soBundle.cameraFps <= 0) ""
                                    else soBundle.cameraFps.toString(),
                                inputFilter = { it.filter(Char::isDigit) },
                                inputValueRange = 0f..UShort.MAX_VALUE.toFloat(),
                                onInputConfirm = {
                                    soBundle =
                                        soBundle.copy(cameraFps = it.toIntOrNull() ?: run { 0 })
                                },
                            )
                            SwitchPreference(
                                title = stringResource(R.string.scrcpyopt_camera_high_speed),
                                modifier =
                                    searchAnchorModifier(
                                        searchRequester("camera_high_speed"),
                                        searchState.highlightedEntryId == "camera_high_speed",
                                    ),
                                summary = "--camera-high-speed",
                                checked = soBundle.cameraHighSpeed,
                                onCheckedChange = {
                                    soBundle = soBundle.copy(cameraHighSpeed = it)
                                },
                            )
                            SwitchPreference(
                                title = stringResource(R.string.scrcpyopt_camera_torch),
                                modifier =
                                    searchAnchorModifier(
                                        searchRequester("camera_torch"),
                                        searchState.highlightedEntryId == "camera_torch",
                                    ),
                                summary = "--camera-torch",
                                checked = soBundle.cameraTorch,
                                onCheckedChange = {
                                    soBundle = soBundle.copy(cameraTorch = it)
                                },
                            )
                        }
                    }
                }
            }

            item(key = ScrcpyOptionsSection.AudioSource.name) {
                Card {
                    GlassDropdownPreference(
                        backdrop = LocalPageBackdrop.current,
                        title = stringResource(R.string.scrcpyopt_audio_source),
                        modifier =
                            searchAnchorModifier(
                                searchRequester("audio_source"),
                                searchState.highlightedEntryId == "audio_source",
                            ),
                        summary = "--audio-source",
                        entry = audioSourceEntry,
                    )
                    SwitchPreference(
                        title = stringResource(R.string.scrcpyopt_audio_dup),
                        modifier =
                            searchAnchorModifier(
                                searchRequester("audio_dup"),
                                searchState.highlightedEntryId == "audio_dup",
                            ),
                        summary = "--audio-dup",
                        checked = soBundle.audioDup,
                        onCheckedChange = {
                            soBundle = soBundle.copy(audioDup = it)
                        },
                    )
                    SwitchPreference(
                        title = stringResource(R.string.scrcpyopt_require_audio),
                        modifier =
                            searchAnchorModifier(
                                searchRequester("require_audio"),
                                searchState.highlightedEntryId == "require_audio",
                            ),
                        summary = "--require-audio",
                        checked = soBundle.requireAudio,
                        onCheckedChange = {
                            soBundle = soBundle.copy(requireAudio = it)
                        },
                    )
                }
            }

            item(key = ScrcpyOptionsSection.Encoders.name) {
                Card {
                    GlassDropdownWithFallback(
                        title = stringResource(R.string.scrcpyopt_video_encoder),
                        modifier =
                            searchAnchorModifier(
                                searchRequester("video_encoder"),
                                searchState.highlightedEntryId == "video_encoder",
                            ),
                        summary = "--video-encoder",
                        entry = videoEncoderEntry,
                        selectedIndex = videoEncoderIndex,
                        dataLoaded = videoEncoders.isNotEmpty(),
                        dataLoading = refreshBusy,
                        overrideEndActionValue = videoEncoderOverrideEndActionValue,
                        onExpandedChange = { expanded ->
                            if (expanded && videoEncoders.isEmpty()) {
                                scope.launch {
                                    AppRuntime.snackbar(R.string.text_fetching)
                                    try {
                                        withContext(Dispatchers.IO) {
                                            scrcpy.listings.getEncoders(forceRefresh = false)
                                        }
                                        AppRuntime.snackbar(R.string.text_fetch_success)
                                    } catch (e: Exception) {
                                        AppRuntime.snackbar(
                                            R.string.text_fetch_failed,
                                            e.message ?: "",
                                        )
                                    }
                                }
                            }
                        },
                        onSelectedIndexChange = {
                            soBundle =
                                soBundle.copy(
                                    videoEncoder = if (it == 0) "" else videoEncoders[it - 1].id
                                )
                        },
                    )
                    SuperTextField(
                        value = videoCodecOptionsInput,
                        onValueChange = { videoCodecOptionsInput = it },
                        onFocusLost = {
                            soBundle = soBundle.copy(videoCodecOptions = videoCodecOptionsInput)
                        },
                        label = "--video-codec-options",
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().padding(all = UiSpacing.Large),
                    )
                    GlassDropdownWithFallback(
                        title = stringResource(R.string.scrcpyopt_audio_encoder),
                        modifier =
                            searchAnchorModifier(
                                searchRequester("audio_encoder"),
                                searchState.highlightedEntryId == "audio_encoder",
                            ),
                        summary = "--audio-encoder",
                        entry = audioEncoderEntry,
                        selectedIndex = audioEncoderIndex,
                        dataLoaded = audioEncoders.isNotEmpty(),
                        dataLoading = refreshBusy,
                        overrideEndActionValue = audioEncoderOverrideEndActionValue,
                        onExpandedChange = { expanded ->
                            if (expanded && audioEncoders.isEmpty()) {
                                scope.launch {
                                    AppRuntime.snackbar(R.string.text_fetching)
                                    try {
                                        withContext(Dispatchers.IO) {
                                            scrcpy.listings.getEncoders(forceRefresh = false)
                                        }
                                        AppRuntime.snackbar(R.string.text_fetch_success)
                                    } catch (e: Exception) {
                                        AppRuntime.snackbar(
                                            R.string.text_fetch_failed,
                                            e.message ?: "",
                                        )
                                    }
                                }
                            }
                        },
                        onSelectedIndexChange = {
                            soBundle =
                                soBundle.copy(
                                    audioEncoder = if (it == 0) "" else audioEncoders[it - 1].id
                                )
                        },
                    )
                    SuperTextField(
                        value = audioCodecOptionsInput,
                        onValueChange = { audioCodecOptionsInput = it },
                        onFocusLost = {
                            soBundle = soBundle.copy(audioCodecOptions = audioCodecOptionsInput)
                        },
                        label = "--audio-codec-options",
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().padding(all = UiSpacing.Large),
                    )
                }
            }

            if (soBundle.videoSource == "display")
                item(key = ScrcpyOptionsSection.DisplayExtras.name) {
                    Card {
                        GlassDropdownPreference(
                            backdrop = LocalPageBackdrop.current,
                            title = stringResource(R.string.scrcpyopt_ime_display_policy),
                            modifier =
                                searchAnchorModifier(
                                    searchRequester("ime_display_policy"),
                                    searchState.highlightedEntryId == "ime_display_policy",
                                ),
                            summary = "--display-ime-policy",
                            entry = displayImePolicyEntry,
                        )
                        SwitchPreference(
                            title = stringResource(R.string.scrcpyopt_no_vd_destroy_content),
                            modifier =
                                searchAnchorModifier(
                                    searchRequester("no_vd_destroy_content"),
                                    searchState.highlightedEntryId == "no_vd_destroy_content",
                                ),
                            summary = "--no-vd-destroy-content",
                            checked = !soBundle.vdDestroyContent,
                            onCheckedChange = {
                                soBundle = soBundle.copy(vdDestroyContent = !it)
                            },
                        )
                        SwitchPreference(
                            title = stringResource(R.string.scrcpyopt_no_vd_decorations),
                            modifier =
                                searchAnchorModifier(
                                    searchRequester("no_vd_decorations"),
                                    searchState.highlightedEntryId == "no_vd_decorations",
                                ),
                            summary = "--no-vd-system-decorations",
                            checked = !soBundle.vdSystemDecorations,
                            onCheckedChange = {
                                soBundle = soBundle.copy(vdSystemDecorations = !it)
                            },
                        )
                        SwitchPreference(
                            title = stringResource(R.string.scrcpyopt_no_downsize_on_error),
                            modifier =
                                searchAnchorModifier(
                                    searchRequester("no_downsize_on_error"),
                                    searchState.highlightedEntryId == "no_downsize_on_error",
                                ),
                            summary = "--no-downsize-on-error",
                            checked = !soBundle.downsizeOnError,
                            onCheckedChange = {
                                soBundle = soBundle.copy(downsizeOnError = !it)
                                if (it)
                                    AppRuntime.snackbar(
                                        R.string.scrcpyopt_no_downsize_on_error_desc
                                    )
                            },
                        )
                        SwitchPreference(
                            title = stringResource(R.string.scrcpyopt_legacy_paste),
                            modifier =
                                searchAnchorModifier(
                                    searchRequester("legacy_paste"),
                                    searchState.highlightedEntryId == "legacy_paste",
                                ),
                            summary = "--legacy-paste",
                            checked = soBundle.legacyPaste,
                            onCheckedChange = {
                                soBundle = soBundle.copy(legacyPaste = it)
                            },
                        )
                        GlassDropdownPreference(
                            backdrop = LocalPageBackdrop.current,
                            title = stringResource(R.string.scrcpyopt_key_inject_mode),
                            modifier =
                                searchAnchorModifier(
                                    searchRequester("key_inject_mode"),
                                    searchState.highlightedEntryId == "key_inject_mode",
                                ),
                            summary = keyInjectModeSummary,
                            entry = keyInjectModeEntry,
                        )
                        SwitchPreference(
                            title = stringResource(R.string.scrcpyopt_no_key_repeat),
                            modifier =
                                searchAnchorModifier(
                                    searchRequester("no_key_repeat"),
                                    searchState.highlightedEntryId == "no_key_repeat",
                                ),
                            summary = "--no-key-repeat",
                            checked = !soBundle.forwardKeyRepeat,
                            onCheckedChange = {
                                soBundle = soBundle.copy(forwardKeyRepeat = !it)
                            },
                            enabled =
                                soBundle.keyInjectMode !=
                                    ClientOptions.KeyInjectMode.PREFER_TEXT.string,
                        )
                        SwitchPreference(
                            title = stringResource(R.string.scrcpyopt_no_clipboard_autosync),
                            modifier =
                                searchAnchorModifier(
                                    searchRequester("no_clipboard_autosync"),
                                    searchState.highlightedEntryId == "no_clipboard_autosync",
                                ),
                            summary = "--no-clipboard-autosync",
                            checked = !soBundle.clipboardAutosync,
                            onCheckedChange = {
                                soBundle = soBundle.copy(clipboardAutosync = !it)
                            },
                        )
                        SwitchPreference(
                            title = stringResource(R.string.scrcpyopt_no_mouse_hover),
                            modifier =
                                searchAnchorModifier(
                                    searchRequester("no_mouse_hover"),
                                    searchState.highlightedEntryId == "no_mouse_hover",
                                ),
                            summary = "--no-mouse-hover",
                            checked = !soBundle.mouseHover,
                            onCheckedChange = {
                                soBundle = soBundle.copy(mouseHover = !it)
                            },
                        )
                        SwitchPreference(
                            title = stringResource(R.string.scrcpyopt_gamepad),
                            modifier =
                                searchAnchorModifier(
                                    searchRequester("gamepad"),
                                    searchState.highlightedEntryId == "gamepad",
                                ),
                            summary = "--gamepad=uhid",
                            checked = soBundle.gamepad,
                            onCheckedChange = {
                                soBundle = soBundle.copy(gamepad = it)
                            },
                        )
                        SwitchPreference(
                            title = stringResource(R.string.scrcpyopt_no_cleanup),
                            modifier =
                                searchAnchorModifier(
                                    searchRequester("no_cleanup"),
                                    searchState.highlightedEntryId == "no_cleanup",
                                ),
                            summary = "--no-cleanup",
                            checked = !soBundle.cleanup,
                            onCheckedChange = {
                                soBundle = soBundle.copy(cleanup = !it)
                                if (it) AppRuntime.snackbar(R.string.scrcpyopt_no_cleanup_desc)
                            },
                        )
                        SwitchPreference(
                            title = stringResource(R.string.scrcpyopt_flex_display),
                            modifier =
                                searchAnchorModifier(
                                    searchRequester("flex_display"),
                                    searchState.highlightedEntryId == "flex_display",
                                ),
                            summary = "--flex-display",
                            checked = soBundle.flexDisplay,
                            onCheckedChange = {
                                soBundle = soBundle.copy(flexDisplay = it)
                                if (it) AppRuntime.snackbar("untested")
                            },
                        )
                        SwitchPreference(
                            title =
                                stringResource(R.string.scrcpyopt_ignore_video_encoder_constraints),
                            modifier =
                                searchAnchorModifier(
                                    searchRequester("ignore_video_encoder_constraints"),
                                    searchState.highlightedEntryId ==
                                        "ignore_video_encoder_constraints",
                                ),
                            summary = "--ignore-video-encoder-constraints",
                            checked = soBundle.ignoreVideoEncoderConstraints,
                            onCheckedChange = {
                                soBundle = soBundle.copy(ignoreVideoEncoderConstraints = it)
                            },
                        )
                    }
                }

            if (soBundle.videoSource == "display")
                item(key = ScrcpyOptionsSection.StartApp.name) {
                    Card {
                        GlassDropdownWithFallback(
                            title = stringResource(R.string.scrcpyopt_start_app),
                            modifier =
                                searchAnchorModifier(
                                    searchRequester("start_app"),
                                    searchState.highlightedEntryId == "start_app",
                                ),
                            summary = "--start-app",
                            entry = appEntry,
                            selectedIndex = appDropdownIndex,
                            dataLoaded = apps.isNotEmpty(),
                            dataLoading = refreshBusy,
                            overrideEndActionValue = startAppOverrideEndActionValue,
                            onExpandedChange = { expanded ->
                                if (expanded && apps.isEmpty()) {
                                    scope.launch {
                                        AppRuntime.snackbar(R.string.text_fetching)
                                        try {
                                            withContext(Dispatchers.IO) {
                                                scrcpy.listings.getApps(forceRefresh = false)
                                            }
                                            AppRuntime.snackbar(R.string.text_fetch_success)
                                        } catch (e: Exception) {
                                            AppRuntime.snackbar(
                                                R.string.text_fetch_failed,
                                                e.message ?: "",
                                            )
                                        }
                                    }
                                }
                            },
                            onSelectedIndexChange = {
                                when (it) {
                                    0 -> {
                                        soBundle =
                                            soBundle.copy(
                                                startApp = "",
                                                startAppUseCustom = false,
                                            )
                                        startAppCustomInput = ""
                                    }

                                    1 -> {
                                        soBundle = soBundle.copy(startAppUseCustom = true)
                                        startAppCustomInput = ""
                                    }

                                    else -> {
                                        val selectedApp = apps[it - 2]
                                        soBundle =
                                            soBundle.copy(
                                                startApp = selectedApp.packageName,
                                                startAppUseCustom = false,
                                            )
                                        startAppCustomInput = ""
                                    }
                                }
                            },
                        )
                        AnimatedVisibility(soBundle.startAppUseCustom) {
                            SuperTextField(
                                value = startAppCustomInput,
                                onValueChange = { startAppCustomInput = it },
                                onFocusLost = {
                                    soBundle =
                                        if (startAppCustomInput in apps.map { it.packageName }) {
                                            soBundle.copy(
                                                startApp = startAppCustomInput,
                                                startAppUseCustom = false,
                                            )
                                        } else {
                                            soBundle.copy(startAppCustom = startAppCustomInput)
                                        }
                                },
                                label = "--start-app",
                                useLabelAsPlaceholder = true,
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().padding(all = UiSpacing.Large),
                            )
                        }
                    }
                }

            if (soBundle.videoSource == "display")
                item(key = ScrcpyOptionsSection.NewDisplay.name) {
                    Card {
                        Column(
                            modifier = Modifier.padding(vertical = UiSpacing.Large),
                            verticalArrangement = Arrangement.spacedBy(UiSpacing.ContentVertical),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = UiSpacing.Large),
                                verticalArrangement = Arrangement.spacedBy(UiSpacing.Medium),
                            ) {
                                Text(
                                    text = "--new-display",
                                    fontWeight = FontWeight.Medium,
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement =
                                        Arrangement.spacedBy(UiSpacing.ContentHorizontal),
                                ) {
                                    SuperTextField(
                                        label = "width",
                                        value = newDisplayWidthInput,
                                        onValueChange = { newDisplayWidthInput = it },
                                        onFocusLost = {
                                            soBundle =
                                                soBundle.copy(
                                                    newDisplay =
                                                        NewDisplay.parseFrom(
                                                                newDisplayWidthInput,
                                                                newDisplayHeightInput,
                                                                newDisplayDpiInput,
                                                            )
                                                            .toString()
                                                )
                                        },
                                        singleLine = true,
                                        keyboardOptions =
                                            KeyboardOptions(
                                                keyboardType = KeyboardType.Number,
                                                imeAction = ImeAction.Next,
                                            ),
                                        keyboardActions =
                                            KeyboardActions(
                                                onNext = {
                                                    focusManager.moveFocus(FocusDirection.Next)
                                                }
                                            ),
                                        modifier = Modifier.weight(1f),
                                    )
                                    SuperTextField(
                                        label = "height",
                                        value = newDisplayHeightInput,
                                        onValueChange = { newDisplayHeightInput = it },
                                        onFocusLost = {
                                            soBundle =
                                                soBundle.copy(
                                                    newDisplay =
                                                        NewDisplay.parseFrom(
                                                                newDisplayWidthInput,
                                                                newDisplayHeightInput,
                                                                newDisplayDpiInput,
                                                            )
                                                            .toString()
                                                )
                                        },
                                        singleLine = true,
                                        keyboardOptions =
                                            KeyboardOptions(
                                                keyboardType = KeyboardType.Number,
                                                imeAction = ImeAction.Next,
                                            ),
                                        keyboardActions =
                                            KeyboardActions(
                                                onNext = {
                                                    focusManager.moveFocus(FocusDirection.Next)
                                                }
                                            ),
                                        modifier = Modifier.weight(1f),
                                    )
                                    SuperTextField(
                                        label = "dpi",
                                        value = newDisplayDpiInput,
                                        onValueChange = { newDisplayDpiInput = it },
                                        onFocusLost = {
                                            soBundle =
                                                soBundle.copy(
                                                    newDisplay =
                                                        NewDisplay.parseFrom(
                                                                newDisplayWidthInput,
                                                                newDisplayHeightInput,
                                                                newDisplayDpiInput,
                                                            )
                                                            .toString()
                                                )
                                        },
                                        singleLine = true,
                                        keyboardOptions =
                                            KeyboardOptions(
                                                keyboardType = KeyboardType.Number,
                                                imeAction = ImeAction.Done,
                                            ),
                                        keyboardActions =
                                            KeyboardActions(onDone = { focusManager.clearFocus() }),
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                            BoxWithConstraints(
                                modifier =
                                    Modifier.fillMaxWidth().padding(horizontal = UiSpacing.Large)
                            ) {
                                val gap = UiSpacing.ContentHorizontal
                                val inputWidth = (maxWidth - gap * 2) / 3
                                val trailingButtonWidth = inputWidth * 2 + gap
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(gap),
                                ) {
                                    TextButton(
                                        text = stringResource(R.string.cd_clear),
                                        onClick = {
                                            newDisplayWidthInput = ""
                                            newDisplayHeightInput = ""
                                            newDisplayDpiInput = ""
                                            soBundle = soBundle.copy(newDisplay = "")
                                        },
                                        modifier = Modifier.width(inputWidth),
                                        enabled = !newDisplayAllBlank,
                                    )
                                    TextButton(
                                        text =
                                            stringResource(
                                                if (newDisplayWidthBlank || newDisplayHeightBlank)
                                                    R.string.scrcpyopt_native
                                                else R.string.button_swap
                                            ),
                                        onClick = {
                                            if (newDisplayWidthBlank || newDisplayHeightBlank) {
                                                val metrics = resources.displayMetrics
                                                newDisplayWidthInput =
                                                    metrics.widthPixels.toString()
                                                newDisplayHeightInput =
                                                    metrics.heightPixels.toString()
                                                newDisplayDpiInput =
                                                    metrics.densityDpi
                                                        .takeIf { it > 0 }
                                                        ?.toString()
                                                        .orEmpty()
                                            } else {
                                                val currentWidth = newDisplayWidthInput.trim()
                                                val currentHeight = newDisplayHeightInput.trim()
                                                newDisplayWidthInput = currentHeight
                                                newDisplayHeightInput = currentWidth
                                            }
                                            soBundle =
                                                soBundle.copy(
                                                    newDisplay =
                                                        NewDisplay.parseFrom(
                                                                newDisplayWidthInput,
                                                                newDisplayHeightInput,
                                                                newDisplayDpiInput,
                                                            )
                                                            .toString()
                                                )
                                        },
                                        modifier = Modifier.width(trailingButtonWidth),
                                        colors = ButtonDefaults.textButtonColorsPrimary(),
                                    )
                                }
                            }
                        }
                    }
                }

            if (soBundle.videoSource == "display")
                item(key = ScrcpyOptionsSection.Crop.name) {
                    Card {
                        Column(
                            modifier = Modifier.padding(vertical = UiSpacing.Large),
                            verticalArrangement = Arrangement.spacedBy(UiSpacing.ContentVertical),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = UiSpacing.Large),
                                verticalArrangement = Arrangement.spacedBy(UiSpacing.Medium),
                            ) {
                                Text(
                                    text = "--crop",
                                    fontWeight = FontWeight.Medium,
                                )
                                Column(
                                    verticalArrangement =
                                        Arrangement.spacedBy(UiSpacing.ContentHorizontal)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement =
                                            Arrangement.spacedBy(UiSpacing.ContentHorizontal),
                                    ) {
                                        SuperTextField(
                                            label = "width",
                                            value = cropWidthInput,
                                            onValueChange = { cropWidthInput = it },
                                            onFocusLost = {
                                                soBundle =
                                                    soBundle.copy(
                                                        crop =
                                                            Crop.parseFrom(
                                                                    cropWidthInput,
                                                                    cropHeightInput,
                                                                    cropXInput,
                                                                    cropYInput,
                                                                )
                                                                .toString()
                                                    )
                                            },
                                            singleLine = true,
                                            keyboardOptions =
                                                KeyboardOptions(
                                                    keyboardType = KeyboardType.Number,
                                                    imeAction = ImeAction.Next,
                                                ),
                                            keyboardActions =
                                                KeyboardActions(
                                                    onNext = {
                                                        focusManager.moveFocus(FocusDirection.Next)
                                                    }
                                                ),
                                            modifier = Modifier.weight(1f),
                                        )
                                        SuperTextField(
                                            label = "height",
                                            value = cropHeightInput,
                                            onValueChange = { cropHeightInput = it },
                                            onFocusLost = {
                                                soBundle =
                                                    soBundle.copy(
                                                        crop =
                                                            Crop.parseFrom(
                                                                    cropWidthInput,
                                                                    cropHeightInput,
                                                                    cropXInput,
                                                                    cropYInput,
                                                                )
                                                                .toString()
                                                    )
                                            },
                                            singleLine = true,
                                            keyboardOptions =
                                                KeyboardOptions(
                                                    keyboardType = KeyboardType.Number,
                                                    imeAction = ImeAction.Next,
                                                ),
                                            keyboardActions =
                                                KeyboardActions(
                                                    onNext = {
                                                        focusManager.moveFocus(FocusDirection.Next)
                                                    }
                                                ),
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement =
                                            Arrangement.spacedBy(UiSpacing.ContentHorizontal),
                                    ) {
                                        SuperTextField(
                                            label = "x",
                                            value = cropXInput,
                                            onValueChange = { cropXInput = it },
                                            onFocusLost = {
                                                soBundle =
                                                    soBundle.copy(
                                                        crop =
                                                            Crop.parseFrom(
                                                                    cropWidthInput,
                                                                    cropHeightInput,
                                                                    cropXInput,
                                                                    cropYInput,
                                                                )
                                                                .toString()
                                                    )
                                            },
                                            singleLine = true,
                                            keyboardOptions =
                                                KeyboardOptions(
                                                    keyboardType = KeyboardType.Number,
                                                    imeAction = ImeAction.Next,
                                                ),
                                            keyboardActions =
                                                KeyboardActions(
                                                    onNext = {
                                                        focusManager.moveFocus(FocusDirection.Next)
                                                    }
                                                ),
                                            modifier = Modifier.weight(1f),
                                        )
                                        SuperTextField(
                                            label = "y",
                                            value = cropYInput,
                                            onValueChange = { cropYInput = it },
                                            onFocusLost = {
                                                soBundle =
                                                    soBundle.copy(
                                                        crop =
                                                            Crop.parseFrom(
                                                                    cropWidthInput,
                                                                    cropHeightInput,
                                                                    cropXInput,
                                                                    cropYInput,
                                                                )
                                                                .toString()
                                                    )
                                            },
                                            singleLine = true,
                                            keyboardOptions =
                                                KeyboardOptions(
                                                    keyboardType = KeyboardType.Number,
                                                    imeAction = ImeAction.Done,
                                                ),
                                            keyboardActions =
                                                KeyboardActions(
                                                    onDone = { focusManager.clearFocus() }
                                                ),
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

            item(key = ScrcpyOptionsSection.LogLevel.name) {
                Card {
                    GlassDropdownPreference(
                        backdrop = LocalPageBackdrop.current,
                        title = stringResource(R.string.scrcpyopt_log_level),
                        modifier =
                            searchAnchorModifier(
                                searchRequester("log_level"),
                                searchState.highlightedEntryId == "log_level",
                            ),
                        summary = "--verbosity",
                        entry = logLevelEntry,
                    )
                }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            taskScope.launch {
                onSaveBundleForProfile(
                    selectedProfileIdLatest,
                    soBundleLatest.commitDrafts(draftSnapshotState.value),
                )
            }
        }
    }
}

private data class OptionDraftSnapshot(
    val videoSource: String,
    val cameraSizeCustom: String,
    val cameraSizeUseCustom: Boolean,
    val cameraSizes: List<String>,
    val cameraAr: String,
    val cameraZoom: String,
    val videoCodecOptions: String,
    val audioCodecOptions: String,
    val startAppCustom: String,
    val startAppUseCustom: Boolean,
    val appPackages: List<String>,
    val newDisplayWidth: String,
    val newDisplayHeight: String,
    val newDisplayDpi: String,
    val cropWidth: String,
    val cropHeight: String,
    val cropX: String,
    val cropY: String,
)

private fun ScrcpyOptions.Bundle.commitDrafts(snapshot: OptionDraftSnapshot): ScrcpyOptions.Bundle {
    var next = this
    if (snapshot.videoSource == "camera") {
        if (snapshot.cameraSizeUseCustom) {
            next =
                if (snapshot.cameraSizeCustom in snapshot.cameraSizes) {
                    next.copy(
                        cameraSize = snapshot.cameraSizeCustom,
                        cameraSizeUseCustom = false,
                    )
                } else {
                    next.copy(cameraSizeCustom = snapshot.cameraSizeCustom)
                }
        }
        next =
            next.copy(
                cameraAr = snapshot.cameraAr,
                cameraZoom = snapshot.cameraZoom,
            )
    }
    next =
        next.copy(
            videoCodecOptions = snapshot.videoCodecOptions,
            audioCodecOptions = snapshot.audioCodecOptions,
        )
    if (snapshot.startAppUseCustom) {
        next =
            if (snapshot.startAppCustom in snapshot.appPackages) {
                next.copy(
                    startApp = snapshot.startAppCustom,
                    startAppUseCustom = false,
                )
            } else {
                next.copy(startAppCustom = snapshot.startAppCustom)
            }
    }
    if (snapshot.videoSource == "display") {
        next =
            next.copy(
                newDisplay =
                    NewDisplay.parseFrom(
                            snapshot.newDisplayWidth,
                            snapshot.newDisplayHeight,
                            snapshot.newDisplayDpi,
                        )
                        .toString(),
                crop =
                    Crop.parseFrom(
                            snapshot.cropWidth,
                            snapshot.cropHeight,
                            snapshot.cropX,
                            snapshot.cropY,
                        )
                        .toString(),
            )
    }
    return next
}

private enum class ProfileDialogMode {
    Create,
    Rename,
}

@Composable
private fun ProfileNameDialog(
    mode: ProfileDialogMode?,
    initialInput: String,
    profiles: List<ScrcpyProfiles.Profile>,
    initialCopySourceProfileId: String?,
    onDismissRequest: () -> Unit,
    onConfirm: (String, String?) -> Unit,
) {
    if (mode == null) return

    val haptic = LocalHapticFeedback.current
    val focusManager = LocalFocusManager.current

    val textDefault = stringResource(R.string.text_default)

    var input by rememberSaveable(mode, initialInput) { mutableStateOf(initialInput) }
    var copySourceProfileId by
        rememberSaveable(mode, initialCopySourceProfileId) {
            mutableStateOf(initialCopySourceProfileId)
        }
    val copySourceEntry =
        DropdownEntry(
            buildList {
                add(
                    DropdownItem(
                        text = textDefault,
                        selected = copySourceProfileId == null,
                        onClick = { copySourceProfileId = null },
                    )
                )
                profiles.forEach { profile ->
                    add(
                        DropdownItem(
                            text = profile.name,
                            selected = profile.id == copySourceProfileId,
                            onClick = { copySourceProfileId = profile.id },
                        )
                    )
                }
            }
        )

    GlassDialog(
        show = true,
        backdrop = LocalPageBackdrop.current,
        title =
            when (mode) {
                ProfileDialogMode.Create -> stringResource(R.string.scrcpyopt_new_profile)
                ProfileDialogMode.Rename -> stringResource(R.string.scrcpyopt_rename_profile)
            },
        summary = stringResource(R.string.scrcpyopt_duplicate_name_hint),
        onDismissRequest = onDismissRequest,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(UiSpacing.ContentVertical)) {
            GlassTextField(
                value = input,
                onValueChange = { input = it },
                label = stringResource(R.string.scrcpyopt_profile_name),
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                modifier = Modifier.fillMaxWidth(),
            )
            AnimatedVisibility(mode == ProfileDialogMode.Create) {
                GlassDropdownPreference(
                    backdrop = LocalPageBackdrop.current,
                    title = stringResource(R.string.scrcpyopt_copy_from),
                    entry = copySourceEntry,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(UiSpacing.ContentHorizontal)) {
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
                        onConfirm(input, copySourceProfileId)
                    },
                    modifier = Modifier.weight(1f),
                    role = GlassDialogButtonRole.Primary,
                ) {
                    Text(
                        text = stringResource(R.string.button_confirm),
                        style = textStyles.button,
                    )
                }
            }
        }
    }
}

@Composable
private fun ManageProfilesSheet(
    show: Boolean,
    profiles: List<ScrcpyProfiles.Profile>,
    selectedProfileId: String,
    onDismissRequest: () -> Unit,
    onCreateProfile: () -> Unit,
    onRenameProfile: (String) -> Unit,
    onDeleteProfile: (String) -> Unit,
    onMoveProfile: (fromIndex: Int, toIndex: Int) -> Unit,
) {
    GlassBottomSheet(
        show = show,
        backdrop = LocalPageBackdrop.current,
        title = stringResource(R.string.scrcpyopt_manage_profiles),
        onDismissRequest = onDismissRequest,
        endAction = {
            GlassIconButton(onClick = onCreateProfile) {
                Icon(
                    imageVector = MiuixIcons.Symbol.Add.toImageVector(),
                    contentDescription = stringResource(R.string.scrcpyopt_new_profile),
                )
            }
        },
    ) {
        val textCurrent = stringResource(R.string.scrcpyopt_current_profile)
        val textRename = stringResource(R.string.scrcpyopt_rename_profile)
        val textDelete = stringResource(R.string.scrcpyopt_delete_profile)
        ReorderableList(
                itemsProvider = {
                    profiles.map { profile ->
                        ReorderableList.Item(
                            id = profile.id,
                            title = profile.name,
                            subtitle = if (profile.id == selectedProfileId) textCurrent else "",
                            onClick =
                                if (profile.id != ScrcpyOptions.GLOBAL_PROFILE_ID) {
                                    { onRenameProfile(profile.id) }
                                } else null,
                            dragEnabled = profile.id != ScrcpyOptions.GLOBAL_PROFILE_ID,
                            endActions =
                                buildList {
                                    if (profile.id != ScrcpyOptions.GLOBAL_PROFILE_ID) {
                                        add(
                                            ReorderableList.EndAction.Icon(
                                                icon = MiuixIcons.Symbol.Edit.toImageVector(),
                                                contentDescription = textRename,
                                                onClick = { onRenameProfile(profile.id) },
                                            )
                                        )
                                        add(
                                            ReorderableList.EndAction.Icon(
                                                icon = MiuixIcons.Symbol.Delete.toImageVector(),
                                                contentDescription = textDelete,
                                                onClick = { onDeleteProfile(profile.id) },
                                            )
                                        )
                                    }
                                },
                        )
                    }
                },
                onSettle = onMoveProfile,
            )
            .invoke()
        Spacer(Modifier.height(UiSpacing.SheetBottom))
    }
}

@Composable
private fun DeleteProfileDialog(
    show: Boolean,
    profileName: String,
    onDismissRequest: () -> Unit,
    onConfirm: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current

    GlassDialog(
        show = show,
        backdrop = LocalPageBackdrop.current,
        title = stringResource(R.string.scrcpyopt_delete_profile),
        summary = stringResource(R.string.scrcpyopt_delete_confirm, profileName),
        onDismissRequest = onDismissRequest,
    ) {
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
                    onConfirm()
                },
                modifier = Modifier.weight(1f),
                role = GlassDialogButtonRole.Destructive,
            ) {
                Text(
                    text = stringResource(R.string.button_delete),
                    style = textStyles.button,
                )
            }
        }
    }
}
