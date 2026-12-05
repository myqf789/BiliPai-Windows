package com.android.purebilibili.feature.message.notification

import com.android.purebilibili.core.platform.PlatformContext

/**
 * Decouples shared notification settings UI (`commonMain`) from Android
 * `NotificationManager` / `WorkManager` / foreground-service scheduling (`:app`)
 * and Desktop tray notification polling.
 */
interface MessageNotificationPlatformHandler {
    fun ensureChannels(context: PlatformContext)
    fun canPost(context: PlatformContext): Boolean
    suspend fun sync(context: PlatformContext): Boolean
}

expect object PlatformMessageNotificationBridge {
    fun registerHandler(handler: MessageNotificationPlatformHandler?)
    fun ensureChannels(context: PlatformContext)
    fun canPost(context: PlatformContext): Boolean
    suspend fun sync(context: PlatformContext): Boolean
}
