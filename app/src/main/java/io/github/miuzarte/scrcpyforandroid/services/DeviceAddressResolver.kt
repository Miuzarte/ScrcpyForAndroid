package io.github.miuzarte.scrcpyforandroid.services

import io.github.miuzarte.scrcpyforandroid.models.DeviceAddress
import io.github.miuzarte.scrcpyforandroid.models.ResolvedEndpoint
import io.github.miuzarte.scrcpyforandroid.nativecore.AdbMdns
import java.net.Inet4Address
import java.net.InetAddress
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible

/** Resolves stable device addresses (DNS names, `.local` names, mDNS service instances) into socket endpoints. */
internal class DeviceAddressResolver {
    /** IPv4 endpoints come before IPv6 endpoints so callers can prefer IPv4 and fall back on connection failure. */
    suspend fun resolve(
        address: DeviceAddress,
        timeoutMs: Long,
    ): List<ResolvedEndpoint> =
        runInterruptible(Dispatchers.IO) {
            when (address) {
                is DeviceAddress.Direct -> resolveDirect(address, timeoutMs)
                is DeviceAddress.Mdns ->
                    AdbMdns.findService(
                            type = address.serviceType,
                            timeoutMs = timeoutMs,
                            includeLanDevices = true,
                            matchInstanceName = address.instanceName,
                        )
                        ?.endpoints
                        .orEmpty()
                is DeviceAddress.Usb -> emptyList()
            }
        }

    /** Resolve local and DNS names without going through mDNS when no `.local` suffix is present. */
    fun resolveDirect(
        address: DeviceAddress.Direct,
        timeoutMs: Long,
    ): List<ResolvedEndpoint> {
        val addresses =
            if (address.isLocalHost) {
                AdbMdns.resolveLocalHost(address.host, timeoutMs)
            } else {
                runCatching { InetAddress.getAllByName(address.host).toList() }.getOrDefault(emptyList())
            }
        return addresses
            .sortedBy { it !is Inet4Address }
            .map { ResolvedEndpoint(it.hostAddress, address.port) }
            .distinctBy { it.toString() }
    }
}
