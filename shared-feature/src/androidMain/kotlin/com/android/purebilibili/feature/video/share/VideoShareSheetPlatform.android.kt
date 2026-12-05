package com.android.purebilibili.feature.video.share

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.widget.ImageView
import android.widget.Toast
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.ui.adaptive.ExternalDragPayload
import com.android.purebilibili.core.ui.adaptive.LocalExternalDragShareEnabled
import com.android.purebilibili.core.ui.adaptive.adaptiveExternalDragSource
import com.android.purebilibili.core.ui.adaptive.buildUrlDragShareText
import com.android.purebilibili.core.ui.adaptive.touchLongPressExternalDragSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal actual fun VideoShareTargetAppIconBadge(
    packageName: String?,
    modifier: Modifier,
): Boolean {
    val context = LocalContext.current
    val appIcon = remember(context, packageName) {
        packageName?.let { pkg ->
            try {
                context.packageManager.getApplicationIcon(pkg)
            } catch (_: PackageManager.NameNotFoundException) {
                null
            }
        }
    }
    if (appIcon == null) return false
    AndroidView(
        factory = { viewContext ->
            ImageView(viewContext).apply {
                scaleType = ImageView.ScaleType.FIT_CENTER
            }
        },
        update = { it.setImageDrawable(appIcon) },
        modifier = modifier.clip(CircleShape),
    )
    return true
}

internal actual suspend fun prepareVideoShareCardMedia(
    context: PlatformContext,
    payload: VideoSharePayload,
): PreparedVideoShareMedia? =
    prepareVideoShareCardFile(context, payload)?.let {
        PreparedVideoShareMedia(uriString = it.uri.toString(), mimeType = it.mimeType)
    }

internal actual suspend fun prepareVideoShareActionMedia(
    context: PlatformContext,
    payload: VideoSharePayload,
    style: VideoShareStyle,
    progressMessage: String,
): PreparedVideoShareMedia? {
    return when (style) {
        VideoShareStyle.LINK -> null
        VideoShareStyle.CARD -> {
            Toast.makeText(context, progressMessage, Toast.LENGTH_SHORT).show()
            val cardFile = prepareVideoShareCardFile(context, payload)
            if (cardFile == null) {
                Toast.makeText(context, "卡片生成失败，已改用链接分享", Toast.LENGTH_SHORT).show()
            }
            cardFile?.let { PreparedVideoShareMedia(it.uri.toString(), it.mimeType) }
        }
    }
}

internal actual suspend fun saveVideoShareCardToGalleryPlatform(
    context: PlatformContext,
    payload: VideoSharePayload,
): Boolean {
    val cardFile = prepareVideoShareCardFile(context, payload) ?: return false
    return withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val fileName = "BiliPai_Share_${payload.bvid.ifBlank { "video" }}_${System.currentTimeMillis()}.png"
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, cardFile.mimeType)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/BiliPai")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }
        val targetUri = resolver.insert(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            values,
        ) ?: return@withContext false
        try {
            resolver.openInputStream(cardFile.uri)?.use { input ->
                resolver.openOutputStream(targetUri)?.use { output ->
                    input.copyTo(output)
                } ?: return@withContext false
            } ?: return@withContext false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(targetUri, values, null, null)
            }
            true
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            runCatching { resolver.delete(targetUri, null, null) }
            false
        }
    }
}

internal actual fun startTargetedVideoSharePlatform(
    context: PlatformContext,
    payload: VideoSharePayload,
    packageName: String,
    appName: String,
    shareMedia: PreparedVideoShareMedia?,
    preferredActivityClassName: String?,
) {
    try {
        val mimeType = shareMedia?.mimeType ?: "text/plain"
        val activityClassName = preferredActivityClassName ?: context.resolveShareActivityClassName(
            packageName = packageName,
            mimeType = mimeType,
        )
        val intent = if (shareMedia != null) {
            buildVideoCoverShareIntent(
                payload = payload,
                coverUri = Uri.parse(shareMedia.uriString),
                mimeType = shareMedia.mimeType,
                packageName = packageName,
                activityClassName = activityClassName,
                contentResolver = context.contentResolver,
            )
        } else {
            buildTargetedShareIntent(
                payload = payload,
                packageName = packageName,
                activityClassName = activityClassName,
            )
        }
        context.startActivityWithTaskFlag(intent)
        VideoShareFeedbackEvents.prepared(payload.bvid)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, "未安装$appName", Toast.LENGTH_SHORT).show()
    } catch (_: Exception) {
        Toast.makeText(context, "无法打开$appName", Toast.LENGTH_SHORT).show()
    }
}

internal actual fun startMoreVideoSharePlatform(
    context: PlatformContext,
    payload: VideoSharePayload,
    shareMedia: PreparedVideoShareMedia?,
) {
    try {
        val sendIntent = if (shareMedia != null) {
            buildVideoCoverShareIntent(
                payload = payload,
                coverUri = Uri.parse(shareMedia.uriString),
                mimeType = shareMedia.mimeType,
                contentResolver = context.contentResolver,
            )
        } else {
            buildVideoShareIntent(payload)
        }
        val chooser = Intent.createChooser(sendIntent, resolveVideoShareChooserTitle(payload))
        if (shareMedia != null) {
            chooser.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivityWithTaskFlag(chooser)
        VideoShareFeedbackEvents.prepared(payload.bvid)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, "无法打开分享面板", Toast.LENGTH_SHORT).show()
    } catch (_: Exception) {
        Toast.makeText(context, "分享失败", Toast.LENGTH_SHORT).show()
    }
}

internal actual fun openVideoShareExternalUrlPlatform(
    context: PlatformContext,
    url: String,
) {
    try {
        context.startActivityWithTaskFlag(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, "没有可打开此链接的应用", Toast.LENGTH_SHORT).show()
    }
}

@Composable
internal actual fun isVideoShareExternalDragEnabled(): Boolean =
    LocalExternalDragShareEnabled.current

@Composable
internal actual fun Modifier.videoSharePreviewExternalDragSource(
    payload: VideoSharePayload,
    shareStyle: VideoShareStyle,
    preparedMedia: PreparedVideoShareMedia?,
): Modifier {
    if (shareStyle == VideoShareStyle.CARD && preparedMedia == null) return this
    val dragPayloadProvider: () -> ExternalDragPayload? = {
        val label = payload.title.ifBlank { payload.bvid.ifBlank { "BiliPai" } }
        val previewTitle = payload.title.ifBlank { payload.bvid }
        if (shareStyle == VideoShareStyle.CARD) {
            preparedMedia?.let { file ->
                ExternalDragPayload.ContentUri(
                    label = label,
                    uri = Uri.parse(file.uriString),
                    mimeType = file.mimeType,
                    previewTitle = previewTitle,
                )
            }
        } else {
            buildUrlDragShareText(payload.url, payload.title)?.let { shareText ->
                ExternalDragPayload.PlainText(
                    label = label,
                    text = shareText,
                    previewTitle = previewTitle,
                )
            }
        }
    }
    return this
        .touchLongPressExternalDragSource(payloadProvider = dragPayloadProvider)
        .adaptiveExternalDragSource(payloadProvider = dragPayloadProvider)
}

@Composable
internal actual fun VideoShareMoreTargetsSheetHost(
    payload: VideoSharePayload,
    shareMedia: PreparedVideoShareMedia?,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val coverFile = shareMedia?.let { VideoShareCoverFile(Uri.parse(it.uriString), it.mimeType) }
    VideoShareMoreTargetsSheet(
        shareMedia = coverFile,
        onDismiss = onDismiss,
        onTargetClick = { target ->
            startTargetedVideoSharePlatform(
                context = context,
                payload = payload,
                packageName = target.packageName,
                appName = target.label,
                shareMedia = shareMedia,
                preferredActivityClassName = target.activityClassName,
            )
            onDismiss()
        },
        onSystemChooserClick = {
            startMoreVideoSharePlatform(context, payload, shareMedia)
            onDismiss()
        },
    )
}

private fun Context.startActivityWithTaskFlag(intent: Intent) {
    if (this !is Activity) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    startActivity(intent)
}

private fun Context.resolveShareActivityClassName(
    packageName: String,
    mimeType: String,
): String? {
    val query = Intent(Intent.ACTION_SEND).apply {
        type = mimeType
        setPackage(packageName)
    }
    val resolveInfos = packageManager.queryIntentActivities(query, 0)
    if (resolveInfos.isEmpty()) return null
    val candidates = resolveInfos.map { info ->
        ShareActivityCandidate(
            packageName = info.activityInfo.packageName,
            className = info.activityInfo.name,
            label = info.loadLabel(packageManager).toString(),
        )
    }
    return resolvePreferredShareActivity(candidates)?.className
}
