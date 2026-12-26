package io.github.miuzarte.scrcpyforandroid.widgets

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import io.github.miuzarte.scrcpyforandroid.R
import io.github.miuzarte.scrcpyforandroid.scrcpy.Scrcpy
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.MoreConnections
import top.yukonga.miuix.kmp.icon.symbol.NoNetwork1
import top.yukonga.miuix.kmp.icon.symbol.Wlan
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.MiuixTheme.isDynamicColor

/** Visual state of the device status cards on the device page. */
internal sealed interface DeviceStatusCardState {
    data object Disconnected : DeviceStatusCardState

    /** [deviceLabel] is null while the connected device properties are not available. */
    data class Connected(val deviceLabel: String?) : DeviceStatusCardState

    data class Streaming(val sessionInfo: Scrcpy.Session.SessionInfo) : DeviceStatusCardState
}

@Composable
internal fun DeviceStatusCard(state: DeviceStatusCardState) {
    StatusCardLayout(spec = deviceStatusCardSpec(state))
}

@Composable
private fun deviceStatusCardSpec(state: DeviceStatusCardState): StatusCardSpec {
    val colorScheme = MiuixTheme.colorScheme
    val isDarkTheme = colorScheme.background.luminance() < 0.5f

    return when (state) {
        is DeviceStatusCardState.Streaming -> {
            val sessionInfo = state.sessionInfo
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

        is DeviceStatusCardState.Connected -> {
            val deviceLabel = state.deviceLabel ?: "N/A"
            StatusCardSpec(
                big =
                    StatusBigCardSpec(
                        title = stringResource(R.string.device_status_adb_connected),
                        subtitle = deviceLabel,
                        containerColor = colorScheme.primaryContainer,
                        titleColor = colorScheme.onPrimaryContainer,
                        subtitleColor = colorScheme.onPrimaryContainer,
                        icon = MiuixIcons.Symbol.Wlan.toImageVector(),
                        iconTint = colorScheme.primary.copy(alpha = 0.6f),
                    ),
                firstSmall =
                    StatusSmallCardSpec(
                        stringResource(R.string.device_status_current),
                        deviceLabel,
                    ),
                secondSmall =
                    StatusSmallCardSpec(
                        stringResource(R.string.label_status),
                        stringResource(R.string.device_status_idle),
                    ),
            )
        }

        DeviceStatusCardState.Disconnected ->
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
}
