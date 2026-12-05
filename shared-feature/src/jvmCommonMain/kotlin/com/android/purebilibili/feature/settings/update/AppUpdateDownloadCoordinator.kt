package com.android.purebilibili.feature.settings

import com.android.purebilibili.core.platform.PlatformContext
import kotlinx.coroutines.flow.Flow

expect object AppUpdateDownloadCoordinator {
    fun enqueue(
        context: PlatformContext,
        asset: AppUpdateAsset,
        releaseVersion: String,
        expectedSha256: String?,
        mirrorUrl: String? = null,
    )

    fun cancel(context: PlatformContext)

    fun observeState(
        context: PlatformContext,
        releaseVersion: String,
        checksumProvided: Boolean,
    ): Flow<AppUpdateDownloadState>
}
