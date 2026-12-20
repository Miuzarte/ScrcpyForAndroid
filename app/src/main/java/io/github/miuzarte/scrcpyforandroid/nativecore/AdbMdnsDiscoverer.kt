package io.github.miuzarte.scrcpyforandroid.nativecore

import android.annotation.SuppressLint
import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import android.util.Log
import java.io.IOException
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

/**
 * Performs mDNS discovery for ADB TLS pairing/connect services on the local network.
 *
 * Uses Android's `NsdManager` to resolve services and returns a host:port pair when a suitable
 * service is found within the provided timeout.
 */
internal object AdbMdnsDiscoverer {

    private lateinit var nsdManager: NsdManager

    /**
     * Serializes discovery calls: NsdManager rejects a second concurrent discovery of the same
     * service type with `FAILURE_ALREADY_ACTIVE`. This is deliberately independent from the ADB
     * connection lock, so a long discovery window cannot stall connect or keep-alive work on an
     * already connected device.
     */
    private val discoveryLock = ReentrantLock()

    fun init(context: Context) {
        if (::nsdManager.isInitialized) return
        nsdManager = context.applicationContext.getSystemService(NsdManager::class.java)
    }

    /** Discover a device that advertises the ADB connect service via mDNS. */
    fun discoverConnectService(
        timeoutMs: Long,
        includeLanDevices: Boolean,
        matchInstanceName: String? = null,
        matchHostAddress: String? = null,
    ): Pair<String, Int>? {
        return discoverService(
            TLS_CONNECT,
            timeoutMs,
            includeLanDevices,
            matchInstanceName,
            matchHostAddress,
        )
    }

    /**
     * Discover a device that advertises the ADB pairing service via mDNS.
     *
     * When [matchInstanceName] is set, only the service announced under exactly that instance name
     * is resolved. The QR pairing flow generates the name itself and the device re-announces it
     * verbatim, so an exact match identifies our own pairing session instead of an unrelated device
     * that happens to be pairing nearby.
     */
    fun discoverPairingService(
        timeoutMs: Long,
        includeLanDevices: Boolean,
        matchInstanceName: String? = null,
    ): Pair<String, Int>? {
        return discoverService(TLS_PAIRING, timeoutMs, includeLanDevices, matchInstanceName, null)
    }

    private fun discoverService(
        serviceType: String,
        timeoutMs: Long,
        includeLanDevices: Boolean,
        matchInstanceName: String?,
        matchHostAddress: String?,
    ): Pair<String, Int>? = discoveryLock.withLock {
        discoverServiceLocked(
            serviceType,
            timeoutMs,
            includeLanDevices,
            matchInstanceName,
            matchHostAddress,
        )
    }

    private fun discoverServiceLocked(
        serviceType: String,
        timeoutMs: Long,
        includeLanDevices: Boolean,
        matchInstanceName: String?,
        matchHostAddress: String?,
    ): Pair<String, Int>? {
        check(::nsdManager.isInitialized) { "AdbMdnsDiscoverer is not initialized" }
        val resultPort = AtomicInteger(-1)
        val resultHost = AtomicReference<String?>(null)
        val discoveryFinished = AtomicBoolean(false)
        val latch = CountDownLatch(1)

        val discoveryListener =
            object : NsdManager.DiscoveryListener {
                override fun onDiscoveryStarted(serviceType: String) {
                    Log.v(TAG, "discovery started: $serviceType")
                }

                override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                    Log.w(TAG, "start discovery failed: $serviceType, error=$errorCode")
                    latch.countDown()
                }

                override fun onDiscoveryStopped(serviceType: String) {
                    Log.v(TAG, "discovery stopped: $serviceType")
                }

                override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {
                    Log.w(TAG, "stop discovery failed: $serviceType, error=$errorCode")
                }

                @Suppress("DEPRECATION")
                @SuppressLint("NewApi")
                override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                    if (discoveryFinished.get()) return
                    // Filtering by instance name before resolving keeps discovery cheap and
                    // avoids resolving (and later using) an unrelated device's service.
                    if (matchInstanceName != null && serviceInfo.serviceName != matchInstanceName) {
                        return
                    }
                    Log.v(TAG, "service found: ${serviceInfo.serviceName}")
                    val resolveListener =
                        object : NsdManager.ResolveListener {
                            override fun onResolveFailed(
                                serviceInfo: NsdServiceInfo,
                                errorCode: Int,
                            ) {
                                Log.v(
                                    TAG,
                                    "resolve failed: ${serviceInfo.serviceName}, error=$errorCode",
                                )
                            }

                            override fun onServiceResolved(serviceInfo: NsdServiceInfo) {
                                if (discoveryFinished.get()) return
                                val hostAddress = resolvedHostAddress(serviceInfo) ?: return
                                if (hostAddress.isBlank()) return
                                if (matchHostAddress != null && hostAddress != matchHostAddress)
                                    return

                                if (!includeLanDevices) {
                                    val isLocalHost = runCatching {
                                        NetworkInterface.getNetworkInterfaces().asSequence().any {
                                            intf ->
                                            intf.inetAddresses.asSequence().any { addr ->
                                                addr.hostAddress == hostAddress
                                            }
                                        }
                                    }
                                        .getOrDefault(false)
                                    if (!isLocalHost) return
                                    if (!isPortOpened(serviceInfo.port)) return
                                }

                                if (resultPort.compareAndSet(-1, serviceInfo.port)) {
                                    resultHost.set(hostAddress)
                                    discoveryFinished.set(true)
                                    latch.countDown()
                                }
                            }
                        }
                    runCatching {
                        nsdManager.resolveService(serviceInfo, resolveListener)
                    }
                        .onFailure { e ->
                            Log.w(TAG, "resolveService failed for ${serviceInfo.serviceName}", e)
                        }
                }

                override fun onServiceLost(serviceInfo: NsdServiceInfo) {
                    Log.v(TAG, "service lost: ${serviceInfo.serviceName}")
                }
            }

        nsdManager.discoverServices(serviceType, NsdManager.PROTOCOL_DNS_SD, discoveryListener)
        latch.await(timeoutMs, TimeUnit.MILLISECONDS)
        runCatching { nsdManager.stopServiceDiscovery(discoveryListener) }

        val port = resultPort.get()
        val host = resultHost.get()
        return if (port > 0 && !host.isNullOrBlank()) host to port else null
    }

    @Suppress("DEPRECATION")
    @SuppressLint("NewApi")
    private fun resolvedHostAddress(serviceInfo: NsdServiceInfo): String? {
        val addresses =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
                serviceInfo.hostAddresses.filterNotNull()
            else listOfNotNull(serviceInfo.host)
        // IPv4 first: converting a link-local IPv6 address to a string drops its scope
        // id (so connecting fails), and the ADB tooling pairs over IPv4 only.
        return (addresses.firstOrNull { it is Inet4Address } ?: addresses.firstOrNull())
            ?.hostAddress
    }

    private fun isPortOpened(port: Int): Boolean =
        try {
            ServerSocket().use {
                it.bind(InetSocketAddress("127.0.0.1", port), 1)
                false
            }
        } catch (_: IOException) {
            true
        }

    private const val TAG = "AdbMdnsDiscoverer"
    private const val TLS_CONNECT = "_adb-tls-connect._tcp"
    private const val TLS_PAIRING = "_adb-tls-pairing._tcp"
}
