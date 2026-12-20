package io.github.miuzarte.scrcpyforandroid.widgets

import android.graphics.Rect
import android.os.Build
import android.view.View
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import java.math.BigInteger
import kotlin.math.ceil
import kotlin.math.roundToInt

internal data class GestureExclusionBounds(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
)

internal fun parseGestureExclusionWidthDp(input: String): Int? {
    if (input.isEmpty() || !input.all(Char::isDigit)) return null
    return input.toBigIntegerOrNull()?.min(BigInteger.valueOf(Int.MAX_VALUE.toLong()))?.toInt()
}

/**
 * 将设置换算为窗口坐标中的左右手势排除矩形
 *
 * 百分比从窗口底部向上计算 宽度按 dp 换算并与窗口半宽取较小值, 防止两侧区域交叠
 */
internal fun calculateGestureExclusionBounds(
    width: Int,
    height: Int,
    density: Float,
    widthDp: Int,
    leftStartPercent: Int,
    leftEndPercent: Int,
    rightStartPercent: Int,
    rightEndPercent: Int,
): List<GestureExclusionBounds> {
    if (width <= 0 || height <= 0 || density <= 0f || widthDp <= 0) return emptyList()
    val exclusionWidth = ceil(widthDp.toDouble() * density).toInt().coerceAtMost(width / 2)
    if (exclusionWidth <= 0) return emptyList()

    val bounds = ArrayList<GestureExclusionBounds>(2)

    fun addEdge(startPercent: Int, endPercent: Int, left: Boolean) {
        val start = startPercent.coerceIn(0, 100)
        val end = endPercent.coerceIn(0, 100)
        if (start >= end) return
        val top = (height * (100 - end) / 100.0).roundToInt().coerceIn(0, height)
        val bottom = (height * (100 - start) / 100.0).roundToInt().coerceIn(0, height)
        if (bottom <= top) return
        bounds +=
            if (left) {
                GestureExclusionBounds(0, top, exclusionWidth, bottom)
            } else {
                GestureExclusionBounds(width - exclusionWidth, top, width, bottom)
            }
    }

    addEdge(leftStartPercent, leftEndPercent, left = true)
    addEdge(rightStartPercent, rightEndPercent, left = false)
    return bounds
}

/** 全屏控制页显示期间, 把两侧配置区域从系统返回手势中排除 */
@Composable
internal fun SystemGestureExclusionEffect(
    enabled: Boolean,
    widthDp: Int,
    leftStartPercent: Int,
    leftEndPercent: Int,
    rightStartPercent: Int,
    rightEndPercent: Int,
) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        SystemGestureExclusionEffectApi29(
            enabled = enabled,
            widthDp = widthDp,
            leftStartPercent = leftStartPercent,
            leftEndPercent = leftEndPercent,
            rightStartPercent = rightStartPercent,
            rightEndPercent = rightEndPercent,
        )
    }
}

@RequiresApi(Build.VERSION_CODES.Q)
@Composable
private fun SystemGestureExclusionEffectApi29(
    enabled: Boolean,
    widthDp: Int,
    leftStartPercent: Int,
    leftEndPercent: Int,
    rightStartPercent: Int,
    rightEndPercent: Int,
) {
    val view = LocalView.current
    val density = LocalDensity.current.density

    DisposableEffect(
        view,
        enabled,
        density,
        widthDp,
        leftStartPercent,
        leftEndPercent,
        rightStartPercent,
        rightEndPercent,
    ) {
        if (!enabled) {
            onDispose {}
        } else {
            fun updateExclusionRects() {
                val rects =
                    if (view.width > 0 && view.height > 0) {
                        calculateGestureExclusionBounds(
                                width = view.width,
                                height = view.height,
                                density = density,
                                widthDp = widthDp,
                                leftStartPercent = leftStartPercent,
                                leftEndPercent = leftEndPercent,
                                rightStartPercent = rightStartPercent,
                                rightEndPercent = rightEndPercent,
                            )
                            .map { Rect(it.left, it.top, it.right, it.bottom) }
                    } else {
                        emptyList()
                    }
                view.setSystemGestureExclusionRects(rects)
            }

            val layoutListener =
                View.OnLayoutChangeListener {
                    _,
                    left,
                    top,
                    right,
                    bottom,
                    oldLeft,
                    oldTop,
                    oldRight,
                    oldBottom ->
                    if (right - left != oldRight - oldLeft || bottom - top != oldBottom - oldTop) {
                        updateExclusionRects()
                    }
                }
            view.addOnLayoutChangeListener(layoutListener)
            updateExclusionRects()

            onDispose {
                view.removeOnLayoutChangeListener(layoutListener)
                view.setSystemGestureExclusionRects(emptyList())
            }
        }
    }
}
