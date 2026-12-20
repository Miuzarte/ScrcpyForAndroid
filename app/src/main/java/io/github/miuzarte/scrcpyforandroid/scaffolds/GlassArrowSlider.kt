package io.github.miuzarte.scrcpyforandroid.scaffolds

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.miuzarte.scrcpyforandroid.R
import io.github.miuzarte.scrcpyforandroid.ui.LocalPageBackdrop
import io.github.miuzarte.scrcpyforandroid.ui.confirm
import io.github.miuzarte.scrcpyforandroid.ui.contextClick
import top.yukonga.miuix.kmp.basic.RangeSlider
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.SliderDefaults.SliderHapticEffect
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.GlassTextField
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme
import top.yukonga.miuix.kmp.theme.MiuixTheme.textStyles

internal fun normalizeRangeInputValues(first: String, second: String): Pair<String, String>? {
    val firstValue = first.trim().toFloatOrNull() ?: return null
    val secondValue = second.trim().toFloatOrNull() ?: return null
    return if (firstValue <= secondValue) {
        first.trim() to second.trim()
    } else {
        second.trim() to first.trim()
    }
}

@Composable
fun GlassArrowSlider(
    title: String,
    summary: String? = null,
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    onValueChangeFinished: (() -> Unit)? = null,
    enabled: Boolean = true,
    hapticEffect: SliderHapticEffect = SliderHapticEffect.Edge,
    showKeyPoints: Boolean = false,
    keyPoints: List<Float> = emptyList(),
    magnetThreshold: Float = 0.02f,
    unit: String = "",
    zeroStateText: String? = null,
    showUnitWhenZeroState: Boolean = false,
    displayFormatter: (Float) -> String = { it.toInt().toString() },
    displayText: String? = null,
    inputTitle: String = title,
    inputSummary: String? = summary,
    inputLabel: String = unit,
    useLabelAsPlaceholder: Boolean = false,
    inputInitialValue: String = displayFormatter(value),
    inputFilter: (String) -> String = { text -> text.filter { it.isDigit() || it == '.' } },
    inputValueRange: ClosedFloatingPointRange<Float>? = null,
    onInputConfirm: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current

    var showInputDialog by remember { mutableStateOf(false) }
    var holdArrow by remember { mutableStateOf(false) }

    ArrowPreference(
        modifier = modifier,
        title = title,
        summary = summary,
        onClick = {
            haptic.contextClick()
            showInputDialog = true
            holdArrow = true
        },
        holdDownState = holdArrow,
        endActions = {
            val isZeroState = value == 0f && zeroStateText != null
            val valueText =
                if (isZeroState) zeroStateText else (displayText ?: displayFormatter(value))
            val shouldShowUnit = unit.isNotBlank() && (!isZeroState || showUnitWhenZeroState)
            val text = if (shouldShowUnit) "$valueText $unit" else valueText
            Text(
                text = text,
                color = colorScheme.onSurfaceVariantActions,
                fontSize = textStyles.body2.fontSize,
            )
        },
        enabled = enabled,
        bottomAction = {
            Slider(
                value = value,
                onValueChange = onValueChange,
                valueRange = valueRange,
                steps = steps,
                onValueChangeFinished = onValueChangeFinished,
                enabled = enabled,
                hapticEffect = hapticEffect,
                showKeyPoints = showKeyPoints,
                keyPoints = keyPoints,
                magnetThreshold = magnetThreshold,
            )
        },
    )

    SliderInputDialog(
        showDialog = showInputDialog,
        title = inputTitle,
        summary = inputSummary,
        label = inputLabel,
        useLabelAsPlaceholder = useLabelAsPlaceholder,
        initialValue = inputInitialValue,
        secondInitialValue = null,
        inputFilter = inputFilter,
        inputValueRange = inputValueRange ?: valueRange,
        onDismissRequest = { showInputDialog = false },
        onDismissFinished = { holdArrow = false },
        onConfirm = { input, _ ->
            onInputConfirm(input)
            showInputDialog = false
        },
    )
}

@Composable
fun GlassArrowSlider(
    title: String,
    summary: String? = null,
    value: ClosedFloatingPointRange<Float>,
    onValueChange: (ClosedFloatingPointRange<Float>) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    onValueChangeFinished: (() -> Unit)? = null,
    enabled: Boolean = true,
    hapticEffect: SliderHapticEffect = SliderHapticEffect.Edge,
    showKeyPoints: Boolean = false,
    keyPoints: List<Float> = emptyList(),
    magnetThreshold: Float = 0.02f,
    unit: String = "",
    displayFormatter: (Float) -> String = { it.toInt().toString() },
    inputTitle: String = title,
    inputSummary: String? = summary,
    inputLabel: String = unit,
    useLabelAsPlaceholder: Boolean = false,
    inputInitialValues: Pair<String, String> =
        displayFormatter(value.start) to displayFormatter(value.endInclusive),
    inputFilter: (String) -> String = { text -> text.filter { it.isDigit() || it == '.' } },
    inputValueRange: ClosedFloatingPointRange<Float>? = null,
    onInputConfirm: (String, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current

    var showInputDialog by remember { mutableStateOf(false) }
    var holdArrow by remember { mutableStateOf(false) }

    fun valueWithUnit(valueText: String): String =
        when {
            unit.isBlank() -> valueText
            unit == "%" -> "$valueText%"
            else -> "$valueText $unit"
        }

    ArrowPreference(
        modifier = modifier,
        title = title,
        summary = summary,
        onClick = {
            haptic.contextClick()
            showInputDialog = true
            holdArrow = true
        },
        holdDownState = holdArrow,
        endActions = {
            val startText = valueWithUnit(displayFormatter(value.start))
            val endText = valueWithUnit(displayFormatter(value.endInclusive))
            Text(
                text = "$startText - $endText",
                color = colorScheme.onSurfaceVariantActions,
                fontSize = textStyles.body2.fontSize,
            )
        },
        enabled = enabled,
        bottomAction = {
            RangeSlider(
                value = value,
                onValueChange = onValueChange,
                valueRange = valueRange,
                steps = steps,
                onValueChangeFinished = onValueChangeFinished,
                enabled = enabled,
                hapticEffect = hapticEffect,
                showKeyPoints = showKeyPoints,
                keyPoints = keyPoints,
                magnetThreshold = magnetThreshold,
            )
        },
    )

    SliderInputDialog(
        showDialog = showInputDialog,
        title = inputTitle,
        summary = inputSummary,
        label = inputLabel,
        useLabelAsPlaceholder = useLabelAsPlaceholder,
        initialValue = inputInitialValues.first,
        secondInitialValue = inputInitialValues.second,
        inputFilter = inputFilter,
        inputValueRange = inputValueRange ?: valueRange,
        onDismissRequest = { showInputDialog = false },
        onDismissFinished = { holdArrow = false },
        onConfirm = { firstInput, secondInput ->
            val second = secondInput ?: return@SliderInputDialog
            normalizeRangeInputValues(firstInput, second)?.let { (start, end) ->
                onInputConfirm(start, end)
                showInputDialog = false
            }
        },
    )
}

@Suppress("DEPRECATION")
@Composable
private fun SliderInputDialog(
    showDialog: Boolean,
    title: String,
    summary: String? = null,
    label: String = "",
    useLabelAsPlaceholder: Boolean = false,
    initialValue: String,
    secondInitialValue: String?,
    inputFilter: (String) -> String,
    inputValueRange: ClosedFloatingPointRange<Float>,
    onDismissRequest: () -> Unit,
    onDismissFinished: () -> Unit,
    onConfirm: (String, String?) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val backdrop = LocalPageBackdrop.current

    GlassDialog(
        show = showDialog,
        backdrop = backdrop,
        title = title,
        summary = summary,
        onDismissRequest = onDismissRequest,
        onDismissFinished = onDismissFinished,
    ) {
        var text by rememberSaveable(initialValue) { mutableStateOf(initialValue) }
        var secondText by
            rememberSaveable(secondInitialValue) {
                mutableStateOf(secondInitialValue ?: "")
            }
        val hasSecondInput = secondInitialValue != null

        if (hasSecondInput) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SliderInputField(
                    value = text,
                    label = label,
                    useLabelAsPlaceholder = useLabelAsPlaceholder,
                    imeAction = ImeAction.Next,
                    modifier = Modifier.weight(1f),
                    onValueChange = { newValue ->
                        text = inputFilter(newValue)
                    },
                )
                SliderInputField(
                    value = secondText,
                    label = label,
                    useLabelAsPlaceholder = useLabelAsPlaceholder,
                    imeAction = ImeAction.Done,
                    modifier = Modifier.weight(1f),
                    onValueChange = { newValue ->
                        secondText = inputFilter(newValue)
                    },
                )
            }
        } else {
            SliderInputField(
                value = text,
                label = label,
                useLabelAsPlaceholder = useLabelAsPlaceholder,
                imeAction = ImeAction.Done,
                modifier = Modifier.padding(bottom = 16.dp),
                onValueChange = { newValue ->
                    text = inputFilter(newValue)
                },
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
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
                    val inputValue = text.toFloatOrNull() ?: 0f
                    val firstValid =
                        inputValue >= inputValueRange.start &&
                            inputValue <= inputValueRange.endInclusive
                    val secondValue = secondText.toFloatOrNull()
                    val secondValid =
                        !hasSecondInput ||
                            (secondValue != null &&
                                secondValue >= inputValueRange.start &&
                                secondValue <= inputValueRange.endInclusive)
                    if (firstValid && secondValid) {
                        onConfirm(text.trim(), if (hasSecondInput) secondText.trim() else null)
                    }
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

@Composable
private fun SliderInputField(
    value: String,
    label: String,
    useLabelAsPlaceholder: Boolean,
    imeAction: ImeAction,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    GlassTextField(
        modifier = modifier,
        value = value,
        label = label,
        useLabelAsPlaceholder = useLabelAsPlaceholder,
        singleLine = true,
        keyboardOptions =
            KeyboardOptions(
                keyboardType = KeyboardType.Number,
                imeAction = imeAction,
            ),
        onValueChange = onValueChange,
    )
}
