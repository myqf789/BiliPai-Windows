package com.android.purebilibili.feature.message.notification

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.store.MultiProcessPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val PlatformContext.messageNotificationSettingsStore
    get() = MultiProcessPreferences.get(this, "message_notification_settings")

actual object MessageNotificationSettingsStore {
    private val enabledKey = booleanPreferencesKey("enabled")
    private val modeKey = stringPreferencesKey("mode")
    private val residentKey = booleanPreferencesKey("resident")
    private val privateMessagesKey = booleanPreferencesKey("private_msg")
    private val repliesKey = booleanPreferencesKey("reply")
    private val atMeKey = booleanPreferencesKey("at_me")
    private val likesKey = booleanPreferencesKey("like_me")
    private val systemNoticesKey = booleanPreferencesKey("system_notice")
    private val legacyMessageCenterKey = booleanPreferencesKey("msg_center")
    private val dynamicKey = booleanPreferencesKey("dynamic")
    private val liveKey = booleanPreferencesKey("live")
    private val foregroundToastKey = booleanPreferencesKey("foreground_toast")

    actual fun getSettings(context: PlatformContext): Flow<MessageNotificationSettings> =
        context.applicationContext.messageNotificationSettingsStore.data.map { prefs ->
            val resolved = if (legacyMessageCenterKey in prefs) {
                val legacyValue = prefs[legacyMessageCenterKey] != false
                context.applicationContext.messageNotificationSettingsStore.edit { mutable ->
                    if (privateMessagesKey !in mutable) mutable[privateMessagesKey] = legacyValue
                    if (repliesKey !in mutable) mutable[repliesKey] = legacyValue
                    if (atMeKey !in mutable) mutable[atMeKey] = legacyValue
                    if (likesKey !in mutable) mutable[likesKey] = legacyValue
                    if (systemNoticesKey !in mutable) mutable[systemNoticesKey] = legacyValue
                    mutable.remove(legacyMessageCenterKey)
                }
            } else prefs
            MessageNotificationSettings(
                enabled = resolved[enabledKey] ?: false,
                mode = resolved[modeKey]?.let { runCatching { MessageNotificationMode.valueOf(it) }.getOrNull() }
                    ?: MessageNotificationMode.POWER_SAVING,
                residentEnabled = resolved[residentKey] ?: false,
                notifyPrivateMessages = resolved[privateMessagesKey] ?: true,
                notifyReplies = resolved[repliesKey] ?: true,
                notifyAtMe = resolved[atMeKey] ?: true,
                notifyLikes = resolved[likesKey] ?: true,
                notifySystemNotices = resolved[systemNoticesKey] ?: true,
                notifyDynamicUpdates = resolved[dynamicKey] ?: true,
                notifyLiveAlerts = resolved[liveKey] ?: true,
                foregroundToastEnabled = resolved[foregroundToastKey] ?: true,
            )
        }

    actual suspend fun setEnabled(context: PlatformContext, enabled: Boolean) {
        context.applicationContext.messageNotificationSettingsStore.edit { it[enabledKey] = enabled }
    }

    actual suspend fun setMode(context: PlatformContext, mode: MessageNotificationMode) {
        context.applicationContext.messageNotificationSettingsStore.edit { it[modeKey] = mode.name }
    }

    actual suspend fun setResidentEnabled(context: PlatformContext, enabled: Boolean) {
        context.applicationContext.messageNotificationSettingsStore.edit { it[residentKey] = enabled }
    }

    actual suspend fun setPrivateMessagesEnabled(context: PlatformContext, enabled: Boolean) {
        context.applicationContext.messageNotificationSettingsStore.edit { it[privateMessagesKey] = enabled }
    }

    actual suspend fun setRepliesEnabled(context: PlatformContext, enabled: Boolean) {
        context.applicationContext.messageNotificationSettingsStore.edit { it[repliesKey] = enabled }
    }

    actual suspend fun setAtMeEnabled(context: PlatformContext, enabled: Boolean) {
        context.applicationContext.messageNotificationSettingsStore.edit { it[atMeKey] = enabled }
    }

    actual suspend fun setLikesEnabled(context: PlatformContext, enabled: Boolean) {
        context.applicationContext.messageNotificationSettingsStore.edit { it[likesKey] = enabled }
    }

    actual suspend fun setSystemNoticesEnabled(context: PlatformContext, enabled: Boolean) {
        context.applicationContext.messageNotificationSettingsStore.edit { it[systemNoticesKey] = enabled }
    }

    actual suspend fun setDynamicUpdatesEnabled(context: PlatformContext, enabled: Boolean) {
        context.applicationContext.messageNotificationSettingsStore.edit { it[dynamicKey] = enabled }
    }

    actual suspend fun setLiveAlertsEnabled(context: PlatformContext, enabled: Boolean) {
        context.applicationContext.messageNotificationSettingsStore.edit { it[liveKey] = enabled }
    }

    actual suspend fun setForegroundToastEnabled(context: PlatformContext, enabled: Boolean) {
        context.applicationContext.messageNotificationSettingsStore.edit { it[foregroundToastKey] = enabled }
    }
}
