package io.github.miuzarte.scrcpyforandroid.miuix

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.LayerOutsets
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.BasicComponent as MiuixBasicComponent
import top.yukonga.miuix.kmp.basic.BasicComponentColors
import top.yukonga.miuix.kmp.basic.BasicComponentDefaults
import top.yukonga.miuix.kmp.glass.GlassMotion

private val EndActionBlurRadius = 4.dp
private val EndActionLayerOutsets = LayerOutsets(left = 12.dp, top = 16.dp, right = 12.dp, bottom = 16.dp)

/**
 * A [MiuixBasicComponent] whose end actions fade out and blur while [holdDownState] is true.
 *
 * The fade matches the value and arrow fade of Miuix glass dropdown rows: the end actions keep their layout bounds, drop to zero alpha and
 * gain a 4dp blur, then restore with the default glass motion. Other parameters forward directly to [MiuixBasicComponent].
 */
@Composable
fun BasicComponent(
    modifier: Modifier = Modifier,
    title: String? = null,
    titleColor: BasicComponentColors = BasicComponentDefaults.titleColor(),
    summary: String? = null,
    summaryColor: BasicComponentColors = BasicComponentDefaults.summaryColor(),
    startAction: @Composable (() -> Unit)? = null,
    endActions: @Composable (RowScope.() -> Unit)? = null,
    bottomAction: (@Composable () -> Unit)? = null,
    insideMargin: PaddingValues = BasicComponentDefaults.InsideMargin,
    onClick: (() -> Unit)? = null,
    onClickLabel: String? = null,
    role: Role? = null,
    holdDownState: Boolean = false,
    enabled: Boolean = true,
    interactionSource: MutableInteractionSource? = null,
) {
    val endActionAlpha by
        animateFloatAsState(
            targetValue = if (holdDownState) 0f else 1f,
            animationSpec = GlassMotion.default(),
            label = "basicComponentEndActionAlpha",
        )
    val animatedEndActions: @Composable (RowScope.() -> Unit)? = endActions?.let { content ->
        {
            Row(
                modifier =
                    Modifier.graphicsLayer {
                        val alpha = endActionAlpha
                        this.alpha = alpha
                        val blurRadius = EndActionBlurRadius.toPx() * (1f - alpha)
                        renderEffect = if (blurRadius > 0.1f) BlurEffect(blurRadius, blurRadius, TileMode.Decal) else null
                        outsets = if (alpha < 1f) EndActionLayerOutsets else LayerOutsets.Zero
                    },
                verticalAlignment = Alignment.CenterVertically,
                content = content,
            )
        }
    }
    MiuixBasicComponent(
        modifier = modifier,
        title = title,
        titleColor = titleColor,
        summary = summary,
        summaryColor = summaryColor,
        startAction = startAction,
        endActions = animatedEndActions,
        bottomAction = bottomAction,
        insideMargin = insideMargin,
        onClick = onClick,
        onClickLabel = onClickLabel,
        role = role,
        holdDownState = holdDownState,
        enabled = enabled,
        interactionSource = interactionSource,
    )
}
