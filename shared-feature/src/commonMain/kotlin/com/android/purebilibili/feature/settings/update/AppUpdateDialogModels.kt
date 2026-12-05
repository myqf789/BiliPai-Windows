package com.android.purebilibili.feature.settings

import androidx.compose.runtime.Immutable

@Immutable
internal data class AppUpdateDialogState(
    val update: AppUpdateCheckResult,
    val downloadState: AppUpdateDownloadState,
    val preferredAssetName: String?,
    val hasAsset: Boolean,
    val showReleaseNotesOnly: Boolean,
    val mirrorEnabled: Boolean,
    val mirrorSource: AppUpdateMirror,
) {
    val showPrimaryAction: Boolean get() = !showReleaseNotesOnly || hasAsset
    val showSecondaryAction: Boolean get() = !showReleaseNotesOnly || downloadState.isActiveDownload()
}

@Immutable
internal data class AppUpdateDialogActions(
    val onPrimaryAction: () -> Unit,
    val onCancelDownload: () -> Unit,
    val onOpenRelease: () -> Unit,
    val onOpenTestRelease: () -> Unit,
    val onMirrorSelect: (AppUpdateMirror) -> Unit,
    val onMirrorAction: () -> Unit,
    val onDismissRequest: () -> Unit,
)

fun appUpdatePrimaryLabel(state: AppUpdateDownloadState, hasAsset: Boolean): String = when {
    state.status == AppUpdateDownloadStatus.COMPLETED -> "安装更新"
    state.status == AppUpdateDownloadStatus.QUEUED -> "等待下载"
    state.status == AppUpdateDownloadStatus.DOWNLOADING -> "下载中"
    !hasAsset -> "前往下载"
    else -> "下载更新"
}

fun appUpdateStatusText(state: AppUpdateDownloadState): String = when (state.status) {
    AppUpdateDownloadStatus.QUEUED -> "等待网络后开始下载"
    AppUpdateDownloadStatus.DOWNLOADING -> {
        val label = if (state.usedGitHubFallback) "已切换到 GitHub 下载" else "正在下载"
        "$label · ${(state.progress * 100).toInt()}%"
    }
    AppUpdateDownloadStatus.COMPLETED ->
        if (state.usedGitHubFallback) "已从 GitHub 下载，可以安装" else "下载完成，可以安装"
    AppUpdateDownloadStatus.FAILED -> state.errorMessage ?: "下载失败，请稍后重试"
    AppUpdateDownloadStatus.IDLE -> ""
}

fun AppUpdateDownloadState.isActiveDownload(): Boolean {
    return status == AppUpdateDownloadStatus.DOWNLOADING || status == AppUpdateDownloadStatus.QUEUED
}
