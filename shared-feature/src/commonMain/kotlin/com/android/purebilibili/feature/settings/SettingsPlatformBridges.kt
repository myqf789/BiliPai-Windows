package com.android.purebilibili.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import com.android.purebilibili.core.bridge.CoreFeatureRuntime
import com.android.purebilibili.core.platform.LocalPlatformContext
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.PlatformShareBridge
import com.android.purebilibili.core.platform.platformSdkInt
import com.android.purebilibili.feature.common.argbBufferToImageBitmap
import com.android.purebilibili.feature.common.decodeImageBytesToArgbBuffer

expect fun hasPostNotificationPermission(context: PlatformContext): Boolean

@Composable
expect fun rememberNotificationPermissionRequester(onResult: (Boolean) -> Unit): () -> Unit

expect fun openSystemNotificationSettings(context: PlatformContext): Boolean

expect fun openSystemAppDetailsSettings(context: PlatformContext): Boolean

expect fun hasOverlayPermission(context: PlatformContext): Boolean

expect fun openOverlayPermissionSettings(context: PlatformContext): Boolean

expect fun hasPipPermission(context: PlatformContext): Boolean

expect fun openPipPermissionSettings(context: PlatformContext): Boolean

expect fun triggerHapticPulse(
    context: PlatformContext,
    durationMs: Long = 18L,
    amplitude: Int = -1,
)

expect fun supportsCustomLauncherIcons(): Boolean

expect fun supportsFoldableHingeDiagnostics(): Boolean

expect fun openPathInSystem(context: PlatformContext, path: String): Boolean

fun supportsWallpaperDynamicColor(): Boolean = platformSdkInt() >= 31

fun supportsAndroidNativeBlur(): Boolean = platformSdkInt() >= 33

expect fun platformSdkIntFull(): Int

@Composable
expect fun ConfigureTransparentModalDialogWindow()

@Composable
expect fun rememberLegacyWriteStoragePermissionRequester(onResult: (Boolean) -> Unit): () -> Unit

expect fun openDonationPaymentApp(context: PlatformContext, channelName: String): String?

fun currentAppVersionName(): String = CoreFeatureRuntime.versionName

fun currentAppVersionCode(): Int = CoreFeatureRuntime.versionCode

fun isDebugBuildRuntime(): Boolean = CoreFeatureRuntime.isDebugBuild

fun copyTextToPlatformClipboard(
    context: PlatformContext,
    label: String,
    text: String,
): Boolean = PlatformShareBridge.copyToClipboard(context, label, text)

@Composable
fun rememberPlatformDrawableImageBitmap(
    drawableName: String,
    defType: String = "drawable",
): ImageBitmap? {
    val context = LocalPlatformContext.current
    return remember(context, drawableName, defType) {
        val bytes = FeatureResourceBridge.loadDrawableBytes(context, drawableName, defType)
            ?: return@remember null
        val buffer = decodeImageBytesToArgbBuffer(bytes) ?: return@remember null
        argbBufferToImageBitmap(buffer)
    }
}

@Composable
expect fun rememberPlatformAccessibilityAnnouncer(): (String) -> Unit

expect fun persistLegacyDisplayMode(context: PlatformContext, mode: Int)

expect suspend fun syncPlatformLauncherIcon(context: PlatformContext)

expect suspend fun syncPlatformThemeLauncherIcon(context: PlatformContext, index: Int)

expect fun hasBundledDefaultSettingsMarker(context: PlatformContext): Boolean

expect fun markBundledDefaultSettingsApplied(context: PlatformContext)

expect fun checkPlatformPermissionGranted(context: PlatformContext, permission: String): Boolean

expect fun readTextFromPlatformClipboard(context: PlatformContext): String?

@Composable
expect fun LauncherIconPreviewImage(
    iconName: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
)

data class PlatformDeviceHardwareInfo(
    val manufacturer: String,
    val model: String,
    val osRelease: String,
    val sdkInt: Int,
)

expect fun currentPlatformDeviceHardwareInfo(): PlatformDeviceHardwareInfo

@Composable
expect fun rememberPlatformHostHardwareAccelerated(): Boolean

@Composable
expect fun rememberRichHapticPatternPerformer(): (
    pattern: com.android.purebilibili.core.ui.AppRichHapticPattern,
    texture: com.android.purebilibili.core.ui.AppHapticTexture,
) -> Unit
