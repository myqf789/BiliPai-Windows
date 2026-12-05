package com.android.purebilibili.feature.plugin.googlecast

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.ui.graphics.vector.ImageVector
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.plugin.BuiltinPlugin
import com.android.purebilibili.core.plugin.BuiltinPluginIds
import com.android.purebilibili.plugin.sdk.CastDiscoveryRequirement
import com.android.purebilibili.plugin.sdk.CastPluginApi
import com.android.purebilibili.plugin.sdk.CastPluginMediaRequest
import com.android.purebilibili.plugin.sdk.CastPluginPlaybackState
import com.android.purebilibili.plugin.sdk.CastPluginRoute
import com.android.purebilibili.plugin.sdk.CastSessionAction
import com.android.purebilibili.plugin.sdk.PluginCapability
import com.android.purebilibili.plugin.sdk.PluginCapabilityManifest
import com.android.purebilibili.plugin.sdk.PluginPlatformContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

actual class GoogleCastPlugin actual constructor() : BuiltinPlugin, CastPluginApi {

    actual val isSupported: Boolean = false
    actual override val id: String = BuiltinPluginIds.GOOGLE_CAST
    actual override val name: String = "Google Cast"
    actual override val description: String = "桌面端暂不支持 Google Cast，请使用 DLNA 投屏"
    actual override val version: String = "0.1.1"
    actual override val author: String = "Leko (lekoOwO)"
    actual override val discoveryRequirement: CastDiscoveryRequirement = CastDiscoveryRequirement.NONE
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

    actual override val routes: StateFlow<List<CastPluginRoute>> =
        MutableStateFlow<List<CastPluginRoute>>(emptyList()).asStateFlow()

    actual override val playbackState: StateFlow<CastPluginPlaybackState> =
        MutableStateFlow(CastPluginPlaybackState()).asStateFlow()

    actual override val isDiscovering: StateFlow<Boolean> =
        MutableStateFlow(false).asStateFlow()

    actual override fun startRouteDiscovery(context: PluginPlatformContext) = Unit

    actual override fun stopRouteDiscovery() = Unit

    actual override suspend fun cast(
        context: PluginPlatformContext,
        route: CastPluginRoute,
        media: CastPluginMediaRequest
    ): Result<Unit> = Result.failure(UnsupportedOperationException("Desktop 端不支持 Google Cast，请使用 DLNA"))

    actual override suspend fun play(): Result<Unit> =
        Result.failure(UnsupportedOperationException("Desktop 端不支持 Google Cast"))

    actual override suspend fun pause(): Result<Unit> =
        Result.failure(UnsupportedOperationException("Desktop 端不支持 Google Cast"))

    actual override suspend fun seek(positionMs: Long): Result<Unit> =
        Result.failure(UnsupportedOperationException("Desktop 端不支持 Google Cast"))

    actual override suspend fun controlSession(
        sessionId: String,
        action: CastSessionAction,
    ): Result<Unit> =
        Result.failure(UnsupportedOperationException("Desktop 端不支持 Google Cast"))

    actual override suspend fun onEnable() = Unit

    actual override suspend fun onDisable() = Unit
}
