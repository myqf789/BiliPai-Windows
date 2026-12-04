package com.android.purebilibili.feature.login

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.ImageBitmap
import com.android.purebilibili.core.platform.PlatformContext

internal expect class PlatformCaptchaSession {
    fun startCaptcha(
        gt: String,
        challenge: String,
        onSuccess: (validate: String, seccode: String, challenge: String) -> Unit,
        onFailed: (error: String) -> Unit,
        onCancel: () -> Unit = {},
    )

    fun destroy()
}

@Composable
internal expect fun rememberPlatformCaptchaSession(): PlatformCaptchaSession?

internal expect fun saveLoginQrImageToGallery(context: PlatformContext, image: ImageBitmap): Boolean

internal expect fun launchOfficialBilibiliApp(context: PlatformContext): Boolean
