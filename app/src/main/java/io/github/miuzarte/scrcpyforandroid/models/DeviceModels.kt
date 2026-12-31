package io.github.miuzarte.scrcpyforandroid.models

import android.os.Parcelable
import io.github.miuzarte.scrcpyforandroid.constants.Defaults
import io.github.miuzarte.scrcpyforandroid.storage.ScrcpyOptions
import java.net.URI
import kotlinx.parcelize.Parcelize
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** 设备连接类型枚举 */
enum class DeviceConnectionType {
    /** 无线 LAN 连接 */
    LAN,

    /** 有线 USB 连接 */
    USB,
}

class DeviceShortcuts(val devices: List<DeviceShortcut>) : List<DeviceShortcut> by devices {
    fun marshalToString(): String = DeviceShortcut.json.encodeToString(devices)

    companion object {
        fun unmarshalFrom(s: String): DeviceShortcuts {
            if (s.isBlank()) return DeviceShortcuts(emptyList())
            val trimmed = s.trim()
            if (trimmed.startsWith("[")) {
                return runCatching {
                        val list =
                            DeviceShortcut.json.decodeFromString<List<DeviceShortcut>>(trimmed).map {
                                if (it.addresses.isEmpty()) it.copy(addresses = listOf("")) else it
                            }
                        DeviceShortcuts(list)
                    }
                    .getOrDefault(DeviceShortcuts(emptyList()))
            }
            return unmarshalFromPipe(s)
        }

        private fun unmarshalFromPipe(s: String): DeviceShortcuts {
            var nextLegacyId = 1
            val list =
                s.lines().mapNotNull { raw ->
                    val firstValue = raw.split("|", limit = 2).firstOrNull()?.trim().orEmpty()
                    if (firstValue.toIntOrNull() != null) {
                        unmarshalDeviceFromPipe(raw)
                    } else {
                        unmarshalDeviceFromPipe(
                                raw,
                                fallbackId = nextLegacyId.toString(),
                            )
                            .also {
                                if (it != null) nextLegacyId++
                            }
                    }
                }
            return DeviceShortcuts(list)
        }

        private fun unmarshalDeviceFromPipe(
            s: String,
            fallbackId: String? = null,
        ): DeviceShortcut? {
            val parts = s.split("|")
            val idInData = parts.firstOrNull()?.trim()?.takeIf { it.toIntOrNull() != null }

            return if (idInData != null) {
                if (parts.size == 7) {
                    val name = parts[1].trim()
                    val host = parts[2].trim()
                    val port = parts[3].trim().toIntOrNull() ?: Defaults.ADB_PORT
                    val startScrcpyOnConnect = parts.getOrNull(4)?.trim() == "1"
                    val openFullscreenOnStart = startScrcpyOnConnect && parts.getOrNull(5)?.trim() == "1"
                    val scrcpyProfileId = parts.getOrNull(6)?.trim()?.takeUnless { it.isNullOrBlank() } ?: ScrcpyOptions.GLOBAL_PROFILE_ID

                    if (host.isNotBlank())
                        DeviceShortcut(
                            id = idInData,
                            name = name,
                            addresses = listOf("$host:$port"),
                            startScrcpyOnConnect = startScrcpyOnConnect,
                            openFullscreenOnStart = openFullscreenOnStart,
                            scrcpyProfileId = scrcpyProfileId,
                        )
                    else null
                } else null
            } else if (fallbackId != null && parts.size == 6) {
                val name = parts[0].trim()
                val host = parts[1].trim()
                val port = parts[2].trim().toIntOrNull() ?: Defaults.ADB_PORT
                val startScrcpyOnConnect = parts.getOrNull(3)?.trim() == "1"
                val openFullscreenOnStart = startScrcpyOnConnect && parts.getOrNull(4)?.trim() == "1"
                val scrcpyProfileId = parts.getOrNull(5)?.trim()?.takeUnless { it.isNullOrBlank() } ?: ScrcpyOptions.GLOBAL_PROFILE_ID

                if (host.isNotBlank())
                    DeviceShortcut(
                        id = fallbackId,
                        name = name,
                        addresses = listOf("$host:$port"),
                        startScrcpyOnConnect = startScrcpyOnConnect,
                        openFullscreenOnStart = openFullscreenOnStart,
                        scrcpyProfileId = scrcpyProfileId,
                    )
                else null
            } else null
        }
    }

    private fun getIndex(id: String) = devices.indexOfFirst { it.id == id }

    private fun getIndex(address: DeviceAddress?): Int {
        if (address == null) return -1
        val key = address.identityKey()
        return devices.indexOfFirst { device ->
            device.addresses.any { addr -> DeviceAddress.parse(addr)?.identityKey() == key }
        }
    }

    fun get(id: String) = devices.firstOrNull { it.id == id }

    fun update(
        id: String? = null,
        name: String? = null,
        startScrcpyOnConnect: Boolean? = null,
        openFullscreenOnStart: Boolean? = null,
        scrcpyProfileId: String? = null,
        updateNameOnlyWhenEmpty: Boolean = false,
        addresses: List<String>? = null,
    ): DeviceShortcuts {
        val idx = if (id != null) getIndex(id) else -1

        if (idx < 0) return this
        val old = devices[idx]

        val updatedAddresses =
            when {
                // 地址列表是编辑器的完整快照, 必须整体写入 (备选地址不能在这里被丢掉)
                addresses != null -> addresses.map { it.trim() }.filter { it.isNotBlank() }.ifEmpty { listOf("") }

                else -> old.addresses
            }

        val updated =
            DeviceShortcut(
                id = old.id,
                name =
                    when {
                        name == null -> old.name
                        updateNameOnlyWhenEmpty && old.name.isNotBlank() -> old.name
                        else -> name
                    },
                addresses = updatedAddresses,
                startScrcpyOnConnect = startScrcpyOnConnect ?: old.startScrcpyOnConnect,
                openFullscreenOnStart = openFullscreenOnStart ?: old.openFullscreenOnStart,
                scrcpyProfileId = scrcpyProfileId ?: old.scrcpyProfileId,
            )

        if (updated == old) return this

        val newList =
            devices.toMutableList().apply {
                this[idx] = updated
            }
        return DeviceShortcuts(newList)
    }

    fun upsert(
        shortcut: DeviceShortcut,
        index: Int? = null,
    ): DeviceShortcuts {
        val normalizedShortcut = normalizeId(shortcut)
        val existingById = getIndex(normalizedShortcut.id)
        val existingIdx =
            if (existingById >= 0) {
                existingById
            } else {
                getIndex(normalizedShortcut.primaryAddress)
            }
        val newList = devices.toMutableList()
        if (existingIdx >= 0) {
            val existingId = devices[existingIdx].id
            newList[existingIdx] = normalizedShortcut.copy(id = existingId)
        } else {
            if (index != null) newList.add(index, normalizedShortcut) else newList.add(normalizedShortcut)
        }
        return DeviceShortcuts(newList)
    }

    /** 记录一次 mDNS 发现得到的直连主机端口: 只更新同一 host 的直连地址 (保留名称、其它地址与用户配置), 没有该 host 的条目时新增一条 */
    fun upsertByHost(host: String, port: Int): DeviceShortcuts {
        if (host.isBlank()) return this
        val idx = devices.indexOfFirst { it.matchesHost(host) }
        if (idx < 0) {
            val address = DeviceAddress.Direct(host = host, port = port).toDeviceString()
            return upsert(DeviceShortcut(addresses = listOf(address)))
        }

        val old = devices[idx]
        val updatedAddresses =
            old.addresses.map { addr ->
                val parsed = DeviceAddress.parse(addr)
                if (parsed is DeviceAddress.Direct && parsed.host.equals(host, ignoreCase = true)) {
                    DeviceAddress.Direct(host = host, port = port).toDeviceString()
                } else {
                    addr
                }
            }
        if (updatedAddresses == old.addresses) return this

        val newList =
            devices.toMutableList().apply {
                this[idx] = old.copy(addresses = updatedAddresses)
            }
        return DeviceShortcuts(newList)
    }

    /** 新增一个以稳定地址标识的设备; 已存在同一地址时保持原条目 (名称与备选地址) 不变 */
    fun addIfAbsent(address: DeviceAddress): DeviceShortcuts {
        if (devices.any { it.matchesAddress(address) }) return this
        return upsert(DeviceShortcut(addresses = listOf(address.toDeviceString())))
    }

    /** 按稳定地址定位条目并写回设备名, mDNS 名称与解析出的 IP/端口无关 */
    fun updateNameByAddress(
        address: DeviceAddress,
        name: String,
        updateNameOnlyWhenEmpty: Boolean = false,
    ): DeviceShortcuts {
        val idx = getIndex(address)
        if (idx < 0) return this

        val old = devices[idx]
        if (old.name == name) return this
        if (updateNameOnlyWhenEmpty && old.name.isNotBlank()) return this

        val newList =
            devices.toMutableList().apply {
                this[idx] = old.copy(name = name)
            }
        return DeviceShortcuts(newList)
    }

    private fun normalizeId(shortcut: DeviceShortcut): DeviceShortcut {
        if (shortcut.id.toIntOrNull() != null) return shortcut
        return shortcut.copy(id = nextId())
    }

    private fun nextId(): String {
        val maxId = devices.maxOfOrNull { it.id.toIntOrNull() ?: 0 } ?: 0
        return (maxId + 1).toString()
    }

    fun move(fromIndex: Int, toIndex: Int): DeviceShortcuts {
        if (fromIndex !in devices.indices || toIndex !in devices.indices) return this
        if (fromIndex == toIndex) return this
        val mutable = devices.toMutableList()
        val item = mutable.removeAt(fromIndex)
        val target = if (toIndex > fromIndex) toIndex - 1 else toIndex
        mutable.add(target, item)
        return DeviceShortcuts(mutable)
    }

    fun remove(id: String) = DeviceShortcuts(devices.filterNot { it.id == id })

    fun clear() = DeviceShortcuts(emptyList())

    fun copy(devices: List<DeviceShortcut> = this.devices): DeviceShortcuts = DeviceShortcuts(devices)
}

@Serializable
data class DeviceShortcut(
    val id: String = "",
    val name: String = "",
    val addresses: List<String> = listOf(""),
    val startScrcpyOnConnect: Boolean = false,
    val openFullscreenOnStart: Boolean = false,
    val scrcpyProfileId: String = ScrcpyOptions.GLOBAL_PROFILE_ID,
) {
    val primaryAddress: DeviceAddress?
        get() = addresses.firstNotNullOfOrNull { DeviceAddress.parse(it) }

    val displayAddress: String
        get() = primaryAddress?.toDeviceString() ?: addresses.firstOrNull().orEmpty()

    val host: String
        get() =
            when (val address = primaryAddress) {
                is DeviceAddress.Direct -> address.host
                is DeviceAddress.Mdns -> address.instanceName
                is DeviceAddress.Usb -> address.vidPid
                null -> ""
            }

    val port: Int
        get() = (primaryAddress as? DeviceAddress.Direct)?.port ?: Defaults.ADB_PORT

    fun matchesAddress(target: ConnectionTarget) = matchesAddress(target.address)

    fun matchesAddress(address: DeviceAddress): Boolean = addresses.any { addr ->
        DeviceAddress.parse(addr)?.identityKey() == address.identityKey()
    }

    /** 仅匹配以直连地址保存的条目, 用于 mDNS 发现结果按解析出的主机更新端口 */
    fun matchesHost(host: String): Boolean = addresses.any { addr ->
        val parsed = DeviceAddress.parse(addr)
        parsed is DeviceAddress.Direct && parsed.host.equals(host, ignoreCase = true)
    }

    companion object {
        val json = Json { ignoreUnknownKeys = true }
    }
}

/** ADB 通过 mDNS 广播的服务类型 */
enum class AdbMdnsServiceType(val serviceType: String) {
    Connect("_adb-tls-connect._tcp"),
    Pairing("_adb-tls-pairing._tcp");

    val qualifiedType: String
        get() = "$serviceType.local."

    companion object {
        fun fromServiceType(value: String): AdbMdnsServiceType? {
            var normalized = value.trim().trimEnd('.')
            if (normalized.endsWith(".local", ignoreCase = true)) normalized = normalized.dropLast(6).trimEnd('.')
            return entries.firstOrNull { it.serviceType.equals(normalized, ignoreCase = true) }
        }
    }
}

private fun encodeHostPort(host: String, port: Int): String = if (':' in host) "[$host]:$port" else "$host:$port"

/** 设备地址的稳定表示; 连接前解析出的 IP 与端口记录在 [ConnectionTarget] 中 */
@Parcelize
sealed class DeviceAddress : Parcelable {
    data class Direct(val host: String, val port: Int = Defaults.ADB_PORT) : DeviceAddress()

    data class Mdns(val instanceName: String, val serviceType: AdbMdnsServiceType) : DeviceAddress()

    data class Usb(val vidPid: String, val deviceId: Int? = null) : DeviceAddress()

    val isLocalHost: Boolean
        get() = this is Direct && host.trimEnd('.').endsWith(".local", ignoreCase = true)

    /** 是否可作为设备列表地址保存, 排除 USB 与配对用 mDNS 服务 */
    fun isSupportedDeviceAddress(): Boolean =
        when (this) {
            is Direct -> true
            is Mdns -> serviceType == AdbMdnsServiceType.Connect
            is Usb -> false
        }

    /** 用于比较的稳定身份, 域名与 mDNS 实例名不区分大小写, 解析端点不参与 */
    fun identityKey(): String =
        when (this) {
            is Direct -> "direct:${host.trimEnd('.').lowercase()}:$port"
            is Mdns -> "mdns:${serviceType.serviceType.lowercase()}:${instanceName.lowercase()}"
            is Usb -> "usb:${vidPid.lowercase()}#${deviceId ?: ""}"
        }

    /** 手动断开后用于阻止自动重连的键; 直连地址额外按主机匹配, 端口变化后仍生效 */
    fun reconnectBlacklistKeys(): Set<String> = buildSet {
        add(identityKey())
        if (this@DeviceAddress is Direct) add("host:${host.trimEnd('.').lowercase()}")
    }

    fun isReconnectBlocked(blockedKeys: Set<String>): Boolean = reconnectBlacklistKeys().any { it in blockedKeys }

    fun toDeviceString(): String =
        when (this) {
            is Direct -> encodeHostPort(host, port)
            is Mdns -> "$instanceName.${serviceType.serviceType}"
            is Usb -> "usb:$vidPid" + (deviceId?.let { "#$it" } ?: "")
        }

    override fun toString(): String = toDeviceString()

    companion object {
        /** 解析地址输入: host:port, [host]:port, xxx.local, mDNS 服务全名, usb:0x{VID}/0x{PID}#{deviceId} */
        fun parse(input: String): DeviceAddress? {
            val text = input.trim().replace('：', ':')
            if (text.isBlank()) return null
            if (text.startsWith("usb:", ignoreCase = true)) return parseUsb(text.substring(4))
            parseMdns(text)?.let {
                return it
            }
            return parseDirect(text)
        }

        private fun parseUsb(text: String): Usb? {
            val hashIndex = text.indexOf('#')
            val vidPidPart = if (hashIndex >= 0) text.substring(0, hashIndex).trim() else text.trim()
            val deviceId = if (hashIndex >= 0) text.substring(hashIndex + 1).trim().toIntOrNull() else null
            if (!vidPidPart.matches(Regex("^0x[0-9A-Fa-f]{4}/0x[0-9A-Fa-f]{4}$"))) return null
            return Usb(vidPidPart, deviceId)
        }

        private fun parseMdns(text: String): Mdns? {
            var normalized = text.trim().trimEnd('.')
            if (normalized.endsWith(".local", ignoreCase = true)) {
                normalized = normalized.dropLast(6).trimEnd('.')
            }
            for (type in AdbMdnsServiceType.entries) {
                val suffix = ".${type.serviceType}"
                if (normalized.endsWith(suffix, ignoreCase = true)) {
                    val instance = normalized.substring(0, normalized.length - suffix.length).trim()
                    if (instance.isNotEmpty()) return Mdns(instance, type)
                }
            }
            return null
        }

        private fun parsePort(value: String): Int? {
            if (value.isEmpty() || value.any { it !in '0'..'9' }) return null
            return value.toIntOrNull()?.takeIf { it in 1..65535 }
        }

        private fun isValidIpv4(host: String): Boolean {
            val octets = host.split('.')
            return octets.size == 4 &&
                octets.all { octet ->
                    octet.isNotEmpty() && octet.length <= 3 && octet.all { it in '0'..'9' } && octet.toInt() in 0..255
                }
        }

        private fun isValidIpv6(host: String): Boolean = ':' in host && runCatching { URI("//[$host]").host }.getOrNull() == "[$host]"

        private fun isValidHostname(host: String): Boolean {
            val name = host.removeSuffix(".")
            if (name.isEmpty() || name.length > 253) return false
            val labels = name.split('.')
            val validLabels = labels.all { label ->
                label.isNotEmpty() &&
                    label.length <= 63 &&
                    !label.startsWith('-') &&
                    !label.endsWith('-') &&
                    label.all { it in 'a'..'z' || it in 'A'..'Z' || it in '0'..'9' || it == '-' }
            }
            return validLabels && labels.last().any { it !in '0'..'9' }
        }

        private fun parseDirect(input: String): Direct? {
            val host: String
            val port: Int
            if (input.startsWith('[')) {
                val closeBracket = input.indexOf(']')
                if (closeBracket < 1) return null
                host = input.substring(1, closeBracket).trim()
                port =
                    if (input.length > closeBracket + 1) {
                        if (input[closeBracket + 1] != ':') return null
                        parsePort(input.substring(closeBracket + 2).trim()) ?: return null
                    } else {
                        Defaults.ADB_PORT
                    }
            } else {
                val colonCount = input.count { it == ':' }
                if (colonCount > 1) {
                    host = input.trim()
                    port = Defaults.ADB_PORT
                } else {
                    val parts = input.split(":", limit = 2)
                    host = parts[0].trim()
                    port = if (parts.size >= 2) parsePort(parts[1].trim()) ?: return null else Defaults.ADB_PORT
                }
            }
            if (host.isBlank() || host.any { it.isWhitespace() }) return null
            val validHost =
                if (':' in host) {
                    isValidIpv6(host)
                } else {
                    isValidIpv4(host) || isValidHostname(host)
                }
            if (!validHost) return null
            if (port !in 1..65535) return null
            return Direct(host, port)
        }
    }
}

/** 解析地址后得到的连接端点 */
data class ResolvedEndpoint(
    val host: String,
    val port: Int,
) {
    override fun toString(): String = encodeHostPort(host, port)
}

@Parcelize
data class ConnectionTarget(
    val host: String,
    val port: Int = Defaults.ADB_PORT,
    val deviceId: Int? = null, // USB 设备 ID, LAN 连接时为 null
    val connectionType: DeviceConnectionType = DeviceConnectionType.LAN,
    /** 产生本次连接的稳定地址, mDNS 名称或 .local 主机名在重连时重新解析 */
    val address: DeviceAddress =
        if (connectionType == DeviceConnectionType.USB) DeviceAddress.Usb(host, deviceId) else DeviceAddress.Direct(host, port),
) : Parcelable {
    /** 输出连接目标的字符串表示 LAN 格式: host:port 或 [host]:port USB 格式: usb:0x{VID}/0x{PID}#{deviceId} */
    override fun toString(): String =
        when (connectionType) {
            DeviceConnectionType.LAN -> encodeHostPort(host, port)
            DeviceConnectionType.USB -> "usb:$host" + (deviceId?.let { "#$it" } ?: "")
        }

    companion object {
        /** 从字符串解析已解析端点的连接目标, 支持 host:port, [host]:port 和 USB 格式. mDNS 服务名需要先解析成端点, 不属于已解析目标, 返回 null. */
        fun unmarshalFrom(s: String): ConnectionTarget? =
            when (val address = DeviceAddress.parse(s)) {
                is DeviceAddress.Direct ->
                    ConnectionTarget(
                        host = address.host,
                        port = address.port,
                        deviceId = null,
                        connectionType = DeviceConnectionType.LAN,
                        address = address,
                    )

                is DeviceAddress.Usb ->
                    ConnectionTarget(
                        host = address.vidPid,
                        port = 0,
                        deviceId = address.deviceId,
                        connectionType = DeviceConnectionType.USB,
                        address = address,
                    )

                is DeviceAddress.Mdns,
                null -> null
            }
    }
}
