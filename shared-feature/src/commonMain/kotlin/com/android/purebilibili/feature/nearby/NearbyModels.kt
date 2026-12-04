package com.android.purebilibili.feature.nearby

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.ui.AppChromeSizeTokens
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.motion.rememberSystemReduceMotion
import com.android.purebilibili.feature.common.FeatureDrawableIcons
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import kotlin.math.roundToInt

const val NEARBY_TITLE = "设备接力"
internal const val NEARBY_MEDIA_VIDEO = "video"
internal const val NEARBY_MEDIA_BANGUMI = "bangumi"
internal const val NEARBY_MEDIA_LIVE = "live"

internal const val NEARBY_DEVICE_PHONE = "phone"
internal const val NEARBY_DEVICE_TABLET = "tablet"
internal const val NEARBY_DEVICE_TV = "tv"

internal const val NEARBY_MAX_QUEUE_ITEMS = 24

enum class NearbyDeviceFormFactor(val wireValue: String, val label: String) {
    PHONE(NEARBY_DEVICE_PHONE, "手机"),
    TABLET(NEARBY_DEVICE_TABLET, "平板"),
    TV(NEARBY_DEVICE_TV, "电视");

    companion object {
        fun fromWire(value: String?): NearbyDeviceFormFactor = when (value?.lowercase()) {
            NEARBY_DEVICE_TABLET -> TABLET
            NEARBY_DEVICE_TV -> TV
            else -> PHONE
        }
    }
}

@Serializable
data class NearbyPeer(
    val id: String,
    val name: String,
    val pin: String,
    val host: String,
    val port: Int,
    val deviceType: String = NEARBY_DEVICE_PHONE,
) {
    val formFactor: NearbyDeviceFormFactor
        get() = NearbyDeviceFormFactor.fromWire(deviceType)
}

@Serializable
data class NearbyQueueItem(
    val bvid: String = "",
    val cid: Long = 0L,
    val title: String = "",
    val cover: String = "",
    val owner: String = "",
    val duration: Long = 0L,
    val isBangumi: Boolean = false,
    val seasonId: Long = 0L,
    val epId: Long = 0L,
)

@Serializable
data class NearbyQueueContext(
    val items: List<NearbyQueueItem> = emptyList(),
    val currentIndex: Int = 0,
    val playMode: String = "",
    val isExternal: Boolean = false,
    val externalSource: String = "",
)

@Serializable
data class NearbyVideo(
    val bvid: String = "",
    val cid: Long = 0L,
    val positionMs: Long = 0L,
    val speed: Float = 1f,
    val title: String = "",
    val cover: String = "",
    val mediaType: String = NEARBY_MEDIA_VIDEO,
    val seasonId: Long = 0L,
    val epId: Long = 0L,
    val roomId: Long = 0L,
    val uname: String = "",
    val playing: Boolean = true,
    val updatedAtMs: Long = 0L,
    val queue: NearbyQueueContext? = null,
    val qualityId: Int = 0,
    val qualityLabel: String = "",
    val danmakuEnabled: Boolean? = null,
    val audioQualityId: Int = 0,
    val audioQualityLabel: String = "",
    val audioLang: String = "",
    val audioLangLabel: String = "",
    val audioOnly: Boolean = false,
) {
    val isLive: Boolean get() = mediaType == NEARBY_MEDIA_LIVE
    val isBangumi: Boolean get() = mediaType == NEARBY_MEDIA_BANGUMI
    val isVideo: Boolean get() = mediaType == NEARBY_MEDIA_VIDEO

    val effectiveQualityLabel: String
        get() = resolveNearbyQualityLabel(qualityId = qualityId, rawLabel = qualityLabel, isLive = isLive)

    val effectiveAudioQualityLabel: String
        get() = resolveNearbyAudioQualityLabel(audioQualityId = audioQualityId, rawLabel = audioQualityLabel)

    val effectiveAudioLangLabel: String
        get() = audioLangLabel.trim().take(24).ifBlank {
            audioLang.trim().take(16)
        }

    val contentKey: String
        get() = when (mediaType) {
            NEARBY_MEDIA_BANGUMI -> "bangumi:$seasonId:$epId"
            NEARBY_MEDIA_LIVE -> "live:$roomId"
            else -> "video:$bvid:$cid"
        }

    val mediaTypeLabel: String
        get() = when (mediaType) {
            NEARBY_MEDIA_BANGUMI -> "番剧"
            NEARBY_MEDIA_LIVE -> "直播"
            else -> if (audioOnly) "听视频" else "视频"
        }

    fun sameContentAs(other: NearbyVideo): Boolean = contentKey == other.contentKey
}

/** 将 B 站视频/番剧/直播清晰度编号归一化为紧凑可读标签。 */
fun resolveNearbyQualityLabel(
    qualityId: Int,
    rawLabel: String = "",
    isLive: Boolean = false,
): String {
    val cleaned = rawLabel.trim().take(24)
    if (cleaned.isNotBlank() && cleaned != "自动") return cleaned
    if (qualityId <= 0) return ""
    return if (isLive) {
        when (qualityId) {
            30000 -> "杜比"
            25000 -> "4K"
            20000 -> "4K"
            10000 -> "原画"
            400 -> "蓝光"
            250 -> "超清"
            150 -> "高清"
            80 -> "流畅"
            else -> ""
        }
    } else {
        when (qualityId) {
            129 -> "HDR Vivid"
            127 -> "8K"
            126 -> "杜比视界"
            125 -> "HDR"
            120 -> "4K"
            116 -> "1080P60"
            112 -> "1080P+"
            100 -> "智能修复"
            80 -> "1080P"
            74 -> "720P60"
            64 -> "720P"
            32 -> "480P"
            16 -> "360P"
            else -> ""
        }
    }
}

/** 将 B 站音轨音质编号归一化为紧凑可读标签（杜比全景声 / Hi-Res / 码率）。 */
fun resolveNearbyAudioQualityLabel(
    audioQualityId: Int,
    rawLabel: String = "",
): String {
    val cleaned = rawLabel.trim().take(24)
    if (cleaned.isNotBlank() && cleaned != "自动") return cleaned
    return when (audioQualityId) {
        30250 -> "杜比全景声"
        30251 -> "Hi-Res"
        30280 -> "192K"
        30232 -> "132K"
        30216 -> "64K"
        else -> ""
    }
}

internal fun formatNearbySpeed(speed: Float): String {
    val scaled = (speed * 100f).roundToInt()
    if (scaled % 100 == 0) {
        return "${scaled / 100}x"
    }
    val whole = scaled / 100
    val frac = (scaled % 100).let { kotlin.math.abs(it) }.toString().padStart(2, '0').trimEnd('0')
    return "${whole}.${frac}x"
}

internal fun formatNearbyPreferenceSummary(
    media: NearbyVideo,
    includeSpeed: Boolean = false,
): String {
    val parts = buildList {
        val quality = media.effectiveQualityLabel
        if (quality.isNotBlank()) add(quality)
        val audio = media.effectiveAudioQualityLabel
        if (media.audioQualityId == 30250 || media.audioQualityId == 30251) {
            if (audio.isNotBlank()) add(audio)
        }
        if (media.audioLang.isNotBlank()) {
            val lang = media.effectiveAudioLangLabel
            if (lang.isNotBlank()) add(lang)
        }
        if (includeSpeed && !media.isLive && kotlin.math.abs(media.speed - 1f) >= 0.01f) {
            add(formatNearbySpeed(media.speed))
        }
        media.danmakuEnabled?.let { enabled ->
            add(if (enabled) "弹幕开" else "弹幕关")
        }
    }
    return parts.joinToString(" · ")
}

internal data class NearbyApproval(
    val peer: NearbyPeer,
    val answer: CompletableDeferred<Boolean>,
    val verificationCode: String = "",
)

internal data class NearbyIncoming(
    val id: String,
    val peer: NearbyPeer,
    val video: NearbyVideo,
    val answer: CompletableDeferred<Boolean>,
    val latest: suspend () -> NearbyVideo,
)

internal data class NearbyRemotePlayback(
    val peer: NearbyPeer,
    val video: NearbyVideo,
    val receivedAtMs: Long,
)

internal data class NearbyPullSession(
    val transferId: String,
    val peer: NearbyPeer,
    val initialMedia: NearbyVideo,
    val fetchLatest: suspend () -> NearbyVideo,
    val finish: suspend (Boolean) -> Unit,
)

internal interface NearbyPullProvider {
    suspend fun readCurrentMedia(): NearbyVideo?
    suspend fun pauseAfterHandoff(expected: NearbyVideo)
}

internal data class NearbyState(
    val receiving: Boolean = false,
    val localDeviceName: String = "",
    val localFormFactor: NearbyDeviceFormFactor = NearbyDeviceFormFactor.PHONE,
    val connectedPins: Set<String> = emptySet(),
    val peers: List<NearbyPeer> = emptyList(),
    val discovered: List<NearbyPeer> = emptyList(),
    val remotePlaying: Map<String, NearbyRemotePlayback> = emptyMap(),
    val pairingCode: String? = null,
    val approval: NearbyApproval? = null,
    val incoming: NearbyIncoming? = null,
    val busy: Boolean = false,
    val status: String = "开启后可与附近的手机、平板或桌面端互相接力续播",
    val localEndpoint: String? = null,
)

internal data class NearbyPersistedSettings(
    val enabled: Boolean,
    val autoAcceptTrusted: Boolean,
)

internal fun sanitizeNearbyDeviceName(raw: String?): String =
    raw.orEmpty()
        .replace(Regex("[\\r\\n\\t]+"), " ")
        .trim()
        .take(24)

internal fun remoteBannerDismissKey(peerPin: String, media: NearbyVideo): String =
    "$peerPin:${media.contentKey}"

/** 选择最适合在顶部浮条展示的远端播放项（忽略与本机相同内容及用户已关闭项）。 */
internal fun selectNearbyBannerCandidate(
    remotePlaying: Map<String, NearbyRemotePlayback>,
    localMedia: NearbyVideo?,
    dismissedKeys: Set<String>,
): NearbyRemotePlayback? {
    return remotePlaying.values
        .asSequence()
        .filter { item ->
            val sameAsLocal = localMedia != null && item.video.sameContentAs(localMedia)
            val dismissed = remoteBannerDismissKey(item.peer.pin, item.video) in dismissedKeys
            !sameAsLocal && !dismissed
        }
        .sortedWith(
            compareByDescending<NearbyRemotePlayback> { it.video.playing }
                .thenByDescending { it.receivedAtMs }
        )
        .firstOrNull()
}

/**
 * 播放器内点击「设备接力」时的直达策略：
 * 当接力已开启、当前正在播放内容且仅连接了唯一一台受信任设备时，直接进入中央大视频卡片流转舞台，
 * 省去在列表中点选唯一设备的一步；其余情况照常打开设备管理面板。
 */
internal fun resolveDirectStageTargetPeer(
    enabled: Boolean,
    peers: List<NearbyPeer>,
    connectedPins: Set<String>,
    localMedia: NearbyVideo?,
): NearbyPeer? {
    if (!enabled || localMedia == null) return null
    val connectedPeers = peers.filter { it.pin in connectedPins }
    return connectedPeers.singleOrNull()
}

/** 供播放器顶栏、标签栏图标等轻量入口订阅的只读接力状态快照。 */
data class NearbyHandoffStatus(
    val enabled: Boolean = false,
    val connectedCount: Int = 0,
)

class NearbyHandoffController(
    val openDevices: () -> Unit,
    val openDeviceManager: () -> Unit = openDevices,
    val status: StateFlow<NearbyHandoffStatus> = MutableStateFlow(NearbyHandoffStatus()),
)

val LocalNearbyHandoff = staticCompositionLocalOf<NearbyHandoffController?> { null }

internal data class NearbyFlight(
    val video: NearbyVideo,
    val incoming: Boolean,
    val peerName: String = "",
)

/** 播放器顶栏（竖屏 / 横屏 / 液态玻璃通用）图标内容，已连接可信设备时在右上角附带在线状态点。 */
@Composable
fun NearbyTopBarIconContent(
    tint: Color = Color.White,
    iconSize: Dp = 20.dp,
    modifier: Modifier = Modifier,
) {
    val controller = LocalNearbyHandoff.current
    val status = controller?.status?.collectAsStateWithLifecycle()?.value ?: NearbyHandoffStatus()
    val liquidGlassEnabled = LocalAppThemeConfig.current.liquidGlassEnabled
    val accent = AppContentColors.selectionAccent(liquidGlassEnabled)
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        AppIcon(
            imageVector = FeatureDrawableIcons.ic_settings_nearby_handoff_24,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(iconSize),
        )
        if (status.connectedCount > 0) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(accent),
            )
        }
    }
}

/** 详情页「简介 / 评论」标签栏右侧智能入口：仅在设备接力开启时出现，已连接设备时高亮并展示在线点。 */
@Composable
fun NearbySmartTabIconButton(modifier: Modifier = Modifier) {
    val controller = LocalNearbyHandoff.current ?: return
    val status by controller.status.collectAsStateWithLifecycle()
    val reduceMotion = rememberSystemReduceMotion()
    val liquidGlassEnabled = LocalAppThemeConfig.current.liquidGlassEnabled
    val accent = AppContentColors.selectionAccent(liquidGlassEnabled)
    AnimatedVisibility(
        visible = NEARBY_HANDOFF_ENABLED && status.enabled,
        enter = if (reduceMotion) EnterTransition.None else fadeIn() + expandHorizontally(expandFrom = Alignment.End),
        exit = if (reduceMotion) ExitTransition.None else fadeOut() + shrinkHorizontally(shrinkTowards = Alignment.End),
    ) {
        AppIconButton(
            onClick = controller.openDevices,
            modifier = modifier
                .width(40.dp)
                .heightIn(min = AppChromeSizeTokens.MinimumTouchTarget),
        ) {
            Box(contentAlignment = Alignment.Center) {
                AppIcon(
                    imageVector = FeatureDrawableIcons.ic_settings_nearby_handoff_24,
                    contentDescription = NEARBY_TITLE,
                    tint = if (status.connectedCount > 0) accent else AppContentColors.secondaryText(),
                    modifier = Modifier.size(20.dp),
                )
                if (status.connectedCount > 0) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(accent),
                    )
                }
            }
        }
    }
}

/** 适用于全屏/竖屏视频画面之上的半透明胶囊入口，保证任意画面亮度下的可读性。 */
@Composable
fun NearbyOverlayChipButton(modifier: Modifier = Modifier) {
    val controller = LocalNearbyHandoff.current ?: return
    val shape = RoundedCornerShape(999.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(Color.Black.copy(alpha = 0.44f))
            .border(1.dp, Color.White.copy(alpha = 0.22f), shape)
            .clickable(onClick = controller.openDevices)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        AppIcon(
            imageVector = FeatureDrawableIcons.ic_settings_nearby_handoff_24,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(15.dp),
        )
        AppText(
            text = NEARBY_TITLE,
            color = Color.White,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
        )
    }
}
