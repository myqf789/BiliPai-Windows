package com.android.purebilibili.feature.plugin

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.components.AppButton
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton

@Composable
actual fun rememberFeatureNotificationPermissionState(
    onPermissionResult: (Boolean) -> Unit,
): FeatureNotificationPermissionState {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        return remember {
            FeatureNotificationPermissionState(
                checkPermission = { true },
                requestPermission = { onPermissionResult(true) },
            )
        }
    }
    val context = LocalContext.current
    val permission = Manifest.permission.POST_NOTIFICATIONS
    var showSettingsDialog by remember { mutableStateOf(false) }

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        onPermissionResult(granted)
        if (!granted) showSettingsDialog = true
    }

    if (showSettingsDialog) {
        AppAlertDialog(
            onDismissRequest = { showSettingsDialog = false },
            title = { AppText("需要通知权限") },
            text = { AppText("请前往系统设置开启通知权限，以接收插件每日汇总提示。") },
            confirmButton = {
                AppButton(
                    onClick = {
                        showSettingsDialog = false
                        runCatching {
                            context.startActivity(
                                Intent(
                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.fromParts("package", context.packageName, null),
                                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        }
                    },
                ) { AppText("前往设置") }
            },
            dismissButton = {
                AppTextButton(onClick = { showSettingsDialog = false }) { AppText("取消") }
            },
        )
    }

    return remember(context, launcher) {
        FeatureNotificationPermissionState(
            checkPermission = {
                ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
            },
            requestPermission = {
                if (ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED) {
                    onPermissionResult(true)
                } else {
                    launcher.launch(permission)
                }
            },
        )
    }
}
