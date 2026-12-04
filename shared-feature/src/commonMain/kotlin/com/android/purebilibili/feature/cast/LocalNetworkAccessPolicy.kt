package com.android.purebilibili.feature.cast

import com.android.purebilibili.core.platform.AppRuntimeContext
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.platformSdkInt

internal enum class LocalNetworkPermissionRequirement {
    NONE,
    LOCAL_NETWORK,
    NEARBY_WIFI_DEVICES,
    LOCATION
}

internal fun resolveLocalNetworkPermissionRequirement(
    sdkInt: Int = platformSdkInt(),
): LocalNetworkPermissionRequirement = when {
    sdkInt >= 37 -> LocalNetworkPermissionRequirement.LOCAL_NETWORK
    sdkInt >= 33 -> LocalNetworkPermissionRequirement.NEARBY_WIFI_DEVICES
    sdkInt >= 31 -> LocalNetworkPermissionRequirement.LOCATION
    else -> LocalNetworkPermissionRequirement.NONE
}

expect fun localNetworkRuntimePermissions(
    sdkInt: Int = platformSdkInt(),
): Array<String>

expect fun hasRawLocalNetworkAccess(
    context: PlatformContext = AppRuntimeContext.require(),
    sdkInt: Int = platformSdkInt(),
): Boolean
