package com.android.purebilibili.feature.video.share

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.android.purebilibili.core.platform.PlatformContext

internal data class PreparedVideoShareMedia(
    val uriString: String,
    val mimeType: String,
)

@Composable
internal expect fun VideoShareTargetAppIconBadge(
    packageName: String?,
    modifier: Modifier = Modifier,
): Boolean

internal expect suspend fun prepareVideoShareCardMedia(
    context: PlatformContext,
    payload: VideoSharePayload,
): PreparedVideoShareMedia?

internal expect suspend fun prepareVideoShareActionMedia(
    context: PlatformContext,
    payload: VideoSharePayload,
    style: VideoShareStyle,
    progressMessage: String,
): PreparedVideoShareMedia?

internal expect suspend fun saveVideoShareCardToGalleryPlatform(
    context: PlatformContext,
    payload: VideoSharePayload,
): Boolean

internal expect fun startTargetedVideoSharePlatform(
    context: PlatformContext,
    payload: VideoSharePayload,
    packageName: String,
    appName: String,
    shareMedia: PreparedVideoShareMedia?,
    preferredActivityClassName: String? = null,
)

internal expect fun startMoreVideoSharePlatform(
    context: PlatformContext,
    payload: VideoSharePayload,
    shareMedia: PreparedVideoShareMedia?,
)

internal expect fun openVideoShareExternalUrlPlatform(
    context: PlatformContext,
    url: String,
)

@Composable
internal expect fun isVideoShareExternalDragEnabled(): Boolean

@Composable
internal expect fun Modifier.videoSharePreviewExternalDragSource(
    payload: VideoSharePayload,
    shareStyle: VideoShareStyle,
    preparedMedia: PreparedVideoShareMedia?,
): Modifier

@Composable
internal expect fun VideoShareMoreTargetsSheetHost(
    payload: VideoSharePayload,
    shareMedia: PreparedVideoShareMedia?,
    onDismiss: () -> Unit,
)
