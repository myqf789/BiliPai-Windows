package com.android.purebilibili.feature.cast

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import com.android.purebilibili.core.platform.PlatformContext

@Composable
internal actual fun rememberLocalNetworkPermissionRequester(
    onResult: () -> Unit,
): () -> Unit {
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        onResult()
    }
    return {
        val permissions = localNetworkRuntimePermissions()
        if (permissions.isEmpty()) {
            onResult()
        } else {
            launcher.launch(permissions)
        }
    }
}

internal actual fun openPlatformAppNetworkSettings(context: PlatformContext) {
    runCatching {
        context.startActivity(
            Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", context.packageName, null)
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}
