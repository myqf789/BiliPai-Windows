package com.android.purebilibili.feature.download

import java.io.EOFException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

fun DownloadTask.deferAutomaticRetry(nowMs: Long): DownloadTask? {
    val delayMs = when (automaticRetries) {
        0 -> 30_000L
        1 -> 60_000L
        else -> return null
    }
    return copy(
        status = DownloadStatus.QUEUED,
        automaticRetries = automaticRetries + 1,
        retryNotBeforeMs = nowMs + delayMs,
    )
}

fun DownloadTask.makeRetryReady(token: String?): DownloadTask? =
    if (isWaitingForRetry && workToken == token) copy(retryNotBeforeMs = 0L) else null

fun isRetryableDownloadFailure(error: Throwable): Boolean {
    val statusCode = extractDownloadHttpStatusCode(error)
    if (statusCode != null) {
        return statusCode == 408 || statusCode == 429 || statusCode in 500..599
    }
    return generateSequence(error) { it.cause }.any {
        it is SocketTimeoutException ||
            it is ConnectException ||
            it is NoRouteToHostException ||
            it is UnknownHostException ||
            it is SocketException ||
            it is EOFException
    }
}
