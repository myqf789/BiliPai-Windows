package com.android.purebilibili.feature.login

import android.app.Activity
import android.content.ContentValues
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import com.android.purebilibili.core.platform.PlatformContext

internal actual class PlatformCaptchaSession(private val activity: Activity) {
    private val delegate = CaptchaManager(activity)

    actual fun startCaptcha(
        gt: String,
        challenge: String,
        onSuccess: (validate: String, seccode: String, challenge: String) -> Unit,
        onFailed: (error: String) -> Unit,
        onCancel: () -> Unit,
    ) {
        delegate.startCaptcha(gt, challenge, onSuccess, onFailed, onCancel)
    }

    actual fun destroy() {
        delegate.destroy()
    }
}

@Composable
internal actual fun rememberPlatformCaptchaSession(): PlatformCaptchaSession? {
    val activity = LocalActivity.current ?: return null
    return remember(activity) { PlatformCaptchaSession(activity) }
}

internal actual fun saveLoginQrImageToGallery(context: PlatformContext, image: ImageBitmap): Boolean {
    return runCatching {
        val bitmap = image.asAndroidBitmap()
        val resolver = context.contentResolver
        val fileName = "BiliPai_Login_QR_${System.currentTimeMillis()}.png"
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/BiliPai")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
        val wrote = resolver.openOutputStream(uri)?.use { stream ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
        } == true
        if (!wrote) {
            resolver.delete(uri, null, null)
            return false
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
        }
        true
    }.getOrDefault(false)
}

internal actual fun launchOfficialBilibiliApp(context: PlatformContext): Boolean {
    val packages = listOf("tv.danmaku.bili", "com.bilibili.app.in")
    for (pkg in packages) {
        val intent = context.packageManager.getLaunchIntentForPackage(pkg) ?: continue
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        return true
    }
    return false
}
