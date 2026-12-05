package com.android.purebilibili.feature.plugin

import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.data.repository.BlockedUpRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

internal actual fun observeBlockedUpSnapshotsBridge(
    context: PlatformContext,
): Flow<List<BlockedUpSnapshotItem>> =
    BlockedUpRepository.getInstance(context).getAllBlockedUps().map { list ->
        list.map { BlockedUpSnapshotItem(mid = it.mid, name = it.name, face = it.face) }
    }

internal actual suspend fun replaceLocalBlockedUserIdsBridge(
    context: PlatformContext,
    mids: Set<Long>,
) {
    BlockedUpRepository.getInstance(context).replaceLocalBlockedUserIds(mids)
}

internal actual suspend fun blockUpLocalBridge(
    context: PlatformContext,
    mid: Long,
    name: String,
    face: String,
) {
    BlockedUpRepository.getInstance(context).blockUp(mid = mid, name = name, face = face)
}

internal actual suspend fun unblockUpLocalBridge(
    context: PlatformContext,
    mid: Long,
) {
    BlockedUpRepository.getInstance(context).unblockUp(mid)
}

internal actual suspend fun blockUpWithSyncBridge(
    context: PlatformContext,
    mid: Long,
    name: String,
    face: String,
) {
    BlockedUpRepository.getInstance(context).blockUpWithBilibiliSync(
        mid = mid,
        name = name,
        face = face,
    )
}
