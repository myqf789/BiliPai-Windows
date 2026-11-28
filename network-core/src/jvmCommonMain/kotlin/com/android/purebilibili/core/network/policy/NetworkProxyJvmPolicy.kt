package com.android.purebilibili.core.network.policy

import java.net.InetSocketAddress
import java.net.Proxy

fun resolveAppHttpProxyOrNull(settings: AppHttpProxySettings): Proxy? {
    if (!settings.enabled) return null
    val host = settings.host.trim()
    val port = parseProxyPort(settings.portText) ?: return null
    if (!isValidProxyHost(host)) return null
    return Proxy(Proxy.Type.HTTP, InetSocketAddress(host, port))
}

private fun resolveDirectProxies(systemProxies: List<Proxy>): List<Proxy> =
    systemProxies.ifEmpty { listOf(Proxy.NO_PROXY) }

/**
 * Prefer configured app proxy; otherwise fall back to system proxy list
 * (VPN / Android system proxy). Empty system list becomes [Proxy.NO_PROXY].
 *
 * - GLOBAL：所有请求走应用代理（保持历史行为）。
 * - SPLIT：仅 [host] 命中域名规则时走应用代理。代理之后追加 [Proxy.NO_PROXY]，
 *   OkHttp 按路由列表依次尝试，代理不可用时自动回落直连；未命中的请求直连。
 */
fun selectAppHttpProxies(
    settings: AppHttpProxySettings,
    systemProxies: List<Proxy>,
    host: String? = null,
): List<Proxy> {
    val custom = resolveAppHttpProxyOrNull(settings)
    if (custom == null) return resolveDirectProxies(systemProxies)
    val useProxy = when (settings.routeMode) {
        ProxyRouteMode.GLOBAL -> true
        ProxyRouteMode.SPLIT -> matchesProxyDomain(settings.proxiedDomains, host)
    }
    if (!useProxy) return resolveDirectProxies(systemProxies)
    return if (settings.routeMode == ProxyRouteMode.SPLIT) {
        listOf(custom, Proxy.NO_PROXY)
    } else {
        listOf(custom)
    }
}
