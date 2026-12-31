package io.github.miuzarte.scrcpyforandroid.models

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceModelsTest {
    @Test
    fun parseDirectAddresses() {
        assertEquals(DeviceAddress.Direct("192.168.1.103", 40445), DeviceAddress.parse("192.168.1.103:40445"))
        assertEquals(DeviceAddress.Direct("192.168.1.103", 40445), DeviceAddress.parse(" 192.168.1.103：40445 "))
        assertEquals(DeviceAddress.Direct("192.168.1.103", 5555), DeviceAddress.parse("192.168.1.103"))
        assertEquals(DeviceAddress.Direct("fe80::1", 5555), DeviceAddress.parse("fe80::1"))
        assertEquals(DeviceAddress.Direct("::ffff:192.168.1.1", 5555), DeviceAddress.parse("::ffff:192.168.1.1"))
        assertEquals(DeviceAddress.Direct("fe80::1", 40445), DeviceAddress.parse("[fe80::1]:40445"))
        assertEquals(DeviceAddress.Direct("android-device.local", 5555), DeviceAddress.parse("android-device.local"))
        assertEquals(DeviceAddress.Direct("android-device.local.", 5555), DeviceAddress.parse("android-device.local."))
        assertEquals(DeviceAddress.Direct("example.com", 5555), DeviceAddress.parse("example.com:5555"))
        assertEquals(DeviceAddress.Direct("localhost", 5555), DeviceAddress.parse("localhost"))
        assertEquals(DeviceAddress.Direct("dev-123.local", 5555), DeviceAddress.parse("dev-123.local"))
        assertNull(DeviceAddress.parse("  "))
    }

    @Test
    fun rejectInvalidDirectAddresses() {
        assertNull(DeviceAddress.parse("999.999.999.999:99999"))
        assertNull(DeviceAddress.parse("999.999.999.999:99999:1"))
        assertNull(DeviceAddress.parse("192.168.1.1:5555:1"))
        assertNull(DeviceAddress.parse("[fe80:::1]:5555"))
        assertNull(DeviceAddress.parse("192.168.1.256:5555"))
        assertNull(DeviceAddress.parse("192.168.1.-1:5555"))
        assertNull(DeviceAddress.parse("192.+1.1.1"))
        assertNull(DeviceAddress.parse("-0.168.1.1"))
        assertNull(DeviceAddress.parse("484647694"))
        assertNull(DeviceAddress.parse("484647694:5555"))
        assertNull(DeviceAddress.parse("192.168.1.1:0"))
        assertNull(DeviceAddress.parse("android-device.local:65536"))
        assertNull(DeviceAddress.parse("android-device.local:"))
        assertNull(DeviceAddress.parse("[fe80::1]:abc"))
        assertNull(DeviceAddress.parse("android-device.local:+5555"))
        assertNull(DeviceAddress.parse("192.168.1"))
        assertNull(DeviceAddress.parse("1.2.3.4.5"))
        assertNull(DeviceAddress.parse("-bad.local"))
        assertNull(DeviceAddress.parse("bad-.local"))
        assertNull(DeviceAddress.parse("bad..local"))
        assertNull(DeviceAddress.parse("bad_host.local"))
        assertNull(DeviceAddress.parse("bad!host.local"))
        assertNull(DeviceAddress.parse("${"a".repeat(64)}.local"))
        assertNull(DeviceAddress.parse(List(4) { "a".repeat(63) }.joinToString(".")))
        assertEquals(DeviceAddress.Direct("10.0.0.255", 65535), DeviceAddress.parse("10.0.0.255:65535"))
        assertEquals(DeviceAddress.Direct("fe80::1", 1), DeviceAddress.parse("[fe80::1]:1"))
    }

    @Test
    fun parseMdnsServiceNames() {
        val connect = DeviceAddress.Mdns("adb-9b4a818-l1PKpU", AdbMdnsServiceType.Connect)
        assertEquals(connect, DeviceAddress.parse("adb-9b4a818-l1PKpU._adb-tls-connect._tcp"))
        assertEquals(connect, DeviceAddress.parse("adb-9b4a818-l1PKpU._adb-tls-connect._tcp."))
        assertEquals(connect, DeviceAddress.parse("adb-9b4a818-l1PKpU._adb-tls-connect._tcp.local."))
        assertEquals(
            DeviceAddress.Mdns("adb-xyz", AdbMdnsServiceType.Pairing),
            DeviceAddress.parse("adb-xyz._adb-tls-pairing._tcp"),
        )
        assertEquals("adb-9b4a818-l1PKpU._adb-tls-connect._tcp", connect.toDeviceString())
        assertNull(DeviceAddress.parse("._adb-tls-connect._tcp"))
    }

    @Test
    fun parseUsbAddress() {
        assertEquals(DeviceAddress.Usb("0x18d1/0x4ee7", 3), DeviceAddress.parse("usb:0x18d1/0x4ee7#3"))
        assertEquals(DeviceAddress.Usb("0x18d1/0x4ee7", null), DeviceAddress.parse("usb:0x18d1/0x4ee7"))
        assertNull(DeviceAddress.parse("usb:not-a-vid-pid"))
    }

    @Test
    fun identityIgnoresCaseAndTrailingDot() {
        assertEquals(
            DeviceAddress.Direct("Android.Local", 5555).identityKey(),
            DeviceAddress.Direct("android.local.", 5555).identityKey(),
        )
        assertEquals(
            DeviceAddress.Mdns("adb-ABC", AdbMdnsServiceType.Connect).identityKey(),
            DeviceAddress.Mdns("adb-abc", AdbMdnsServiceType.Connect).identityKey(),
        )
        assertFalse(
            DeviceAddress.Mdns("adb-abc", AdbMdnsServiceType.Connect).identityKey() ==
                DeviceAddress.Mdns("adb-abc", AdbMdnsServiceType.Pairing).identityKey()
        )
        assertFalse(DeviceAddress.Direct("192.168.1.103", 40445).identityKey() == DeviceAddress.Direct("192.168.1.103", 5555).identityKey())
    }

    @Test
    fun connectionTargetKeepsStableAddress() {
        val mdns = DeviceAddress.Mdns("adb-abc", AdbMdnsServiceType.Connect)
        val target = ConnectionTarget(host = "192.168.1.103", port = 40445, address = mdns)
        assertEquals("192.168.1.103:40445", target.toString())
        assertEquals(mdns, target.address)
        assertNull(ConnectionTarget.unmarshalFrom("adb-abc._adb-tls-connect._tcp"))

        val direct = ConnectionTarget.unmarshalFrom("192.168.1.103:40445")
        assertNotNull(direct)
        assertEquals(DeviceAddress.Direct("192.168.1.103", 40445), direct!!.address)
        assertEquals("192.168.1.103:40445", direct.host + ":" + direct.port)
    }

    @Test
    fun mdnsShortcutMatchesResolvedTargetAndKeepsName() {
        val mdns = DeviceAddress.Mdns("adb-9b4a818-l1PKpU", AdbMdnsServiceType.Connect)
        val shortcut =
            DeviceShortcut(
                id = "1",
                name = "My phone",
                addresses = listOf(mdns.toDeviceString(), "192.168.1.20:5555"),
            )
        val target = ConnectionTarget(host = "192.168.1.103", port = 40445, address = mdns)
        assertTrue(shortcut.matchesAddress(target))
        assertEquals("My phone", shortcut.name)
        assertEquals(mdns.toDeviceString(), shortcut.displayAddress)
        assertEquals("adb-9b4a818-l1PKpU", shortcut.host)
        assertFalse(shortcut.matchesHost("192.168.1.103"))

        val shortcuts = DeviceShortcuts(listOf(shortcut))
        val renamed = shortcuts.updateNameByAddress(mdns, "Renamed", updateNameOnlyWhenEmpty = false)
        assertEquals("Renamed", renamed.get("1")!!.name)
        assertEquals(2, renamed.get("1")!!.addresses.size)
    }

    @Test
    fun addIfAbsentDoesNotOverwriteExistingDevice() {
        val mdns = DeviceAddress.Mdns("adb-abc", AdbMdnsServiceType.Connect)
        val existing =
            DeviceShortcut(
                id = "1",
                name = "Keep me",
                addresses = listOf(mdns.toDeviceString(), "192.168.1.20:5555"),
            )
        val shortcuts = DeviceShortcuts(listOf(existing))
        val unchanged = shortcuts.addIfAbsent(mdns)
        assertEquals(shortcuts, unchanged)
        assertEquals("Keep me", unchanged.get("1")!!.name)
        assertEquals(2, unchanged.get("1")!!.addresses.size)

        val added = shortcuts.addIfAbsent(DeviceAddress.Mdns("adb-new", AdbMdnsServiceType.Connect))
        assertEquals(2, added.size)
        assertEquals("adb-new._adb-tls-connect._tcp", added.last().displayAddress)
    }

    @Test
    fun upsertByHostOnlyUpdatesDirectAddresses() {
        val mdns = DeviceAddress.Mdns("adb-abc", AdbMdnsServiceType.Connect)
        val shortcut =
            DeviceShortcut(
                id = "1",
                name = "Phone",
                addresses = listOf(mdns.toDeviceString(), "192.168.1.103:40445", "192.168.1.200:5555"),
            )
        val updated = DeviceShortcuts(listOf(shortcut)).upsertByHost("192.168.1.103", 41000)
        val device = updated.get("1")!!
        assertEquals("Phone", device.name)
        assertEquals(listOf(mdns.toDeviceString(), "192.168.1.103:41000", "192.168.1.200:5555"), device.addresses)

        val added = DeviceShortcuts(emptyList()).upsertByHost("192.168.1.50", 37000)
        assertEquals(1, added.size)
        assertEquals("192.168.1.50:37000", added.first().displayAddress)
    }

    @Test
    fun shortcutSerializationKeepsMdnsName() {
        val mdns = "adb-abc._adb-tls-connect._tcp"
        val source = DeviceShortcuts(listOf(DeviceShortcut(id = "7", name = "Phone", addresses = listOf(mdns))))
        val restored = DeviceShortcuts.unmarshalFrom(source.marshalToString())
        assertEquals(mdns, restored.get("7")!!.displayAddress)
        assertEquals("Phone", restored.get("7")!!.name)
    }

    @Test
    fun directBlacklistSurvivesPortChanges() {
        val blocked = DeviceAddress.Direct("192.168.1.5", 40445).reconnectBlacklistKeys()
        assertTrue(DeviceAddress.Direct("192.168.1.5", 40445).isReconnectBlocked(blocked))
        assertTrue(DeviceAddress.Direct("192.168.1.5", 5555).isReconnectBlocked(blocked))
        assertTrue(DeviceAddress.Direct("192.168.1.5".uppercase(), 38301).isReconnectBlocked(blocked))
        assertFalse(DeviceAddress.Direct("192.168.1.6", 40445).isReconnectBlocked(blocked))
        assertFalse(DeviceAddress.Mdns("adb-abc", AdbMdnsServiceType.Connect).isReconnectBlocked(blocked))
    }

    @Test
    fun mdnsBlacklistUsesServiceIdentity() {
        val service = DeviceAddress.Mdns("adb-ABC", AdbMdnsServiceType.Connect)
        val blocked = service.reconnectBlacklistKeys()
        assertTrue(DeviceAddress.Mdns("adb-abc", AdbMdnsServiceType.Connect).isReconnectBlocked(blocked))
        assertFalse(DeviceAddress.Mdns("adb-abc", AdbMdnsServiceType.Pairing).isReconnectBlocked(blocked))
        assertFalse(DeviceAddress.Direct("192.168.1.103", 38301).isReconnectBlocked(blocked))
    }

    @Test
    fun serviceTypeParsingIgnoresCaseAndLocalSuffix() {
        assertEquals(
            AdbMdnsServiceType.Connect,
            AdbMdnsServiceType.fromServiceType("_ADB-TLS-CONNECT._TCP.LOCAL."),
        )
        assertEquals(
            AdbMdnsServiceType.Pairing,
            AdbMdnsServiceType.fromServiceType("_adb-tls-pairing._tcp"),
        )
    }
}
