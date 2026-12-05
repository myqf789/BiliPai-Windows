package com.android.purebilibili.feature.login

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toAwtImage
import com.android.purebilibili.core.platform.AppPaths
import com.android.purebilibili.core.platform.ExternalWebPresenter
import com.android.purebilibili.core.platform.LocalPlatformContext
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.WebPresentationRequest
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

internal actual class PlatformCaptchaSession(private val context: PlatformContext) {
    actual fun startCaptcha(
        gt: String,
        challenge: String,
        onSuccess: (validate: String, seccode: String, challenge: String) -> Unit,
        onFailed: (error: String) -> Unit,
        onCancel: () -> Unit,
    ) {
        val opened = ExternalWebPresenter.open(
            context,
            WebPresentationRequest(
                url = "https://passport.bilibili.com/login",
                title = "极验安全验证",
            ),
        )
        if (!opened) {
            onFailed("桌面端暂不支持嵌入式极验弹窗，请优先使用扫码登录或 Cookie 导入")
        } else {
            onFailed("已在浏览器打开登录验证页；建议使用 TV/Web 扫码登录或导入 Cookie")
        }
    }

    actual fun destroy() = Unit
}

@Composable
internal actual fun rememberPlatformCaptchaSession(): PlatformCaptchaSession? {
    val context = LocalPlatformContext.current
    return remember(context) { PlatformCaptchaSession(context) }
}

internal actual fun saveLoginQrImageToGallery(context: PlatformContext, image: ImageBitmap): Boolean {
    return runCatching {
        val awt = image.toAwtImage()
        val buffered = BufferedImage(awt.getWidth(null), awt.getHeight(null), BufferedImage.TYPE_INT_ARGB).also {
            val g = it.createGraphics()
            g.drawImage(awt, 0, 0, null)
            g.dispose()
        }
        val dir = File(AppPaths.downloadsDir(context), "qr").apply { mkdirs() }
        val file = File(dir, "BiliPai_Login_QR_${System.currentTimeMillis()}.png")
        ImageIO.write(buffered, "png", file)
    }.getOrDefault(false)
}

internal actual fun launchOfficialBilibiliApp(context: PlatformContext): Boolean = false
