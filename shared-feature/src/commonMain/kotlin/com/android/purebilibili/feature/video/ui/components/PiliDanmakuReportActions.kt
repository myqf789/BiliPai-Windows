package com.android.purebilibili.feature.video.ui.components

import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.appScopeContext
import com.android.purebilibili.core.platform.PlatformToastBridge
import com.android.purebilibili.core.store.DanmakuSettingsScope
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.data.repository.DanmakuRepository
import com.android.purebilibili.feature.video.danmaku.appendDanmakuUserHashBlockRule
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first

/** All request identity and sender values belong to the menu that submitted them. */
suspend fun submitPiliDanmakuReport(
    context: PlatformContext,
    cid: Long,
    dmid: Long,
    reason: Int,
    explanation: String,
    userHash: String,
    blockUser: Boolean,
    settingsScope: DanmakuSettingsScope,
) {
    if (cid <= 0L || dmid <= 0L) {
        PlatformToastBridge.show(context, "举报失败：视频或弹幕标识无效", isLong = false)
        return
    }
    val report = DanmakuRepository.reportDanmaku(
        cid = cid,
        dmid = dmid,
        reason = reason,
        content = explanation.trim(),
    )
    currentCoroutineContext().ensureActive()
    val reportMessage = report.fold(
        onSuccess = { "举报成功" },
        onFailure = { "举报失败：${it.message ?: "未知错误"}" },
    )
    val blockMessage = if (blockUser) {
        persistPiliDanmakuSenderBlock(context, userHash, settingsScope)
    } else {
        null
    }
    PlatformToastBridge.show(
        context,
        listOfNotNull(reportMessage, blockMessage).joinToString("\n"),
        isLong = true,
    )
}

suspend fun blockPiliDanmakuSender(
    context: PlatformContext,
    userHash: String,
    settingsScope: DanmakuSettingsScope,
) {
    PlatformToastBridge.show(
        context,
        persistPiliDanmakuSenderBlock(context, userHash, settingsScope),
        isLong = true,
    )
}

private suspend fun persistPiliDanmakuSenderBlock(
    context: PlatformContext,
    userHash: String,
    settingsScope: DanmakuSettingsScope,
): String {
    val sender = userHash.trim()
    if (sender.isBlank()) return "屏蔽失败：该弹幕缺少发送者标识"
    val localMessage = try {
        // Read the store at submission time; a menu snapshot must not overwrite newer rules.
        val currentRules = SettingsManager.getDanmakuBlockRulesRaw(context, settingsScope).first()
        val updatedRules = appendDanmakuUserHashBlockRule(currentRules, sender)
        if (currentRules != updatedRules) {
            SettingsManager.setDanmakuBlockRulesRaw(context, updatedRules, settingsScope)
        }
        resolveDanmakuBlockActionFeedbackMessage(
            target = DanmakuBlockActionTarget.USER,
            changed = currentRules != updatedRules,
        )
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        "本地屏蔽失败：${error.message ?: "未知错误"}"
    }
    val cloud = DanmakuRepository.addDanmakuCloudFilterRule(type = 2, filter = sender)
    currentCoroutineContext().ensureActive()
    return cloud.fold(
        onSuccess = { "$localMessage；云端屏蔽成功" },
        onFailure = { "$localMessage；云端屏蔽失败：${it.message ?: "未知错误"}" },
    )
}
