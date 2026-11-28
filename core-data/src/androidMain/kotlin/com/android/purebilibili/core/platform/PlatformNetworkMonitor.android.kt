package com.android.purebilibili.core.platform

import android.content.Context
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.os.Build
import com.android.purebilibili.core.network.CoreDataLog
import com.android.purebilibili.core.network.NetworkDnsInvalidationTracker
import com.android.purebilibili.core.network.buildNetworkDnsSignature

actual object PlatformNetworkMonitor {
    actual fun registerDnsInvalidation(
        context: PlatformContext,
        onInvalidateDns: () -> Unit,
        onFirstNetworkAvailable: (Boolean) -> Unit,
    ) {
        val appContext = context.appScopeContext()
        val manager = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        if (manager == null) {
            onFirstNetworkAvailable(false)
            return
        }
        val tracker = NetworkDnsInvalidationTracker()
        runCatching {
            manager.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    if (tracker.onAvailable(network.toString())) {
                        onInvalidateDns()
                    }
                    onFirstNetworkAvailable(true)
                }

                override fun onLost(network: Network) {
                    if (tracker.onLost(network.toString())) {
                        onInvalidateDns()
                    }
                }

                override fun onLinkPropertiesChanged(
                    network: Network,
                    linkProperties: LinkProperties,
                ) {
                    val privateDnsActive = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        linkProperties.isPrivateDnsActive
                    } else {
                        false
                    }
                    val privateDnsServerName = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        linkProperties.privateDnsServerName
                    } else {
                        null
                    }
                    val signature = buildNetworkDnsSignature(
                        dnsServerAddresses = linkProperties.dnsServers.map { it.hostAddress.orEmpty() },
                        isPrivateDnsActive = privateDnsActive,
                        privateDnsServerName = privateDnsServerName,
                    )
                    if (tracker.onLinkPropertiesChanged(network.toString(), signature)) {
                        onInvalidateDns()
                    }
                }
            })
        }.onFailure {
            onFirstNetworkAvailable(false)
            CoreDataLog.w("ApiClient", "Unable to register the default network callback", it)
        }
    }
}
