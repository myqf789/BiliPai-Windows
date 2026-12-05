package com.android.purebilibili.core.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

@Composable
actual fun rememberNotificationPermissionState(
    onPermissionResult: (Boolean) -> Unit,
): PermissionState = remember {
    PermissionState(
        permission = "",
        checkPermission = { true },
        requestPermission = { onPermissionResult(true) },
    )
}
