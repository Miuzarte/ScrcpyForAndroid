package io.github.miuzarte.scrcpyforandroid.pages

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.miuzarte.scrcpyforandroid.R
import io.github.miuzarte.scrcpyforandroid.constants.UiSpacing
import io.github.miuzarte.scrcpyforandroid.scaffolds.GlassTextDropdownPreference
import io.github.miuzarte.scrcpyforandroid.scaffolds.LazyColumn
import io.github.miuzarte.scrcpyforandroid.scaffolds.SectionSmallTitle
import io.github.miuzarte.scrcpyforandroid.storage.Settings
import io.github.miuzarte.scrcpyforandroid.storage.Storage.appSettings
import io.github.miuzarte.scrcpyforandroid.ui.*
import kotlinx.coroutines.*
import top.yukonga.miuix.kmp.basic.*
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.squircle.squircleBorder
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.Colors
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme
import top.yukonga.miuix.kmp.theme.MiuixTheme.textStyles
import top.yukonga.miuix.kmp.theme.ThemeColorSpec
import top.yukonga.miuix.kmp.theme.ThemeController
import top.yukonga.miuix.kmp.theme.ThemePaletteStyle

private val navTransitionStyleOptions =
    listOf(
        R.string.pref_transition_style_miuix,
        R.string.pref_transition_style_aosp,
    )
private val topAppBarStyleOptions =
    listOf(
        R.string.pref_top_bar_style_original,
        R.string.pref_top_bar_style_glass,
    )
private val fullscreenBlurFixOptions =
    listOf(
        R.string.pref_fullscreen_blur_fix_disabled to R.string.pref_summary_fullscreen_blur_fix_disabled,
        R.string.pref_fullscreen_blur_fix_temporary to R.string.pref_summary_fullscreen_blur_fix_temporary,
        R.string.pref_fullscreen_blur_fix_enabled to R.string.pref_summary_fullscreen_blur_fix_enabled,
    )

@Composable
internal fun ThemeSettingsScreen() {
    val haptic = LocalHapticFeedback.current
    val navigator = LocalRootNavigator.current
    val scrollBehavior = MiuixScrollBehavior()
    val listState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }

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
        onDispose { taskScope.launch { appSettings.saveBundle(asBundleLatest) } }
    }

    val blurSupported = remember { isBlurEffectSupported() }
    val blurBackdrop = rememberBlurBackdrop(asBundle.blur)
    val blurActive = blurBackdrop != null
    val systemDark = isSystemInDarkTheme()
    val isDark =
        when (asBundle.themeBaseIndex) {
            2 -> true
            1 -> false
            else -> systemDark
        }

    CompositionLocalProvider(
        LocalEnableBlur provides asBundle.blur,
        LocalTopAppBarStyle provides asBundle.topAppBarStyle,
    ) {
        Scaffold(
            topBar = {
                BlurredBar(backdrop = blurBackdrop) {
                    AdaptiveTopAppBar(
                        title = stringResource(R.string.pref_title_theme_settings),
                        scrollBehavior = scrollBehavior,
                        color = if (blurActive) Color.Transparent else colorScheme.surface,
                        defaultWindowInsetsPadding = false,
                        navigationIcon = {
                            AdaptiveBackButton(
                                onClick = {
                                    haptic.contextClick()
                                    navigator.pop()
                                },
                                contentDescription = stringResource(R.string.cd_back),
                            )
                        },
                    )
                }
            }
        ) { innerPadding ->
            Box(modifier = if (blurActive) Modifier.layerBackdrop(blurBackdrop) else Modifier) {
                LazyColumn(
                    contentPadding = innerPadding,
                    scrollBehavior = scrollBehavior,
                    state = listState,
                ) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth().selectableGroup(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            val lightPreviewColors =
                                if (asBundle.monet) {
                                    rememberMonetPreviewColors(
                                        asBundle.monetSeedIndex,
                                        asBundle.monetColorSpec,
                                        asBundle.monetPaletteStyle,
                                        dark = false,
                                    )
                                } else {
                                    null
                                }
                            val darkPreviewColors =
                                if (asBundle.monet) {
                                    rememberMonetPreviewColors(
                                        asBundle.monetSeedIndex,
                                        asBundle.monetColorSpec,
                                        asBundle.monetPaletteStyle,
                                        dark = true,
                                    )
                                } else {
                                    null
                                }
                            ThemeModePreview(
                                title = stringResource(R.string.theme_light),
                                dark = false,
                                monetColors = lightPreviewColors,
                                isSelected = !isDark,
                                onClick = { asBundle = asBundle.copy(themeBaseIndex = 1) },
                                modifier = Modifier.weight(1f),
                            )
                            ThemeModePreview(
                                title = stringResource(R.string.theme_dark),
                                dark = true,
                                monetColors = darkPreviewColors,
                                isSelected = isDark,
                                onClick = { asBundle = asBundle.copy(themeBaseIndex = 2) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    item {
                        Card {
                            SwitchPreference(
                                title = stringResource(R.string.theme_follow_system),
                                checked = asBundle.themeBaseIndex == 0,
                                onCheckedChange = { follow ->
                                    asBundle = asBundle.copy(themeBaseIndex = if (follow) 0 else if (isDark) 2 else 1)
                                },
                            )
                        }
                    }

                    item {
                        Card {
                            SwitchPreference(
                                title = stringResource(R.string.pref_title_monet),
                                summary = stringResource(R.string.pref_summary_monet),
                                checked = asBundle.monet,
                                onCheckedChange = {
                                    asBundle = asBundle.copy(monet = it)
                                },
                            )
                            AnimatedVisibility(asBundle.monet) {
                                val selectedIndex =
                                    asBundle.monetSeedIndex.coerceIn(
                                        0,
                                        MonetKeyColorOptions.lastIndex,
                                    )
                                val monetKeyColorEntry =
                                    DropdownEntry(
                                        MonetKeyColorOptions.mapIndexed { index, label ->
                                            DropdownItem(
                                                text = label,
                                                selected = index == selectedIndex,
                                                onClick = {
                                                    asBundle = asBundle.copy(monetSeedIndex = index)
                                                },
                                            )
                                        }
                                    )
                                GlassDropdownPreference(
                                    backdrop = blurBackdrop,
                                    title = stringResource(R.string.pref_title_monet_key_color),
                                    summary = stringResource(R.string.pref_summary_monet_key_color),
                                    entry = monetKeyColorEntry,
                                )
                            }
                            AnimatedVisibility(asBundle.monet && asBundle.monetSeedIndex > 0) {
                                Column {
                                    val paletteStyleIndex =
                                        asBundle.monetPaletteStyle.coerceIn(
                                            0,
                                            ThemePaletteStyle.entries.lastIndex,
                                        )
                                    val monetPaletteStyleEntry =
                                        DropdownEntry(
                                            ThemePaletteStyle.entries.mapIndexed { index, style ->
                                                DropdownItem(
                                                    text = style.name,
                                                    selected = index == paletteStyleIndex,
                                                    onClick = {
                                                        asBundle = asBundle.copy(monetPaletteStyle = index)
                                                    },
                                                )
                                            }
                                        )
                                    GlassDropdownPreference(
                                        backdrop = blurBackdrop,
                                        title = stringResource(R.string.pref_title_monet_palette_style),
                                        summary = stringResource(R.string.pref_summary_monet_palette_style),
                                        entry = monetPaletteStyleEntry,
                                    )
                                    val colorSpecIndex =
                                        asBundle.monetColorSpec.coerceIn(
                                            0,
                                            ThemeColorSpec.entries.lastIndex,
                                        )
                                    val monetColorSpecEntry =
                                        DropdownEntry(
                                            ThemeColorSpec.entries.mapIndexed { index, spec ->
                                                DropdownItem(
                                                    text = spec.name,
                                                    selected = index == colorSpecIndex,
                                                    onClick = {
                                                        asBundle = asBundle.copy(monetColorSpec = index)
                                                    },
                                                )
                                            }
                                        )
                                    GlassDropdownPreference(
                                        backdrop = blurBackdrop,
                                        title = stringResource(R.string.pref_title_monet_color_spec),
                                        summary = stringResource(R.string.pref_summary_monet_color_spec),
                                        entry = monetColorSpecEntry,
                                    )
                                }
                            }
                            SwitchPreference(
                                title = stringResource(R.string.pref_title_squircle),
                                summary = stringResource(R.string.pref_summary_squircle),
                                checked = asBundle.squircle,
                                onCheckedChange = {
                                    asBundle = asBundle.copy(squircle = it)
                                },
                            )
                            // miuix 的模糊依赖 RuntimeShader 和 RenderEffect, 低版本没有完整实现, 不显示该设置;
                            // rememberBlurBackdrop 在组合处回退
                            AnimatedVisibility(visible = blurSupported) {
                                Column {
                                    SwitchPreference(
                                        title = stringResource(R.string.pref_title_blur),
                                        summary = stringResource(R.string.pref_summary_blur),
                                        checked = asBundle.blur,
                                        onCheckedChange = {
                                            asBundle = asBundle.copy(blur = it)
                                        },
                                    )
                                    AnimatedVisibility(visible = asBundle.blur) {
                                        Column {
                                            SwitchPreference(
                                                title = stringResource(R.string.pref_title_preview_blur_fix),
                                                summary = stringResource(R.string.pref_summary_preview_blur_fix),
                                                checked = asBundle.previewBlurFix,
                                                onCheckedChange = {
                                                    asBundle = asBundle.copy(previewBlurFix = it)
                                                },
                                            )
                                            SwitchPreference(
                                                title = stringResource(R.string.pref_title_fullscreen_component_blur),
                                                summary = stringResource(R.string.pref_summary_fullscreen_component_blur),
                                                checked = asBundle.fullscreenComponentBlur,
                                                onCheckedChange = {
                                                    asBundle = asBundle.copy(fullscreenComponentBlur = it)
                                                },
                                            )
                                            AnimatedVisibility(visible = asBundle.fullscreenComponentBlur) {
                                                Column {
                                                    val fullscreenBlurFixIndex =
                                                        asBundle.fullscreenBlurFixMode.coerceIn(
                                                            0,
                                                            fullscreenBlurFixOptions.lastIndex,
                                                        )
                                                    val fullscreenBlurFixEntry =
                                                        DropdownEntry(
                                                            fullscreenBlurFixOptions.mapIndexed { index, (titleResId, summaryResId) ->
                                                                DropdownItem(
                                                                    text = stringResource(titleResId),
                                                                    summary = stringResource(summaryResId),
                                                                    selected = index == fullscreenBlurFixIndex,
                                                                    onClick = {
                                                                        asBundle = asBundle.copy(fullscreenBlurFixMode = index)
                                                                    },
                                                                )
                                                            }
                                                        )
                                                    GlassTextDropdownPreference(
                                                        title = stringResource(R.string.pref_title_fullscreen_blur_fix),
                                                        summary = stringResource(R.string.pref_summary_fullscreen_blur_fix),
                                                        entries = listOf(fullscreenBlurFixEntry),
                                                        backdrop = blurBackdrop,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            val topAppBarStyleIndex =
                                asBundle.topAppBarStyle.coerceIn(
                                    0,
                                    topAppBarStyleOptions.lastIndex,
                                )
                            val topAppBarStyleEntry =
                                DropdownEntry(
                                    topAppBarStyleOptions.mapIndexed { index, titleResId ->
                                        DropdownItem(
                                            text = stringResource(titleResId),
                                            selected = index == topAppBarStyleIndex,
                                            onClick = {
                                                asBundle = asBundle.copy(topAppBarStyle = index)
                                            },
                                        )
                                    }
                                )
                            GlassDropdownPreference(
                                backdrop = blurBackdrop,
                                title = stringResource(R.string.pref_title_top_bar_style),
                                summary = stringResource(R.string.pref_summary_top_bar_style),
                                entry = topAppBarStyleEntry,
                            )
                            SwitchPreference(
                                title = stringResource(R.string.pref_title_floating_bottom_bar),
                                summary = stringResource(R.string.pref_summary_floating_bottom_bar),
                                checked = asBundle.floatingBottomBar,
                                onCheckedChange = {
                                    asBundle = asBundle.copy(floatingBottomBar = it)
                                },
                            )
                        }
                    }

                    item {
                        SectionSmallTitle(stringResource(R.string.section_navigation))
                        Card {
                            val navTransitionStyleIndex =
                                asBundle.navTransitionStyle.coerceIn(
                                    0,
                                    navTransitionStyleOptions.lastIndex,
                                )
                            val navTransitionStyleEntry =
                                DropdownEntry(
                                    navTransitionStyleOptions.mapIndexed { index, titleResId ->
                                        DropdownItem(
                                            text = stringResource(titleResId),
                                            selected = index == navTransitionStyleIndex,
                                            onClick = {
                                                asBundle = asBundle.copy(navTransitionStyle = index)
                                            },
                                        )
                                    }
                                )
                            GlassDropdownPreference(
                                backdrop = blurBackdrop,
                                title = stringResource(R.string.pref_title_transition_style),
                                summary = stringResource(R.string.pref_summary_transition_style),
                                entry = navTransitionStyleEntry,
                            )
                            SwitchPreference(
                                title = stringResource(R.string.pref_title_enable_swipe_back),
                                summary = stringResource(R.string.pref_summary_enable_swipe_back),
                                checked = asBundle.swipeBack,
                                onCheckedChange = {
                                    asBundle = asBundle.copy(swipeBack = it)
                                },
                            )
                        }
                    }

                    item {
                        Spacer(modifier = Modifier.height(UiSpacing.PageBottom))
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemeModePreview(
    title: String,
    dark: Boolean,
    monetColors: Colors?,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier =
            modifier.semantics(mergeDescendants = true) {
                role = Role.RadioButton
                selected = isSelected
            },
        cornerRadius = 26.dp,
        insideMargin = PaddingValues(vertical = 6.dp),
        colors = CardDefaults.defaultColors(color = Color.Transparent),
        onClick = onClick,
    ) {
        Box(
            modifier =
                Modifier.fillMaxWidth()
                    .squircleBorder(
                        width = 3.dp,
                        color = if (isSelected) colorScheme.primary else Color.Transparent,
                        cornerRadius = 26.dp,
                    )
                    .padding(6.dp)
        ) {
            ThemeModeIllustration(dark = dark, monetColors = monetColors)
        }
        Text(
            text = title,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            color = if (isSelected) colorScheme.primary else colorScheme.onSurfaceSecondary,
            style = textStyles.body2,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun ThemeModeIllustration(
    dark: Boolean,
    monetColors: Colors?,
    modifier: Modifier = Modifier,
) {
    Spacer(
        modifier =
            modifier.fillMaxWidth().aspectRatio(1f).squircleClip(20.dp).drawWithCache {
                val bgBrush = if (monetColors == null) Brush.verticalGradient(themeIllustrationGradientColors) else null
                val bgColor = monetColors?.background ?: Color.Unspecified
                val defaultPanelColor = if (dark) themeIllustrationDarkPanelColor else themeIllustrationLightPanelColor
                val defaultLineColor = if (dark) themeIllustrationDarkLineColor else themeIllustrationLightLineColor
                val accentPanelColor = monetColors?.secondaryContainerVariant ?: defaultPanelColor
                val accentLineColor = monetColors?.onSecondaryContainerVariant ?: defaultLineColor
                val panelColor = monetColors?.surfaceContainer ?: defaultPanelColor
                val lineColor = monetColors?.onSurfaceContainer ?: defaultLineColor
                onDrawBehind {
                    if (bgBrush != null) drawRect(brush = bgBrush) else drawRect(color = bgColor)
                    val unitX = size.width / 680f
                    val unitY = size.height / 680f
                    val cornerUnit = minOf(unitX, unitY)
                    val panelSize = Size(584f * unitX, 176f * unitY)
                    val panelCorner = CornerRadius(44f * cornerUnit)
                    val lineCorner = CornerRadius(12f * cornerUnit)
                    val lineX = 112f * unitX
                    val lineH = 24f * unitY
                    for (i in themeIllustrationRowTops.indices) {
                        val top = themeIllustrationRowTops[i]
                        val rowLineColor = if (i == 0) accentLineColor else lineColor
                        drawRoundRect(
                            color = if (i == 0) accentPanelColor else panelColor,
                            topLeft = Offset(48f * unitX, top * unitY),
                            size = panelSize,
                            cornerRadius = panelCorner,
                        )
                        for (j in themeIllustrationLineOffsets.indices) {
                            drawRoundRect(
                                color = rowLineColor,
                                topLeft = Offset(lineX, (top + themeIllustrationLineOffsets[j]) * unitY),
                                size = Size(themeIllustrationLineWidths[j] * unitX, lineH),
                                cornerRadius = lineCorner,
                            )
                        }
                    }
                }
            }
    )
}

@Composable
private fun rememberMonetPreviewColors(
    seedIndex: Int,
    colorSpec: Int,
    paletteStyle: Int,
    dark: Boolean,
): Colors {
    val keyColor = monetKeyColorFor(seedIndex)
    val spec = ThemeColorSpec.entries.getOrNull(colorSpec) ?: ThemeColorSpec.Spec2021
    val style = ThemePaletteStyle.entries.getOrNull(paletteStyle) ?: ThemePaletteStyle.Content
    val controller =
        remember(keyColor, spec, style, dark) {
            ThemeController(
                colorSchemeMode = if (dark) ColorSchemeMode.MonetDark else ColorSchemeMode.MonetLight,
                keyColor = keyColor,
                colorSpec = spec,
                paletteStyle = style,
            )
        }
    return controller.currentColors()
}

private val themeIllustrationGradientColors = listOf(Color(0xFF406EFF), Color(0xFF55B9FA))
private val themeIllustrationLightPanelColor = Color.White.copy(alpha = 0.2f)
private val themeIllustrationDarkPanelColor = Color.Black.copy(alpha = 0.2f)
private val themeIllustrationLightLineColor = Color(0xFF285ABC).copy(alpha = 0.6f)
private val themeIllustrationDarkLineColor = Color.White.copy(alpha = 0.35f)
private val themeIllustrationRowTops = floatArrayOf(148f, 356f)
private val themeIllustrationLineOffsets = floatArrayOf(52f, 100f)
private val themeIllustrationLineWidths = floatArrayOf(460f, 312f)
