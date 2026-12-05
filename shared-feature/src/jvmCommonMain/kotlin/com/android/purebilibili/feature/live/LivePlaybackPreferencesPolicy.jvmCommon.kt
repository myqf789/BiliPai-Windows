package com.android.purebilibili.feature.live

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

internal actual fun normalizeLiveCdnHost(input: String): Result<String?> {
    val value = input.trim()
    if (value.isEmpty()) return Result.success(null)
    val url = (if ("://" in value) value else "https://$value").toHttpUrlOrNull()
        ?: return Result.failure(IllegalArgumentException("请输入有效的 HTTP 或 HTTPS 域名"))
    if (url.username.isNotEmpty() || url.password.isNotEmpty() || url.encodedPath != "/" || url.query != null || url.fragment != null) {
        return Result.failure(IllegalArgumentException("只需填写域名及可选端口，不要填写路径、参数或账号"))
    }
    return Result.success(url.toString())
}

internal actual fun overrideLiveCdnUrl(source: String, preferredHost: String?): String {
    val original = source.toHttpUrlOrNull() ?: return source
    val host = preferredHost?.toHttpUrlOrNull() ?: return source
    return original.newBuilder().scheme(host.scheme).host(host.host).port(host.port).build().toString()
}
