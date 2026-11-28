package com.android.purebilibili.core.network.policy

internal data class ParsedGithubUri(
    val scheme: String?,
    val host: String?,
    val userInfo: String?,
    val query: String?,
    val fragment: String?,
    val port: Int,
    val rawPath: String?,
    val asciiString: String,
)

internal expect fun parseGithubUri(raw: String): ParsedGithubUri?

internal expect fun currentTimeMillis(): Long

internal expect class PolicyLock() {
    fun <T> withLock(block: () -> T): T
}
