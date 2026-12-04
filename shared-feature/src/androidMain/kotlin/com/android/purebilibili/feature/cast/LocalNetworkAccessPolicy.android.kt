package com.android.purebilibili.feature.cast

import android.Manifest
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.android.purebilibili.core.platform.PlatformContext

actual fun localNetworkRuntimePermissions(
    sdkInt: Int,
): Array<String> = when (resolveLocalNetworkPermissionRequirement(sdkInt)) {
    LocalNetworkPermissionRequirement.LOCAL_NETWORK -> arrayOf(Manifest.permission.ACCESS_LOCAL_NETWORK)
    LocalNetworkPermissionRequirement.NEARBY_WIFI_DEVICES -> arrayOf(Manifest.permission.NEARBY_WIFI_DEVICES)
    LocalNetworkPermissionRequirement.LOCATION -> arrayOf(
        Manifest.permission.ACCESS_FINE_LOCATION,
        Manifest.permission.ACCESS_COARSE_LOCATION,
    )
    LocalNetworkPermissionRequirement.NONE -> emptyArray()
}

actual fun hasRawLocalNetworkAccess(
    context: PlatformContext,
    sdkInt: Int,
): Boolean = localNetworkRuntimePermissions(sdkInt).all { permission ->
    ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
}
