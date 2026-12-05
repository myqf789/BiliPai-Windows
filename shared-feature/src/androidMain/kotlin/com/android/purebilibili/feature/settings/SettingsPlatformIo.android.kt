package com.android.purebilibili.feature.settings

import android.content.ContentValues
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.AtomicFile
import android.util.DisplayMetrics
import androidx.annotation.DrawableRes
import com.android.purebilibili.core.bridge.CoreFeatureRuntime
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.PlatformUriInputResolver
import com.android.purebilibili.core.platform.PlatformLog
import com.android.purebilibili.core.platform.currentEpochMillis
import com.android.purebilibili.feature.settings.share.SettingsShareDeviceDebugInfo
import com.android.purebilibili.feature.settings.share.buildSettingsShareDeviceDebugInfo
import com.android.purebilibili.feature.settings.share.resolveAndroidNativeVariantNameFromValue
import com.android.purebilibili.feature.settings.share.resolveDebugThemeValues
import com.android.purebilibili.feature.settings.share.resolveUiPresetNameFromValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonElement
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest

internal actual fun readPlatformTargetBytes(context: PlatformContext, target: String): ByteArray? {
    val uri = runCatching { Uri.parse(target) }.getOrNull()
    if (uri != null && !uri.scheme.isNullOrBlank()) {
        PlatformUriInputResolver.resolve(context, target)?.readBytes()?.let { return it }
        return runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()
    }
    return File(target).takeIf { it.isFile }?.readBytes()
}

internal actual fun writePlatformTargetBytes(context: PlatformContext, target: String, bytes: ByteArray) {
    val uri = runCatching { Uri.parse(target) }.getOrNull()
    if (uri != null && !uri.scheme.isNullOrBlank() && uri.scheme != "file") {
        context.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(bytes)
        } ?: error("无法写入目标文件: $target")
        return
    }
    val file = if (uri?.scheme == "file") File(uri.path ?: target) else File(target)
    file.parentFile?.mkdirs()
    file.writeBytes(bytes)
}

internal actual fun writeAtomicFileBytes(file: File, bytes: ByteArray) {
    file.parentFile?.mkdirs()
    val atomicFile = AtomicFile(file)
    val output = atomicFile.startWrite()
    try {
        output.write(bytes)
        atomicFile.finishWrite(output)
    } catch (error: Throwable) {
        atomicFile.failWrite(output)
        throw error
    }
}

internal actual fun readAppAssetText(context: PlatformContext, assetName: String): String? = runCatching {
    context.assets.open(assetName).use { input ->
        input.bufferedReader(Charsets.UTF_8).readText()
    }
}.getOrNull()

private object InstalledApkDigestCache {
    @Volatile
    private var cachedSourcePath: String? = null

    @Volatile
    private var cachedSha256: String? = null

    suspend fun sha256(context: PlatformContext): String? = withContext(Dispatchers.IO) {
        val sourcePath = context.applicationInfo?.sourceDir ?: return@withContext null
        val cachedPath = cachedSourcePath
        val cachedDigest = cachedSha256
        if (cachedPath == sourcePath && cachedDigest != null) {
            return@withContext cachedDigest
        }
        val digest = runCatching {
            val messageDigest = MessageDigest.getInstance("SHA-256")
            FileInputStream(File(sourcePath)).use { input ->
                val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    messageDigest.update(buffer, 0, read)
                }
            }
            messageDigest.digest().joinToString(separator = "") { byte -> "%02x".format(byte) }
        }.getOrNull()
        if (digest != null) {
            cachedSourcePath = sourcePath
            cachedSha256 = digest
        }
        digest
    }
}

internal actual suspend fun calculateInstalledBinarySha256(context: PlatformContext): String? =
    InstalledApkDigestCache.sha256(context.applicationContext)

@Suppress("DEPRECATION")
internal actual fun isExistingAppInstallation(context: PlatformContext): Boolean = runCatching {
    val info = context.packageManager.getPackageInfo(context.packageName, 0)
    info.lastUpdateTime > info.firstInstallTime
}.getOrDefault(false)

internal actual fun capturePlatformSettingsDebugInfo(
    context: PlatformContext,
    rawSettings: Map<String, JsonElement>,
): SettingsShareDeviceDebugInfo {
    val metrics: DisplayMetrics = context.resources.displayMetrics
    val config: Configuration = context.resources.configuration
    val (uiPresetValue, nativeVariantValue) = resolveDebugThemeValues(rawSettings)
    val nightMask = config.uiMode and Configuration.UI_MODE_NIGHT_MASK
    return buildSettingsShareDeviceDebugInfo(
        androidSdkInt = Build.VERSION.SDK_INT,
        androidRelease = Build.VERSION.RELEASE.orEmpty(),
        securityPatch = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Build.VERSION.SECURITY_PATCH.orEmpty()
        } else {
            ""
        },
        manufacturer = Build.MANUFACTURER.orEmpty(),
        brand = Build.BRAND.orEmpty(),
        model = Build.MODEL.orEmpty(),
        device = Build.DEVICE.orEmpty(),
        product = Build.PRODUCT.orEmpty(),
        hardware = Build.HARDWARE.orEmpty(),
        displayId = Build.DISPLAY.orEmpty(),
        widthPixels = metrics.widthPixels,
        heightPixels = metrics.heightPixels,
        density = metrics.density,
        densityDpi = metrics.densityDpi,
        scaledDensity = metrics.scaledDensity,
        xdpi = metrics.xdpi,
        ydpi = metrics.ydpi,
        widthDp = config.screenWidthDp.toFloat(),
        heightDp = config.screenHeightDp.toFloat(),
        smallestWidthDp = config.smallestScreenWidthDp,
        fontScale = config.fontScale,
        uiModeNight = nightMask == Configuration.UI_MODE_NIGHT_YES,
        uiPresetValue = uiPresetValue,
        uiPresetName = resolveUiPresetNameFromValue(uiPresetValue),
        androidNativeVariantValue = nativeVariantValue,
        androidNativeVariantName = resolveAndroidNativeVariantNameFromValue(nativeVariantValue),
        appVersionName = CoreFeatureRuntime.versionName,
        appVersionCode = CoreFeatureRuntime.versionCode.toLong(),
    )
}

internal suspend fun saveDonationQrToGallery(
    context: PlatformContext,
    @DrawableRes qrResource: Int,
): Boolean = withContext(Dispatchers.IO) {
    val resolver = context.contentResolver
    var target: Uri? = null
    var completed = false
    try {
        val now = currentEpochMillis()
        val name = "BiliPai_Support_$now.jpg"
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            put(MediaStore.Images.Media.DATE_TAKEN, now)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/BiliPai")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            } else {
                @Suppress("DEPRECATION")
                val directory = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "BiliPai")
                check(directory.isDirectory || directory.mkdirs())
                @Suppress("DEPRECATION")
                put(MediaStore.Images.Media.DATA, File(directory, name).absolutePath)
            }
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: return@withContext false
        target = uri
        val output = resolver.openOutputStream(uri) ?: return@withContext false
        output.use { sink -> context.resources.openRawResource(qrResource).use { it.copyTo(sink) } }
        currentCoroutineContext().ensureActive()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val published = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
            check(resolver.update(uri, published, null, null) > 0)
        }
        completed = true
        true
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        PlatformLog.e("DonationQr", "Unable to save appreciation code", error)
        false
    } finally {
        if (!completed) target?.let { uri ->
            try {
                resolver.delete(uri, null, null)
            } catch (error: Exception) {
                PlatformLog.e("DonationQr", "Unable to remove incomplete appreciation image", error)
            }
        }
    }
}

internal actual suspend fun saveDonationQrToGallery(
    context: PlatformContext,
    channel: DonationPaymentChannel,
): Boolean {
    val resId = donationQrResource(context, channel)
    if (resId == 0) return false
    return saveDonationQrToGallery(context, resId)
}
