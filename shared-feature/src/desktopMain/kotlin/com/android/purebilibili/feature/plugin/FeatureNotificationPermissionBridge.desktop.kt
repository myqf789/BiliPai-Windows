package com.android.purebilibili.feature.plugin

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.android.purebilibili.core.platform.LocalPlatformContext
import com.android.purebilibili.core.platform.PushNotificationBridge

@Composable
actual fun rememberFeatureNotificationPermissionState(
    onPermissionResult: (Boolean) -> Unit,
): FeatureNotificationPermissionState {
    val context = LocalPlatformContext.current
    return remember(context) {
        FeatureNotificationPermissionState(
            checkPermission = { PushNotificationBridge.hasPermission(context) },
            requestPermission = { onPermissionResult(PushNotificationBridge.hasPermission(context)) },
        )
    }
}
