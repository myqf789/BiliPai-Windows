package com.android.purebilibili.core.ui.components

import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.PlatformToastBridge

fun AppBulletinController?.showOrPlatformToast(
    context: PlatformContext,
    message: String,
    tone: AppBulletinTone = AppBulletinTone.Neutral,
    isLong: Boolean = false,
) {
    if (this != null) {
        show(message = message, tone = tone)
    } else {
        PlatformToastBridge.show(context = context, message = message, isLong = isLong)
    }
}
