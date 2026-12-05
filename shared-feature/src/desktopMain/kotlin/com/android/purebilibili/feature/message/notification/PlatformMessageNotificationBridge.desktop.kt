package com.android.purebilibili.feature.message.notification

import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.PushNotificationBridge
import kotlin.concurrent.Volatile

actual object PlatformMessageNotificationBridge {
    @Volatile
    private var handler: MessageNotificationPlatformHandler? = null

    actual fun registerHandler(handler: MessageNotificationPlatformHandler?) {
        this.handler = handler
    }

    actual fun ensureChannels(context: PlatformContext) {
        handler?.ensureChannels(context)
    }

    actual fun canPost(context: PlatformContext): Boolean =
        handler?.canPost(context) ?: PushNotificationBridge.hasPermission(context)

    actual suspend fun sync(context: PlatformContext): Boolean =
        handler?.sync(context) ?: true
}
