package javax.jmdns.impl

import java.io.IOException
import java.net.InetAddress
import javax.jmdns.JmDNS
import javax.jmdns.impl.constants.DNSConstants
import javax.jmdns.impl.constants.DNSRecordClass
import javax.jmdns.impl.constants.DNSRecordType

/**
 * JmDNS only exposes service discovery, so host name resolution uses its query sender and cache directly.
 *
 * The helper lives in this package because the address records' [InetAddress] accessor is package-private.
 */
object JmDnsHostLookup {
    fun normalizeHostName(host: String): String {
        var name = host.trim().trimEnd('.').lowercase()
        if (!name.endsWith(".local")) name += ".local"
        return "$name."
    }

    /** Send A and AAAA questions for [hostFqdn]; responses arrive on the JmDNS listener and fill its cache. */
    fun requestAddresses(
        dns: JmDNS,
        hostFqdn: String,
    ) {
        val impl = dns as? JmDNSImpl ?: return
        val outgoing = DNSOutgoing(DNSConstants.FLAGS_QR_QUERY)
        outgoing.addQuestion(DNSQuestion.newQuestion(hostFqdn, DNSRecordType.TYPE_A, DNSRecordClass.CLASS_IN, false))
        outgoing.addQuestion(DNSQuestion.newQuestion(hostFqdn, DNSRecordType.TYPE_AAAA, DNSRecordClass.CLASS_IN, false))
        try {
            impl.send(outgoing)
        } catch (_: IOException) {
            // A later retry sends the query again.
        }
    }

    fun cachedAddresses(
        dns: JmDNS,
        hostFqdn: String,
    ): List<InetAddress> {
        val impl = dns as? JmDNSImpl ?: return emptyList()
        val now = System.currentTimeMillis()
        val types = listOf(DNSRecordType.TYPE_A, DNSRecordType.TYPE_AAAA)
        return types.flatMap { type ->
            impl.cache
                .getDNSEntryList(hostFqdn, type, DNSRecordClass.CLASS_ANY)
                .filterIsInstance<DNSRecord.Address>()
                .filter { !it.isExpired(now) }
                .mapNotNull { it.address }
        }
    }
}
