package com.android.purebilibili.feature.settings

import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.database.entity.BlockedUp
import com.android.purebilibili.data.repository.buildBlockedUpShareJson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal class BlockedListFileService(private val context: PlatformContext) {

    suspend fun exportJsonToTarget(
        target: String,
        blockedUps: List<BlockedUp>
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val json = buildBlockedUpShareJson(blockedUps)
            writePlatformTargetBytes(context, target, json.toByteArray(Charsets.UTF_8))
        }
    }

    suspend fun readImportText(target: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val bytes = readPlatformTargetBytes(context, target) ?: error("无法读取黑名单 JSON 文件")
            bytes.toString(Charsets.UTF_8)
        }
    }
}

internal fun buildBlockedListJsonFileName(
    epochMs: Long = com.android.purebilibili.core.platform.currentEpochMillis(),
): String {
    return "bilipai-blocked-ups-$epochMs.json"
}
