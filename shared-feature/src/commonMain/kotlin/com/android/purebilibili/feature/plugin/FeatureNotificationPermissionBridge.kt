package com.android.purebilibili.feature.plugin

import androidx.compose.runtime.Composable

class FeatureNotificationPermissionState(
    val checkPermission: () -> Boolean,
    val requestPermission: () -> Unit,
) {
    val isGranted: Boolean
        get() = checkPermission()

    fun request() = requestPermission()

    fun launchWithPermission(block: () -> Unit) {
        if (isGranted) {
            block()
        } else {
            requestPermission()
        }
    }
}

@Composable
expect fun rememberFeatureNotificationPermissionState(
    onPermissionResult: (Boolean) -> Unit = {},
): FeatureNotificationPermissionState
