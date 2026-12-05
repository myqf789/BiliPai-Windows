package com.android.purebilibili.feature.download

import kotlinx.coroutines.CancellationException
import java.io.IOException
import kotlin.concurrent.Volatile

enum class DownloadStage {
    STREAM_RESOLUTION, STREAM_REFRESH, QUEUE, SCHEDULING, FOREGROUND, PREPARATION, VIDEO_TRANSFER,
    AUDIO_TRANSFER, CDN_FALLBACK, TRACK_INTEGRITY, MUX, EXPORT, COMPLETE,
}

enum class DownloadOutcome {
    ACCEPTED, DUPLICATE, STARTED, COMPLETED, FAILED, RETRY, PAUSED, CANCELLED, INTERRUPTED,
}

enum class DownloadFailureReason {
    HTTP, NETWORK, INTEGRITY, IO, PERMISSION, UNAVAILABLE, OTHER,
}

/**
 * Decouples `:shared-feature` download telemetry from `:app`'s Firebase `AnalyticsHelper`
 * and optional Android Media3 `HttpDataSource` exceptions.
 */
object DownloadTelemetryHooks {
    @Volatile
    var collectionGenerationProvider: () -> Long? = { null }

    @Volatile
    var logDownloadStage: (
        generation: Long,
        stage: DownloadStage,
        outcome: DownloadOutcome,
        attempt: Int?,
        reason: DownloadFailureReason?,
        httpStatus: Int?,
    ) -> Unit = { _, _, _, _, _, _ -> }

    @Volatile
    var extraHttpStatusCodeExtractor: (Throwable) -> Int? = { null }
}

fun extractDownloadHttpStatusCode(error: Throwable): Int? =
    (error as? HttpStatusException)?.statusCode
        ?: DownloadTelemetryHooks.extraHttpStatusCodeExtractor(error)

/** Each observation belongs to the collection settings that were active when it started. */
class DownloadTelemetry {
    private val generation = DownloadTelemetryHooks.collectionGenerationProvider()

    fun record(
        stage: DownloadStage,
        outcome: DownloadOutcome,
        error: Throwable? = null,
        unavailable: Boolean = false,
        attempt: Int? = null,
    ) {
        val collection = generation ?: return
        val causes = generateSequence<Throwable>(error) { it.cause }.take(8).toList()
        val httpStatus = causes.firstNotNullOfOrNull(::extractDownloadHttpStatusCode)
        val reason = when {
            httpStatus != null -> DownloadFailureReason.HTTP
            causes.any(::isRetryableDownloadFailure) -> DownloadFailureReason.NETWORK
            causes.any { it is SecurityException } -> DownloadFailureReason.PERMISSION
            causes.any { it is DownloadTrackIntegrityException } -> DownloadFailureReason.INTEGRITY
            causes.any { it is IOException } -> DownloadFailureReason.IO
            unavailable || error is DownloadStreamUnavailableException -> DownloadFailureReason.UNAVAILABLE
            error != null -> DownloadFailureReason.OTHER
            else -> null
        }
        DownloadTelemetryHooks.logDownloadStage(collection, stage, outcome, attempt, reason, httpStatus)
    }
}

class DownloadStreamUnavailableException(message: String) : IllegalStateException(message)

suspend fun <T> observeDownloadStreamResolution(
    resolve: suspend () -> T,
): T {
    val telemetry = DownloadTelemetry()
    return try {
        resolve().also { stream ->
            telemetry.record(
                DownloadStage.STREAM_RESOLUTION,
                if (stream == null) DownloadOutcome.FAILED else DownloadOutcome.COMPLETED,
                unavailable = stream == null,
            )
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        telemetry.record(DownloadStage.STREAM_RESOLUTION, DownloadOutcome.FAILED, error)
        throw error
    }
}
