package com.android.purebilibili.feature.settings

import android.content.Context
import com.android.purebilibili.core.platform.PlatformContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

actual object AppUpdateDownloadCoordinator {
    actual fun enqueue(
        context: PlatformContext,
        asset: AppUpdateAsset,
        releaseVersion: String,
        expectedSha256: String?,
        mirrorUrl: String?,
    ) {
        val invoked = runCatching {
            val clazz = Class.forName("com.android.purebilibili.feature.settings.AppUpdateDownloadWorkerBridge")
            clazz.getMethod(
                "enqueue",
                Context::class.java,
                String::class.java,
                String::class.java,
                java.lang.Long.TYPE,
                String::class.java,
                String::class.java,
                String::class.java,
            ).invoke(
                null,
                context.applicationContext,
                asset.name,
                asset.downloadUrl,
                asset.sizeBytes,
                releaseVersion,
                expectedSha256,
                mirrorUrl,
            )
            true
        }.getOrDefault(false)
        if (!invoked) {
            val targetUrl = mirrorUrl?.takeIf { it.isNotBlank() } ?: asset.downloadUrl
            SettingsPlatformHostBridge.scheduleAppUpdateDownload?.invoke(
                context.applicationContext,
                targetUrl,
                releaseVersion,
            )
        }
    }

    actual fun cancel(context: PlatformContext) {
        runCatching {
            val clazz = Class.forName("com.android.purebilibili.feature.settings.AppUpdateDownloadWorkerBridge")
            clazz.getMethod("cancel", Context::class.java)
                .invoke(null, context.applicationContext)
        }
    }

    @Suppress("UNCHECKED_CAST")
    actual fun observeState(
        context: PlatformContext,
        releaseVersion: String,
        checksumProvided: Boolean,
    ): Flow<AppUpdateDownloadState> {
        return runCatching {
            val clazz = Class.forName("com.android.purebilibili.feature.settings.AppUpdateDownloadWorkerBridge")
            clazz.getMethod(
                "observeState",
                Context::class.java,
                String::class.java,
                java.lang.Boolean.TYPE,
            ).invoke(
                null,
                context.applicationContext,
                releaseVersion,
                checksumProvided,
            ) as? Flow<AppUpdateDownloadState>
        }.getOrNull() ?: flowOf(AppUpdateDownloadState())
    }
}
