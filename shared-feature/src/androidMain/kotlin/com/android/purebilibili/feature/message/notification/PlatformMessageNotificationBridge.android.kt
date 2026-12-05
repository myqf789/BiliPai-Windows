package com.android.purebilibili.feature.message.notification

import android.app.NotificationChannel
import android.app.NotificationManager
import androidx.core.app.NotificationManagerCompat
import com.android.purebilibili.core.platform.PlatformContext
import kotlin.concurrent.Volatile

actual object PlatformMessageNotificationBridge {
    private const val CHANNEL_MESSAGES = "message_notification_channel"
    private const val CHANNEL_SERVICE = "message_notification_service_channel"

    @Volatile
    private var handler: MessageNotificationPlatformHandler? = null

    actual fun registerHandler(handler: MessageNotificationPlatformHandler?) {
        this.handler = handler
    }

    actual fun ensureChannels(context: PlatformContext) {
        handler?.let {
            it.ensureChannels(context)
            return
        }
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_MESSAGES, "消息通知", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "私信、互动消息、关注更新与开播提醒"
                setShowBadge(true)
            }
        )
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_SERVICE, "后台消息监测", NotificationManager.IMPORTANCE_LOW).apply {
                description = "常驻后台监测消息时显示的常驻通知"
                setShowBadge(false)
                setSound(null, null)
            }
        )
    }

    actual fun canPost(context: PlatformContext): Boolean {
        handler?.let { return it.canPost(context) }
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return false
        return context.getSystemService(NotificationManager::class.java)
            ?.getNotificationChannel(CHANNEL_MESSAGES)
            ?.importance != NotificationManager.IMPORTANCE_NONE
    }

    actual suspend fun sync(context: PlatformContext): Boolean =
        handler?.sync(context) ?: false
}
