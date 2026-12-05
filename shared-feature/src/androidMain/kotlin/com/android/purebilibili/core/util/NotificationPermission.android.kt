package com.android.purebilibili.core.util

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.components.AppButton
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton

@Composable
actual fun rememberNotificationPermissionState(
    onPermissionResult: (Boolean) -> Unit,
): PermissionState {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        return remember {
            PermissionState(
                permission = "",
                checkPermission = { true },
                requestPermission = { onPermissionResult(true) },
            )
        }
    }

    val permission = Manifest.permission.POST_NOTIFICATIONS
    val context = LocalContext.current
    var showRationale by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        onPermissionResult(granted)
        if (!granted && !shouldShowNotificationRationale(context, permission)) {
            showSettingsDialog = true
        }
    }

    if (showRationale) {
        AppAlertDialog(
            onDismissRequest = { showRationale = false },
            icon = {
                AppIcon(
                    Icons.Outlined.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
            },
            title = { AppText("开启通知") },
            text = { AppText("开启通知后，您可以在后台播放视频时通过通知栏控制播放。") },
            confirmButton = {
                AppButton(
                    onClick = {
                        showRationale = false
                        permissionLauncher.launch(permission)
                    },
                ) {
                    AppText("授权")
                }
            },
            dismissButton = {
                AppTextButton(onClick = { showRationale = false }) {
                    AppText("取消")
                }
            },
        )
    }

    if (showSettingsDialog) {
        AppAlertDialog(
            onDismissRequest = { showSettingsDialog = false },
            icon = {
                AppIcon(
                    Icons.Outlined.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
            },
            title = { AppText("权限已关闭") },
            text = { AppText("您已拒绝该权限。如需使用此功能，请在系统设置中手动开启权限。") },
            confirmButton = {
                AppButton(
                    onClick = {
                        showSettingsDialog = false
                        openNotificationAppSettings(context)
                    },
                ) {
                    AppText("去设置")
                }
            },
            dismissButton = {
                AppTextButton(onClick = { showSettingsDialog = false }) {
                    AppText("取消")
                }
            },
        )
    }

    return remember(permission) {
        PermissionState(
            permission = permission,
            checkPermission = {
                ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
            },
            requestPermission = {
                when {
                    ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED -> {
                        onPermissionResult(true)
                    }
                    shouldShowNotificationRationale(context, permission) -> {
                        showRationale = true
                    }
                    else -> {
                        permissionLauncher.launch(permission)
                    }
                }
            },
        )
    }
}

private fun shouldShowNotificationRationale(context: Context, permission: String): Boolean {
    var ctx: Context = context
    while (ctx is ContextWrapper) {
        if (ctx is Activity) {
            return ActivityCompat.shouldShowRequestPermissionRationale(ctx, permission)
        }
        ctx = ctx.baseContext
    }
    return false
}

private fun openNotificationAppSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
        data = Uri.fromParts("package", context.packageName, null)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(intent)
}
