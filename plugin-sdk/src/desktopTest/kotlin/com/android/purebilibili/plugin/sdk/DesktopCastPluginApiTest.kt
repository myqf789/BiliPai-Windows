package com.android.purebilibili.plugin.sdk

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DesktopCastPluginApiTest {

    @Test
    fun desktopPluginContextWorksWithCastPluginApi() = runBlocking {
        var started = false
        var castCount = 0
        val plugin = object : CastPluginApi {
            override val capabilityManifest = PluginCapabilityManifest(
                pluginId = "test.dlna",
                displayName = "Test DLNA",
                version = "1.0.0",
                apiVersion = 1,
                entryClassName = "test.Dlna",
                capabilities = setOf(PluginCapability.NETWORK),
            )
            override val routes: StateFlow<List<CastPluginRoute>> = MutableStateFlow(emptyList())
            override fun startRouteDiscovery(context: PluginPlatformContext) {
                started = true
            }
            override fun stopRouteDiscovery() = Unit
            override suspend fun cast(
                context: PluginPlatformContext,
                route: CastPluginRoute,
                media: CastPluginMediaRequest,
            ): Result<Unit> {
                castCount++
                return Result.success(Unit)
            }
        }

        plugin.startRouteDiscovery(DesktopPluginPlatformContext)
        val result = plugin.cast(
            DesktopPluginPlatformContext,
            CastPluginRoute("r1", "Living Room TV"),
            CastPluginMediaRequest("http://127.0.0.1/stream.mp4", "Sample"),
        )

        assertTrue(started)
        assertEquals(1, castCount)
        assertTrue(result.isSuccess)
    }
}
