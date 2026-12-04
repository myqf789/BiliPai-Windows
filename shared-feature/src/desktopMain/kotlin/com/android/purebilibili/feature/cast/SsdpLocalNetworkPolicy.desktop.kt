package com.android.purebilibili.feature.cast

import com.android.purebilibili.core.platform.LocalNetworkDiscovery
import com.android.purebilibili.core.platform.LocalNetworkInterfaceInfo
import com.android.purebilibili.core.platform.PlatformContext
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface

internal actual object SsdpPlatformNetwork {
    actual fun resolveLocalNetworkBinding(context: PlatformContext): SsdpLocalNetworkBinding {
        val candidates = LocalNetworkDiscovery.listIpv4Interfaces(context)
        val selected = selectPreferredSsdpInterface(candidates)
            ?: return SsdpLocalNetworkBinding(
                networkInterface = null,
                ipv4Address = null,
                transportLabel = "none",
            )
        val inetAddr = runCatching { InetAddress.getByName(selected.ipv4Address) as? Inet4Address }.getOrNull()
        val nif = inetAddr?.let { runCatching { NetworkInterface.getByInetAddress(it) }.getOrNull() }
        val transportLabel = if (selected.supportsMulticast) "lan-multicast" else "lan-unicast"
        return SsdpLocalNetworkBinding(
            networkInterface = nif,
            ipv4Address = inetAddr,
            transportLabel = transportLabel,
        )
    }

    actual fun acquireMulticastLock(context: PlatformContext): AutoCloseable? = null

    internal fun selectPreferredSsdpInterface(
        interfaces: List<LocalNetworkInterfaceInfo>,
    ): LocalNetworkInterfaceInfo? {
        if (interfaces.isEmpty()) return null
        return interfaces.sortedWith(
            compareByDescending<LocalNetworkInterfaceInfo> { !it.isVirtualOrTunnel }
                .thenByDescending { it.supportsMulticast }
                .thenByDescending { it.ipv4Address.startsWith("192.168.") }
                .thenByDescending { it.ipv4Address.startsWith("10.") || it.ipv4Address.startsWith("172.") }
                .thenBy { it.name }
        ).firstOrNull()
    }
}
