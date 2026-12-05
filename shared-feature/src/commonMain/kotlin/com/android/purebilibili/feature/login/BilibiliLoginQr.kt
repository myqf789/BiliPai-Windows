package com.android.purebilibili.feature.login

enum class BilibiliLoginQrType(val label: String) {
    WEB("网页"),
    TV("TV"),
}

/** A login request ID, not an account credential. Never fetch an arbitrary scanned URL. */
internal class BilibiliLoginQr(
    val type: BilibiliLoginQrType,
    val key: String,
    val usesAccountPage: Boolean = false,
) {
    val origin: String
        get() = if (usesAccountPage) "https://account.bilibili.com" else "https://passport.bilibili.com"
    val confirmationPage: String
        get() = when (type) {
            BilibiliLoginQrType.WEB -> if (usesAccountPage)
                "https://account.bilibili.com/h5/account-h5/auth/scan-web?qrcode_key=$key"
                else "https://passport.bilibili.com/h5-app/passport/login/scan?qrcode_key=$key"
            BilibiliLoginQrType.TV -> "https://passport.bilibili.com/x/passport-tv-login/h5/qrcode/auth?auth_code=$key"
        }
}

private val QR_HEX_KEY_REGEX = Regex("[0-9a-fA-F]{32}")

internal fun parseBilibiliLoginQr(raw: String): BilibiliLoginQr? {
    if (raw.length > 4096) return null
    val trimmed = raw.trim()
    if (!trimmed.startsWith("https://", ignoreCase = true) || trimmed.contains('#')) return null
    val afterScheme = trimmed.substring(8)
    val slashIdx = afterScheme.indexOf('/')
    val queryIdx = afterScheme.indexOf('?')
    val authorityEnd = listOf(slashIdx, queryIdx).filter { it >= 0 }.minOrNull() ?: afterScheme.length
    val authority = afterScheme.substring(0, authorityEnd)
    if (authority.isEmpty() || authority.contains('@')) return null
    val colonIdx = authority.indexOf(':')
    val host: String
    if (colonIdx >= 0) {
        host = authority.substring(0, colonIdx).lowercase()
        val port = authority.substring(colonIdx + 1)
        if (port != "443") return null
    } else {
        host = authority.lowercase()
    }
    val pathAndQuery = afterScheme.substring(authorityEnd)
    val pathEnd = pathAndQuery.indexOf('?').takeIf { it >= 0 } ?: pathAndQuery.length
    val path = pathAndQuery.substring(0, pathEnd).ifEmpty { "/" }
    val query = if (pathEnd < pathAndQuery.length) pathAndQuery.substring(pathEnd + 1) else ""

    val type = when (host to path) {
        "account.bilibili.com" to "/h5/account-h5/auth/scan-web" -> BilibiliLoginQrType.WEB
        "passport.bilibili.com" to "/h5-app/passport/login/scan" -> BilibiliLoginQrType.WEB
        "passport.bilibili.com" to "/x/passport-tv-login/h5/qrcode/auth" -> BilibiliLoginQrType.TV
        else -> return null
    }
    val parameter = if (type == BilibiliLoginQrType.WEB) "qrcode_key" else "auth_code"
    val values = query.split('&')
        .filter { it.isNotEmpty() }
        .mapNotNull { segment ->
            val eqIdx = segment.indexOf('=')
            val name = if (eqIdx >= 0) segment.substring(0, eqIdx) else segment
            val value = if (eqIdx >= 0) segment.substring(eqIdx + 1) else ""
            if (name == parameter) value else null
        }
    val key = values.singleOrNull() ?: return null
    if (!key.matches(QR_HEX_KEY_REGEX)) return null
    return BilibiliLoginQr(type, key, usesAccountPage = host == "account.bilibili.com")
}
