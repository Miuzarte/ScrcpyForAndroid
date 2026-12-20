package io.github.miuzarte.scrcpyforandroid

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import io.github.miuzarte.scrcpyforandroid.constants.UiSpacing
import io.github.miuzarte.scrcpyforandroid.i18n.LocalizedActivity
import io.github.miuzarte.scrcpyforandroid.password.*
import io.github.miuzarte.scrcpyforandroid.scaffolds.LazyColumn
import io.github.miuzarte.scrcpyforandroid.scaffolds.ReorderableList
import io.github.miuzarte.scrcpyforandroid.services.AppRuntime
import io.github.miuzarte.scrcpyforandroid.services.LocalSnackbarController
import io.github.miuzarte.scrcpyforandroid.services.SnackbarController
import io.github.miuzarte.scrcpyforandroid.storage.Settings
import io.github.miuzarte.scrcpyforandroid.storage.Storage.appSettings
import io.github.miuzarte.scrcpyforandroid.ui.*
import kotlinx.coroutines.*
import top.yukonga.miuix.kmp.basic.*
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.glass.*
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Blocklist
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.Edit
import top.yukonga.miuix.kmp.icon.symbol.Key
import top.yukonga.miuix.kmp.icon.symbol.More
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.squircle.LocalSquircleEnabled
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme
import top.yukonga.miuix.kmp.theme.MiuixTheme.textStyles

class LockscreenPasswordActivity : LocalizedActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        enableEdgeToEdge()
        PasswordRepository.refresh()
        setContent {
            val asBundle by appSettings.bundleState.collectAsState()
            val hostState = remember { SnackbarHostState() }
            val scope = rememberCoroutineScope()
            val snackbarController =
                remember(scope, hostState) {
                    SnackbarController(scope = scope, hostState = hostState)
                }
            DisposableEffect(hostState) {
                val unregister = AppRuntime.registerSnackbarHostState(hostState)
                onDispose(unregister)
            }
            val themeController =
                remember(
                    asBundle.themeBaseIndex,
                    asBundle.monet,
                    asBundle.monetSeedIndex,
                    asBundle.monetPaletteStyle,
                    asBundle.monetColorSpec,
                ) {
                    asBundle.createThemeController()
                }
            MiuixTheme(controller = themeController) {
                ApplySystemBarsAppearance(this.window)
                CompositionLocalProvider(
                    LocalEnableBlur provides asBundle.blur,
                    LocalTopAppBarStyle provides asBundle.topAppBarStyle,
                    LocalSquircleEnabled provides asBundle.squircle,
                    LocalSnackbarController provides snackbarController,
                ) {
                    LockscreenPasswordScreen(
                        activity = this,
                        hostState = hostState,
                    )
                }
            }
        }
    }

    companion object {
        fun createIntent(context: Context): Intent {
            return Intent(context, LockscreenPasswordActivity::class.java)
        }
    }
}

private enum class PasswordDialogMode {
    Create,
    Rename,
}

@Composable
private fun LockscreenPasswordScreen(
    activity: LockscreenPasswordActivity,
    hostState: SnackbarHostState,
) {
    val scope = rememberCoroutineScope()
    val taskScope = remember { CoroutineScope(SupervisorJob() + Dispatchers.IO) }
    val scrollBehavior = MiuixScrollBehavior()

    val haptic = LocalHapticFeedback.current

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

    val entries by PasswordRepository.entriesState.collectAsState()
    var pendingCreate by rememberSaveable { mutableStateOf(false) }
    var showRiskDialog by rememberSaveable { mutableStateOf(!BiometricGate.isDeviceSecure()) }
    var showDisableDialog by rememberSaveable { mutableStateOf(false) }
    var pendingDeleteId by rememberSaveable { mutableStateOf<String?>(null) }
    var dialogMode by rememberSaveable { mutableStateOf<PasswordDialogMode?>(null) }
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    var editorInitialName by rememberSaveable { mutableStateOf("") }

    DisposableEffect(Unit) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                editorInitialName = ""
            }
        }
        activity.lifecycle.addObserver(observer)
        onDispose { activity.lifecycle.removeObserver(observer) }
    }

    val textCreate = stringResource(R.string.password_authenticate_create)
    val textSubtitle = stringResource(R.string.password_authenticate_subtitle)
    LaunchedEffect(pendingCreate) {
        if (!pendingCreate) return@LaunchedEffect
        if (asBundle.passwordRequireAuth) {
            val ok =
                BiometricGate.authenticate(
                    activity = activity,
                    title = textCreate,
                    subtitle = textSubtitle,
                )
            if (!ok) {
                AppRuntime.snackbar(R.string.password_auth_failed)
                pendingCreate = false
                return@LaunchedEffect
            }
        }
        dialogMode = PasswordDialogMode.Create
        editingId = null
        editorInitialName = ""
        pendingCreate = false
    }

    val blurBackdrop = rememberBlurBackdrop(asBundle.blur)
    val blurActive = blurBackdrop != null
    var showMenu by remember { mutableStateOf(false) }
    val menuAnchor = rememberGlassPopupAnchor()
    val menuEntries =
        listOf(
            DropdownEntry(
                items =
                    listOf(
                        DropdownItem(
                            text = stringResource(R.string.password_create_new),
                            onClick = {
                                pendingCreate = true
                            },
                        )
                    )
            )
        )

    CompositionLocalProvider(LocalPageBackdrop provides blurBackdrop) {
        Box(modifier = Modifier.fillMaxSize()) {
            Scaffold(
                topBar = {
                    BlurredBar(backdrop = blurBackdrop) {
                        AdaptiveTopAppBar(
                            title = stringResource(R.string.password_autofill_title),
                            color = if (blurActive) Color.Transparent else colorScheme.surface,
                            navigationIcon = {
                                AdaptiveBackButton(
                                    onClick = {
                                        haptic.contextClick()
                                        activity.onBackPressedDispatcher.onBackPressed()
                                    },
                                    contentDescription = stringResource(R.string.cd_back),
                                )
                            },
                            actions = {
                                AdaptiveTopAppBarMenuButton(
                                    entries = menuEntries,
                                    anchor = menuAnchor,
                                    onClick = { showMenu = true },
                                    imageVector = MiuixIcons.Symbol.More.toImageVector(),
                                    contentDescription = stringResource(R.string.cd_more),
                                )
                            },
                            scrollBehavior = scrollBehavior,
                        )
                    }
                },
                snackbarHost = { SnackbarHost(hostState) },
            ) { pagePadding ->
                Box(modifier = if (blurActive) Modifier.layerBackdrop(blurBackdrop) else Modifier) {
                    LockscreenPasswordPage(
                        contentPadding = pagePadding,
                        scrollBehavior = scrollBehavior,
                        entries = entries,
                        requireAuth = asBundle.passwordRequireAuth,
                        canAuthenticate = BiometricGate.canAuthenticate(),
                        onToggleRequireAuth = { checked ->
                            if (checked) {
                                asBundle = asBundle.copy(passwordRequireAuth = true)
                            } else {
                                if (entries.any { it.cipherText != null }) {
                                    showDisableDialog = true
                                } else {
                                    asBundle = asBundle.copy(passwordRequireAuth = false)
                                }
                            }
                        },
                        onCreate = {
                            pendingCreate = true
                        },
                        onRename = { entry ->
                            dialogMode = PasswordDialogMode.Rename
                            editingId = entry.id
                            editorInitialName = entry.name
                        },
                        onDelete = { entry ->
                            pendingDeleteId = entry.id
                        },
                        onMove = { fromIndex, toIndex ->
                            val reordered =
                                entries.toMutableList().apply {
                                    add(toIndex, removeAt(fromIndex))
                                }
                            PasswordRepository.updateOrder(reordered.map { it.id })
                        },
                    )
                }

                GlassDialog(
                    show = showRiskDialog,
                    backdrop = LocalPageBackdrop.current,
                    title = stringResource(R.string.password_no_lock_screen),
                    summary = stringResource(R.string.password_no_lock_screen_warn),
                    onDismissRequest = activity::finish,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(UiSpacing.ContentHorizontal),
                    ) {
                        GlassDialogButton(
                            onClick = {
                                haptic.contextClick()
                                activity.finish()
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
                                showRiskDialog = false
                            },
                            modifier = Modifier.weight(1f),
                            role = GlassDialogButtonRole.Primary,
                        ) {
                            Text(
                                text = stringResource(R.string.password_agree),
                                style = textStyles.button,
                            )
                        }
                    }
                }

                GlassDialog(
                    show = showDisableDialog,
                    backdrop = LocalPageBackdrop.current,
                    title = stringResource(R.string.password_auth_lost_warn),
                    summary = stringResource(R.string.password_auth_lost_detail),
                    onDismissRequest = { showDisableDialog = false },
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(UiSpacing.ContentHorizontal),
                    ) {
                        GlassDialogButton(
                            onClick = {
                                haptic.contextClick()
                                showDisableDialog = false
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                text = stringResource(R.string.button_cancel),
                                style = textStyles.button,
                            )
                        }
                        val textAuthToDisable = stringResource(R.string.password_auth_to_disable)
                        val textAuthSubtitle = stringResource(R.string.password_auth_subtitle)
                        GlassDialogButton(
                            onClick = {
                                haptic.confirm()
                                scope.launch {
                                    if (entries.any { it.cipherText != null }) {
                                        val ok =
                                            BiometricGate.authenticate(
                                                activity = activity,
                                                title = textAuthToDisable,
                                                subtitle = textAuthSubtitle,
                                            )
                                        if (!ok) {
                                            AppRuntime.snackbar(R.string.password_auth_failed)
                                            showDisableDialog = false
                                            return@launch
                                        }
                                    }
                                    asBundle = asBundle.copy(passwordRequireAuth = false)
                                    entries.forEach { entry ->
                                        PasswordRepository.update(
                                            entry.copy(
                                                cipherText = entry.cipherText?.copyOf(),
                                                createdWithAuth =
                                                    entry.createdWithAuth.takeIf {
                                                        it !=
                                                            PasswordCreatedState
                                                                .AuthenticatedCreated
                                                    }
                                                        ?: PasswordCreatedState
                                                            .AuthenticatedCreatedModified,
                                            )
                                        )
                                    }
                                    showDisableDialog = false
                                }
                            },
                            modifier = Modifier.weight(1f),
                            role = GlassDialogButtonRole.Primary,
                        ) {
                            Text(
                                text = stringResource(R.string.password_continue_disable),
                                style = textStyles.button,
                            )
                        }
                    }
                }

                pendingDeleteId?.let { deleteId ->
                    val target = entries.firstOrNull { it.id == deleteId }
                    if (target != null) {
                        GlassDialog(
                            show = true,
                            backdrop = LocalPageBackdrop.current,
                            title = stringResource(R.string.password_delete_confirm),
                            summary = stringResource(R.string.password_delete_msg, target.name),
                            onDismissRequest = { pendingDeleteId = null },
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement =
                                    Arrangement.spacedBy(UiSpacing.ContentHorizontal),
                            ) {
                                GlassDialogButton(
                                    onClick = {
                                        haptic.contextClick()
                                        pendingDeleteId = null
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
                                        PasswordRepository.delete(target.id)
                                        pendingDeleteId = null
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
                }

                val textDefaultName =
                    stringResource(R.string.password_default_name, entries.size + 1)
                PasswordEditorSheet(
                    show = dialogMode != null,
                    mode = dialogMode ?: PasswordDialogMode.Create,
                    initialName = editorInitialName,
                    onDismissRequest = {
                        dialogMode = null
                        editingId = null
                        editorInitialName = ""
                    },
                    onConfirm = { nameInput, passwordInput ->
                        val sanitizedName = PasswordSanitizer.filterName(nameInput)
                        val resolvedName = sanitizedName.ifBlank { textDefaultName }
                        when (dialogMode) {
                            PasswordDialogMode.Create -> {
                                val sanitizedPassword =
                                    PasswordSanitizer.filterPassword(passwordInput)
                                val passwordChars = sanitizedPassword.toCharArray()
                                if (passwordChars.isEmpty()) {
                                    AppRuntime.snackbar(R.string.password_cannot_be_empty)
                                    return@PasswordEditorSheet
                                }
                                PasswordRepository.create(
                                    name = resolvedName,
                                    cipherText = passwordChars,
                                    createdWithAuth =
                                        if (asBundle.passwordRequireAuth)
                                            PasswordCreatedState.AuthenticatedCreated
                                        else PasswordCreatedState.UnauthenticatedCreated,
                                )
                            }

                            PasswordDialogMode.Rename -> {
                                val targetId = editingId ?: return@PasswordEditorSheet
                                PasswordRepository.rename(targetId, resolvedName)
                            }

                            null -> return@PasswordEditorSheet
                        }

                        dialogMode = null
                        editingId = null
                        editorInitialName = ""
                    },
                )
            }
            AdaptiveTopAppBarMenuHost(
                show = showMenu,
                onDismissRequest = { showMenu = false },
                anchor = menuAnchor,
                entries = menuEntries,
                imageVector = MiuixIcons.Symbol.More.toImageVector(),
                contentDescription = stringResource(R.string.cd_more),
                backdrop = blurBackdrop,
            )
        }
    }
}

@Composable
private fun LockscreenPasswordPage(
    contentPadding: PaddingValues,
    scrollBehavior: ScrollBehavior,
    entries: List<PasswordEntry>,
    requireAuth: Boolean,
    canAuthenticate: Boolean,
    onToggleRequireAuth: (Boolean) -> Unit,
    onCreate: () -> Unit,
    onRename: (PasswordEntry) -> Unit,
    onDelete: (PasswordEntry) -> Unit,
    onMove: (Int, Int) -> Unit,
) {
    val haptic = LocalHapticFeedback.current

    LazyColumn(
        contentPadding = contentPadding,
        scrollBehavior = scrollBehavior,
        bottomInnerPadding = UiSpacing.PageBottom,
    ) {
        item {
            Card {
                SwitchPreference(
                    title = stringResource(R.string.password_require_auth),
                    summary =
                        stringResource(
                            if (canAuthenticate) R.string.password_require_auth_detail
                            else R.string.password_no_auth_capability
                        ),
                    checked = requireAuth,
                    enabled = canAuthenticate || requireAuth,
                    onCheckedChange = onToggleRequireAuth,
                )
            }
        }

        item { Spacer(Modifier.height(UiSpacing.Medium)) }

        if (entries.isEmpty())
            item {
                Card {
                    ArrowPreference(
                        title = stringResource(R.string.password_create_new),
                        summary = stringResource(R.string.password_or_menu_hint),
                        onClick = {
                            haptic.contextClick()
                            onCreate()
                        },
                    )
                }
            }
        else
            item {
                val textInvalidated = stringResource(R.string.password_status_invalidated)
                val textAuthenticated = stringResource(R.string.password_status_authenticated)
                val textUnauthenticated = stringResource(R.string.password_status_unauthenticated)
                val textBurned = stringResource(R.string.password_status_burned)
                val textEdit = stringResource(R.string.cd_edit)
                val textConfirm = stringResource(R.string.password_delete_confirm)
                ReorderableList(
                        itemsProvider = {
                            entries.map { entry ->
                                ReorderableList.Item(
                                    id = entry.id,
                                    icon =
                                        if (entry.cipherText == null)
                                            MiuixIcons.Symbol.Blocklist.toImageVector()
                                        else MiuixIcons.Symbol.Key.toImageVector(),
                                    title = entry.name,
                                    subtitle =
                                        if (entry.cipherText == null) textInvalidated
                                        else
                                            when (entry.createdWithAuth) {
                                                PasswordCreatedState.AuthenticatedCreated ->
                                                    textAuthenticated
                                                PasswordCreatedState.UnauthenticatedCreated ->
                                                    textUnauthenticated
                                                PasswordCreatedState.AuthenticatedCreatedModified ->
                                                    textBurned
                                            },
                                    onClick = {
                                        haptic.contextClick()
                                        if (entry.cipherText != null) onRename(entry)
                                    },
                                    endActions =
                                        listOf(
                                            ReorderableList.EndAction.Icon(
                                                icon = MiuixIcons.Symbol.Edit.toImageVector(),
                                                contentDescription = textEdit,
                                                onClick = {
                                                    haptic.contextClick()
                                                    if (entry.cipherText != null) onRename(entry)
                                                },
                                            ),
                                            ReorderableList.EndAction.Icon(
                                                icon = MiuixIcons.Symbol.Delete.toImageVector(),
                                                contentDescription = textConfirm,
                                                onClick = {
                                                    haptic.contextClick()
                                                    onDelete(entry)
                                                },
                                            ),
                                        ),
                                )
                            }
                        },
                        onSettle = onMove,
                    )
                    .invoke()
            }

        item {
            Text(
                text = stringResource(R.string.password_disclaimer),
                fontSize = textStyles.body2.fontSize,
                color = colorScheme.onSurfaceVariantSummary,
                modifier =
                    Modifier.fillMaxWidth()
                        .padding(top = UiSpacing.Large)
                        .padding(horizontal = UiSpacing.Large),
            )
        }
    }
}

@Composable
private fun PasswordEditorSheet(
    show: Boolean,
    mode: PasswordDialogMode,
    initialName: String,
    onDismissRequest: () -> Unit,
    onConfirm: (String, String) -> Unit,
) {
    val haptic = LocalHapticFeedback.current

    val focusManager = LocalFocusManager.current
    var nameBuffer by rememberSaveable(mode, show, initialName) { mutableStateOf(initialName) }
    var passwordBuffer by rememberSaveable(mode, show) { mutableStateOf("") }

    GlassBottomSheet(
        show = show,
        backdrop = LocalPageBackdrop.current,
        title =
            stringResource(
                if (mode == PasswordDialogMode.Create) R.string.password_create_new
                else R.string.password_rename
            ),
        onDismissRequest = onDismissRequest,
        startAction = {
            GlassIconButton(
                onClick = {
                    haptic.contextClick()
                    onDismissRequest()
                }
            ) {
                Icon(
                    imageVector = MiuixIcons.Symbol.Close1.toImageVector(),
                    contentDescription = stringResource(R.string.cd_close),
                )
            }
        },
        endAction = {
            GlassIconButton(
                onClick = {
                    haptic.contextClick()
                    onConfirm(nameBuffer, passwordBuffer)
                }
            ) {
                Icon(
                    imageVector = MiuixIcons.Symbol.Ok.toImageVector(),
                    contentDescription = stringResource(R.string.cd_save),
                )
            }
        },
    ) {
        Column(
            modifier = Modifier.padding(vertical = UiSpacing.Large),
            verticalArrangement = Arrangement.spacedBy(UiSpacing.ContentVertical),
        ) {
            GlassTextField(
                value = nameBuffer,
                onValueChange = { nameBuffer = it },
                label = stringResource(R.string.label_name),
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth().padding(horizontal = UiSpacing.Large),
            )
            AnimatedVisibility(mode == PasswordDialogMode.Create) {
                GlassTextField(
                    value = passwordBuffer,
                    onValueChange = { passwordBuffer = it },
                    label = stringResource(R.string.password_lockscreen_label),
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions =
                        KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            autoCorrectEnabled = false,
                            imeAction = ImeAction.Done,
                        ),
                    keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = UiSpacing.Large),
                )
            }
            Spacer(Modifier.height(UiSpacing.SheetBottom))
        }
    }
}
