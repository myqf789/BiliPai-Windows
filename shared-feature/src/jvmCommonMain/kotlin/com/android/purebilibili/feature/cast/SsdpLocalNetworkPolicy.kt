package com.android.purebilibili.feature.cast

import com.android.purebilibili.core.platform.PlatformContext
import java.net.Inet4Address
import java.net.MulticastSocket
import java.net.NetworkInterface

internal data class SsdpLocalNetworkBinding(
    val networkInterface: NetworkInterface?,
    val ipv4Address: Inet4Address?,
    val transportLabel: String,
    val bindSocket: (MulticastSocket) -> Unit = {},
)

internal expect object SsdpPlatformNetwork {
    fun resolveLocalNetworkBinding(context: PlatformContext): SsdpLocalNetworkBinding
    fun acquireMulticastLock(context: PlatformContext): AutoCloseable?
}

internal fun scoreLocalNetwork(
    hasWifi: Boolean,
    hasEthernet: Boolean,
    hasVpn: Boolean,
    notVpnCapability: Boolean,
): Int {
    if (!hasWifi && !hasEthernet) return -1
    var score = 0
    if (hasWifi) score += 10
    if (hasEthernet) score += 8
    if (!hasVpn) score += 5
    if (notVpnCapability) score += 3
    return score
}

/**
 * Accept both M-SEARCH unicast replies and passive ssdp:alive NOTIFY adverts.
 */
internal fun isUsableSsdpDiscoveryMessage(firstLine: String, nts: String): Boolean {
    val line = firstLine.trim()
    if (line.startsWith("HTTP/1.", ignoreCase = true) && line.contains("200")) return true
    if (line.startsWith("NOTIFY", ignoreCase = true)) {
        return nts.isBlank() || nts.equals("ssdp:alive", ignoreCase = true)
    }
    return false
}
