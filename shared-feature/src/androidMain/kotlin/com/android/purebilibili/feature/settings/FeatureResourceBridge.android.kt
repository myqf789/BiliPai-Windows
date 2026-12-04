package com.android.purebilibili.feature.settings

import android.os.Build
import android.os.StatFs
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.vectorResource
import com.android.purebilibili.core.platform.PlatformContext
import kotlin.system.exitProcess

actual object FeatureResourceBridge {
    @Composable
    actual fun rememberDrawableVector(drawableName: String): ImageVector? {
        val context = LocalContext.current
        val resId = context.resources.getIdentifier(drawableName, "drawable", context.packageName)
        if (resId == 0) return null
        return runCatching { ImageVector.vectorResource(resId) }.getOrNull()
    }

    actual fun loadDrawableBytes(context: PlatformContext, drawableName: String, defType: String): ByteArray? {
        val resId = context.resources.getIdentifier(drawableName, defType, context.packageName)
        if (resId == 0) return null
        return runCatching {
            context.resources.openRawResource(resId).use { it.readBytes() }
        }.getOrNull()
    }

    actual fun availableStorageBytes(path: String): Long = runCatching {
        StatFs(path).availableBytes
    }.getOrDefault(0L)

    actual fun exitApplicationProcess() = exitProcess(0)

    actual fun platformSdkLevel(): Int = Build.VERSION.SDK_INT
}
