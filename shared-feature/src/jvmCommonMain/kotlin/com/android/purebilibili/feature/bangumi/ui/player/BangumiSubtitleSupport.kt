package com.android.purebilibili.feature.bangumi.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.platform.LocalPlatformContext
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.data.repository.VideoRepository
import com.android.purebilibili.feature.video.subtitle.PiliStyledSubtitleText
import com.android.purebilibili.feature.video.subtitle.SubtitleAutoPreference
import com.android.purebilibili.feature.video.subtitle.SubtitleCue
import com.android.purebilibili.feature.video.subtitle.SubtitleDisplayMode
import com.android.purebilibili.feature.video.subtitle.SubtitleToolsStore
import com.android.purebilibili.feature.video.subtitle.SubtitleTrackMeta
import com.android.purebilibili.feature.video.subtitle.buildSubtitleTrackOptions
import com.android.purebilibili.feature.video.subtitle.isLikelyAiSubtitleTrack
import com.android.purebilibili.feature.video.subtitle.mapPlayerInfoSubtitleTracks
import com.android.purebilibili.feature.video.subtitle.normalizeSubtitleDisplayMode
import com.android.purebilibili.feature.video.subtitle.normalizeSubtitleVerticalOffsetFraction
import com.android.purebilibili.feature.video.subtitle.orderSubtitleTracksByPreference
import com.android.purebilibili.feature.video.subtitle.resolveDefaultSubtitleLanguages
import com.android.purebilibili.feature.video.subtitle.resolveSubtitleDisplayModeByAutoPreference
import com.android.purebilibili.feature.video.subtitle.resolveSubtitleTextAt
import com.android.purebilibili.feature.video.subtitle.resolveSubtitleTrackDisplayLabel
import com.android.purebilibili.feature.video.subtitle.shouldRenderPrimarySubtitle
import com.android.purebilibili.feature.video.subtitle.shouldRenderSecondarySubtitle
import com.android.purebilibili.feature.video.ui.components.PlayerSubtitleAppearance
import com.android.purebilibili.feature.video.ui.overlay.SubtitleControlCallbacks
import com.android.purebilibili.feature.video.ui.overlay.SubtitleControlUiState
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** Cross-platform bangumi subtitle track loader and display-mode selector. */
@Composable
fun rememberBangumiSubtitles(
    bvid: String,
    cid: Long,
    isMuted: Boolean,
): BangumiSubtitleState {
    val context = LocalPlatformContext.current
    val scope = rememberCoroutineScope()
    val preference by SettingsManager.getSubtitleAutoPreference(context)
        .collectAsStateWithLifecycle(initialValue = SubtitleAutoPreference.OFF)
    val positionLocked by SettingsManager.getSubtitlePositionLocked(context)
        .collectAsStateWithLifecycle(initialValue = true)
    var tracks by remember(bvid, cid) { mutableStateOf<List<SubtitleTrackMeta>>(emptyList()) }
    var selectedKey by remember(bvid, cid) { mutableStateOf<String?>(null) }
    var modeOverride by remember(bvid, cid) { mutableStateOf<SubtitleDisplayMode?>(null) }
    var enabled by remember(bvid, cid) { mutableStateOf(true) }
    var largeText by remember { mutableStateOf(false) }
    var primaryCues by remember(bvid, cid) { mutableStateOf<List<SubtitleCue>>(emptyList()) }
    var secondaryCues by remember(bvid, cid) { mutableStateOf<List<SubtitleCue>>(emptyList()) }
    LaunchedEffect(bvid, cid) {
        if (bvid.isBlank() || cid <= 0L) return@LaunchedEffect
        val loaded = VideoRepository.getPlayerInfo(bvid, cid).getOrNull()?.subtitle?.subtitles
            ?.let(::mapPlayerInfoSubtitleTracks)?.let(::orderSubtitleTracksByPreference).orEmpty()
        currentCoroutineContext().ensureActive()
        tracks = loaded
    }
    // 与视频播放器保持一致：默认主轨优先中文字幕（含 AI 中文）。
    val defaultLanguages = resolveDefaultSubtitleLanguages(tracks)
    val primary = tracks.firstOrNull { it.trackKey == selectedKey }
        ?: tracks.firstOrNull { it.lan == defaultLanguages.primaryLanguage }
        ?: tracks.firstOrNull()
    val secondary = tracks.firstOrNull { it.trackKey != primary?.trackKey && it.lan.startsWith("en") }
        ?: tracks.firstOrNull { it.trackKey != primary?.trackKey }
    LaunchedEffect(bvid, cid, primary?.trackKey, secondary?.trackKey) {
        primaryCues = emptyList()
        secondaryCues = emptyList()
        suspend fun load(track: SubtitleTrackMeta?): List<SubtitleCue> {
            if (track == null) return emptyList()
            val loaded = VideoRepository.getSubtitleCues(
                track.subtitleUrl,
                bvid,
                cid,
                track.id,
                track.idStr,
                track.lan,
            ).getOrNull().orEmpty()
            currentCoroutineContext().ensureActive()
            return loaded
        }
        primaryCues = load(primary)
        secondaryCues = load(secondary)
    }
    val mode = normalizeSubtitleDisplayMode(
        modeOverride ?: resolveSubtitleDisplayModeByAutoPreference(
            preference = preference,
            hasPrimaryTrack = primary != null,
            hasSecondaryTrack = secondary != null,
            primaryTrackLikelyAi = primary?.let(::isLikelyAiSubtitleTrack) == true,
            secondaryTrackLikelyAi = secondary?.let(::isLikelyAiSubtitleTrack) == true,
            isMuted = isMuted,
            primaryTrackLanguage = primary?.lan,
            secondaryTrackLanguage = secondary?.lan,
        ),
        primary != null,
        secondary != null,
    )
    return BangumiSubtitleState(
        controls = SubtitleControlUiState(
            trackAvailable = tracks.isNotEmpty(),
            primaryAvailable = primary != null,
            secondaryAvailable = secondary != null,
            enabled = enabled && mode != SubtitleDisplayMode.OFF,
            displayMode = mode,
            primaryLabel = primary?.let(::resolveSubtitleTrackDisplayLabel).orEmpty(),
            secondaryLabel = secondary?.let(::resolveSubtitleTrackDisplayLabel).orEmpty(),
            trackOptions = buildSubtitleTrackOptions(tracks, primary?.trackKey),
            largeTextEnabled = largeText,
            positionLocked = positionLocked,
        ),
        callbacks = SubtitleControlCallbacks(
            onDisplayModeChange = { modeOverride = it; enabled = it != SubtitleDisplayMode.OFF },
            onEnabledChange = {
                enabled = it
                if (it && mode == SubtitleDisplayMode.OFF) modeOverride = SubtitleDisplayMode.PRIMARY_ONLY
            },
            onTrackSelected = { selectedKey = it; enabled = true; modeOverride = SubtitleDisplayMode.PRIMARY_ONLY },
            onLargeTextChange = { largeText = it },
            onPositionLockedChange = { scope.launch { SettingsManager.setSubtitlePositionLocked(context, it) } },
        ),
        primaryCues = primaryCues,
        secondaryCues = secondaryCues,
    )
}

/** Platform-neutral bangumi subtitle overlay driven by caller-supplied playback position. */
@Composable
fun BoxScope.BangumiSubtitleOverlay(
    positionMs: Long,
    state: BangumiSubtitleState,
    controlsVisible: Boolean,
    isFullscreen: Boolean,
    viewportHeightPx: Int,
) {
    if (!state.controls.enabled || state.controls.displayMode == SubtitleDisplayMode.OFF) return
    val primary = if (shouldRenderPrimarySubtitle(state.controls.displayMode)) {
        resolveSubtitleTextAt(state.primaryCues, positionMs)
    } else null
    val secondary = if (shouldRenderSecondarySubtitle(state.controls.displayMode)) {
        resolveSubtitleTextAt(state.secondaryCues, positionMs)
    } else null
    val context = LocalPlatformContext.current
    val scope = rememberCoroutineScope()
    val appearance by remember(context) { SubtitleToolsStore.appearance(context) }
        .collectAsStateWithLifecycle(initialValue = PlayerSubtitleAppearance())
    val savedOffset by SettingsManager.getSubtitleVerticalOffsetFraction(context)
        .collectAsStateWithLifecycle(initialValue = 0f)
    var offsetFraction by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    LaunchedEffect(savedOffset) {
        if (!dragging) offsetFraction = normalizeSubtitleVerticalOffsetFraction(savedOffset)
    }
    val maxDragHeightPx = viewportHeightPx.takeIf { it > 0 }?.toFloat()
        ?: LocalWindowInfo.current.containerSize.height.toFloat()
    if (primary.isNullOrBlank() && secondary.isNullOrBlank()) return
    val customAppearance = appearance != PlayerSubtitleAppearance()
    Column(
        Modifier
            .align(Alignment.BottomCenter)
            .padding(
                bottom = if (controlsVisible) {
                    76.dp
                } else if (customAppearance) {
                    appearance.bottomPadding.dp
                } else if (isFullscreen) {
                    24.dp
                } else {
                    12.dp
                },
            )
            .offset { IntOffset(0, (offsetFraction * maxDragHeightPx).roundToInt()) }
            .fillMaxWidth(0.9f)
            .then(
                if (state.controls.positionLocked) {
                    Modifier
                } else {
                    Modifier.pointerInput(maxDragHeightPx) {
                        detectDragGestures(
                            onDragStart = { dragging = true },
                            onDragEnd = {
                                val releasedOffset = offsetFraction
                                dragging = false
                                scope.launch { SettingsManager.setSubtitleVerticalOffsetFraction(context, releasedOffset) }
                            },
                            onDragCancel = {
                                dragging = false
                                offsetFraction = savedOffset
                            },
                        ) { change, delta ->
                            change.consume()
                            offsetFraction = normalizeSubtitleVerticalOffsetFraction(
                                offsetFraction + delta.y / maxDragHeightPx.coerceAtLeast(1f)
                            )
                        }
                    }
                },
            )
            .then(
                if (customAppearance) {
                    Modifier.padding(horizontal = appearance.horizontalPadding.dp, vertical = 6.dp)
                } else {
                    Modifier.background(Color.Black.copy(alpha = 0.65f)).padding(horizontal = 12.dp, vertical = 6.dp)
                },
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // 自定义外观在两种材质共用；默认值保留原有番剧字幕排版。
        if (customAppearance) {
            if (!primary.isNullOrBlank()) {
                PiliStyledSubtitleText(primary, if (state.controls.largeTextEnabled) 22 else 16, appearance, isFullscreen)
            }
            if (!secondary.isNullOrBlank()) {
                PiliStyledSubtitleText(secondary, if (state.controls.largeTextEnabled) 18 else 14, appearance, isFullscreen)
            }
        } else {
            if (!primary.isNullOrBlank()) {
                AppText(primary, color = Color.White, fontSize = if (state.controls.largeTextEnabled) 22.sp else 16.sp)
            }
            if (!secondary.isNullOrBlank()) {
                AppText(secondary, color = Color.White, fontSize = if (state.controls.largeTextEnabled) 18.sp else 14.sp)
            }
        }
    }
}
