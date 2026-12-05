package com.android.purebilibili.feature.plugin

import com.android.purebilibili.core.platform.PlatformContext
import kotlinx.coroutines.flow.Flow

internal data class BlockedUpSnapshotItem(
    val mid: Long,
    val name: String,
    val face: String,
)

internal expect fun observeBlockedUpSnapshotsBridge(
    context: PlatformContext,
): Flow<List<BlockedUpSnapshotItem>>

internal expect suspend fun replaceLocalBlockedUserIdsBridge(
    context: PlatformContext,
    mids: Set<Long>,
)

internal expect suspend fun blockUpLocalBridge(
    context: PlatformContext,
    mid: Long,
    name: String,
    face: String,
)

internal expect suspend fun unblockUpLocalBridge(
    context: PlatformContext,
    mid: Long,
)

internal expect suspend fun blockUpWithSyncBridge(
    context: PlatformContext,
    mid: Long,
    name: String,
    face: String,
)
