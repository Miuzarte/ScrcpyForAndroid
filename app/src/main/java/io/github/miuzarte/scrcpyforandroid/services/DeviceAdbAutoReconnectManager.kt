package io.github.miuzarte.scrcpyforandroid.services

import android.util.Log
import io.github.miuzarte.scrcpyforandroid.models.ConnectionTarget
import io.github.miuzarte.scrcpyforandroid.models.DeviceAddress
import io.github.miuzarte.scrcpyforandroid.models.DeviceConnectionType
import io.github.miuzarte.scrcpyforandroid.models.DeviceShortcut
import io.github.miuzarte.scrcpyforandroid.models.ResolvedEndpoint
import java.io.Closeable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private const val TAG = "DeviceAdbAutoReconnectManager"

internal class DeviceAdbAutoReconnectManager(
    private val controller: ConnectionController,
    private val stateStore: ConnectionStateStore,
    private val backgroundRunner: DeviceAdbBackgroundRunner = DeviceAdbBackgroundRunner(),
) : Closeable {

    fun shouldAutoReconnect(connectionType: DeviceConnectionType): Boolean {
        return when (connectionType) {
            DeviceConnectionType.LAN -> true
            DeviceConnectionType.USB -> false
        }
    }

    private fun canKeepAliveReconnect(connectionType: DeviceConnectionType): Boolean {
        if (!shouldAutoReconnect(connectionType)) return false
        val cause = stateStore.state.value.disconnectCause
        return cause != DisconnectCause.User && cause != DisconnectCause.KillAdbOnClose
    }

    suspend fun runKeepAliveLoop(
        isForeground: () -> Boolean,
        intervalMs: Long,
        connectTimeoutMs: Long,
        keepAliveTimeoutMs: Long,
        onReconnectSuccess: suspend (ConnectionTarget) -> Unit,
        onReconnectFailure: suspend (Throwable) -> Unit,
    ) {
        withContext(backgroundRunner.dispatcher) {
            val initialTarget = stateStore.state.value.adbSession.currentTarget ?: return@withContext
            if (!shouldAutoReconnect(initialTarget.connectionType)) {
                Log.i(TAG, "runKeepAliveLoop(): USB connection, skipping keepalive loop")
                return@withContext
            }
            val identity = initialTarget.address.identityKey()
            while (
                stateStore.state.value.adbSession.isConnected &&
                    stateStore.state.value.adbSession.currentTarget?.address?.identityKey() == identity
            ) {
                if (!isForeground()) {
                    delay(intervalMs)
                    continue
                }
                delay(intervalMs)
                val alive = runCatching { controller.keepAliveCheck(keepAliveTimeoutMs) }.getOrElse { false }
                if (alive) continue
                if (!canKeepAliveReconnect(initialTarget.connectionType)) break

                try {
                    val newTarget = controller.connectAddress(initialTarget.address, connectTimeoutMs)
                    controller.handleAdbConnected(
                        newTarget,
                        stateStore.state.value.adbSession.connectedScrcpyProfileId,
                    )
                    withContext(Dispatchers.Main) { onReconnectSuccess(newTarget) }
                } catch (cancel: CancellationException) {
                    throw cancel
                } catch (error: Exception) {
                    withContext(Dispatchers.Main) { onReconnectFailure(error) }
                    break
                }
            }
        }
    }

    suspend fun runAutoReconnectLoop(
        isForeground: () -> Boolean,
        isAutoReconnectEnabled: () -> Boolean,
        isBusy: () -> Boolean,
        isAdbConnecting: () -> Boolean,
        hasActiveSession: () -> Boolean,
        savedShortcuts: () -> List<DeviceShortcut>,
        isBlacklisted: (DeviceAddress) -> Boolean,
        connectTimeoutMs: Long,
        probeTimeoutMs: Int,
        discoverTimeoutMs: Long,
        resolveTimeoutMs: Long,
        onDirectPortChanged: suspend (host: String, oldPort: Int, newPort: Int) -> Unit,
        onReconnected: suspend (device: DeviceShortcut, target: ConnectionTarget, discoveredFromMdns: Boolean) -> Unit,
        retryIntervalMs: Long,
    ) {
        withContext(backgroundRunner.dispatcher) {
            val triedShortcutAddresses = mutableSetOf<String>()
            while (!stateStore.state.value.adbSession.isConnected && isAutoReconnectEnabled()) {
                if (!isForeground() || isBusy() || isAdbConnecting() || hasActiveSession()) {
                    delay(retryIntervalMs)
                    continue
                }

                if (
                    connectSavedShortcut(
                        savedShortcuts(),
                        isAdbConnecting,
                        isBlacklisted,
                        triedShortcutAddresses,
                        resolveTimeoutMs,
                        probeTimeoutMs,
                        connectTimeoutMs,
                        onReconnected,
                    )
                ) {
                    continue
                }
                if (
                    connectDiscoveredService(
                        savedShortcuts(),
                        isAdbConnecting,
                        isBlacklisted,
                        discoverTimeoutMs,
                        connectTimeoutMs,
                        onDirectPortChanged,
                        onReconnected,
                    )
                ) {
                    continue
                }
                delay(retryIntervalMs)
            }
        }
    }

    /** Try each saved address directly; names are resolved again on every attempt so mDNS port changes are followed. */
    private suspend fun connectSavedShortcut(
        shortcuts: List<DeviceShortcut>,
        isAdbConnecting: () -> Boolean,
        isBlacklisted: (DeviceAddress) -> Boolean,
        triedAddresses: MutableSet<String>,
        resolveTimeoutMs: Long,
        probeTimeoutMs: Int,
        connectTimeoutMs: Long,
        onReconnected: suspend (DeviceShortcut, ConnectionTarget, Boolean) -> Unit,
    ): Boolean {
        for (device in shortcuts) {
            if (stateStore.state.value.adbSession.isConnected || isAdbConnecting()) return false
            for (rawAddress in device.addresses) {
                val address = DeviceAddress.parse(rawAddress) ?: continue
                if (address is DeviceAddress.Usb || address is DeviceAddress.Mdns) continue
                if (isBlacklisted(address)) continue
                val key = address.identityKey()
                if (key in triedAddresses) continue
                val endpoints =
                    try {
                        controller.resolveAddress(address, resolveTimeoutMs)
                    } catch (cancel: CancellationException) {
                        throw cancel
                    } catch (error: Exception) {
                        Log.w(TAG, "resolve failed for $rawAddress", error)
                        emptyList()
                    }
                var attempted = false
                for (endpoint in endpoints) {
                    if (stateStore.state.value.adbSession.isConnected || isAdbConnecting()) return false
                    if (!controller.probeTcpReachable(endpoint.host, endpoint.port, probeTimeoutMs)) continue
                    attempted = true
                    val target =
                        try {
                            controller.connectResolved(address, endpoint, connectTimeoutMs).also {
                                controller.handleAdbConnected(it, device.scrcpyProfileId)
                            }
                        } catch (cancel: CancellationException) {
                            throw cancel
                        } catch (error: Exception) {
                            Log.w(TAG, "connect failed for $rawAddress -> $endpoint", error)
                            continue
                        }
                    triedAddresses += key
                    withContext(Dispatchers.Main) { onReconnected(device, target, false) }
                    return true
                }
                if (attempted) triedAddresses += key
            }
        }
        return false
    }

    /** Discover `_adb-tls-connect._tcp` services and match them to saved devices by service identity or host address. */
    private suspend fun connectDiscoveredService(
        shortcuts: List<DeviceShortcut>,
        isAdbConnecting: () -> Boolean,
        isBlacklisted: (DeviceAddress) -> Boolean,
        discoverTimeoutMs: Long,
        connectTimeoutMs: Long,
        onDirectPortChanged: suspend (String, Int, Int) -> Unit,
        onReconnected: suspend (DeviceShortcut, ConnectionTarget, Boolean) -> Unit,
    ): Boolean {
        val services =
            try {
                controller.listConnectServices(discoverTimeoutMs)
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (error: Exception) {
                Log.w(TAG, "mDNS discovery failed", error)
                emptyList()
            }
        val attemptedServices = mutableSetOf<String>()
        for (service in services) {
            if (stateStore.state.value.adbSession.isConnected || isAdbConnecting()) return false
            if (!attemptedServices.add(service.address.identityKey())) continue
            val match =
                shortcuts.firstNotNullOfOrNull { device ->
                    val address =
                        device.addresses
                            .mapNotNull { DeviceAddress.parse(it) }
                            .firstOrNull { parsed ->
                                when (parsed) {
                                    is DeviceAddress.Mdns -> parsed.identityKey() == service.address.identityKey()
                                    is DeviceAddress.Direct -> service.matchesHost(parsed.host)
                                    is DeviceAddress.Usb -> false
                                }
                            } ?: return@firstNotNullOfOrNull null
                    address to device
                } ?: continue
            val (matchedAddress, device) = match
            if (isBlacklisted(matchedAddress)) continue
            val connectionAddress: DeviceAddress
            val endpoint: ResolvedEndpoint
            when (matchedAddress) {
                is DeviceAddress.Mdns -> {
                    connectionAddress = matchedAddress
                    endpoint = service.endpoints.firstOrNull() ?: continue
                }
                is DeviceAddress.Direct -> {
                    val matchedEndpoint = service.endpoints.firstOrNull { service.matchesHost(it.host) } ?: continue
                    if (matchedEndpoint.port != matchedAddress.port) {
                        withContext(Dispatchers.Main) {
                            onDirectPortChanged(matchedAddress.host, matchedAddress.port, matchedEndpoint.port)
                        }
                    }
                    endpoint = matchedEndpoint
                    connectionAddress = DeviceAddress.Direct(matchedAddress.host, matchedEndpoint.port)
                }
                is DeviceAddress.Usb -> continue
            }
            if (isBlacklisted(connectionAddress)) continue
            val target =
                try {
                    controller.connectResolved(connectionAddress, endpoint, connectTimeoutMs).also {
                        controller.handleAdbConnected(it, device.scrcpyProfileId)
                    }
                } catch (cancel: CancellationException) {
                    throw cancel
                } catch (error: Exception) {
                    Log.w(TAG, "connect failed for discovered ${service.instanceName}", error)
                    continue
                }
            withContext(Dispatchers.Main) { onReconnected(device, target, true) }
            return true
        }
        return false
    }

    override fun close() {
        backgroundRunner.close()
    }
}
