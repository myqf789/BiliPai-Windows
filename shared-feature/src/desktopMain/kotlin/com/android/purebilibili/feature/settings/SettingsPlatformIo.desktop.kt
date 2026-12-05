package com.android.purebilibili.feature.settings

import com.android.purebilibili.core.bridge.CoreFeatureRuntime
import com.android.purebilibili.core.platform.AppPaths
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.PlatformShareBridge
import com.android.purebilibili.core.platform.currentEpochMillis
import com.android.purebilibili.feature.common.createQrImageBitmap
import com.android.purebilibili.feature.settings.share.SettingsShareDeviceDebugInfo
import com.android.purebilibili.feature.settings.share.buildSettingsShareDeviceDebugInfo
import com.android.purebilibili.feature.settings.share.resolveAndroidNativeVariantNameFromValue
import com.android.purebilibili.feature.settings.share.resolveDebugThemeValues
import com.android.purebilibili.feature.settings.share.resolveUiPresetNameFromValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonElement
import java.awt.GraphicsEnvironment
import java.awt.Toolkit
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import javax.imageio.ImageIO

internal actual fun readPlatformTargetBytes(context: PlatformContext, target: String): ByteArray? =
    File(target).takeIf { it.isFile }?.readBytes()

internal actual fun writePlatformTargetBytes(context: PlatformContext, target: String, bytes: ByteArray) {
    val file = File(target)
    file.parentFile?.mkdirs()
    writeAtomicFileBytes(file, bytes)
}

internal actual fun writeAtomicFileBytes(file: File, bytes: ByteArray) {
    val parent = file.parentFile ?: error("无效文件路径: ${file.absolutePath}")
    if (!parent.exists()) parent.mkdirs()
    val tmp = File(parent, "${file.name}.tmp")
    tmp.writeBytes(bytes)
    try {
        Files.move(
            tmp.toPath(),
            file.toPath(),
            StandardCopyOption.REPLACE_EXISTING,
            StandardCopyOption.ATOMIC_MOVE,
        )
    } catch (_: AtomicMoveNotSupportedException) {
        Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
    }
}

internal actual fun readAppAssetText(context: PlatformContext, assetName: String): String? {
    val fromResource = Thread.currentThread().contextClassLoader
        ?.getResourceAsStream(assetName)
        ?.use { it.bufferedReader(Charsets.UTF_8).readText() }
    if (fromResource != null) return fromResource
    val localFile = File(AppPaths.filesDir(context, "assets"), assetName)
    return localFile.takeIf { it.isFile }?.readText(Charsets.UTF_8)
}

internal actual suspend fun calculateInstalledBinarySha256(context: PlatformContext): String? = withContext(Dispatchers.IO) {
    val codeSource = runCatching {
        CoreFeatureRuntime::class.java.protectionDomain?.codeSource?.location?.toURI()?.let(::File)
    }.getOrNull()?.takeIf { it.isFile } ?: return@withContext null
    runCatching {
        val digest = MessageDigest.getInstance("SHA-256")
        codeSource.inputStream().use { input ->
            val buf = ByteArray(DEFAULT_BUFFER_SIZE)
            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                digest.update(buf, 0, n)
            }
        }
        digest.digest().joinToString("") { "%02x".format(it) }
    }.getOrNull()
}

internal actual fun isExistingAppInstallation(context: PlatformContext): Boolean {
    val prefsFile = File(AppPaths.configFile(context, "settings_prefs.preferences_pb"))
    return prefsFile.isFile && prefsFile.length() > 0L
}

internal actual fun capturePlatformSettingsDebugInfo(
    context: PlatformContext,
    rawSettings: Map<String, JsonElement>,
): SettingsShareDeviceDebugInfo {
    val (uiPresetValue, nativeVariantValue) = resolveDebugThemeValues(rawSettings)
    val screen = runCatching { Toolkit.getDefaultToolkit().screenSize }.getOrNull()
    val dpi = runCatching { Toolkit.getDefaultToolkit().screenResolution }.getOrElse { 96 }
    val density = (dpi / 96f).coerceAtLeast(1f)
    val widthPx = screen?.width ?: 1920
    val heightPx = screen?.height ?: 1080
    val isDarkOs = runCatching {
        val ge = GraphicsEnvironment.getLocalGraphicsEnvironment()
        ge.isHeadlessInstance.not() && System.getProperty("os.name").orEmpty().contains("Windows", true)
    }.getOrDefault(false)
    return buildSettingsShareDeviceDebugInfo(
        androidSdkInt = 0,
        androidRelease = "${System.getProperty("os.name").orEmpty()} ${System.getProperty("os.version").orEmpty()}".trim(),
        securityPatch = "",
        manufacturer = System.getProperty("os.arch").orEmpty(),
        brand = "Desktop",
        model = System.getProperty("os.name").orEmpty(),
        device = "windows-x64",
        product = "BiliPai Desktop",
        hardware = System.getProperty("java.vm.name").orEmpty(),
        displayId = "desktop",
        widthPixels = widthPx,
        heightPixels = heightPx,
        density = density,
        densityDpi = dpi,
        scaledDensity = density,
        xdpi = dpi.toFloat(),
        ydpi = dpi.toFloat(),
        widthDp = widthPx / density,
        heightDp = heightPx / density,
        smallestWidthDp = (minOf(widthPx, heightPx) / density).toInt(),
        fontScale = 1f,
        uiModeNight = isDarkOs && false,
        uiPresetValue = uiPresetValue,
        uiPresetName = resolveUiPresetNameFromValue(uiPresetValue),
        androidNativeVariantValue = nativeVariantValue,
        androidNativeVariantName = resolveAndroidNativeVariantNameFromValue(nativeVariantValue),
        appVersionName = CoreFeatureRuntime.versionName,
        appVersionCode = CoreFeatureRuntime.versionCode.toLong(),
    )
}

internal actual suspend fun saveDonationQrToGallery(
    context: PlatformContext,
    channel: DonationPaymentChannel,
): Boolean = withContext(Dispatchers.IO) {
    val url = GITHUB_URL
    val qr = createQrImageBitmap(url, sizePx = 512) ?: return@withContext false
    val pixels = IntArray(qr.width * qr.height)
    qr.readPixels(pixels)
    val buffered = java.awt.image.BufferedImage(qr.width, qr.height, java.awt.image.BufferedImage.TYPE_INT_ARGB)
    buffered.setRGB(0, 0, qr.width, qr.height, pixels, 0, qr.width)
    val bytes = ByteArrayOutputStream().use { out ->
        ImageIO.write(buffered, "png", out)
        out.toByteArray()
    }
    PlatformShareBridge.shareImageBytes(
        context = context,
        imageBytes = bytes,
        fileName = "BiliPai_Support_${channel.name.lowercase()}_${currentEpochMillis()}.png",
        title = "BiliPai 支持二维码",
    )
}
