package com.android.purebilibili.feature.cast

import com.android.purebilibili.core.platform.LocalNetworkDiscovery
import com.android.purebilibili.core.platform.PlatformContext

actual fun localNetworkRuntimePermissions(
    sdkInt: Int,
): Array<String> = emptyArray()

actual fun hasRawLocalNetworkAccess(
    context: PlatformContext,
    sdkInt: Int,
): Boolean = LocalNetworkDiscovery.hasRawLocalNetworkAccess(context)
