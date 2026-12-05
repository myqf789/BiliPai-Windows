package com.android.purebilibili.feature.message.notification

import com.android.purebilibili.core.platform.KeyValueEditor
import com.android.purebilibili.core.platform.KeyValueStoreFactory
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.edit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

actual object MessageNotificationSettingsStore {
    private const val STORE_NAME = "message_notification_settings"
    private val revision = MutableStateFlow(0L)

    private fun store(context: PlatformContext) = KeyValueStoreFactory.open(context, STORE_NAME)

    private fun readSnapshot(context: PlatformContext): MessageNotificationSettings {
        val kv = store(context)
        return MessageNotificationSettings(
            enabled = kv.getBoolean("enabled", false),
            mode = kv.getString("mode", null)?.let { runCatching { MessageNotificationMode.valueOf(it) }.getOrNull() }
                ?: MessageNotificationMode.POWER_SAVING,
            residentEnabled = kv.getBoolean("resident", false),
            notifyPrivateMessages = kv.getBoolean("private_msg", true),
            notifyReplies = kv.getBoolean("reply", true),
            notifyAtMe = kv.getBoolean("at_me", true),
            notifyLikes = kv.getBoolean("like_me", true),
            notifySystemNotices = kv.getBoolean("system_notice", true),
            notifyDynamicUpdates = kv.getBoolean("dynamic", true),
            notifyLiveAlerts = kv.getBoolean("live", true),
            foregroundToastEnabled = kv.getBoolean("foreground_toast", true),
        )
    }

    actual fun getSettings(context: PlatformContext): Flow<MessageNotificationSettings> =
        revision.map { readSnapshot(context) }.distinctUntilChanged()

    private fun update(context: PlatformContext, block: KeyValueEditor.() -> Unit) {
        store(context).edit(block = block)
        revision.value++
    }

    actual suspend fun setEnabled(context: PlatformContext, enabled: Boolean) = update(context) { putBoolean("enabled", enabled) }
    actual suspend fun setMode(context: PlatformContext, mode: MessageNotificationMode) = update(context) { putString("mode", mode.name) }
    actual suspend fun setResidentEnabled(context: PlatformContext, enabled: Boolean) = update(context) { putBoolean("resident", enabled) }
    actual suspend fun setPrivateMessagesEnabled(context: PlatformContext, enabled: Boolean) = update(context) { putBoolean("private_msg", enabled) }
    actual suspend fun setRepliesEnabled(context: PlatformContext, enabled: Boolean) = update(context) { putBoolean("reply", enabled) }
    actual suspend fun setAtMeEnabled(context: PlatformContext, enabled: Boolean) = update(context) { putBoolean("at_me", enabled) }
    actual suspend fun setLikesEnabled(context: PlatformContext, enabled: Boolean) = update(context) { putBoolean("like_me", enabled) }
    actual suspend fun setSystemNoticesEnabled(context: PlatformContext, enabled: Boolean) = update(context) { putBoolean("system_notice", enabled) }
    actual suspend fun setDynamicUpdatesEnabled(context: PlatformContext, enabled: Boolean) = update(context) { putBoolean("dynamic", enabled) }
    actual suspend fun setLiveAlertsEnabled(context: PlatformContext, enabled: Boolean) = update(context) { putBoolean("live", enabled) }
    actual suspend fun setForegroundToastEnabled(context: PlatformContext, enabled: Boolean) = update(context) { putBoolean("foreground_toast", enabled) }
}
