package io.github.miuzarte.scrcpyforandroid.pages

import android.content.Intent
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import io.github.miuzarte.scrcpyforandroid.BuildConfig
import io.github.miuzarte.scrcpyforandroid.R
import io.github.miuzarte.scrcpyforandroid.pages.effect.BgEffectBackground
import io.github.miuzarte.scrcpyforandroid.services.AppUpdateChecker
import io.github.miuzarte.scrcpyforandroid.storage.AppSettings
import io.github.miuzarte.scrcpyforandroid.ui.*
import java.util.Locale.getDefault
import kotlinx.coroutines.flow.onEach
import top.yukonga.miuix.kmp.basic.*
import top.yukonga.miuix.kmp.blur.*
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme
import top.yukonga.miuix.kmp.theme.MiuixTheme.textStyles

@Composable
internal fun AboutScreen() {
    val haptic = LocalHapticFeedback.current
    val navigator = LocalRootNavigator.current
    val enableBlur = LocalEnableBlur.current
    val blurBackdrop = rememberBlurBackdrop(enableBlur)
    val topAppBarScrollBehavior = MiuixScrollBehavior()
    val lazyListState = rememberLazyListState()
    var logoHeightPx by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        AppUpdateChecker.ensureChecked(BuildConfig.VERSION_NAME)
    }

    val scrollProgress by remember {
        derivedStateOf {
            if (logoHeightPx <= 0) {
                0f
            } else {
                val index = lazyListState.firstVisibleItemIndex
                val offset = lazyListState.firstVisibleItemScrollOffset
                if (index > 0) 1f else (offset.toFloat() / logoHeightPx).coerceIn(0f, 1f)
            }
        }
    }
    // About 顶栏滚过 logo 区之前完全透明 (backdrop 传 null, 无底色也无模糊), 之后才显示模糊;
    // 同时把 topAppBarScrollBehavior 接进下面的列表, 让 BlurredBar 拿到 contentOffset 驱动渐进模糊的淡入
    // (SmallTopAppBar 会把它钉住, 只更新 contentOffset, 顶栏不会塌陷)
    val collapsed by remember { derivedStateOf { scrollProgress == 1f } }
    val blurActive by
        remember(blurBackdrop) { derivedStateOf { blurBackdrop != null && scrollProgress == 1f } }

    Scaffold(
        topBar = {
            BlurredBar(
                backdrop =
                    if (
                        blurActive ||
                            LocalTopAppBarStyle.current == AppSettings.TopAppBarStyle.GLASS
                    )
                        blurBackdrop
                    else null
            ) {
                AdaptiveTopAppBar(
                    title = stringResource(R.string.about_title),
                    compact = true,
                    scrollBehavior = topAppBarScrollBehavior,
                    color =
                        if (blurActive) Color.Transparent
                        else colorScheme.surface.copy(alpha = if (collapsed) 1f else 0f),
                    titleColor = colorScheme.onSurface.copy(alpha = scrollProgress),
                    titleAlpha = { scrollProgress },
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
        Box(
            modifier = if (blurBackdrop != null) Modifier.layerBackdrop(blurBackdrop) else Modifier
        ) {
            AboutContent(
                padding =
                    PaddingValues(
                        top = innerPadding.calculateTopPadding(),
                        bottom = innerPadding.calculateBottomPadding(),
                    ),
                topAppBarScrollBehavior = topAppBarScrollBehavior,
                enableBlur = enableBlur,
                lazyListState = lazyListState,
                scrollProgress = scrollProgress,
                onLogoHeightChanged = { logoHeightPx = it },
            )
        }
    }
}

@Composable
private fun AboutContent(
    padding: PaddingValues,
    topAppBarScrollBehavior: ScrollBehavior,
    enableBlur: Boolean,
    lazyListState: LazyListState,
    scrollProgress: Float,
    onLogoHeightChanged: (Int) -> Unit,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val updateState by AppUpdateChecker.state.collectAsState()
    val backdrop = rememberLayerBackdrop()
    var isOs3Effect by remember { mutableStateOf(true) }
    val blurEnabled = remember(enableBlur) { enableBlur && isBlurEffectSupported() }
    val isDark = colorScheme.background.luminance() < 0.5f
    val heroBlendColors = remember(isDark) { heroBlendColors(isDark) }
    val cardBlendColors = remember(isDark) { aboutCardBlendToken(isDark) }

    var logoAreaY by remember { mutableFloatStateOf(0f) }
    var projectNameY by remember { mutableFloatStateOf(0f) }
    var versionCodeY by remember { mutableFloatStateOf(0f) }
    var projectNameProgress by remember { mutableFloatStateOf(0f) }
    var versionCodeProgress by remember { mutableFloatStateOf(0f) }
    var initialLogoAreaY by remember { mutableFloatStateOf(0f) }

    val textAboutError = stringResource(R.string.about_error)
    val (releaseStatusText, releasesUrl) =
        remember(textAboutError, updateState) {
            when (val state = updateState) {
                AppUpdateChecker.State.Idle -> null to AppUpdateChecker.RELEASES_URL
                AppUpdateChecker.State.Checking -> "..." to AppUpdateChecker.RELEASES_URL
                is AppUpdateChecker.State.Ready ->
                    state.release.latestVersion to state.release.htmlUrl
                is AppUpdateChecker.State.Error -> textAboutError to AppUpdateChecker.RELEASES_URL
            }
        }

    LaunchedEffect(lazyListState) {
        snapshotFlow { lazyListState.firstVisibleItemScrollOffset }
            .onEach { offset ->
                if (lazyListState.firstVisibleItemIndex > 0) {
                    projectNameProgress = 1f
                    versionCodeProgress = 1f
                    return@onEach
                }
                if (initialLogoAreaY == 0f && logoAreaY > 0f) {
                    initialLogoAreaY = logoAreaY
                }
                val refLogoAreaY = if (initialLogoAreaY > 0f) initialLogoAreaY else logoAreaY
                val stage1TotalLength = refLogoAreaY - versionCodeY
                val stage2TotalLength = versionCodeY - projectNameY
                val versionCodeDelay = stage1TotalLength * 0.5f
                versionCodeProgress =
                    ((offset.toFloat() - versionCodeDelay) /
                            (stage1TotalLength - versionCodeDelay).coerceAtLeast(1f))
                        .coerceIn(0f, 1f)
                projectNameProgress =
                    ((offset.toFloat() - stage1TotalLength) / stage2TotalLength.coerceAtLeast(1f))
                        .coerceIn(0f, 1f)
            }
            .collect {}
    }

    @Composable
    fun AboutCard(
        modifier: Modifier = Modifier.padding(horizontal = 12.dp),
        content: @Composable () -> Unit,
    ) {
        Card(
            modifier =
                modifier.textureBlur(
                    backdrop = backdrop,
                    shape = RoundedCornerShape(16.dp),
                    blurRadius = 60f,
                    noiseCoefficient = BlurDefaults.NoiseCoefficient,
                    colors = BlurColors(blendColors = cardBlendColors),
                    enabled = blurEnabled,
                ),
            colors =
                CardDefaults.defaultColors(
                    color = if (blurEnabled) Color.Transparent else colorScheme.surfaceContainer,
                    contentColor = Color.Transparent,
                ),
        ) {
            content()
        }
    }

    BgEffectBackground(
        dynamicBackground = true,
        modifier = Modifier.fillMaxSize(),
        bgModifier = if (blurEnabled) Modifier.layerBackdrop(backdrop) else Modifier,
        effectBackground = true,
        isOs3Effect = isOs3Effect,
        alpha = { 1f - scrollProgress },
    ) {
        Column(
            modifier =
                Modifier.fillMaxWidth()
                    .padding(
                        top = padding.calculateTopPadding() + 92.dp,
                        start = 24.dp,
                        end = 24.dp,
                    ),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            BoxWithConstraints(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                val density = LocalDensity.current
                val textMeasurer = rememberTextMeasurer()
                val baseTitleFontSize = 32.sp
                val titleLayout =
                    remember(textMeasurer) {
                        textMeasurer.measure(
                            text = "Scrcpy for Android",
                            style =
                                TextStyle(
                                    fontWeight = FontWeight.Black,
                                    fontSize = baseTitleFontSize,
                                ),
                            softWrap = false,
                        )
                    }
                val titleFontSize =
                    with(density) {
                        val availableWidthPx = maxWidth.roundToPx().toFloat()
                        val measuredWidthPx = titleLayout.size.width.toFloat().coerceAtLeast(1f)
                        val scale = (availableWidthPx / measuredWidthPx).coerceAtMost(1f)
                        (baseTitleFontSize.value * scale).coerceAtLeast(24f).sp
                    }
                Text(
                    text = "Scrcpy for Android",
                    modifier =
                        Modifier.padding(top = 12.dp, bottom = 6.dp)
                            .onGloballyPositioned { coordinates ->
                                if (projectNameY != 0f) return@onGloballyPositioned
                                val y = coordinates.positionInWindow().y
                                val size = coordinates.size
                                projectNameY = y + size.height
                            }
                            .graphicsLayer {
                                alpha = 1f - projectNameProgress
                                scaleX = 1f - (projectNameProgress * 0.05f)
                                scaleY = 1f - (projectNameProgress * 0.05f)
                            }
                            .textureBlur(
                                backdrop = backdrop,
                                shape = RoundedCornerShape(16.dp),
                                blurRadius = 150f,
                                noiseCoefficient = BlurDefaults.NoiseCoefficient,
                                colors = BlurColors(blendColors = heroBlendColors),
                                contentBlendMode = BlendMode.DstIn,
                                enabled = blurEnabled,
                            ),
                    color = colorScheme.onBackground,
                    fontWeight = FontWeight.Bold,
                    fontSize = titleFontSize,
                )
            }
            Text(
                text =
                    "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})" +
                        " · ${BuildConfig.BUILD_TYPE.uppercase(getDefault())} BUILD",
                modifier =
                    Modifier.fillMaxWidth()
                        .graphicsLayer {
                            alpha = 1f - versionCodeProgress
                            scaleX = 1f - (versionCodeProgress * 0.05f)
                            scaleY = 1f - (versionCodeProgress * 0.05f)
                        }
                        .onGloballyPositioned { coordinates ->
                            if (versionCodeY != 0f) return@onGloballyPositioned
                            val y = coordinates.positionInWindow().y
                            val size = coordinates.size
                            versionCodeY = y + size.height
                        },
                color = colorScheme.onSurfaceVariantSummary,
                fontSize = 14.sp,
                textAlign = TextAlign.Center,
            )
            Text(
                text = AppUpdateChecker.REPO_URL.removePrefix("https://"),
                modifier =
                    Modifier.fillMaxWidth()
                        .graphicsLayer {
                            alpha = 1f - versionCodeProgress
                            scaleX = 1f - (versionCodeProgress * 0.05f)
                            scaleY = 1f - (versionCodeProgress * 0.05f)
                        }
                        .onGloballyPositioned { coordinates ->
                            if (versionCodeY != 0f) return@onGloballyPositioned
                            val y = coordinates.positionInWindow().y
                            val size = coordinates.size
                            versionCodeY = y + size.height
                        },
                color = colorScheme.onSurfaceVariantSummary,
                fontSize = 14.sp,
                textAlign = TextAlign.Center,
            )
        }

        LazyColumn(
            state = lazyListState,
            modifier =
                Modifier.fillMaxSize()
                    // 只把滚动量喂给顶栏的渐进模糊, 不参与顶栏塌陷 (见 AboutScreen)
                    .nestedScroll(topAppBarScrollBehavior.nestedScrollConnection),
            contentPadding =
                PaddingValues(
                    top = padding.calculateTopPadding(),
                    bottom = padding.calculateBottomPadding() + 16.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "logoSpacer") {
                Box(
                    modifier =
                        Modifier.fillMaxWidth()
                            .height(320.dp)
                            .padding(top = 36.dp)
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onDoubleTap = {
                                        isOs3Effect = !isOs3Effect
                                    }
                                )
                            }
                            .onSizeChanged { onLogoHeightChanged(it.height) }
                            .onGloballyPositioned { coordinates ->
                                val y = coordinates.positionInWindow().y
                                val size = coordinates.size
                                logoAreaY = y + size.height
                            },
                    contentAlignment = Alignment.TopCenter,
                ) {}
            }
            item(key = "about") {
                Column(
                    modifier =
                        Modifier.fillParentMaxHeight()
                            .padding(bottom = padding.calculateBottomPadding()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    AboutCard {
                        ArrowPreference(
                            title = stringResource(R.string.about_project_repo),
                            endActions = {
                                Text(
                                    text = "GitHub",
                                    fontSize = textStyles.body2.fontSize,
                                    color = colorScheme.onSurfaceVariantActions,
                                )
                            },
                            onClick = {
                                haptic.contextClick()
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, AppUpdateChecker.REPO_URL.toUri())
                                )
                            },
                        )
                        ArrowPreference(
                            title = stringResource(R.string.about_releases),
                            endActions = {
                                releaseStatusText?.let {
                                    Text(
                                        text = it,
                                        fontSize = textStyles.body2.fontSize,
                                        color = colorScheme.onSurfaceVariantActions,
                                    )
                                }
                            },
                            onClick = {
                                haptic.contextClick()
                                context.startActivity(
                                    Intent(
                                        Intent.ACTION_VIEW,
                                        releasesUrl.toUri(),
                                    )
                                )
                            },
                        )
                    }
                    AboutCard {
                        ArrowPreference(
                            title = "License",
                            endActions = {
                                Text(
                                    text = "Apache-2.0",
                                    fontSize = textStyles.body2.fontSize,
                                    color = colorScheme.onSurfaceVariantActions,
                                )
                            },
                            onClick = {
                                haptic.contextClick()
                                context.startActivity(
                                    Intent(
                                        Intent.ACTION_VIEW,
                                        "https://www.apache.org/licenses/LICENSE-2.0.txt".toUri(),
                                    )
                                )
                            },
                        )
                    }
                    AboutCard {
                        listOf(
                                Pair("Miuix", "https://github.com/compose-miuix-ui/miuix"),
                                Pair("scrcpy", "https://github.com/Genymobile/scrcpy"),
                            )
                            .forEach { (name, repo) ->
                                ArrowPreference(
                                    title = name,
                                    endActions = {
                                        Text(
                                            text = "GitHub",
                                            fontSize = textStyles.body2.fontSize,
                                            color = colorScheme.onSurfaceVariantActions,
                                        )
                                    },
                                    onClick = {
                                        haptic.contextClick()
                                        context.startActivity(
                                            Intent(
                                                Intent.ACTION_VIEW,
                                                repo.toUri(),
                                            )
                                        )
                                    },
                                )
                            }
                    }
                }
            }
        }
    }
}

private fun heroBlendColors(isDark: Boolean): List<BlendColorEntry> =
    if (isDark)
        listOf(
            BlendColorEntry(Color(0xE6A1A1A1), BlurBlendMode.ColorDodge),
            BlendColorEntry(Color(0x4DE6E6E6), BlurBlendMode.LinearLight),
            BlendColorEntry(Color(0xFF1AF500), BlurBlendMode.Lab),
        )
    else
        listOf(
            BlendColorEntry(Color(0xCC4A4A4A), BlurBlendMode.ColorBurn),
            BlendColorEntry(Color(0xFF4F4F4F), BlurBlendMode.LinearLight),
            BlendColorEntry(Color(0xFF1AF200), BlurBlendMode.Lab),
        )

private fun aboutCardBlendToken(isDark: Boolean): List<BlendColorEntry> =
    if (isDark)
        listOf(
            BlendColorEntry(Color(0x4DA9A9A9), BlurBlendMode.Luminosity),
            BlendColorEntry(Color(0x1A9C9C9C), BlurBlendMode.PlusDarker),
        )
    else
        listOf(
            BlendColorEntry(Color(0x340034F9), BlurBlendMode.Overlay),
            BlendColorEntry(Color(0xB3FFFFFF), BlurBlendMode.HardLight),
        )
