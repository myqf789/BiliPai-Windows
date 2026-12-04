package com.android.purebilibili.feature.cast

import android.content.Context
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.appScopeContext
import com.android.purebilibili.core.util.Logger
import java.net.Inet4Address
import java.net.MulticastSocket
import java.net.NetworkInterface

internal actual object SsdpPlatformNetwork {
    private const val TAG = "SsdpDiscovery"

    actual fun resolveLocalNetworkBinding(context: PlatformContext): SsdpLocalNetworkBinding {
        val connectivityManager =
            context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val candidates = connectivityManager.allNetworks.mapNotNull { network ->
            val caps = connectivityManager.getNetworkCapabilities(network) ?: return@mapNotNull null
            val hasWifi = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
            val hasEthernet = caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
            val hasVpn = caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
            val notVpn = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
            val score = scoreLocalNetwork(
                hasWifi = hasWifi,
                hasEthernet = hasEthernet,
                hasVpn = hasVpn,
                notVpnCapability = notVpn,
            )
            if (score < 0) return@mapNotNull null
            val transportLabel = when {
                hasWifi && hasVpn -> "wifi+vpn"
                hasWifi -> "wifi"
                hasEthernet && hasVpn -> "ethernet+vpn"
                hasEthernet -> "ethernet"
                else -> "local"
            }
            Triple(network, score, transportLabel)
        }

        val preferred = candidates.maxByOrNull { it.second }
            ?: return SsdpLocalNetworkBinding(
                networkInterface = null,
                ipv4Address = null,
                transportLabel = "none",
                bindSocket = { socket ->
                    connectivityManager.activeNetwork?.let { active ->
                        runCatching { active.bindSocket(socket) }
                    }
                },
            )

        val network = preferred.first
        val linkProperties = connectivityManager.getLinkProperties(network)
        val ipv4 = resolveIpv4Address(linkProperties)
        val nif = ipv4?.let { runCatching { NetworkInterface.getByInetAddress(it) }.getOrNull() }

        return SsdpLocalNetworkBinding(
            networkInterface = nif,
            ipv4Address = ipv4,
            transportLabel = preferred.third,
            bindSocket = { socket ->
                runCatching { network.bindSocket(socket) }
                    .onSuccess { Logger.i(TAG, "📺 [DLNA] Socket FD bound to local Network object") }
                    .onFailure { error ->
                        Logger.w(TAG, "📺 [DLNA] Network.bindSocket failed: ${error.message}")
                    }
            },
        )
    }

    actual fun acquireMulticastLock(context: PlatformContext): AutoCloseable? {
        return try {
            val wifiManager =
                context.appScopeContext().getSystemService(Context.WIFI_SERVICE) as WifiManager
            val lock = wifiManager.createMulticastLock("SsdpDiscovery").apply {
                setReferenceCounted(false)
                acquire()
            }
            AutoCloseable {
                runCatching {
                    if (lock.isHeld) lock.release()
                }
            }
        } catch (e: Exception) {
            Logger.w(TAG, "📺 [DLNA] Failed to acquire multicast lock: ${e.message}")
            null
        }
    }

    private fun resolveIpv4Address(linkProperties: LinkProperties?): Inet4Address? {
        return linkProperties
            ?.linkAddresses
            ?.map { it.address }
            ?.firstOrNull { address -> address is Inet4Address && !address.isLoopbackAddress }
            as? Inet4Address
    }
}
