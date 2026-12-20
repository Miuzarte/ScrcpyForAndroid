package io.github.miuzarte.scrcpyforandroid.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import top.yukonga.miuix.kmp.glass.GlassIconButton

/**
 * A [GlassIconButton] with a disabled state that blocks pointer input and exposes disabled
 * semantics to accessibility services.
 *
 * @param onClick Action invoked while enabled.
 * @param contentDescription Description exposed while disabled.
 * @param modifier Modifier applied to the glass button.
 * @param enabled Whether the button accepts input.
 * @param content Button content.
 */
@Composable
fun AppGlassIconButton(
    onClick: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    if (enabled) {
        GlassIconButton(
            onClick = onClick,
            modifier = modifier,
            content = content,
        )
        return
    }
    GlassIconButton(
        onClick = {},
        modifier =
            modifier
                .clearAndSetSemantics {
                    this.contentDescription = contentDescription
                    role = Role.Button
                    disabled()
                }
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            awaitPointerEvent(PointerEventPass.Initial).changes.forEach {
                                it.consume()
                            }
                        }
                    }
                },
        content = content,
    )
}
