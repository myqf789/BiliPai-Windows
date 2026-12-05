package com.android.purebilibili.feature.profile

import androidx.compose.runtime.Composable
import com.android.purebilibili.core.platform.PlatformContext
import java.io.File

internal expect suspend fun cropAndEncodeProfileAvatarJpeg(
    context: PlatformContext,
    uriString: String,
): ByteArray

internal expect suspend fun importWallpaperImage(
    context: PlatformContext,
    sourceUri: String,
    destinationDirectory: File,
): File

internal expect suspend fun importWallpaperMedia(
    context: PlatformContext,
    sourceUri: String,
    destinationDirectory: File,
): File

internal expect fun saveProfileWallpaperBytesToGallery(
    context: PlatformContext,
    bytes: ByteArray,
    fileName: String,
): Boolean

internal expect fun isProfileImageGifUri(
    context: PlatformContext,
    uriString: String,
): Boolean

internal expect fun isValidProfileImageFile(file: File): Boolean

@Composable
internal expect fun ProfileSkinVideoSurface(
    videoPath: String,
    loop: Boolean,
    activePlayback: Boolean,
    modifier: androidx.compose.ui.Modifier,
)

@Composable
internal expect fun ProfileImmersiveSystemBarsEffect(
    context: PlatformContext,
    shouldControlSystemBars: Boolean,
    lightStatusBars: Boolean,
)
