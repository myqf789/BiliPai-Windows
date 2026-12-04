package com.android.purebilibili.core.network

import com.android.purebilibili.core.platform.monotonicElapsedMs
import java.io.IOException
import java.security.MessageDigest
import java.util.Base64

data class PlaybackTransportInfo(
    val engine: String,
    val proxy: String? = null,
    val protocol: String? = null,
    val host: String? = null,
    val status: Int? = null,
    val addressFamily: String? = null,
) {
    fun describe(): String = buildString {
        append("engine=$engine")
        append(" proxy=${proxy ?: "unknown"}")
        protocol?.takeIf { it.isNotBlank() }?.let { append(" protocol=$it") }
        addressFamily?.let { append(" addressFamily=$it") }
        host?.let { append(" endpoint=${it.takeIf(playbackDiagnosticHost::matches) ?: "external"}") }
        status?.let { append(" http=$it") }
    }
}

private val playbackDiagnosticHost = Regex(
    "(?:[a-z0-9-]+\\.)+(?:bilibili\\.com|bilivideo\\.(?:com|cn)|akamaized\\.net)",
    RegexOption.IGNORE_CASE,
)

class PlaybackTransportTrace(proxy: String? = null) {
    @Volatile
    var snapshot = PlaybackTransportInfo(engine = "OkHttp", proxy = proxy)
        private set

    @Synchronized
    internal fun onRoute(proxy: String, protocol: String?, addressFamily: String?) {
        snapshot = snapshot.copy(proxy = proxy, protocol = protocol, addressFamily = addressFamily)
    }

    @Synchronized
    internal fun onResponse(host: String, protocol: String, status: Int) {
        snapshot = snapshot.copy(host = host, protocol = protocol, status = status)
    }
}

class PlaybackTransportFailure(val transport: PlaybackTransportInfo) : IOException("Playback transport details")

data class PlaybackTransportRecovery(
    val cause: String,
    val succeeded: Boolean,
    val transport: PlaybackTransportInfo,
) {
    fun describe(): String =
        "Cronet → OkHttp cause=$cause result=${if (succeeded) "opened" else "failed"} ${transport.describe()}"
}

class PlaybackTransportRecoveryFailure(val recovery: PlaybackTransportRecovery) : IOException("Playback transport fallback failed")

private class BoundedTransportLruCache<K, V>(private val maxSize: Int) {
    private val map = object : LinkedHashMap<K, V>(maxSize, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<K, V>?): Boolean = size > maxSize
    }

    @Synchronized
    fun put(key: K, value: V) {
        map[key] = value
    }

    @Synchronized
    fun get(key: K): V? = map[key]
}

/** Keep only bounded, short-lived results for the exact issued address and playback account. */
object PlaybackTransportRecoveryDiagnostics {
    private data class Entry(val result: PlaybackTransportRecovery, val recordedAtMs: Long)
    private val entries = BoundedTransportLruCache<Pair<String, String>, Entry>(32)

    fun record(url: String, account: String, result: PlaybackTransportRecovery) {
        entries.put(account to key(url), Entry(result, monotonicElapsedMs()))
    }

    fun recent(url: String, account: String): PlaybackTransportRecovery? =
        entries.get(account to key(url))
            ?.takeIf { monotonicElapsedMs() - it.recordedAtMs < 300_000 }
            ?.result

    private fun key(url: String): String = Base64.getEncoder().encodeToString(
        MessageDigest.getInstance("SHA-256").digest(url.toByteArray()),
    )
}

/** Scope API observations to the media and playback account that issued the request. */
object PlaybackApiTransportDiagnostics {
    private data class Key(val bvid: String, val cid: Long, val account: String)
    private data class Entry(val info: PlaybackTransportInfo, val recordedAtMs: Long)
    private val entries = BoundedTransportLruCache<Key, Entry>(32)

    fun record(bvid: String, cid: Long, account: String, info: PlaybackTransportInfo) {
        entries.put(Key(bvid, cid, account), Entry(info, monotonicElapsedMs()))
    }

    fun recent(bvid: String, cid: Long, account: String): PlaybackTransportInfo? =
        entries.get(Key(bvid, cid, account))
            ?.takeIf { monotonicElapsedMs() - it.recordedAtMs < 600_000 }
            ?.info
}
