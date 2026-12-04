package com.android.purebilibili.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import com.android.purebilibili.core.platform.PlatformContext

/**
 * Platform-neutral bridge for settings icon resolution.
 * Android: resolves custom drawable resources via vectorResource().
 * Desktop: resolves to nearest Material Icons equivalent.
 */
expect object FeatureResourceBridge {
    /** Resolve a named drawable resource to an ImageVector (best-effort on Desktop). */
    @Composable
    fun rememberDrawableVector(drawableName: String): ImageVector?

    /** Load raw bytes of a drawable resource (for QR images, avatars, etc.). Returns null on Desktop. */
    fun loadDrawableBytes(context: PlatformContext, drawableName: String, defType: String = "drawable"): ByteArray?

    /** Available disk storage bytes for the given absolute path. */
    fun availableStorageBytes(path: String): Long

    /** Terminate the application process. */
    fun exitApplicationProcess()

    /** Platform SDK integer (Android SDK level, or 0 on Desktop). */
    fun platformSdkLevel(): Int
}
