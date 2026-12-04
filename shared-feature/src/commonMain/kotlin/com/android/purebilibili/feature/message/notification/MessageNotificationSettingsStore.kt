package com.android.purebilibili.feature.message.notification

import com.android.purebilibili.core.platform.PlatformContext
import kotlinx.coroutines.flow.Flow

enum class MessageNotificationMode { POWER_SAVING, MORE_TIMELY }

data class MessageNotificationSettings(
    val enabled: Boolean = false,
    val mode: MessageNotificationMode = MessageNotificationMode.POWER_SAVING,
    val residentEnabled: Boolean = false,
    val notifyPrivateMessages: Boolean = true,
    val notifyReplies: Boolean = true,
    val notifyAtMe: Boolean = true,
    val notifyLikes: Boolean = true,
    val notifySystemNotices: Boolean = true,
    val notifyDynamicUpdates: Boolean = true,
    val notifyLiveAlerts: Boolean = true,
    val foregroundToastEnabled: Boolean = true,
)

expect object MessageNotificationSettingsStore {
    fun getSettings(context: PlatformContext): Flow<MessageNotificationSettings>
    suspend fun setEnabled(context: PlatformContext, enabled: Boolean)
    suspend fun setMode(context: PlatformContext, mode: MessageNotificationMode)
    suspend fun setResidentEnabled(context: PlatformContext, enabled: Boolean)
    suspend fun setPrivateMessagesEnabled(context: PlatformContext, enabled: Boolean)
    suspend fun setRepliesEnabled(context: PlatformContext, enabled: Boolean)
    suspend fun setAtMeEnabled(context: PlatformContext, enabled: Boolean)
    suspend fun setLikesEnabled(context: PlatformContext, enabled: Boolean)
    suspend fun setSystemNoticesEnabled(context: PlatformContext, enabled: Boolean)
    suspend fun setDynamicUpdatesEnabled(context: PlatformContext, enabled: Boolean)
    suspend fun setLiveAlertsEnabled(context: PlatformContext, enabled: Boolean)
    suspend fun setForegroundToastEnabled(context: PlatformContext, enabled: Boolean)
}
