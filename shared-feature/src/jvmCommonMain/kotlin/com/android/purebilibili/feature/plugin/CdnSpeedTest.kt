package com.android.purebilibili.feature.plugin

import com.android.purebilibili.core.platform.LocalNetworkDiscovery
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.monotonicElapsedMs
import com.android.purebilibili.core.network.NetworkModule
import com.android.purebilibili.data.repository.VideoRepository
import com.android.purebilibili.plugin.sdk.PlaybackCdnCandidate
import com.android.purebilibili.plugin.sdk.PlaybackCdnCandidateSource
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.ProducerScope
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException
import java.util.concurrent.TimeUnit

private const val SAMPLE_BVID = "BV1fK4y1t7hj"
private const val SAMPLE_CID = 196018899L
internal const val CDN_SPEED_TEST_SAMPLE_BYTES = 512 * 1024
private const val RESULT_TTL_MS = 30 * 60_000L

internal data class CdnSpeedResult(
    val preference: PlaybackCdnPreference,
    val bytesPerSecond: Long?,
    val responseMs: Long?,
    val host: String? = preference.host,
)

internal enum class CdnResultSort(val label: String) {
    FASTEST("从快到慢"),
    MOST_USED("最常用"),
}

internal sealed interface CdnSpeedTestUpdate {
    data object Preparing : CdnSpeedTestUpdate
    data class Testing(
        val preference: PlaybackCdnPreference,
        val tested: List<CdnSpeedResult>,
        val total: Int,
        val host: String,
        val downloaded: Int = 0,
        val bytesPerSecond: Long? = null,
    ) : CdnSpeedTestUpdate {
        val currentResult: CdnSpeedResult
            get() = CdnSpeedResult(preference, bytesPerSecond, responseMs = null, host = host)
    }
    data object Finished : CdnSpeedTestUpdate
    data class Failed(val message: String) : CdnSpeedTestUpdate
}

internal fun rankCdnSpeedResults(
    results: List<CdnSpeedResult>,
    sort: CdnResultSort = CdnResultSort.FASTEST,
    completedByHost: Map<String, Int> = emptyMap(),
): List<CdnSpeedResult> =
    results.sortedWith(
        cdnResultComparator<CdnSpeedResult>(sort, { result ->
            result.host?.let(completedByHost::get) ?: 0
        }, CdnSpeedResult::bytesPerSecond).thenBy { it.responseMs },
    )

internal fun <T> cdnResultComparator(
    sort: CdnResultSort,
    completedRequests: (T) -> Int,
    bytesPerSecond: (T) -> Long?,
): Comparator<T> {
    val bySpeed = compareByDescending(bytesPerSecond)
    return when (sort) {
        CdnResultSort.FASTEST -> bySpeed
        CdnResultSort.MOST_USED -> compareByDescending(completedRequests).then(bySpeed)
    }
}

object CdnSpeedTest {
    private data class Report(
        val networkKey: String,
        val timeMs: Long,
        val results: List<CdnSpeedResult>,
    )

    private val report = MutableStateFlow<Report?>(null)
    private val measurement = Mutex()

    internal fun currentNetworkKey(context: PlatformContext): String? {
        val lan = LocalNetworkDiscovery.selectPrimaryLanIpv4(context)
        if (!lan.isNullOrBlank()) return lan
        return LocalNetworkDiscovery.listIpv4Interfaces(context).firstOrNull()?.ipv4Address
    }

    internal fun currentResults(context: PlatformContext): List<CdnSpeedResult>? {
        val cached = report.value ?: return null
        return resultsForNetwork(cached, currentNetworkKey(context))
    }

    internal fun recommendedPreference(): PlaybackCdnPreference? {
        if (report.value == null) return null
        val context = com.android.purebilibili.core.platform.AppRuntimeContext.getOrNull() ?: return null
        return currentResults(context)?.firstOrNull()?.takeIf { it.bytesPerSecond != null }?.preference
    }

    internal fun observeResults(context: PlatformContext) = flow {
        while (kotlin.coroutines.coroutineContext.isActive) {
            emit(currentNetworkKey(context))
            delay(5_000L)
        }
    }.combine(report) { networkKey, cached ->
        resultsForNetwork(cached, networkKey).orEmpty()
    }

    private fun resultsForNetwork(cached: Report?, networkKey: String?): List<CdnSpeedResult>? =
        cached?.results?.takeIf {
            networkKey != null && networkKey == cached.networkKey && monotonicElapsedMs() - cached.timeMs < RESULT_TTL_MS
        }

    internal fun measure(context: PlatformContext) = channelFlow<CdnSpeedTestUpdate> {
        measurement.withLock { measureCurrentNetwork(context) }
    }

    private suspend fun ProducerScope<CdnSpeedTestUpdate>.measureCurrentNetwork(context: PlatformContext) {
        send(CdnSpeedTestUpdate.Preparing)
        val initialNetworkKey = currentNetworkKey(context) ?: "default"
        val data = try {
            VideoRepository.getInitialPlayUrlData(SAMPLE_BVID, SAMPLE_CID, targetQuality = 32)
        } catch (_: IOException) {
            null
        }
        val sample = data?.dash?.video?.firstOrNull { track ->
            (listOf(track.baseUrl) + track.backupUrl.orEmpty()).any {
                isHostPortableCdnUrl(it) || isAkamaiCdnUrl(it)
            }
        }
        if (sample == null) {
            send(CdnSpeedTestUpdate.Failed("无法获取测速视频流"))
            return
        }
        val urls = (listOf(sample.baseUrl) + sample.backupUrl.orEmpty())
            .filter { it.startsWith("https://") }
        val candidates = urls.map { PlaybackCdnCandidate(it, null, PlaybackCdnCandidateSource.ORIGINAL) }
        val targets = PlaybackCdnPreference.entries
            .filter { it != PlaybackCdnPreference.AUTO }
            .sortedByDescending { it.host != null }
            .mapNotNull { preference ->
                val url = applyPlaybackCdnPreference(candidates, preference).firstOrNull()?.videoUrl
                    ?.takeUnless(::isRiskyCdnUrl)
                    ?.takeIf {
                        when (preference) {
                            PlaybackCdnPreference.AKAMAI -> isAkamaiCdnUrl(it)
                            else -> preference.host == null || preference.host == hostFromCdnUrl(it)
                        }
                    }
                    ?: return@mapNotNull null
                preference to url
            }
            .distinctBy { (_, url) -> hostFromCdnUrl(url) }
        if (targets.isEmpty()) {
            send(CdnSpeedTestUpdate.Failed("测速视频没有可用线路"))
            return
        }
        val client = cdnRangeOkHttpClient.newBuilder()
            .retryOnConnectionFailure(false)
            .callTimeout(4, TimeUnit.SECONDS)
            .build()
        val range = CdnByteRange(0L, CDN_SPEED_TEST_SAMPLE_BYTES - 1L)
        var results = emptyList<CdnSpeedResult>()
        for ((preference, url) in targets) {
            val nowKey = currentNetworkKey(context) ?: "default"
            if (nowKey != initialNetworkKey) {
                send(CdnSpeedTestUpdate.Failed("网络已切换，请重新测速"))
                return
            }
            val host = hostFromCdnUrl(url)
            val current = CdnSpeedTestUpdate.Testing(preference, results, targets.size, host)
            send(current)
            val result = try {
                val measured = readExactCdnRange(client, url, range) { bytes, elapsedMs ->
                    trySend(current.copy(downloaded = bytes, bytesPerSecond = bytes * 1_000L / elapsedMs))
                }
                CdnSpeedResult(preference, measured.bytes.size * 1_000L / measured.elapsedMs, measured.firstByteMs, host)
            } catch (_: IOException) {
                CdnSpeedResult(preference, null, null, host)
            }
            results = results + result
        }
        val finalKey = currentNetworkKey(context) ?: "default"
        if (finalKey != initialNetworkKey) {
            send(CdnSpeedTestUpdate.Failed("网络已切换，请重新测速"))
            return
        }
        val ranked = rankCdnSpeedResults(results)
        report.value = Report(finalKey, monotonicElapsedMs(), ranked)
        send(CdnSpeedTestUpdate.Finished)
    }
}
