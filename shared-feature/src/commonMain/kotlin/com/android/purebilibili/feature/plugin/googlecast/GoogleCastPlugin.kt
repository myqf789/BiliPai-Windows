package com.android.purebilibili.feature.plugin.googlecast

import androidx.compose.ui.graphics.vector.ImageVector
import com.android.purebilibili.core.plugin.BuiltinPlugin
import com.android.purebilibili.plugin.sdk.CastDiscoveryRequirement
import com.android.purebilibili.plugin.sdk.CastPluginApi
import com.android.purebilibili.plugin.sdk.CastPluginMediaRequest
import com.android.purebilibili.plugin.sdk.CastPluginPlaybackState
import com.android.purebilibili.plugin.sdk.CastPluginRoute
import com.android.purebilibili.plugin.sdk.CastSessionAction
import com.android.purebilibili.plugin.sdk.PluginPlatformContext
import kotlinx.coroutines.flow.StateFlow

expect class GoogleCastPlugin() : BuiltinPlugin, CastPluginApi {
    val isSupported: Boolean
    override val id: String
    override val name: String
    override val description: String
    override val version: String
    override val author: String
    override val discoveryRequirement: CastDiscoveryRequirement
    override val icon: ImageVector
    override val routes: StateFlow<List<CastPluginRoute>>
    override val playbackState: StateFlow<CastPluginPlaybackState>
    override val isDiscovering: StateFlow<Boolean>

    override fun startRouteDiscovery(context: PluginPlatformContext)
    override fun stopRouteDiscovery()
    override suspend fun cast(
        context: PluginPlatformContext,
        route: CastPluginRoute,
        media: CastPluginMediaRequest
    ): Result<Unit>
    override suspend fun play(): Result<Unit>
    override suspend fun pause(): Result<Unit>
    override suspend fun seek(positionMs: Long): Result<Unit>
    override suspend fun controlSession(
        sessionId: String,
        action: CastSessionAction,
    ): Result<Unit>
    override suspend fun onEnable()
    override suspend fun onDisable()
}
