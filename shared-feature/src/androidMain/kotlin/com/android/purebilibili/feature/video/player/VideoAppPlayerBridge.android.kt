@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.android.purebilibili.feature.video.player

import android.content.ComponentCallbacks2
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.DataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.RenderersFactory
import com.android.purebilibili.core.network.NetworkModule
import com.android.purebilibili.core.player.VideoDecoderDiagnostics
import com.android.purebilibili.core.player.audio.AudioOutputDeviceInfo
import com.android.purebilibili.core.player.withVideoDecoderPreference
import com.android.purebilibili.core.platform.PlatformLog
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.data.model.VideoLoadError
import com.android.purebilibili.feature.plugin.CdnByteRange
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import okhttp3.Call
import okhttp3.OkHttpClient
import java.lang.reflect.Method
import java.lang.reflect.Modifier
import kotlin.concurrent.Volatile

internal data class VideoAppCdnPrefetchRequest(
    val candidates: List<String>,
    val start: Long,
    val length: Long,
    val trackCacheKey: String,
    val bufferedDurationMs: Long,
    val frontierPositionMs: Long,
)

internal data class VideoAppQualitySwitchTelemetry(
    val fromQuality: Int,
    val requestedQuality: Int,
    val actualQuality: Int,
    val source: String,
    val success: Boolean,
    val latencyMs: Long,
)

data class VideoQualitySwitchTelemetryResult(
    val fromQuality: Int,
    val requestedQuality: Int,
    val actualQuality: Int?,
    val source: String,
    val outcome: String,
    val reason: String,
    val durationMs: Long,
)

class VideoQualitySwitchTelemetryAttempt(
    val fromQuality: Int,
    val requestedQuality: Int,
    val source: String,
    private val startedAtMs: Long,
) {
    val timeoutAtMs: Long = startedAtMs + 30_000L
    private var actualQuality: Int? = null
    private var fallback = false
    private var finished = false

    fun applied(actual: Int, wasFallback: Boolean) {
        actualQuality = actual
        fallback = wasFallback || actual != requestedQuality
    }

    fun poll(nowMs: Long, isCurrent: Boolean, ready: Boolean): VideoQualitySwitchTelemetryResult? {
        if (!isCurrent) return finish("canceled", "media_changed", nowMs)
        if (actualQuality != null && ready) {
            return finish(if (fallback) "fallback" else "success", "ready", nowMs)
        }
        if (nowMs >= timeoutAtMs) return finish("timeout", "not_ready", nowMs)
        return null
    }

    fun finish(outcome: String, reason: String, nowMs: Long): VideoQualitySwitchTelemetryResult? {
        if (finished) return null
        finished = true
        return VideoQualitySwitchTelemetryResult(
            fromQuality,
            requestedQuality,
            actualQuality,
            source,
            outcome,
            reason,
            (nowMs - startedAtMs).coerceAtLeast(0L),
        )
    }
}

fun playbackErrorCategory(code: Int): String = when (code) {
    PlaybackException.ERROR_CODE_TIMEOUT,
    PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT -> "timeout"
    PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED -> "network"
    PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS -> "http"
    in 2000..2999 -> "io"
    in 3000..3999 -> "source_format"
    in 4000..4999 -> "decoder"
    in 5000..5999 -> "audio_output"
    in 6000..6999 -> "drm"
    else -> "other"
}

fun loadErrorCategory(error: VideoLoadError): String = when (error) {
    VideoLoadError.NetworkError -> "network"
    VideoLoadError.Timeout -> "timeout"
    VideoLoadError.WbiSignatureError -> "request_verification"
    VideoLoadError.VideoNotFound -> "unavailable"
    VideoLoadError.RegionRestricted -> "region_restricted"
    is VideoLoadError.BangumiRedirect -> "content_redirect"
    VideoLoadError.VipRequired -> "vip_required"
    VideoLoadError.CidNotFound -> "missing_media_info"
    VideoLoadError.PlayUrlEmpty -> "empty_play_url"
    is VideoLoadError.RateLimited, is VideoLoadError.GlobalCooldown -> "cooldown"
    is VideoLoadError.ApiError -> "api"
    is VideoLoadError.UnknownError -> "other"
}

/**
 * Decouples `:shared-feature` (`androidMain`) playback classes (`VideoPlaybackUseCase`,
 * `MiniPlayerManager`, `VideoPlaybackViewModel`) from `:app`-scoped `core/player` singletons
 * (`PlaybackMediaCache`, `HiResCompatibleRenderersFactory`, `AudioOutputRouteMonitor`,
 * `CdnDashSegmentPrefetcher`, `PlaybackService`, `PlaybackWidgetProvider`, `AnalyticsHelper`, `CrashReporter`).
 *
 * Explicit hooks are registered by `:app` entry points (`VideoDetailPlayerFactory`, `PlaybackService`,
 * `VideoActivity`); lazy reflection fallbacks preserve behavior if `MiniPlayerManager` is invoked from
 * `PureApplication.onCreate()` before a player screen opens.
 */
object VideoAppPlayerBridge {
    private const val TAG = "VideoAppPlayerBridge"
    const val ACTION_PLAYBACK_SERVICE_START_FOREGROUND = "com.android.purebilibili.action.START_FOREGROUND"
    const val ACTION_PLAYBACK_SERVICE_STOP_FOREGROUND = "com.android.purebilibili.action.STOP_FOREGROUND"

    @Volatile
    var buildCachedDataSourceFactoryHook: ((Context, DataSource.Factory) -> DataSource.Factory)? = null

    @Volatile
    var buildCdnOptimizedDataSourceFactoryHook: ((Context, DataSource.Factory, Map<String, String>) -> DataSource.Factory)? = null

    @Volatile
    var buildCancelableOkHttpDataSourceFactoryHook: ((Call.Factory, Map<String, String>) -> Pair<DataSource.Factory, () -> Unit>)? = null

    @Volatile
    var prefetchRangeHook: (suspend (Context, DataSource.Factory, Uri, String, Long, Long, () -> Unit) -> Unit)? = null

    @Volatile
    var logSeekHook: ((Long, Long, Long, Long) -> Unit)? = null

    @Volatile
    var createRenderersFactoryHook: ((Context) -> RenderersFactory)? = null

    @Volatile
    var updateMonoAudioEnabledHook: ((Boolean) -> Unit)? = null

    @Volatile
    var updateAudioSyncOffsetsHook: ((Map<String, Int>) -> Unit)? = null

    @Volatile
    var snapshotAudioOutputRouteHook: (suspend (Context, Int?) -> AudioOutputDeviceInfo)? = null

    @Volatile
    var currentAudioOutputRouteForSessionHook: ((Int) -> AudioOutputDeviceInfo)? = null

    @Volatile
    var observeAudioOutputRouteForSessionHook: ((Flow<Int>) -> Flow<AudioOutputDeviceInfo>)? = null

    @Volatile
    var publishPlaybackWidgetHook: ((Context, Player, String?, String?) -> Unit)? = null

    @Volatile
    var requestPlaybackWidgetUpdateHook: ((Context) -> Unit)? = null

    @Volatile
    var reportVideoErrorHook: ((String, String, String, Throwable?) -> Unit)? = null

    @Volatile
    var logVideoErrorHook: ((String, String, Int?) -> Unit)? = null

    @Volatile
    var logVideoPlayHook: ((String, String, String?, Long?) -> Unit)? = null

    @Volatile
    var logVideoProgressHook: ((String, Int, Long) -> Unit)? = null

    @Volatile
    var logVideoCompleteHook: ((String, Long) -> Unit)? = null

    @Volatile
    var analyticsCollectionEnabledFlow: StateFlow<Boolean> = MutableStateFlow(false)

    @Volatile
    var isAnalyticsCollectionEnabledHook: (() -> Boolean)? = null

    @Volatile
    var analyticsCollectionGenerationHook: (() -> Long)? = null

    @Volatile
    var logQualitySwitchRequestHook: ((Int, Int, String) -> Unit)? = null

    @Volatile
    var logQualitySwitchResultHook: ((VideoQualitySwitchTelemetryResult) -> Unit)? = null

    @Volatile
    var prefetchCdnDashSegmentHook: (suspend (Context, List<String>, CdnByteRange, String, Long, Long) -> Unit)? = null

    @Volatile
    var cdnRangeClientHook: (() -> Call.Factory)? = null

    @Volatile
    var isHwDecodeEnabledHook: ((Context) -> Boolean)? = null

    @Volatile
    var preferredVolumeSyncHook: (() -> Float)? = null

    @Volatile
    var applyPreferredVolumeHook: ((Player) -> Unit)? = null

    @Volatile
    var observeActiveAudioOutputRouteHook: (() -> Flow<AudioOutputDeviceInfo>)? = null

    @Volatile
    var shouldRequestIdlePlaybackReleaseOnTrimLevelHook: ((Int) -> Boolean)? = null

    @Volatile
    var trimDanmakuCachesHook: (() -> Unit)? = null

    @Volatile
    var resolveNotificationIconResHook: ((Context, String) -> Int)? = null

    @Volatile
    var resolveActivePlaybackLaunchIntentHook: ((Context, String?) -> Intent)? = null

    fun buildCachedDataSourceFactory(
        context: Context,
        upstreamFactory: DataSource.Factory,
    ): DataSource.Factory {
        buildCachedDataSourceFactoryHook?.let { return it(context, upstreamFactory) }
        return invokePlaybackMediaCache(
            methodName = "buildCachedDataSourceFactory",
            paramTypes = arrayOf(Context::class.java, DataSource.Factory::class.java),
            args = arrayOf(context, upstreamFactory),
        ) as? DataSource.Factory ?: upstreamFactory
    }

    fun buildCdnOptimizedDataSourceFactory(
        context: Context,
        upstreamFactory: DataSource.Factory,
        cacheKeysByUrl: Map<String, String>,
    ): DataSource.Factory {
        buildCdnOptimizedDataSourceFactoryHook?.let { return it(context, upstreamFactory, cacheKeysByUrl) }
        return invokePlaybackMediaCache(
            methodName = "buildCdnOptimizedDataSourceFactory",
            paramTypes = arrayOf(Context::class.java, DataSource.Factory::class.java, Map::class.java),
            args = arrayOf(context, upstreamFactory, cacheKeysByUrl),
        ) as? DataSource.Factory ?: upstreamFactory
    }

    @Suppress("UNCHECKED_CAST")
    fun buildCancelableOkHttpDataSourceFactory(
        callFactory: Call.Factory,
        defaultRequestProperties: Map<String, String>,
    ): Pair<DataSource.Factory, () -> Unit> {
        buildCancelableOkHttpDataSourceFactoryHook?.let { return it(callFactory, defaultRequestProperties) }
        val reflected = invokePlaybackMediaCache(
            methodName = "buildCancelableOkHttpDataSourceFactory",
            paramTypes = arrayOf(Call.Factory::class.java, Map::class.java),
            args = arrayOf(callFactory, defaultRequestProperties),
        ) as? Pair<DataSource.Factory, () -> Unit>
        if (reflected != null) return reflected
        val okHttpFactory = androidx.media3.datasource.okhttp.OkHttpDataSource.Factory(callFactory)
            .setDefaultRequestProperties(defaultRequestProperties)
        return okHttpFactory to {}
    }

    suspend fun prefetchRange(
        context: Context,
        upstreamFactory: DataSource.Factory,
        url: Uri,
        cacheKey: String,
        position: Long,
        length: Long,
        onCancelUpstream: () -> Unit,
    ) {
        prefetchRangeHook?.let {
            it(context, upstreamFactory, url, cacheKey, position, length, onCancelUpstream)
            return
        }
        // Fallback when hook is not yet registered: no-op (prefetch is pure acceleration).
    }

    fun logSeek(
        targetPositionMs: Long,
        currentPositionMs: Long,
        bufferedPositionMs: Long,
        durationMs: Long,
    ) {
        logSeekHook?.let {
            it(targetPositionMs, currentPositionMs, bufferedPositionMs, durationMs)
            return
        }
        invokePlaybackMediaCache(
            methodName = "logSeek",
            paramTypes = arrayOf(Long::class.javaPrimitiveType!!, Long::class.javaPrimitiveType!!, Long::class.javaPrimitiveType!!, Long::class.javaPrimitiveType!!),
            args = arrayOf(targetPositionMs, currentPositionMs, bufferedPositionMs, durationMs),
        )
    }

    fun isHwDecodeEnabled(context: Context): Boolean {
        isHwDecodeEnabledHook?.let { return it(context) }
        return runCatching {
            val clazz = Class.forName("com.android.purebilibili.core.store.PlayerSettingsCache")
            val instance = clazz.getField("INSTANCE").get(null)
            clazz.getMethod("isHwDecodeEnabled", Context::class.java).invoke(instance, context) as Boolean
        }.getOrElse {
            SettingsManager.getHwDecodeSync(context)
        }
    }

    fun decorateExoPlayerWithDecoderDiagnostics(player: ExoPlayer, context: Context): ExoPlayer {
        return VideoDecoderDiagnostics.attach(player, isHwDecodeEnabled(context))
    }

    fun preferredVolumeSync(): Float {
        preferredVolumeSyncHook?.let { return it() }
        return runCatching {
            val clazz = Class.forName("com.android.purebilibili.core.player.PlayerVolumeController")
            val instance = clazz.getField("INSTANCE").get(null)
            (clazz.getMethod("preferredVolumeSync").invoke(instance) as? Float) ?: 1f
        }.getOrDefault(1f)
    }

    fun applyPreferredVolume(player: Player) {
        applyPreferredVolumeHook?.let {
            it(player)
            return
        }
        runCatching {
            val clazz = Class.forName("com.android.purebilibili.core.player.PlayerVolumeController")
            val instance = clazz.getField("INSTANCE").get(null)
            clazz.getMethod("applyPreferredVolume", Player::class.java).invoke(instance, player)
        }.onFailure {
            player.volume = preferredVolumeSync().coerceIn(0f, 1f)
        }
    }

    fun createRenderersFactory(
        context: Context,
        loudnessNormalization: Boolean = false,
    ): RenderersFactory {
        if (!loudnessNormalization) {
            createRenderersFactoryHook?.let { return it(context) }
        }
        val factoryClassName = if (loudnessNormalization) {
            "com.android.purebilibili.core.player.LoudnessAwareRenderersFactory"
        } else {
            "com.android.purebilibili.core.player.HiResCompatibleRenderersFactory"
        }
        val factory = runCatching {
            val clazz = Class.forName(factoryClassName)
            val ctor = clazz.getConstructor(Context::class.java)
            ctor.newInstance(context) as RenderersFactory
        }.getOrElse {
            DefaultRenderersFactory(context)
        }
        if (factory is DefaultRenderersFactory) {
            factory.setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)
            factory.withVideoDecoderPreference(isHwDecodeEnabled(context))
        }
        return factory
    }

    fun shouldRequestIdlePlaybackReleaseOnTrimLevel(level: Int): Boolean {
        shouldRequestIdlePlaybackReleaseOnTrimLevelHook?.let { return it(level) }
        return runCatching {
            val clazz = Class.forName("com.android.purebilibili.app.PureApplicationRuntimeConfig")
            val instance = clazz.getField("INSTANCE").get(null)
            clazz.getMethod("shouldRequestIdlePlaybackReleaseOnTrimLevel", Int::class.javaPrimitiveType)
                .invoke(instance, level) as Boolean
        }.getOrElse {
            level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND ||
                level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL
        }
    }

    fun updateMonoAudioEnabled(enabled: Boolean) {
        updateMonoAudioEnabledHook?.let {
            it(enabled)
            return
        }
        runCatching {
            val clazz = Class.forName("com.android.purebilibili.core.player.HiResCompatibleRenderersFactory")
            val companion = clazz.getField("Companion").get(null)
            companion?.javaClass?.getMethod("updateMonoAudioEnabled", Boolean::class.javaPrimitiveType)
                ?.invoke(companion, enabled)
        }
    }

    fun updateAudioSyncOffsets(offsets: Map<String, Int>) {
        updateAudioSyncOffsetsHook?.let {
            it(offsets)
            return
        }
        runCatching {
            val clazz = Class.forName("com.android.purebilibili.core.player.HiResCompatibleRenderersFactory")
            val companion = clazz.getField("Companion").get(null)
            companion?.javaClass?.getMethod("updateAudioSyncOffsets", Map::class.java)
                ?.invoke(companion, offsets)
        }
    }

    suspend fun snapshotAudioOutputRoute(context: Context, audioSessionId: Int?): AudioOutputDeviceInfo {
        return snapshotAudioOutputRouteHook?.invoke(context, audioSessionId) ?: AudioOutputDeviceInfo.UNKNOWN
    }

    fun currentAudioOutputRouteForSession(audioSessionId: Int): AudioOutputDeviceInfo {
        return currentAudioOutputRouteForSessionHook?.invoke(audioSessionId) ?: AudioOutputDeviceInfo.UNKNOWN
    }

    fun observeAudioOutputRouteForSession(audioSessionId: Flow<Int>): Flow<AudioOutputDeviceInfo> {
        return observeAudioOutputRouteForSessionHook?.invoke(audioSessionId)
            ?: flowOf(AudioOutputDeviceInfo.UNKNOWN)
    }

    fun observeActiveAudioOutputRoute(): Flow<AudioOutputDeviceInfo> {
        observeActiveAudioOutputRouteHook?.let { return it() }
        return runCatching {
            val clazz = Class.forName("com.android.purebilibili.core.player.audio.AudioOutputRouteMonitor")
            val instance = clazz.getField("INSTANCE").get(null)
            @Suppress("UNCHECKED_CAST")
            clazz.getMethod("observeActiveRoute").invoke(instance) as? Flow<AudioOutputDeviceInfo>
        }.getOrNull() ?: flowOf(AudioOutputDeviceInfo.UNKNOWN)
    }

    fun startPlaybackForegroundService(context: Context): Boolean {
        return runCatching {
            val serviceClass = Class.forName("com.android.purebilibili.feature.video.player.PlaybackService")
            val intent = Intent(context, serviceClass).apply {
                action = ACTION_PLAYBACK_SERVICE_START_FOREGROUND
            }
            ContextCompat.startForegroundService(context, intent)
            true
        }.onFailure {
            PlatformLog.e(TAG, "Failed to start PlaybackService foreground", it)
        }.getOrDefault(false)
    }

    fun stopPlaybackForegroundService(context: Context, stopServiceDirectly: Boolean) {
        runCatching {
            val serviceClass = Class.forName("com.android.purebilibili.feature.video.player.PlaybackService")
            val intent = Intent(context, serviceClass).apply {
                action = ACTION_PLAYBACK_SERVICE_STOP_FOREGROUND
            }
            if (stopServiceDirectly) {
                context.stopService(intent)
            } else {
                context.startService(intent)
            }
        }
    }

    fun publishPlaybackWidget(
        context: Context,
        player: Player,
        title: String?,
        bvid: String?,
    ) {
        publishPlaybackWidgetHook?.let {
            it(context, player, title, bvid)
            return
        }
        runCatching {
            val providerClass = Class.forName("com.android.purebilibili.feature.widget.PlaybackWidgetProvider")
            val companion = providerClass.getField("Companion").get(null)
            val method = companion?.javaClass?.getMethod(
                "publish",
                Context::class.java,
                Player::class.java,
                String::class.java,
                String::class.java,
            )
            method?.invoke(companion, context, player, title, bvid)
        }
    }

    fun requestPlaybackWidgetUpdate(context: Context) {
        requestPlaybackWidgetUpdateHook?.let {
            it(context)
            return
        }
        runCatching {
            val providerClass = Class.forName("com.android.purebilibili.feature.widget.PlaybackWidgetProvider")
            val companion = providerClass.getField("Companion").get(null)
            val method = companion?.javaClass?.getMethod("requestUpdate", Context::class.java)
            method?.invoke(companion, context)
        }
    }

    fun reportVideoError(
        bvid: String,
        errorType: String,
        errorMessage: String,
        exception: Throwable?,
    ) {
        reportVideoErrorHook?.let {
            it(bvid, errorType, errorMessage, exception)
            return
        }
        runCatching {
            val clazz = Class.forName("com.android.purebilibili.core.util.CrashReporter")
            val instance = clazz.getField("INSTANCE").get(null)
            val method = clazz.getMethod(
                "reportVideoError",
                String::class.java,
                String::class.java,
                String::class.java,
                Throwable::class.java,
            )
            method.invoke(instance, bvid, errorType, errorMessage, exception)
        }
    }

    fun logVideoError(errorType: String, stage: String, errorCode: Int? = null) {
        logVideoErrorHook?.let {
            it(errorType, stage, errorCode)
            return
        }
        runCatching {
            val clazz = Class.forName("com.android.purebilibili.core.util.AnalyticsHelper")
            val instance = clazz.getField("INSTANCE").get(null)
            val method = clazz.getMethod(
                "logVideoError",
                String::class.java,
                String::class.java,
                Integer::class.java,
            )
            method.invoke(instance, errorType, stage, errorCode)
        }
    }

    fun isAnalyticsCollectionEnabled(): Boolean {
        isAnalyticsCollectionEnabledHook?.let { return it() }
        return runCatching {
            val clazz = Class.forName("com.android.purebilibili.core.util.AnalyticsHelper")
            val instance = clazz.getField("INSTANCE").get(null)
            clazz.getMethod("isCollectionEnabled").invoke(instance) as Boolean
        }.getOrElse { analyticsCollectionEnabledFlow.value }
    }

    fun analyticsCollectionGeneration(): Long {
        analyticsCollectionGenerationHook?.let { return it() }
        return runCatching {
            val clazz = Class.forName("com.android.purebilibili.core.util.AnalyticsHelper")
            val instance = clazz.getField("INSTANCE").get(null)
            (clazz.getMethod("collectionGeneration").invoke(instance) as? Long) ?: 0L
        }.getOrDefault(0L)
    }

    fun logQualitySwitchRequest(fromQuality: Int, requestedQuality: Int, source: String) {
        logQualitySwitchRequestHook?.let {
            it(fromQuality, requestedQuality, source)
            return
        }
        runCatching {
            val clazz = Class.forName("com.android.purebilibili.core.util.AnalyticsHelper")
            val instance = clazz.getField("INSTANCE").get(null)
            clazz.getMethod("logQualitySwitchRequest", Int::class.javaPrimitiveType, Int::class.javaPrimitiveType, String::class.java)
                .invoke(instance, fromQuality, requestedQuality, source)
        }
    }

    fun logQualitySwitchResult(result: VideoQualitySwitchTelemetryResult) {
        logQualitySwitchResultHook?.let {
            it(result)
            return
        }
        runCatching {
            val resultClass = Class.forName("com.android.purebilibili.core.util.QualitySwitchTelemetryResult")
            val ctor = resultClass.getConstructor(
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType,
                Integer::class.java,
                String::class.java,
                String::class.java,
                String::class.java,
                Long::class.javaPrimitiveType,
            )
            val appResult = ctor.newInstance(
                result.fromQuality,
                result.requestedQuality,
                result.actualQuality,
                result.source,
                result.outcome,
                result.reason,
                result.durationMs,
            )
            val clazz = Class.forName("com.android.purebilibili.core.util.AnalyticsHelper")
            val instance = clazz.getField("INSTANCE").get(null)
            clazz.getMethod("logQualitySwitchResult", resultClass).invoke(instance, appResult)
        }
    }

    fun logVideoPlay(videoId: String, title: String, category: String? = null, duration: Long? = null) {
        logVideoPlayHook?.let {
            it(videoId, title, category, duration)
            return
        }
        runCatching {
            val clazz = Class.forName("com.android.purebilibili.core.util.AnalyticsHelper")
            val instance = clazz.getField("INSTANCE").get(null)
            clazz.getMethod("logVideoPlay", String::class.java, String::class.java, String::class.java, java.lang.Long::class.java)
                .invoke(instance, videoId, title, category, duration)
        }
    }

    fun logVideoProgress(videoId: String, progress: Int, watchTime: Long) {
        logVideoProgressHook?.let {
            it(videoId, progress, watchTime)
            return
        }
        runCatching {
            val clazz = Class.forName("com.android.purebilibili.core.util.AnalyticsHelper")
            val instance = clazz.getField("INSTANCE").get(null)
            clazz.getMethod("logVideoProgress", String::class.java, Int::class.javaPrimitiveType, Long::class.javaPrimitiveType)
                .invoke(instance, videoId, progress, watchTime)
        }
    }

    fun logVideoComplete(videoId: String, watchTime: Long) {
        logVideoCompleteHook?.let {
            it(videoId, watchTime)
            return
        }
        runCatching {
            val clazz = Class.forName("com.android.purebilibili.core.util.AnalyticsHelper")
            val instance = clazz.getField("INSTANCE").get(null)
            clazz.getMethod("logVideoComplete", String::class.java, Long::class.javaPrimitiveType)
                .invoke(instance, videoId, watchTime)
        }
    }

    suspend fun prefetchCdnDashSegment(
        context: Context,
        candidates: List<String>,
        indexRange: CdnByteRange,
        trackCacheKey: String,
        bufferedDurationMs: Long,
        frontierPositionMs: Long,
    ) {
        prefetchCdnDashSegmentHook?.invoke(
            context,
            candidates,
            indexRange,
            trackCacheKey,
            bufferedDurationMs,
            frontierPositionMs,
        )
    }

    fun cdnRangeClient(): Call.Factory {
        cdnRangeClientHook?.let { return it() }
        return runCatching {
            val clazz = Class.forName("com.android.purebilibili.feature.plugin.CdnPlaybackDataSource")
            val instance = clazz.getField("INSTANCE").get(null)
            clazz.getMethod("getRangeClient").invoke(instance) as Call.Factory
        }.getOrElse {
            NetworkModule.playbackOkHttpClient
        }
    }

    fun trimDanmakuCachesForBackground() {
        trimDanmakuCachesHook?.let {
            it()
            return
        }
        runCatching {
            val clazz = Class.forName("com.android.purebilibili.feature.video.danmaku.DanmakuSessionFactory")
            val instance = clazz.getField("INSTANCE").get(null)
            clazz.getMethod("trimCachesForBackground").invoke(instance)
        }
    }

    fun resolveNotificationIconRes(context: Context, iconKey: String): Int {
        resolveNotificationIconResHook?.let { return it(context, iconKey) }
        val resName = when (com.android.purebilibili.core.store.normalizeAppIconKey(iconKey)) {
            "icon_blue_snow_maid" -> "ic_launcher_blue_snow_maid_monochrome" to "mipmap"
            "icon_blue_snow_maid_front" -> "ic_launcher_blue_snow_maid_front_monochrome" to "mipmap"
            "icon_bilipai",
            "icon_bilipai_pink",
            "icon_bilipai_white",
            "icon_bilipai_theme",
            "icon_bilipai_monet" -> "ic_launcher_bilipai_monet_foreground" to "mipmap"
            "icon_3d" -> "ic_launcher_play_window_monochrome" to "drawable"
            else -> "ic_launcher_blue_snow_maid_monochrome" to "mipmap"
        }
        val id = context.resources.getIdentifier(resName.first, resName.second, context.packageName)
        return if (id != 0) id else context.applicationInfo.icon
    }

    fun resolveActivePlaybackLaunchIntent(context: Context, bvid: String?): Intent {
        resolveActivePlaybackLaunchIntentHook?.let { return it(context, bvid) }
        val mainActivityClass = runCatching {
            Class.forName("com.android.purebilibili.MainActivity")
        }.getOrNull()
        val intent = if (mainActivityClass != null) {
            Intent(context, mainActivityClass)
        } else {
            context.packageManager.getLaunchIntentForPackage(context.packageName) ?: Intent()
        }
        return intent.apply {
            bvid?.takeIf { it.isNotBlank() }?.let { activeBvid ->
                action = Intent.ACTION_VIEW
                data = Uri.parse("https://www.bilibili.com/video/$activeBvid")
            }
            putExtra("open_active_playback", true)
            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
    }

    private fun invokePlaybackMediaCache(
        methodName: String,
        paramTypes: Array<Class<*>>,
        args: Array<Any?>,
    ): Any? {
        return runCatching {
            val clazz = Class.forName("com.android.purebilibili.core.player.PlaybackMediaCache")
            val instance = clazz.getField("INSTANCE").get(null)
            val method: Method = clazz.getMethod(methodName, *paramTypes)
            if (!Modifier.isPublic(method.modifiers)) method.isAccessible = true
            method.invoke(instance, *args)
        }.getOrNull()
    }
}
