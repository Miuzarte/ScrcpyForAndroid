package io.github.miuzarte.scrcpyforandroid.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import io.github.miuzarte.scrcpyforandroid.storage.AppSettings
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurColors
import top.yukonga.miuix.kmp.blur.BlurDefaults
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.material.isRenderEffectSupported
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme

val LocalEnableBlur = staticCompositionLocalOf { true }
val LocalPreviewTextureView = staticCompositionLocalOf { false }
val LocalTopAppBarStyle = staticCompositionLocalOf { AppSettings.TopAppBarStyle.GLASS }
val LocalTopAppBarBackdrop = staticCompositionLocalOf<LayerBackdrop?> { null }
val LocalPageBackdrop = staticCompositionLocalOf<LayerBackdrop?> { null }

/**
 * 当前设备是否支持模糊
 *
 * miuix 的模糊整条管线由 RuntimeShader 与 RenderEffect 构成: 前者是 android.graphics.RuntimeShader (AGSL, API 33+ 引入), 后者是 android.graphics.RenderEffect
 * (API 31+ 引入), 低版本只会画出底色而没有任何模糊, 所以两者都要判断
 */
fun isBlurEffectSupported(): Boolean = isRenderEffectSupported() && isRuntimeShaderSupported()

@Composable
fun rememberBlurBackdrop(enableBlur: Boolean): LayerBackdrop? {
    if (!enableBlur || !isBlurEffectSupported()) return null
    return rememberLayerBackdrop(backgroundColor = colorScheme.surface)
}

@Composable
fun BlurredBar(
    backdrop: LayerBackdrop?,
    blurTexture: Boolean? = null,
    content: @Composable () -> Unit,
) {
    val useTextureBlur = blurTexture ?: (LocalTopAppBarStyle.current == AppSettings.TopAppBarStyle.ORIGINAL)
    val blurActive = backdrop != null && useTextureBlur
    Box {
        if (blurActive) {
            Box(
                modifier =
                    Modifier.matchParentSize()
                        .textureBlur(
                            backdrop = backdrop,
                            shape = RectangleShape,
                            blurRadius = 25f,
                            colors = barBlurColors(),
                        )
            )
        }
        CompositionLocalProvider(LocalTopAppBarBackdrop provides backdrop) {
            content()
        }
    }
}

@Composable
private fun barBlurColors(): BlurColors =
    BlurDefaults.blurColors(blendColors = listOf(BlendColorEntry(color = colorScheme.surface.copy(0.8f))))
