package com.android.purebilibili.feature.settings

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import com.android.purebilibili.core.platform.PlatformContext

internal actual fun canWriteSystemSettings(context: PlatformContext): Boolean =
    Settings.System.canWrite(context)

@Composable
internal actual fun rememberWriteSystemSettingsRequester(
    onResult: () -> Unit,
): () -> Boolean {
    val context = LocalContext.current
    val currentOnResult = rememberUpdatedState(onResult)
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        currentOnResult.value()
    }
    return {
        val intent = Intent(
            Settings.ACTION_MANAGE_WRITE_SETTINGS,
            Uri.parse("package:${context.packageName}"),
        )
        runCatching {
            launcher.launch(intent)
            true
        }.getOrDefault(false)
    }
}
