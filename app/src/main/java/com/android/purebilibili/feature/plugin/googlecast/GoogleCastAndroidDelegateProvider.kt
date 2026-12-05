package com.android.purebilibili.feature.plugin.googlecast

import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.plugin.sdk.CastPluginMediaRequest
import com.android.purebilibili.plugin.sdk.CastPluginPlaybackState
import com.android.purebilibili.plugin.sdk.CastPluginRoute
import com.android.purebilibili.plugin.sdk.CastSessionAction
import kotlinx.coroutines.flow.StateFlow

object GoogleCastAndroidDelegateProvider {
    fun ensureRegistered() {
        if (GoogleCastAndroidBridge.delegate != null) return
        GoogleCastAndroidBridge.delegate = object : GoogleCastAndroidDelegate {
            override val routes: StateFlow<List<CastPluginRoute>> = GoogleCastRouteManager.routes
            override val playbackState: StateFlow<CastPluginPlaybackState> = Media3CastPlaybackController.playbackState
            override val isDiscovering: StateFlow<Boolean> = GoogleCastRouteManager.isDiscovering

            override fun startDiscovery(context: PlatformContext) {
                GoogleCastRouteManager.startDiscovery(context)
            }

            override fun stopDiscovery() {
                GoogleCastRouteManager.stopDiscovery()
            }

            override suspend fun cast(
                context: PlatformContext,
                routeId: String,
                deviceLabel: String,
                media: CastPluginMediaRequest,
            ): Result<Unit> = Media3CastPlaybackController.cast(
                context = context,
                routeId = routeId,
                deviceLabel = deviceLabel,
                media = media,
            )

            override suspend fun play(): Result<Unit> = Media3CastPlaybackController.play()

            override suspend fun pause(): Result<Unit> = Media3CastPlaybackController.pause()

            override suspend fun seek(positionMs: Long): Result<Unit> = Media3CastPlaybackController.seek(positionMs)

            override suspend fun controlSession(
                sessionId: String,
                action: CastSessionAction,
            ): Result<Unit> = Media3CastPlaybackController.controlSession(sessionId, action)

            override suspend fun releaseOnDisable() {
                Media3CastPlaybackController.release()
                GoogleCastPlaybackController.detach()
                GoogleCastRouteManager.stopDiscovery()
            }
        }
    }
}
