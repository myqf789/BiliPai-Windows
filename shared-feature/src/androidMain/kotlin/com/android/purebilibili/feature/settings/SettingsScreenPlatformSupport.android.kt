package com.android.purebilibili.feature.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.android.purebilibili.core.platform.PlatformContext

internal actual fun persistImageSaveTreePermission(
    context: PlatformContext,
    treeUriOrPath: String,
) {
    if (!treeUriOrPath.startsWith("content://")) return
    val takeFlags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
    runCatching {
        context.contentResolver.takePersistableUriPermission(Uri.parse(treeUriOrPath), takeFlags)
    }
}

internal actual fun updatePlatformDiagnosticsEnabled(
    context: PlatformContext,
    enabled: Boolean,
) {
    runCatching {
        val clazz = Class.forName("com.android.purebilibili.core.performance.Android17Diagnostics")
        val instance = clazz.getField("INSTANCE").get(null)
        clazz.getMethod("updateEnabled", Context::class.java, Boolean::class.javaPrimitiveType)
            .invoke(instance, context, enabled)
    }
}

internal actual fun openAppOpenByDefaultSettings(context: PlatformContext): Boolean = runCatching {
    val action = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Settings.ACTION_APP_OPEN_BY_DEFAULT_SETTINGS
    } else {
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS
    }
    val intent = Intent(action).apply {
        data = Uri.parse("package:${context.packageName}")
        if (context !is android.app.Activity) {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }
    context.startActivity(intent)
    true
}.getOrDefault(false)
