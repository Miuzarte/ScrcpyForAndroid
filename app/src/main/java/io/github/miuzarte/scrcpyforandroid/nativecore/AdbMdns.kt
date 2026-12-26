package io.github.miuzarte.scrcpyforandroid.nativecore

import android.content.Context
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.wifi.WifiManager
import android.util.Log
import io.github.miuzarte.scrcpyforandroid.models.AdbMdnsServiceType
import io.github.miuzarte.scrcpyforandroid.models.DeviceAddress
import io.github.miuzarte.scrcpyforandroid.models.ResolvedEndpoint
import java.io.Closeable
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import javax.jmdns.JmDNS
import javax.jmdns.ServiceEvent
import javax.jmdns.ServiceInfo
import javax.jmdns.ServiceListener
import javax.jmdns.impl.JmDnsHostLookup

/** One resolved ADB mDNS service; [hostAddresses] keeps only addresses usable for the socket connect. */
data class MdnsServiceInstance(
    val serviceType: AdbMdnsServiceType,
    val instanceName: String,
    val hostAddresses: List<InetAddress>,
    val port: Int,
) {
    val address: DeviceAddress.Mdns
        get() = DeviceAddress.Mdns(instanceName, serviceType)

    val endpoints: List<ResolvedEndpoint>
        get() =
            hostAddresses
                .sortedBy { it !is Inet4Address }
                .mapNotNull { address -> address.hostAddress?.let { ResolvedEndpoint(it, port) } }
                .distinctBy { it.toString() }

    fun matchesHost(host: String): Boolean = hostAddresses.any { it.hostAddress?.equals(host, ignoreCase = true) == true }
}

/**
 * Process-wide JmDNS runtime for ADB wireless debugging.
 *
 * JmDNS binds one socket per local interface address, so the runtime owns one instance per eligible IPv4 address. Instances are reused
 * across discovery and resolution calls, rebuilt when the local interface set changes, and active browse listeners are moved to the new
 * instances. A non-reference-counted [WifiManager.MulticastLock] is held only while discovery or resolution is active.
 */
internal object AdbMdns {
    private const val TAG = "AdbMdns"
    private const val JMDNS_NAME = "scrcpy-for-android"
    private const val QUERY_RETRY_MS = 400L
    private const val RESOLUTION_GRACE_MS = 150L
    private const val POLL_INTERVAL_MS = 25L

    private class BrowseRegistration(
        val types: Set<AdbMdnsServiceType>,
        val includeLanDevices: Boolean,
        val onChanged: (List<MdnsServiceInstance>) -> Unit,
    ) {
        val services = ConcurrentHashMap<String, MdnsServiceInstance>()

        @Volatile var attachedInstances: List<JmDNS> = emptyList()

        @Volatile var closed: Boolean = false
        var listener: ServiceListener? = null
    }

    private val lock = Any()
    private var appContext: Context? = null
    private var wifiManager: WifiManager? = null
    private var connectivityManager: ConnectivityManager? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null
    private var refreshExecutor: ExecutorService? = null
    private val refreshPending = AtomicBoolean(false)
    private var multicastLock: WifiManager.MulticastLock? = null
    private var lockHeld = false
    private var activeOperations = 0
    private var instances: List<JmDNS> = emptyList()
    private var interfaceSignature: List<String> = emptyList()
    private val registrations = mutableListOf<BrowseRegistration>()

    @Volatile private var closed = false

    fun init(context: Context) {
        val applicationContext = context.applicationContext
        val manager = applicationContext.getSystemService(ConnectivityManager::class.java)
        var newCallback: ConnectivityManager.NetworkCallback? = null
        synchronized(lock) {
            appContext = applicationContext
            wifiManager = applicationContext.getSystemService(WifiManager::class.java)
            connectivityManager = manager
            closed = false
            if (refreshExecutor == null || refreshExecutor?.isShutdown == true) {
                refreshExecutor = Executors.newSingleThreadExecutor { runnable ->
                    Thread(runnable, "adb-mdns-refresh").apply { isDaemon = true }
                }
            }
            refreshPending.set(false)
            if (networkCallback == null) {
                val callback =
                    object : ConnectivityManager.NetworkCallback() {
                        override fun onAvailable(network: Network) {
                            scheduleRefresh()
                        }

                        override fun onLost(network: Network) {
                            scheduleRefresh()
                        }

                        override fun onLinkPropertiesChanged(
                            network: Network,
                            linkProperties: LinkProperties,
                        ) {
                            scheduleRefresh()
                        }
                    }
                networkCallback = callback
                newCallback = callback
            }
        }
        val callback = newCallback ?: return
        val result = runCatching {
            if (manager == null) error("ConnectivityManager unavailable")
            manager.registerDefaultNetworkCallback(callback)
        }
        result.onFailure { error ->
            Log.w(TAG, "registerDefaultNetworkCallback failed", error)
            synchronized(lock) {
                if (networkCallback === callback) networkCallback = null
            }
        }
        if (result.isSuccess) {
            val unregister = synchronized(lock) { closed || networkCallback !== callback }
            if (unregister) {
                manager?.let { cm ->
                    runCatching { cm.unregisterNetworkCallback(callback) }
                }
            }
        }
    }

    fun shutdown() {
        var callbackToUnregister: ConnectivityManager.NetworkCallback? = null
        var executor: ExecutorService? = null
        val callbacks = mutableListOf<BrowseRegistration>()
        synchronized(lock) {
            closed = true
            callbackToUnregister = networkCallback
            networkCallback = null
            executor = refreshExecutor
            refreshExecutor = null
            refreshPending.set(false)
            for (registration in registrations) {
                detachRegistrationLocked(registration)
                registration.closed = true
                registration.services.clear()
                callbacks += registration
            }
            registrations.clear()
            closeInstancesLocked()
            interfaceSignature = emptyList()
            if (lockHeld) {
                runCatching { multicastLock?.release() }
                lockHeld = false
            }
            activeOperations = 0
        }
        callbackToUnregister?.let { callback ->
            runCatching { connectivityManager?.unregisterNetworkCallback(callback) }
        }
        executor?.shutdownNow()
        for (registration in callbacks) {
            runCatching { registration.onChanged(emptyList()) }
        }
    }

    /**
     * Browse services continuously until the returned handle is closed. Callbacks run on JmDNS threads and receive the current resolved
     * service list sorted by type and instance name.
     */
    fun browse(
        types: Set<AdbMdnsServiceType>,
        includeLanDevices: Boolean = true,
        onChanged: (List<MdnsServiceInstance>) -> Unit,
    ): Closeable {
        val registration = BrowseRegistration(types, includeLanDevices, onChanged)
        if (beginOperation(registration) == null) {
            registration.closed = true
            return Closeable {}
        }
        var handleClosed = false
        return Closeable {
            if (handleClosed) return@Closeable
            handleClosed = true
            closeBrowse(registration)
        }
    }

    /**
     * Wait for one service matching either its instance name or a resolved host address.
     *
     * Blocking; callers run this on a worker thread. Thread interruption stops waiting early.
     */
    fun findService(
        type: AdbMdnsServiceType,
        timeoutMs: Long,
        includeLanDevices: Boolean = true,
        matchInstanceName: String? = null,
        matchHostAddress: String? = null,
    ): MdnsServiceInstance? {
        val result = AtomicReference<MdnsServiceInstance?>()
        val latch = CountDownLatch(1)
        val handle =
            browse(setOf(type), includeLanDevices) { list ->
                val match = list.firstOrNull { service ->
                    (matchInstanceName == null || service.instanceName.equals(matchInstanceName, ignoreCase = true)) &&
                        (matchHostAddress == null || service.matchesHost(matchHostAddress))
                }
                if (match != null && result.compareAndSet(null, match)) latch.countDown()
            }
        try {
            val deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(timeoutMs.coerceAtLeast(0))
            while (result.get() == null && !closed) {
                val remaining = deadline - System.nanoTime()
                if (remaining <= 0) break
                try {
                    if (latch.await(minOf(remaining, TimeUnit.MILLISECONDS.toNanos(50)), TimeUnit.NANOSECONDS)) break
                } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                    break
                }
            }
        } finally {
            runCatching { handle.close() }
        }
        return result.get()
    }

    /** Collect the services announced within [timeoutMs], then stop browsing. Blocking; thread interruption stops early. */
    fun listServices(
        type: AdbMdnsServiceType,
        timeoutMs: Long,
        includeLanDevices: Boolean = true,
    ): List<MdnsServiceInstance> {
        val latest = AtomicReference<List<MdnsServiceInstance>>(emptyList())
        val handle =
            browse(setOf(type), includeLanDevices) { list ->
                latest.set(list)
            }
        try {
            val deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(timeoutMs.coerceAtLeast(0))
            while (System.nanoTime() < deadline && !closed) {
                val remaining = (deadline - System.nanoTime()) / 1_000_000
                if (remaining <= 0) break
                try {
                    Thread.sleep(minOf(remaining, 50L))
                } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                    break
                }
            }
        } finally {
            runCatching { handle.close() }
        }
        return latest.get()
    }

    /** Resolve a `.local` host name to its A/AAAA records, IPv4 first. Blocking; thread interruption stops early. */
    fun resolveLocalHost(
        hostName: String,
        timeoutMs: Long,
    ): List<InetAddress> {
        val fqdn = JmDnsHostLookup.normalizeHostName(hostName)
        val result = LinkedHashMap<String, InetAddress>()
        var firstFoundAt = -1L
        if (beginOperation() == null) return emptyList()
        try {
            val deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(timeoutMs.coerceAtLeast(0))
            var lastQueryAt = 0L
            while (!closed) {
                val current = currentInstances()
                val now = System.currentTimeMillis()
                if (current.isEmpty() || now - lastQueryAt >= QUERY_RETRY_MS) {
                    lastQueryAt = now
                    for (jmdns in current) {
                        runCatching { JmDnsHostLookup.requestAddresses(jmdns, fqdn) }
                    }
                }
                var foundNew = false
                for (jmdns in current) {
                    val nif = networkInterfaceOf(jmdns)
                    for (address in JmDnsHostLookup.cachedAddresses(jmdns, fqdn)) {
                        val scoped = address.withScope(nif)
                        val key = scoped.hostAddress
                        if (key != null && result.putIfAbsent(key, scoped) == null) foundNew = true
                    }
                }
                if (foundNew && firstFoundAt < 0) firstFoundAt = now
                if (firstFoundAt >= 0 && now - firstFoundAt >= RESOLUTION_GRACE_MS) break
                if (System.nanoTime() >= deadline) break
                try {
                    Thread.sleep(POLL_INTERVAL_MS)
                } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                    break
                }
            }
        } finally {
            endOperation()
        }
        return result.values.sortedBy { it !is Inet4Address }
    }

    private fun scheduleRefresh() {
        if (closed) return
        if (!refreshPending.compareAndSet(false, true)) return
        val executor = synchronized(lock) { if (closed) null else refreshExecutor }
        if (executor == null) {
            refreshPending.set(false)
            return
        }
        runCatching {
            executor.execute {
                refreshPending.set(false)
                refreshInstances()
            }
        }
            .onFailure { refreshPending.set(false) }
    }

    /** Called from the network callback thread; rebuild instances and reattach browse listeners when interfaces changed. */
    private fun refreshInstances() {
        val emptied: List<BrowseRegistration>
        synchronized(lock) {
            if (closed || activeOperations == 0) return
            emptied = ensureStartedLocked()
        }
        for (registration in emptied) publish(registration)
    }

    private fun beginOperation(registration: BrowseRegistration? = null): List<JmDNS>? {
        val emptied = mutableListOf<BrowseRegistration>()
        val snapshot =
            synchronized(lock) {
                if (closed) return null
                var started = false
                try {
                    emptied += ensureStartedLocked()
                    activeOperations++
                    started = true
                    acquireLockLocked()
                    if (registration != null) {
                        registrations += registration
                        attachRegistrationLocked(registration, instances)
                    }
                    instances.toList()
                } catch (error: Exception) {
                    Log.w(TAG, "JmDNS initialization failed", error)
                    if (started) {
                        if (registration != null) {
                            detachRegistrationLocked(registration)
                            registrations.remove(registration)
                        }
                        activeOperations = (activeOperations - 1).coerceAtLeast(0)
                        releaseLockIfIdleLocked()
                    }
                    null
                }
            }
        for (reg in emptied) publish(reg)
        return snapshot
    }

    private fun closeBrowse(registration: BrowseRegistration) {
        synchronized(lock) {
            if (!registrations.remove(registration)) return
            registration.closed = true
            detachRegistrationLocked(registration)
            registration.services.clear()
            activeOperations = (activeOperations - 1).coerceAtLeast(0)
            releaseLockIfIdleLocked()
        }
    }

    private fun endOperation() {
        synchronized(lock) {
            activeOperations = (activeOperations - 1).coerceAtLeast(0)
            releaseLockIfIdleLocked()
        }
    }

    private fun releaseLockIfIdleLocked() {
        if (activeOperations == 0 && lockHeld) {
            runCatching { multicastLock?.release() }
            lockHeld = false
        }
    }

    private fun currentInstances(): List<JmDNS> = synchronized(lock) { if (closed) emptyList() else instances.toList() }

    /** Return active registrations whose cached services were cleared because instances were rebuilt. */
    private fun ensureStartedLocked(): List<BrowseRegistration> {
        val addresses = localIPv4Addresses()
        val signature = addresses.mapNotNull { it.hostAddress }.sorted()
        if (signature == interfaceSignature && instances.isNotEmpty()) return emptyList()
        val active = registrations.toList()
        for (registration in active) detachRegistrationLocked(registration)
        closeInstancesLocked()
        val created = createInstancesLocked(addresses)
        instances = created
        interfaceSignature = signature
        Log.i(TAG, "JmDNS instances ready on ${signature.ifEmpty { listOf("default") }}")
        for (registration in active) {
            if (registration.closed) continue
            registration.services.clear()
            attachRegistrationLocked(registration, created)
        }
        return active.filter { !it.closed }
    }

    private fun createInstancesLocked(addresses: List<InetAddress>): List<JmDNS> {
        val created = mutableListOf<JmDNS>()
        for (address in addresses) {
            runCatching { JmDNS.create(address, JMDNS_NAME) }
                .onSuccess { created += it }
                .onFailure { Log.w(TAG, "JmDNS.create failed on ${address.hostAddress}", it) }
        }
        if (created.isEmpty()) {
            runCatching { JmDNS.create(null, JMDNS_NAME) }
                .onSuccess { created += it }
                .onFailure { Log.w(TAG, "JmDNS.create fallback failed", it) }
        }
        return created
    }

    private fun closeInstancesLocked() {
        for (jmdns in instances) {
            runCatching { jmdns.close() }
        }
        instances = emptyList()
    }

    private fun attachRegistrationLocked(
        registration: BrowseRegistration,
        targets: List<JmDNS>,
    ) {
        val listener = registration.listener ?: createListener(registration).also { registration.listener = it }
        registration.attachedInstances = targets
        for (type in registration.types) {
            for (jmdns in targets) {
                runCatching { jmdns.addServiceListener(type.qualifiedType, listener) }
                    .onFailure { Log.w(TAG, "addServiceListener failed for ${type.serviceType}", it) }
            }
        }
    }

    private fun detachRegistrationLocked(registration: BrowseRegistration) {
        val listener = registration.listener ?: return
        val targets = registration.attachedInstances
        for (type in registration.types) {
            for (jmdns in targets) {
                runCatching { jmdns.removeServiceListener(type.qualifiedType, listener) }
            }
        }
        registration.attachedInstances = emptyList()
    }

    private fun createListener(registration: BrowseRegistration): ServiceListener =
        object : ServiceListener {
            private fun isActive(event: ServiceEvent): Boolean = !registration.closed && event.dns in registration.attachedInstances

            override fun serviceAdded(event: ServiceEvent) {
                if (!isActive(event)) return
                runCatching { event.dns.requestServiceInfo(event.type, event.name, false) }
            }

            override fun serviceRemoved(event: ServiceEvent) {
                if (!isActive(event)) return
                val type = AdbMdnsServiceType.fromServiceType(event.type) ?: return
                if (registration.services.remove(serviceKey(type, event.name)) != null) publish(registration)
            }

            override fun serviceResolved(event: ServiceEvent) {
                if (!isActive(event)) return
                val type = AdbMdnsServiceType.fromServiceType(event.type) ?: return
                val info = event.info ?: return
                val service = info.toServiceInstance(type, event.dns) ?: return
                if (!registration.includeLanDevices && !hasLocalHost(service.hostAddresses)) return
                val previous = registration.services.put(serviceKey(type, service.instanceName), service)
                if (previous != service) publish(registration)
            }
        }

    private fun publish(registration: BrowseRegistration) {
        if (registration.closed) return
        val list =
            registration.services.values.sortedWith(
                compareBy<MdnsServiceInstance> { it.serviceType.ordinal }.thenBy { it.instanceName.lowercase() }
            )
        runCatching { registration.onChanged(list) }
    }

    private fun acquireLockLocked() {
        if (lockHeld) return
        val manager = wifiManager ?: return
        runCatching {
            val created = manager.createMulticastLock("scrcpy-for-android-mdns")
            created.setReferenceCounted(false)
            created.acquire()
            multicastLock = created
            lockHeld = true
        }
            .onFailure { Log.w(TAG, "MulticastLock acquire failed", it) }
    }

    private fun localIPv4Addresses(): List<InetAddress> {
        val result = mutableListOf<InetAddress>()
        runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return@runCatching
            for (nif in interfaces) {
                if (!nif.isUp || nif.isLoopback || !nif.supportsMulticast()) continue
                for (address in nif.inetAddresses) {
                    if (address is Inet4Address && !address.isLoopbackAddress) result += address
                }
            }
        }
        return result.distinctBy { it.hostAddress }
    }

    private fun serviceKey(
        type: AdbMdnsServiceType,
        instanceName: String,
    ): String = "${type.serviceType}:${instanceName.lowercase()}"

    private fun ServiceInfo.toServiceInstance(
        type: AdbMdnsServiceType,
        dns: JmDNS,
    ): MdnsServiceInstance? {
        if (port <= 0) return null
        val addresses = inetAddresses?.toList().orEmpty()
        if (addresses.isEmpty()) return null
        val nif = networkInterfaceOf(dns)
        val scoped = addresses.map { it.withScope(nif) }.distinctBy { it.hostAddress }
        val rawName = name ?: return null
        val suffix = ".${type.serviceType}"
        val instanceName = if (rawName.endsWith(suffix, ignoreCase = true)) rawName.dropLast(suffix.length) else rawName
        if (instanceName.isBlank()) return null
        return MdnsServiceInstance(type, instanceName, scoped, port)
    }

    private fun networkInterfaceOf(dns: JmDNS): NetworkInterface? = runCatching {
        NetworkInterface.getByInetAddress(dns.inetAddress)
    }
        .getOrNull()

    private fun InetAddress.withScope(nif: NetworkInterface?): InetAddress {
        if (this !is Inet6Address || !isLinkLocalAddress || nif == null) return this
        val scope = nif.index
        if (scope <= 0) return this
        return runCatching { Inet6Address.getByAddress(null, address, scope) }.getOrDefault(this)
    }

    private fun hasLocalHost(addresses: List<InetAddress>): Boolean {
        val local = runCatching {
            NetworkInterface.getNetworkInterfaces()
                ?.toList()
                .orEmpty()
                .flatMap { it.inetAddresses.toList() }
                .mapNotNull { it.hostAddress }
                .toSet()
        }
            .getOrDefault(emptySet())
        return addresses.any { address ->
            val host = address.hostAddress ?: return@any false
            host in local
        }
    }
}
