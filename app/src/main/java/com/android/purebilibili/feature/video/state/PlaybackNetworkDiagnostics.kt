package com.android.purebilibili.feature.video.state

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource
import com.android.purebilibili.core.network.PlaybackTransportFailure
import com.android.purebilibili.core.network.PlaybackTransportRecoveryFailure
import com.android.purebilibili.feature.plugin.BoundedCdnRangeFailure

private val mediaCdnDomain = Regex("[a-zA-Z0-9.-]+[.](?:bilivideo[.](?:com|cn)|akamaized[.]net)", RegexOption.IGNORE_CASE)
private val openEndedRange = Regex("bytes=[0-9]+-", RegexOption.IGNORE_CASE)
private val boundedRange = Regex("bytes=[0-9]+-[0-9]+", RegexOption.IGNORE_CASE)

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
internal fun Throwable.playbackHttpLoadFailure(
    trackType: Int = C.TRACK_TYPE_UNKNOWN,
    responseUri: Uri? = null,
): PlaybackHttpLoadFailure? {
    val causes = generateSequence(this) { it.cause }.toList()
    val transport = causes.asSequence().flatMap { it.suppressed.asSequence() }
        .filterIsInstance<PlaybackTransportFailure>().firstOrNull()?.transport
    val error = causes.filterIsInstance<HttpDataSource.HttpDataSourceException>()
        .firstOrNull() ?: return null
    val status = (error as? HttpDataSource.InvalidResponseCodeException)?.responseCode
    if (status == null && transport == null) return null
    val boundedFailure = error.suppressed.filterIsInstance<BoundedCdnRangeFailure>().lastOrNull()
    val spec = error.dataSpec
    return PlaybackHttpLoadFailure(
        status = status,
        host = (responseUri ?: spec.uri).host?.takeIf(mediaCdnDomain::matches),
        trackType = trackType,
        fileName = spec.uri.lastPathSegment,
        range = playbackRequestRange(spec),
        boundedRetryFailed = boundedFailure != null,
        boundedStatus = boundedFailure?.status,
        transport = transport,
        networkFailure = when {
            causes.any { it is java.net.UnknownHostException } -> "DNS"
            causes.any { it is javax.net.ssl.SSLException } -> "TLS"
            causes.any { it is java.net.SocketTimeoutException } -> "timeout"
            causes.any { it is java.net.ConnectException } -> "connect"
            else -> null
        },
        transportRecoveryCause = causes.asSequence().flatMap { it.suppressed.asSequence() }
            .filterIsInstance<PlaybackTransportRecoveryFailure>().firstOrNull()?.recovery?.cause,
    )
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
private fun playbackRequestRange(spec: DataSpec): String {
    val header = spec.httpRequestHeaders.entries.firstOrNull { (name, _) ->
        name.equals("Range", ignoreCase = true)
    }?.value
    return when {
        header != null && openEndedRange.matches(header) -> "open"
        header != null && boundedRange.matches(header) -> "bounded"
        header != null -> "other"
        spec.length != C.LENGTH_UNSET.toLong() -> "bounded"
        spec.position > 0 -> "open"
        else -> "none"
    }
}
