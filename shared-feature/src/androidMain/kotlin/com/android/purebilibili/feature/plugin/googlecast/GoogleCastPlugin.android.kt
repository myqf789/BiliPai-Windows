package com.android.purebilibili.feature.plugin.googlecast

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.ui.graphics.vector.ImageVector
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.platformSdkInt
import com.android.purebilibili.core.plugin.BuiltinPlugin
import com.android.purebilibili.core.plugin.BuiltinPluginIds
import com.android.purebilibili.core.util.Logger
import com.android.purebilibili.feature.cast.hasRawLocalNetworkAccess
import com.android.purebilibili.plugin.sdk.CastDiscoveryRequirement
import com.android.purebilibili.plugin.sdk.CastPluginApi
import com.android.purebilibili.plugin.sdk.CastPluginMediaRequest
import com.android.purebilibili.plugin.sdk.CastPluginPlaybackState
import com.android.purebilibili.plugin.sdk.CastPluginRoute
import com.android.purebilibili.plugin.sdk.CastSessionAction
import com.android.purebilibili.plugin.sdk.PluginCapability
import com.android.purebilibili.plugin.sdk.PluginCapabilityManifest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val TAG = "GoogleCastPlugin"

/**
 * Android Google Cast delegate populated by `:app`'s Media3 Cast module (`GoogleCastRouteManager`,
 * `Media3CastPlaybackController`, `GoogleCastPlaybackController`), keeping GMS dependencies out of `:shared-feature`.
 */
interface GoogleCastAndroidDelegate {
    val routes: StateFlow<List<CastPluginRoute>>
    val playbackState: StateFlow<CastPluginPlaybackState>
    val isDiscovering: StateFlow<Boolean>
    fun startDiscovery(context: PlatformContext)
    fun stopDiscovery()
    suspend fun cast(
        context: PlatformContext,
        routeId: String,
        deviceLabel: String,
        media: CastPluginMediaRequest,
    ): Result<Unit>
    suspend fun play(): Result<Unit>
    suspend fun pause(): Result<Unit>
    suspend fun seek(positionMs: Long): Result<Unit>
    suspend fun controlSession(sessionId: String, action: CastSessionAction): Result<Unit> =
        when (action) {
            CastSessionAction.PLAY -> play()
            CastSessionAction.PAUSE -> pause()
            CastSessionAction.STOP -> runCatching { releaseOnDisable() }
        }
    suspend fun releaseOnDisable()
}

object GoogleCastAndroidBridge {
    @Volatile
    var delegate: GoogleCastAndroidDelegate? = null
}

fun resolveGoogleCastDiscoveryRequirement(sdkInt: Int): CastDiscoveryRequirement =
    if (sdkInt >= 37) CastDiscoveryRequirement.RAW_LOCAL_NETWORK else CastDiscoveryRequirement.NONE

actual class GoogleCastPlugin actual constructor() : BuiltinPlugin, CastPluginApi {

    actual val isSupported: Boolean = true
    actual override val id: String = BuiltinPluginIds.GOOGLE_CAST
    actual override val name: String = "Google Cast"
    actual override val description: String = "将视频投屏到 Chromecast / Google Cast 设备"
    actual override val version: String = "0.1.1"
    actual override val author: String = "Leko (lekoOwO)"
    actual override val discoveryRequirement: CastDiscoveryRequirement
        get() = resolveGoogleCastDiscoveryRequirement(platformSdkInt())
    actual override val icon: ImageVector = Icons.Rounded.Cast
    override val capabilityManifest: PluginCapabilityManifest = PluginCapabilityManifest(
        pluginId = id,
        displayName = name,
        version = version,
        apiVersion = 1,
        entryClassName = "com.android.purebilibili.feature.plugin.googlecast.GoogleCastPlugin",
        capabilities = setOf(
            PluginCapability.PLAYER_STATE,
            PluginCapability.PLAYER_CONTROL,
            PluginCapability.NETWORK,
            PluginCapability.PLUGIN_STORAGE
        )
    )

    private val fallbackRoutes = MutableStateFlow<List<CastPluginRoute>>(emptyList()).asStateFlow()
    private val fallbackPlayback = MutableStateFlow(CastPluginPlaybackState()).asStateFlow()
    private val fallbackDiscovering = MutableStateFlow(false).asStateFlow()

    private fun resolveDelegate(): GoogleCastAndroidDelegate? {
        GoogleCastAndroidBridge.delegate?.let { return it }
        // Lazily initialize :app reflection delegate if available
        return runCatching {
            val clazz = Class.forName("com.android.purebilibili.feature.plugin.googlecast.GoogleCastAndroidDelegateProvider")
            val instance = clazz.getField("INSTANCE").get(null)
            clazz.getMethod("ensureRegistered").invoke(instance)
            GoogleCastAndroidBridge.delegate
        }.getOrNull()
    }

    actual override val routes: StateFlow<List<CastPluginRoute>>
        get() = resolveDelegate()?.routes ?: fallbackRoutes

    actual override val playbackState: StateFlow<CastPluginPlaybackState>
        get() = resolveDelegate()?.playbackState ?: fallbackPlayback

    actual override val isDiscovering: StateFlow<Boolean>
        get() = resolveDelegate()?.isDiscovering ?: fallbackDiscovering

    actual override fun startRouteDiscovery(context: PlatformContext) {
        resolveDelegate()?.startDiscovery(context)
    }

    actual override fun stopRouteDiscovery() {
        resolveDelegate()?.stopDiscovery()
    }

    actual override suspend fun cast(
        context: PlatformContext,
        route: CastPluginRoute,
        media: CastPluginMediaRequest
    ): Result<Unit> {
        if (platformSdkInt() >= 37 && !hasRawLocalNetworkAccess(context)) {
            onDiscoveryAccessRevoked()
            return Result.failure(SecurityException("请先允许本地网络权限，再连接 Google Cast 设备"))
        }
        val delegate = resolveDelegate()
            ?: return Result.failure(UnsupportedOperationException("Google Cast 运行时未初始化"))
        return delegate.cast(
            context = context,
            routeId = route.routeId,
            deviceLabel = route.name,
            media = media,
        )
    }

    actual override suspend fun play(): Result<Unit> =
        resolveDelegate()?.play() ?: Result.failure(UnsupportedOperationException("Google Cast 运行时未初始化"))

    actual override suspend fun pause(): Result<Unit> =
        resolveDelegate()?.pause() ?: Result.failure(UnsupportedOperationException("Google Cast 运行时未初始化"))

    actual override suspend fun seek(positionMs: Long): Result<Unit> =
        resolveDelegate()?.seek(positionMs) ?: Result.failure(UnsupportedOperationException("Google Cast 运行时未初始化"))

    actual override suspend fun controlSession(
        sessionId: String,
        action: CastSessionAction,
    ): Result<Unit> =
        resolveDelegate()?.controlSession(sessionId, action)
            ?: Result.failure(UnsupportedOperationException("Google Cast 运行时未初始化"))

    actual override suspend fun onEnable() {
        resolveDelegate()
        Logger.d(TAG, "Google Cast plugin enabled")
    }

    actual override suspend fun onDisable() {
        resolveDelegate()?.releaseOnDisable()
        Logger.d(TAG, "Google Cast plugin disabled")
    }
}
