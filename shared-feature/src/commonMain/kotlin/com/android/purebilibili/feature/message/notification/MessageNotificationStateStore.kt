package com.android.purebilibili.feature.message.notification

import com.android.purebilibili.core.platform.PlatformContext
import kotlinx.serialization.Serializable

@Serializable
data class AccountNotificationState(
    val initialized: Set<String> = emptySet(),
    val dynamicProbeBaseline: String? = null,
    val dynamicUpBaselines: Map<Long, String> = emptyMap(),
    val pendingDynamicIds: Map<String, Long> = emptyMap(),
    val dynamicRedDotObservedIds: Set<String> = emptySet(),
    val pendingPrivateSessionKeys: Set<String> = emptySet(),
    val replyUnreadCount: Int? = null,
    val atUnreadCount: Int? = null,
    val likeUnreadCount: Int? = null,
    val seenSystemCursors: List<Long> = emptyList(),
    val sessionMsgKeys: Map<String, Long> = emptyMap(),
    val liveSessions: Map<Long, Long> = emptyMap(),
)

expect object MessageNotificationStateStore {
    suspend fun checkedRecently(context: PlatformContext, mid: Long): Boolean
    suspend fun markChecked(context: PlatformContext, mid: Long)
    suspend fun getState(context: PlatformContext, mid: Long): AccountNotificationState
    suspend fun putState(context: PlatformContext, mid: Long, state: AccountNotificationState)
    suspend fun clearAll(context: PlatformContext)
}
