package com.android.purebilibili.core.network.policy

import java.net.URI

internal actual fun parseGithubUri(raw: String): ParsedGithubUri? {
    val uri = runCatching { URI(raw) }.getOrNull() ?: return null
    return ParsedGithubUri(
        scheme = uri.scheme,
        host = uri.host,
        userInfo = uri.userInfo,
        query = uri.query,
        fragment = uri.fragment,
        port = uri.port,
        rawPath = uri.rawPath,
        asciiString = uri.toASCIIString(),
    )
}

internal actual fun currentTimeMillis(): Long = System.currentTimeMillis()

internal actual class PolicyLock actual constructor() {
    private val lock = Any()

    actual fun <T> withLock(block: () -> T): T = synchronized(lock) { block() }
}
