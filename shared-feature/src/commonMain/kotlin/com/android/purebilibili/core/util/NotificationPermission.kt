package com.android.purebilibili.core.util

import androidx.compose.runtime.Composable

/**
 * 权限状态封装
 */
class PermissionState(
    val permission: String,
    private val checkPermission: () -> Boolean,
    private val requestPermission: () -> Unit,
) {
    /** 检查是否已授权 */
    val isGranted: Boolean get() = checkPermission()

    /** 请求权限（会显示说明对话框） */
    fun request() = requestPermission()

    /** 如果有权限则执行，否则请求权限 */
    fun launchWithPermission(block: () -> Unit) {
        if (isGranted) {
            block()
        } else {
            requestPermission()
        }
    }
}

/**
 * 通知权限快捷方法
 */
@Composable
expect fun rememberNotificationPermissionState(
    onPermissionResult: (Boolean) -> Unit = {},
): PermissionState
