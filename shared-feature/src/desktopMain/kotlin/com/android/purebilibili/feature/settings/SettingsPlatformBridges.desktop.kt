package com.android.purebilibili.feature.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.PlatformShareBridge
import com.android.purebilibili.core.platform.PlatformToastBridge
import com.android.purebilibili.core.ui.components.AppIcon
import java.awt.Desktop
import java.awt.Toolkit
import java.awt.datatransfer.DataFlavor
import java.io.File

actual fun platformSdkIntFull(): Int = 0

@Composable
actual fun ConfigureTransparentModalDialogWindow() = Unit

@Composable
actual fun rememberLegacyWriteStoragePermissionRequester(onResult: (Boolean) -> Unit): () -> Unit = {
    onResult(true)
}

actual fun openDonationPaymentApp(context: PlatformContext, channelName: String): String? {
    PlatformShareBridge.copyToClipboard(context, "BiliPai", currentOfficialGithubUrl())
    PlatformToastBridge.show(context, "桌面端暂无移动端支付客户端，已复制项目主页链接")
    return null
}

actual fun hasPostNotificationPermission(context: PlatformContext): Boolean = true

@Composable
actual fun rememberNotificationPermissionRequester(onResult: (Boolean) -> Unit): () -> Unit = {
    onResult(true)
}

actual fun openSystemNotificationSettings(context: PlatformContext): Boolean = runCatching {
    val osName = System.getProperty("os.name").orEmpty()
    if (osName.contains("Windows", ignoreCase = true)) {
        ProcessBuilder("cmd", "/c", "start", "ms-settings:notifications").start()
        true
    } else {
        false
    }
}.getOrDefault(false)

actual fun openSystemAppDetailsSettings(context: PlatformContext): Boolean =
    openSystemNotificationSettings(context)

actual fun hasOverlayPermission(context: PlatformContext): Boolean = true

actual fun openOverlayPermissionSettings(context: PlatformContext): Boolean = false

actual fun hasPipPermission(context: PlatformContext): Boolean = true

actual fun openPipPermissionSettings(context: PlatformContext): Boolean = false

actual fun triggerHapticPulse(
    context: PlatformContext,
    durationMs: Long,
    amplitude: Int,
) {
    // Desktop has no tactile vibrator motor.
}

actual fun supportsCustomLauncherIcons(): Boolean = false

actual fun supportsFoldableHingeDiagnostics(): Boolean = false

actual fun openPathInSystem(context: PlatformContext, path: String): Boolean = runCatching {
    val file = File(path)
    if (!file.exists() || !Desktop.isDesktopSupported()) return@runCatching false
    Desktop.getDesktop().open(file)
    true
}.getOrDefault(false)

@Composable
actual fun rememberPlatformAccessibilityAnnouncer(): (String) -> Unit = {}

actual fun persistLegacyDisplayMode(context: PlatformContext, mode: Int) = Unit

actual suspend fun syncPlatformLauncherIcon(context: PlatformContext) = Unit

actual suspend fun syncPlatformThemeLauncherIcon(context: PlatformContext, index: Int) = Unit

private fun bundledDefaultMarkerFile(context: PlatformContext): File =
    File(com.android.purebilibili.core.platform.AppPaths.filesDir(context, "settings-profiles"), ".bundled_default_applied_v1")

actual fun hasBundledDefaultSettingsMarker(context: PlatformContext): Boolean =
    bundledDefaultMarkerFile(context).isFile

actual fun markBundledDefaultSettingsApplied(context: PlatformContext) {
    val file = bundledDefaultMarkerFile(context)
    file.parentFile?.mkdirs()
    file.writeText("1", Charsets.UTF_8)
}

actual fun checkPlatformPermissionGranted(context: PlatformContext, permission: String): Boolean = true

actual fun readTextFromPlatformClipboard(context: PlatformContext): String? = runCatching {
    val clipboard = Toolkit.getDefaultToolkit().systemClipboard
    if (!clipboard.isDataFlavorAvailable(DataFlavor.stringFlavor)) return@runCatching null
    clipboard.getData(DataFlavor.stringFlavor) as? String
}.getOrNull()

@Composable
actual fun LauncherIconPreviewImage(
    iconName: String,
    contentDescription: String?,
    modifier: Modifier,
) {
    val bitmap = rememberPlatformDrawableImageBitmap(iconName, defType = "mipmap")
        ?: rememberPlatformDrawableImageBitmap(iconName, defType = "drawable")
    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = modifier,
        )
    } else {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            AppIcon(Icons.Outlined.Apps, contentDescription = contentDescription)
        }
    }
}

actual fun currentPlatformDeviceHardwareInfo(): PlatformDeviceHardwareInfo = PlatformDeviceHardwareInfo(
    manufacturer = System.getProperty("os.name").orEmpty().ifBlank { "Desktop" },
    model = System.getProperty("os.arch").orEmpty().ifBlank { "x64" },
    osRelease = System.getProperty("os.version").orEmpty().ifBlank { "Unknown" },
    sdkInt = 0,
)

@Composable
actual fun rememberPlatformHostHardwareAccelerated(): Boolean = true

@Composable
actual fun rememberRichHapticPatternPerformer(): (
    pattern: com.android.purebilibili.core.ui.AppRichHapticPattern,
    texture: com.android.purebilibili.core.ui.AppHapticTexture,
) -> Unit = { _, _ -> }
