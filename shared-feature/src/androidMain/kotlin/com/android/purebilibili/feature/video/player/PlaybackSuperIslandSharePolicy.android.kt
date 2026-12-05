package com.android.purebilibili.feature.video.player

import android.app.Notification
import android.content.Context
import android.os.Build
import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.CommandButton
import androidx.media3.session.MediaNotification
import androidx.media3.session.MediaSession
import com.google.common.collect.ImmutableList

fun isXiaomiHyperIslandDevice(
    manufacturer: String? = Build.MANUFACTURER,
    brand: String? = Build.BRAND,
): Boolean {
    return listOf(manufacturer, brand).any { raw ->
        val normalized = raw?.trim()?.lowercase().orEmpty()
        normalized == "xiaomi" || normalized == "redmi" || normalized == "poco"
    }
}

fun resolveMediaItemSuperIslandShareData(
    mediaItem: MediaItem?,
    fallbackBvid: String? = null,
    fallbackTitle: String = "",
    fallbackOwner: String = "",
): PlaybackSuperIslandShareData? {
    val metadata = mediaItem?.mediaMetadata
    return resolveMediaMetadataSuperIslandShareData(
        bvidFromExtras = metadata?.extras?.getString("bvid"),
        mediaId = mediaItem?.mediaId,
        metadataTitle = metadata?.title?.toString(),
        metadataArtist = metadata?.artist?.toString(),
        fallbackBvid = fallbackBvid,
        fallbackTitle = fallbackTitle,
        fallbackOwner = fallbackOwner,
    )
}

fun resolvePlaybackSuperIslandMediaParamJson(
    isLiveMode: Boolean,
    bvid: String?,
    roomId: Long,
    title: String,
    owner: String,
    manufacturer: String? = Build.MANUFACTURER,
    brand: String? = Build.BRAND,
): String? {
    if (!isXiaomiHyperIslandDevice(manufacturer = manufacturer, brand = brand)) {
        return null
    }
    val shareData = resolvePlaybackSuperIslandShareData(
        isLiveMode = isLiveMode,
        bvid = bvid,
        roomId = roomId,
        title = title,
        owner = owner,
    ) ?: return null
    return buildMiuiFocusMediaIslandParamJson(shareData)
}

fun attachSuperIslandMediaShareExtra(
    context: Context,
    notification: Notification,
    shareData: PlaybackSuperIslandShareData?,
    manufacturer: String? = Build.MANUFACTURER,
    brand: String? = Build.BRAND,
): Notification {
    if (!isXiaomiHyperIslandDevice(manufacturer = manufacturer, brand = brand) || shareData == null) {
        return notification
    }
    val json = buildMiuiFocusMediaIslandParamJson(shareData)
    val extras = Bundle().apply {
        putString(EXTRA_MIUI_FOCUS_PARAM_MEDIA, json)
    }
    return Notification.Builder.recoverBuilder(context, notification)
        .addExtras(extras)
        .build()
}

/**
 * 复用任意 MediaNotification.Provider，为生成的媒体通知补充小米超级岛拖拽分享元数据。
 */
@UnstableApi
class SuperIslandDecoratingMediaNotificationProvider(
    private val context: Context,
    private val delegate: MediaNotification.Provider,
    private val shareDataProvider: (MediaSession) -> PlaybackSuperIslandShareData?,
) : MediaNotification.Provider {

    override fun createNotification(
        mediaSession: MediaSession,
        mediaButtonPreferences: ImmutableList<CommandButton>,
        actionFactory: MediaNotification.ActionFactory,
        onNotificationChangedCallback: MediaNotification.Provider.Callback,
    ): MediaNotification {
        val initial = delegate.createNotification(
            mediaSession,
            mediaButtonPreferences,
            actionFactory,
        ) { updated ->
            onNotificationChangedCallback.onNotificationChanged(decorate(mediaSession, updated))
        }
        return decorate(mediaSession, initial)
    }

    private fun decorate(
        mediaSession: MediaSession,
        mediaNotification: MediaNotification,
    ): MediaNotification {
        val decorated = attachSuperIslandMediaShareExtra(
            context = context,
            notification = mediaNotification.notification,
            shareData = shareDataProvider(mediaSession),
        )
        return if (decorated === mediaNotification.notification) {
            mediaNotification
        } else {
            MediaNotification(mediaNotification.notificationId, decorated)
        }
    }

    override fun handleCustomCommand(session: MediaSession, action: String, extras: Bundle): Boolean =
        delegate.handleCustomCommand(session, action, extras)

    override fun getNotificationChannelInfo(): MediaNotification.Provider.NotificationChannelInfo =
        delegate.notificationChannelInfo
}
