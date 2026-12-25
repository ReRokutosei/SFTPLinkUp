package linkup.tiny.dancer.data

import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.SocketException

data class LocalEndpoint(
    val ifaceName: String,
    val ipv4: String,
)

object NetworkInfoHelper {
    /**
     * Lists non-loopback IPv4 addresses sorted so Wi-Fi/AP interfaces appear first
     * (useful when cellular and local wireless debugging Wi-Fi are both active).
     */
    fun getLocalIpv4Addresses(): List<LocalEndpoint> = try {
        val result = mutableListOf<LocalEndpoint>()
        val interfaces = NetworkInterface.getNetworkInterfaces() ?: return emptyList()
        while (interfaces.hasMoreElements()) {
            val iface = interfaces.nextElement()
            if (!iface.isUp || iface.isLoopback || iface.isVirtual) continue
            val name = iface.name.orEmpty()
            if (name.startsWith("tun") || name.startsWith("ppp") || name.startsWith("dummy")) continue
            val addrs = iface.inetAddresses
            while (addrs.hasMoreElements()) {
                val addr = addrs.nextElement()
                if (addr is Inet4Address && !addr.isLoopbackAddress && !addr.isLinkLocalAddress) {
                    addr.hostAddress?.let { ip ->
                        result.add(LocalEndpoint(ifaceName = name, ipv4 = ip))
                    }
                }
            }
        }
        result.sortedBy { endpoint ->
            when {
                endpoint.ipv4.startsWith("192.168.50.") -> 0
                endpoint.ifaceName.startsWith("wlan") || endpoint.ifaceName.startsWith("ap") -> 1
                endpoint.ipv4.startsWith("192.168.") -> 2
                endpoint.ipv4.startsWith("10.") || endpoint.ipv4.startsWith("172.") -> 3
                else -> 4
            }
        }
    } catch (_: SocketException) {
        emptyList()
    }
}
