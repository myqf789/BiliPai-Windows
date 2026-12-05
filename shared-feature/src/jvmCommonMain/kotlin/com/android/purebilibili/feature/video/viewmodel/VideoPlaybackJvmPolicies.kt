package com.android.purebilibili.feature.video.viewmodel

import com.android.purebilibili.core.platform.monotonicElapsedMs
import com.android.purebilibili.core.player.policy.PlaybackQualityMode
import com.android.purebilibili.core.subtitle.SubtitleCue
import com.android.purebilibili.core.subtitle.SubtitleTrackMeta
import com.android.purebilibili.core.subtitle.buildSubtitleTrackKey
import com.android.purebilibili.data.model.VideoLoadError
import com.android.purebilibili.data.model.response.DashAudio
import com.android.purebilibili.data.model.response.DashVideo
import com.android.purebilibili.data.model.response.MentionSearchUser
import com.android.purebilibili.data.model.response.Page
import com.android.purebilibili.data.model.response.SponsorSegment
import com.android.purebilibili.data.model.response.UgcEpisode
import com.android.purebilibili.data.model.response.ViewInfo
import com.android.purebilibili.feature.plugin.SponsorBlockVideoSnapshot
import com.android.purebilibili.feature.video.controller.QualityPermissionResult
import com.android.purebilibili.feature.video.player.ExternalPlaylistSource
import com.android.purebilibili.feature.video.player.PlayMode
import com.android.purebilibili.feature.video.player.PlaylistItem
import com.android.purebilibili.feature.video.playback.next.inPublishOrder
import com.android.purebilibili.feature.video.playback.next.isSeasonEpisode
import com.android.purebilibili.feature.video.playback.resolver.shouldExternalPlaylistBlockSeason
import com.android.purebilibili.feature.video.usecase.VideoLoadResult
import com.android.purebilibili.plugin.sdk.PlaybackCdnCandidate
import com.android.purebilibili.plugin.sdk.PlaybackCdnCandidateSource
import com.android.purebilibili.plugin.sdk.SkipAction
import kotlinx.coroutines.channels.Channel
data class PlaybackStallRecoveryDecision(
    val nextCdnIndex: Int? = null
) {
    val shouldSwitchCdn: Boolean get() = nextCdnIndex != null
}

fun resolvePlaybackStallRecoveryDecision(
    playbackState: Int,
    playWhenReady: Boolean,
    firstFrameRendered: Boolean,
    forwardBufferDurationMs: Long,
    currentCdnIndex: Int,
    cdnCandidateCount: Int,
    attemptedCdnIndexes: Set<Int>,
    usesAdaptivePlayback: Boolean
): PlaybackStallRecoveryDecision {
    if (
        playbackState != 2 ||
        !playWhenReady ||
        forwardBufferDurationMs > (if (firstFrameRendered) 0L else 500L) ||
        cdnCandidateCount <= 1 ||
        usesAdaptivePlayback
    ) {
        return PlaybackStallRecoveryDecision()
    }

    val nextIndex = (1 until cdnCandidateCount)
        .asSequence()
        .map { offset -> (currentCdnIndex + offset) % cdnCandidateCount }
        .firstOrNull { candidate -> candidate !in attemptedCdnIndexes }
    return PlaybackStallRecoveryDecision(nextCdnIndex = nextIndex)
}

data class CommentMentionSearchUiState(
    val query: String = "",
    val users: List<MentionSearchUser> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

// SponsorSkipUiState, SponsorContributionPhase, SponsorContributionUiState moved to shared-feature SponsorContributionModels.kt


fun reduceSponsorSkipUiState(
    previous: SponsorSkipUiState,
    action: SkipAction?
): SponsorSkipUiState {
    return when (action) {
        null -> previous
        is SkipAction.ShowButton -> SponsorSkipUiState(
            visible = true,
            segmentId = action.segmentId,
            skipToMs = action.skipToMs,
            label = action.label
        )

        else -> previous.copy(
            visible = false,
            segmentId = null,
            skipToMs = 0L,
            label = null
        )
    }
}

fun shouldResumePlaybackAfterSponsorBlockSkip(
    playWhenReadyBeforeSkip: Boolean
): Boolean {
    // 空降助手跳过是用户启用的连续播放能力；跳过后保持暂停会让每个片段都需要再点一次播放。
    return true
}


fun resolveSponsorBlockSkipTargetPositionMs(
    requestedPositionMs: Long,
    durationMs: Long,
): Long {
    val safeRequestedPositionMs = requestedPositionMs.coerceAtLeast(0L)
    if (durationMs <= 0L) return safeRequestedPositionMs

    // 所有类别都可能覆盖视频末尾。跳到实际结尾以进入正常完成流程，
    // 不再拉回结尾前一秒，避免重播已跳过的尾段或将短视频跳回开头。
    return safeRequestedPositionMs.coerceAtMost(durationMs)
}

fun buildSponsorBlockVideoSnapshot(currentState: VideoPlaybackUiState): SponsorBlockVideoSnapshot? {
    val success = currentState as? VideoPlaybackUiState.Success ?: return null
    val info = success.info
    return SponsorBlockVideoSnapshot(
        videoTitle = info.title,
        bvid = info.bvid,
        cid = info.cid,
        videoCoverUrl = info.pic,
        upName = info.owner.name,
        upFaceUrl = info.owner.face,
        upMid = info.owner.mid
    )
}

data class AudioModePlaylist(
    val items: List<PlaylistItem>,
    val startIndex: Int
)


fun buildAudioModeCollectionPlaylist(
    episodes: List<UgcEpisode>,
    currentBvid: String,
    currentCid: Long
): AudioModePlaylist? {
    val playableEpisodes = episodes.filter { it.bvid.isNotBlank() }.inPublishOrder()
    val items = playableEpisodes
        .map { episode ->
            PlaylistItem(
                bvid = episode.bvid,
                cid = episode.cid,
                title = episode.title.ifBlank {
                    episode.arc?.title?.takeIf { title -> title.isNotBlank() } ?: episode.bvid
                },
                cover = episode.arc?.pic.orEmpty(),
                owner = "",
                duration = episode.arc?.duration?.toLong() ?: 0L
            )
        }
    if (items.isEmpty()) return null

    val exactIndex = playableEpisodes.indexOfFirst { episode ->
        episode.bvid == currentBvid &&
            currentCid > 0L &&
            episode.cid == currentCid
    }
    val fallbackIndex = playableEpisodes.indexOfFirst { it.bvid == currentBvid }
    val startIndex = when {
        exactIndex >= 0 -> exactIndex
        fallbackIndex >= 0 -> fallbackIndex
        else -> 0
    }.coerceIn(0, items.lastIndex)

    return AudioModePlaylist(
        items = items,
        startIndex = startIndex
    )
}

fun buildAudioModePagePlaylist(
    pages: List<com.android.purebilibili.data.model.response.Page>,
    currentBvid: String,
    currentCid: Long,
    videoTitle: String,
    cover: String,
    owner: String
): AudioModePlaylist? {
    if (pages.size <= 1 || currentBvid.isBlank()) return null

    val items = pages.mapIndexed { index, page ->
        PlaylistItem(
            bvid = currentBvid,
            cid = page.cid,
            title = page.part.ifBlank { if (index == 0) videoTitle else "P${index + 1}" },
            cover = cover,
            owner = owner,
            duration = page.duration
        )
    }
    val startIndex = pages.indexOfFirst { it.cid == currentCid }
        .takeIf { it >= 0 }
        ?: 0
    return AudioModePlaylist(items = items, startIndex = startIndex)
}

/** 听视频模式下，收藏夹/稍后再看等外部队列优先于视频自带合集队列。 */
fun shouldApplyAudioModeCollectionPlaylist(
    isInAudioMode: Boolean,
    keepExternalPlaylist: Boolean
): Boolean {
    return isInAudioMode && !keepExternalPlaylist
}

fun shouldYieldSpaceQueueToAudioModeCollection(
    isInAudioMode: Boolean,
    externalPlaylistSource: ExternalPlaylistSource,
    info: ViewInfo
): Boolean {
    if (!isInAudioMode || externalPlaylistSource != ExternalPlaylistSource.SPACE) return false
    val playableSeasonCount = info.ugc_season?.sections
        ?.flatMap { it.episodes }
        ?.count { it.bvid.isNotBlank() }
        ?: 0
    return info.pages.size > 1 || playableSeasonCount > 1
}

fun buildAudioModeCollectionAndPagePlaylist(
    episodes: List<UgcEpisode>,
    pages: List<com.android.purebilibili.data.model.response.Page>,
    currentBvid: String,
    currentCid: Long,
    videoTitle: String,
    cover: String,
    owner: String
): AudioModePlaylist? {
    val playableEpisodes = episodes.filter { it.bvid.isNotBlank() }.inPublishOrder()
    if (playableEpisodes.isEmpty()) {
        return buildAudioModePagePlaylist(
            pages = pages,
            currentBvid = currentBvid,
            currentCid = currentCid,
            videoTitle = videoTitle,
            cover = cover,
            owner = owner
        )
    }
    if (pages.size <= 1) {
        return buildAudioModeCollectionPlaylist(
            episodes = playableEpisodes,
            currentBvid = currentBvid,
            currentCid = currentCid
        )
    }
    val pagePlaylist = buildAudioModePagePlaylist(
        pages = pages,
        currentBvid = currentBvid,
        currentCid = currentCid,
        videoTitle = videoTitle,
        cover = cover,
        owner = owner
    ) ?: return buildAudioModeCollectionPlaylist(
        episodes = playableEpisodes,
        currentBvid = currentBvid,
        currentCid = currentCid
    )

    var expandedCurrent = false
    val items = buildList {
        playableEpisodes.forEach { episode ->
            if (!expandedCurrent && episode.bvid == currentBvid) {
                expandedCurrent = true
                addAll(pagePlaylist.items)
            } else {
                add(
                    PlaylistItem(
                        bvid = episode.bvid,
                        cid = episode.cid,
                        title = episode.title.ifBlank {
                            episode.arc?.title?.takeIf { title -> title.isNotBlank() } ?: episode.bvid
                        },
                        cover = episode.arc?.pic.orEmpty(),
                        owner = owner.takeIf { episode.bvid == currentBvid }.orEmpty(),
                        duration = episode.arc?.duration?.toLong() ?: 0L
                    )
                )
            }
        }
        if (!expandedCurrent) {
            addAll(pagePlaylist.items)
        }
    }
    val startIndex = items.indexOfFirst {
        it.bvid == currentBvid && (currentCid <= 0L || it.cid == currentCid)
    }.takeIf { it >= 0 } ?: 0
    return AudioModePlaylist(items = items, startIndex = startIndex)
}

fun appendRemainingSpaceItemsAfterAudioCollection(
    collectionItems: List<PlaylistItem>,
    spacePlaylist: List<PlaylistItem>,
    currentBvid: String,
    includeRemainingSpaceUploads: Boolean,
): List<PlaylistItem> {
    if (!includeRemainingSpaceUploads || collectionItems.isEmpty() || spacePlaylist.isEmpty()) {
        return collectionItems
    }
    val collectionBvids = collectionItems.mapTo(HashSet(collectionItems.size)) { it.bvid }
    val currentIndex = spacePlaylist.indexOfFirst { it.bvid == currentBvid }
    val tailCandidates = if (currentIndex >= 0) {
        spacePlaylist.drop(currentIndex + 1)
    } else {
        spacePlaylist
    }
    val remaining = tailCandidates.filter { item ->
        item.bvid.isNotBlank() && collectionBvids.add(item.bvid)
    }
    return if (remaining.isEmpty()) collectionItems else collectionItems + remaining
}

data class PlaybackCdnFallbackState(
    val selectedVideoUrl: String = "",
    val selectedAudioUrl: String? = null,
    val fallbackVideoUrl: String? = null,
    val fallbackAudioUrl: String? = null,
    val fallbackCandidates: List<com.android.purebilibili.plugin.sdk.PlaybackCdnCandidate> = emptyList(),
    val regionLabel: String? = null,
    val usesCustomRule: Boolean = false,
    val fallbackConsumed: Boolean = false
) {
    val usesCdnRewrite: Boolean
        get() = !fallbackConsumed &&
            !fallbackVideoUrl.isNullOrBlank() &&
            (selectedVideoUrl != fallbackVideoUrl || selectedAudioUrl != fallbackAudioUrl)

    fun markFallbackConsumed(): PlaybackCdnFallbackState = copy(fallbackConsumed = true)

    fun advanceFallback(
        currentFallbackVideoUrl: String,
        currentFallbackAudioUrl: String?
    ): PlaybackCdnFallbackState {
        val remaining = fallbackCandidates.filterNot { candidate ->
            (candidate.videoUrl == selectedVideoUrl && candidate.audioUrl == selectedAudioUrl) ||
                (candidate.videoUrl == currentFallbackVideoUrl && candidate.audioUrl == currentFallbackAudioUrl)
        }
        val next = remaining.firstOrNull()
        return copy(
            selectedVideoUrl = currentFallbackVideoUrl,
            selectedAudioUrl = currentFallbackAudioUrl,
            fallbackVideoUrl = next?.videoUrl,
            fallbackAudioUrl = next?.audioUrl,
            fallbackCandidates = remaining,
            usesCustomRule = false,
            fallbackConsumed = next == null
        )
    }

    companion object {
        val Inactive = PlaybackCdnFallbackState()
    }
}

fun buildPlaybackCdnFallbackState(
    selectedVideoUrl: String,
    selectedAudioUrl: String?,
    originalVideoUrl: String,
    originalAudioUrl: String?,
    regionLabel: String?,
    audioFallbackUrl: String? = null,
    fallbackCandidates: List<com.android.purebilibili.plugin.sdk.PlaybackCdnCandidate> = emptyList(),
    usesCustomRule: Boolean = false
): PlaybackCdnFallbackState {
    val fallbackAudioUrl = when {
        selectedAudioUrl != originalAudioUrl -> originalAudioUrl
        !audioFallbackUrl.isNullOrBlank() -> audioFallbackUrl
        else -> originalAudioUrl
    }
    val candidates = fallbackCandidates.ifEmpty {
        listOf(
            com.android.purebilibili.plugin.sdk.PlaybackCdnCandidate(
                videoUrl = originalVideoUrl,
                audioUrl = fallbackAudioUrl,
                source = com.android.purebilibili.plugin.sdk.PlaybackCdnCandidateSource.ORIGINAL
            )
        )
    }
    // 首选与回退共用已完成选线的候选顺序。
    val firstFallback = candidates.firstOrNull { candidate ->
        candidate.videoUrl != selectedVideoUrl || candidate.audioUrl != selectedAudioUrl
    }
    return PlaybackCdnFallbackState(
        selectedVideoUrl = selectedVideoUrl,
        selectedAudioUrl = selectedAudioUrl,
        fallbackVideoUrl = firstFallback?.videoUrl,
        fallbackAudioUrl = firstFallback?.audioUrl,
        fallbackCandidates = candidates,
        regionLabel = regionLabel,
        usesCustomRule = usesCustomRule,
        fallbackConsumed = firstFallback == null
    )
}

fun buildPlaybackAudioUrlCandidates(
    audioUrl: String?,
    cachedDashAudios: List<DashAudio>
): List<String> {
    val selectedAudio = audioUrl
        ?.takeIf { it.isNotBlank() }
        ?.let { selectedUrl ->
            cachedDashAudios.firstOrNull { audio ->
                audio.baseUrl == selectedUrl || audio.getValidUrl() == selectedUrl ||
                    audio.backupUrl.orEmpty().any { backupUrl -> backupUrl == selectedUrl }
            }
        }

    val raw = if (selectedAudio != null) {
        // 使用所选音轨的原始签名地址，避免携带 getValidUrl 的合成 host。
        (listOf(selectedAudio.baseUrl) + selectedAudio.backupUrl.orEmpty())
            .filter { it.isNotBlank() }.distinct()
    } else {
        listOfNotNull(audioUrl?.takeIf { it.isNotBlank() })
    }
    // 原始候选全是 PCDN 路径时，把 getValidUrl 选出的可换 host 地址放到前面。
    return if (raw.any { com.android.purebilibili.feature.plugin.isHostPortableCdnUrl(it) }) {
        raw
    } else {
        (listOfNotNull(audioUrl?.takeIf { com.android.purebilibili.feature.plugin.isHostPortableCdnUrl(it) }) + raw)
            .distinct()
    }
}

fun buildPlaybackVideoUrlCandidates(
    videoUrl: String,
    quality: Int,
    cachedDashVideos: List<DashVideo>
): List<String> {
    val selectedVideo = cachedDashVideos.firstOrNull { video ->
        video.id == quality && (
            video.baseUrl == videoUrl || video.getValidUrl() == videoUrl ||
                video.backupUrl.orEmpty().any { backupUrl -> backupUrl == videoUrl }
            )
    }

    val raw = if (selectedVideo != null) {
        // 编码与画质已经选定，只展开该轨道的原始地址。
        (listOf(selectedVideo.baseUrl) + selectedVideo.backupUrl.orEmpty())
            .filter { it.isNotBlank() }.distinct()
    } else {
        listOf(videoUrl).filter { it.isNotBlank() }
    }
    // 原始候选全是 PCDN 路径时，把 getValidUrl 选出的可换 host 地址放到前面。
    return if (raw.any { com.android.purebilibili.feature.plugin.isHostPortableCdnUrl(it) }) {
        raw
    } else {
        (listOfNotNull(videoUrl.takeIf { com.android.purebilibili.feature.plugin.isHostPortableCdnUrl(it) }) + raw)
            .distinct()
    }
}

fun shouldFallbackFromCdnRewrite(
    state: PlaybackCdnFallbackState,
    playbackReady: Boolean
): Boolean {
    return state.usesCdnRewrite && !playbackReady
}


fun shouldFallbackFromCdnRewrite(
    state: PlaybackCdnFallbackState,
    playbackReady: Boolean,
    expectedAudioTrack: Boolean,
    hasSelectedAudioTrack: Boolean,
    audioRendererError: Boolean
): Boolean {
    if (!state.usesCdnRewrite) return false
    if (!playbackReady) return true
    if (audioRendererError) return true
    return expectedAudioTrack && !hasSelectedAudioTrack
}

fun hostForPlaybackLog(url: String?): String {
    val value = url?.takeIf { it.isNotBlank() } ?: return ""
    return runCatching { java.net.URI(value).host.orEmpty() }.getOrDefault("")
}

// VideoPlaybackUiState moved to :shared-feature jvmCommonMain (VideoPlaybackUiState.kt)

fun resolveCommentReplyTargets(replyRpid: Long?, replyRoot: Long?): Pair<Long, Long> {
    val parent = replyRpid?.takeIf { it > 0L } ?: 0L
    if (parent == 0L) return 0L to 0L
    val root = replyRoot?.takeIf { it > 0L } ?: parent
    return root to parent
}

fun resolveCommentReplyMessage(
    message: String,
    replyName: String?,
    replyRoot: Long?
): String {
    val normalizedMessage = message.trim()
    val normalizedName = replyName?.trim().orEmpty()
    return if ((replyRoot ?: 0L) > 0L && normalizedName.isNotEmpty()) {
        " 回复 @$normalizedName : $normalizedMessage"
    } else {
        normalizedMessage
    }
}

fun resolvePlayerTransientEventChannelCapacity(): Int = Channel.BUFFERED

data class FavoriteFolderMutation(
    val addFolderIds: Set<Long>,
    val removeFolderIds: Set<Long>
)

data class FavoriteFolderSaveEvent(
    val aid: Long,
    val isFavorited: Boolean,
    val version: Long
)

data class ExternalPlaylistSyncDecision(
    val keepExternalPlaylist: Boolean,
    val matchedIndex: Int = -1
)

fun resolveFavoriteFolderMutation(
    original: Set<Long>,
    selected: Set<Long>
): FavoriteFolderMutation {
    return FavoriteFolderMutation(
        addFolderIds = selected - original,
        removeFolderIds = original - selected
    )
}

fun shouldBootstrapPlayerContext(
    hasBoundContext: Boolean,
    hasGlobalContext: Boolean
): Boolean {
    return !hasBoundContext && hasGlobalContext
}

fun resolveFavoriteFolderDialogTargetAid(
    requestedAid: Long?,
    currentAid: Long?
): Long? {
    return requestedAid?.takeIf { it > 0L } ?: currentAid?.takeIf { it > 0L }
}

fun resolveCommentSendTargetAid(
    requestedAid: Long?,
    currentAid: Long?
): Long? {
    return requestedAid?.takeIf { it > 0L } ?: currentAid?.takeIf { it > 0L }
}

fun shouldSyncFavoriteFolderUiState(
    targetAid: Long?,
    currentAid: Long?
): Boolean {
    return targetAid != null && currentAid != null && targetAid > 0L && targetAid == currentAid
}

fun shouldApplyVideoLoadResult(
    activeRequestToken: Long,
    resultRequestToken: Long,
    expectedBvid: String,
    currentBvid: String
): Boolean {
    return activeRequestToken == resultRequestToken && expectedBvid == currentBvid
}

/**
 * When loading a different media identity, halt the attached player immediately so the previous
 * video's audio cannot keep playing under a black/loading surface (collection in-page switch).
 */
fun shouldHaltPlaybackForPendingMediaSwitch(
    force: Boolean,
    skipPlayerPrepare: Boolean,
    requestBvid: String,
    requestCid: Long,
    currentBvid: String,
    currentCid: Long,
    uiBvid: String?,
    uiCid: Long
): Boolean {
    if (skipPlayerPrepare) return false
    val effectiveBvid = currentBvid.takeIf { it.isNotBlank() }
        ?: uiBvid?.takeIf { it.isNotBlank() }
        ?: return false
    if (effectiveBvid != requestBvid) return true
    if (force && requestCid > 0L) {
        val effectiveCid = when {
            currentCid > 0L -> currentCid
            uiCid > 0L -> uiCid
            else -> 0L
        }
        if (effectiveCid > 0L && effectiveCid != requestCid) return true
    }
    return false
}

fun resolveRequestedStartPositionMs(
    cachedPositionMs: Long,
    fallbackResumePositionMs: Long
): Long {
    val safeCachedPositionMs = cachedPositionMs.coerceAtLeast(0L)
    if (safeCachedPositionMs > 0L) return safeCachedPositionMs
    return fallbackResumePositionMs.coerceAtLeast(0L)
}

fun resolvePageSwitchStartPositionMs(
    cachedPositionMs: Long,
    pageDurationSeconds: Long,
    ignoreSavedProgress: Boolean,
    endedRestartThresholdMs: Long = 5_000L
): Long {
    if (ignoreSavedProgress) return 0L
    val safeCachedPositionMs = cachedPositionMs.coerceAtLeast(0L)
    val durationMs = pageDurationSeconds.coerceAtLeast(0L) * 1000L
    val restartBoundaryMs = (durationMs - endedRestartThresholdMs.coerceAtLeast(0L)).coerceAtLeast(0L)
    if (durationMs > 0L && safeCachedPositionMs >= restartBoundaryMs) {
        return 0L
    }
    return safeCachedPositionMs
}

fun resolveInitialPlaybackQualityMode(qualityId: Int): PlaybackQualityMode =
    PlaybackQualityMode.fromQualityId(qualityId)

fun resolvePlaybackQualityModeForQualitySelection(qualityId: Int): PlaybackQualityMode {
    return PlaybackQualityMode.fromQualityId(qualityId)
}

fun resolveRelatedPlayUrlPreloadCount(
    relatedCount: Int,
    isWifi: Boolean
): Int {
    if (relatedCount <= 0 || !isWifi) return 0
    // Avoid speculative playurl/detail requests for videos the user has not opened.
    return 0
}

fun resolvePlaybackIntentForSourceReplacement(
    playWhenReady: Boolean,
    isPlaying: Boolean
): Boolean {
    return playWhenReady || isPlaying
}

data class QualitySwitchFailureDialogState(
    val requestedQualityId: Int,
    val requestedQualityLabel: String,
    val title: String,
    val message: String
)

enum class InitialQualityUnavailableReason {
    DATA_SAVER,
    LOGIN_REQUIRED,
    VIP_REQUIRED,
    SERVER_DOWNGRADED
}

fun resolveInitialQualityUnavailableReason(
    requestedQualityId: Int,
    actualQualityId: Int,
    isLoggedIn: Boolean,
    isVip: Boolean,
    dataSaverLimited: Boolean
): InitialQualityUnavailableReason? {
    if (dataSaverLimited && requestedQualityId > 32) {
        return InitialQualityUnavailableReason.DATA_SAVER
    }
    if (requestedQualityId < 80 || actualQualityId >= requestedQualityId) {
        return null
    }
    if (requestedQualityId >= 112 && !isVip) {
        return InitialQualityUnavailableReason.VIP_REQUIRED
    }
    if (requestedQualityId >= 80 && !isLoggedIn) {
        return InitialQualityUnavailableReason.LOGIN_REQUIRED
    }
    return InitialQualityUnavailableReason.SERVER_DOWNGRADED
}

fun resolveInitialQualityWarningTarget(
    requestedQualityId: Int,
    isLoggedIn: Boolean,
    isVip: Boolean,
    resolvedTargetQuality: Int? = null,
    dataSaverLimited: Boolean = false
): Int {
    if (!dataSaverLimited) {
        resolvedTargetQuality?.takeIf { it > 0 }?.let { return it }
    }
    if (requestedQualityId < 127) return requestedQualityId
    return when {
        isVip -> 120
        isLoggedIn -> 80
        else -> 64
    }
}

fun shouldShowInitialQualityUnavailableDialog(
    unavailableReason: InitialQualityUnavailableReason?,
    premiumAutoUpgradeScheduled: Boolean
): Boolean = unavailableReason != null && !premiumAutoUpgradeScheduled


fun shouldBlockPremiumQualitySwitchDuringCooldown(
    requestedQualityId: Int,
    cacheContainsRequestedQuality: Boolean,
    appApiCooldownRemainingMs: Long
): Boolean {
    return requestedQualityId >= 112 &&
        !cacheContainsRequestedQuality &&
        appApiCooldownRemainingMs > 0L
}

fun formatQualitySwitchCooldownMessage(
    requestedQualityLabel: String,
    remainingMs: Long
): String {
    val totalSeconds = (remainingMs / 1000L).coerceAtLeast(1L)
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    val waitHint = if (minutes > 0L) {
        "大约 ${minutes} 分 ${seconds} 秒后"
    } else {
        "大约 ${seconds} 秒后"
    }
    return "$requestedQualityLabel 当前受接口风控影响，暂时拿不到可切换轨道。请 $waitHint 再试，或切换网络后重试。"
}

fun resolveQualitySwitchFailureMessage(
    requestedQualityLabel: String,
    permissionResult: QualityPermissionResult? = null,
    loadError: VideoLoadError? = null,
    hasCachedDashTracks: Boolean = true,
    cacheContainsRequestedQuality: Boolean = true,
    qualityRefetchCooldownRemainingMs: Long? = null,
    initialUnavailableReason: InitialQualityUnavailableReason? = null
): String {
    initialUnavailableReason?.let { reason ->
        return when (reason) {
            InitialQualityUnavailableReason.DATA_SAVER ->
                "本次加载受省流量模式限制，已按 480P 请求。关闭应用内的省流量模式后，可在播放器中重新选择 $requestedQualityLabel。"
            InitialQualityUnavailableReason.LOGIN_REQUIRED ->
                "$requestedQualityLabel 需要有效登录 Cookie，当前取流接口没有通过登录鉴权，所以服务端只返回了低画质。"
            InitialQualityUnavailableReason.VIP_REQUIRED ->
                "$requestedQualityLabel 属于大会员画质，当前账号不是大会员，已自动使用可播放的较低画质。"
            InitialQualityUnavailableReason.SERVER_DOWNGRADED ->
                "服务端没有返回 $requestedQualityLabel 的可播放轨道，可能是该分P不支持、接口临时降档或当前 Cookie 已失效。"
        }
    }

    permissionResult?.let { permission ->
        return when (permission) {
            is QualityPermissionResult.RequiresVip -> "$requestedQualityLabel 需要大会员，当前账号暂时不能切换到这个画质。"
            is QualityPermissionResult.RequiresLogin -> "$requestedQualityLabel 需要先登录，登录后再试一次就好。"
            is QualityPermissionResult.UnsupportedByDevice -> "$requestedQualityLabel 需要当前设备支持对应的显示能力或解码能力。"
            is QualityPermissionResult.Permitted -> ""
        }
    }

    loadError?.let { error ->
        return when (error) {
            is VideoLoadError.Timeout -> "请求 $requestedQualityLabel 超时了，网络或 CDN 可能正在抖动。"
            is VideoLoadError.NetworkError -> "请求 $requestedQualityLabel 失败，当前网络连接不稳定。"
            is VideoLoadError.VipRequired -> "$requestedQualityLabel 需要大会员，服务端没有返回可播放地址。"
            is VideoLoadError.RegionRestricted -> "$requestedQualityLabel 在当前地区不可用。"
            is VideoLoadError.PlayUrlEmpty -> "服务端没有返回 $requestedQualityLabel 的可播放地址，可能是接口临时降档。"
            else -> error.toUserMessage()
        }
    }

    qualityRefetchCooldownRemainingMs?.takeIf { it > 0L }?.let { remainingMs ->
        return formatQualitySwitchCooldownMessage(
            requestedQualityLabel = requestedQualityLabel,
            remainingMs = remainingMs
        )
    }

    if (!hasCachedDashTracks) {
        return "当前页面没有缓存到可切换轨道，重新请求目标画质时也没有拿到结果。"
    }
    if (!cacheContainsRequestedQuality) {
        return "当前视频没有返回 $requestedQualityLabel 的可播放轨道，可能是该分P暂不支持或接口临时降档。"
    }
    return "$requestedQualityLabel 的轨道已经找到，但播放器没能完成切换。"
}

fun buildQualitySwitchFailureDialogState(
    requestedQualityId: Int,
    requestedQualityLabel: String,
    permissionResult: QualityPermissionResult? = null,
    loadError: VideoLoadError? = null,
    hasCachedDashTracks: Boolean = true,
    cacheContainsRequestedQuality: Boolean = true,
    qualityRefetchCooldownRemainingMs: Long? = null,
    initialUnavailableReason: InitialQualityUnavailableReason? = null
): QualitySwitchFailureDialogState {
    return QualitySwitchFailureDialogState(
        requestedQualityId = requestedQualityId,
        requestedQualityLabel = requestedQualityLabel,
        title = if (initialUnavailableReason != null) {
            "未能使用 $requestedQualityLabel"
        } else {
            "切换到 $requestedQualityLabel 失败"
        },
        message = resolveQualitySwitchFailureMessage(
            requestedQualityLabel = requestedQualityLabel,
            permissionResult = permissionResult,
            loadError = loadError,
            hasCachedDashTracks = hasCachedDashTracks,
            cacheContainsRequestedQuality = cacheContainsRequestedQuality,
            qualityRefetchCooldownRemainingMs = qualityRefetchCooldownRemainingMs,
            initialUnavailableReason = initialUnavailableReason
        )
    )
}

fun shouldApplyPlayerInfoResult(
    activeRequestToken: Long,
    resultRequestToken: Long,
    expectedBvid: String,
    expectedCid: Long,
    currentBvid: String,
    currentCid: Long
): Boolean {
    return activeRequestToken == resultRequestToken &&
        expectedBvid == currentBvid &&
        expectedCid == currentCid
}

fun shouldApplySubtitleLoadResult(
    activeSubtitleToken: Long,
    resultSubtitleToken: Long,
    expectedBvid: String,
    expectedCid: Long,
    currentBvid: String,
    currentCid: Long
): Boolean {
    return activeSubtitleToken == resultSubtitleToken &&
        expectedBvid == currentBvid &&
        expectedCid == currentCid
}

fun buildSubtitleTrackBindingKey(
    subtitleId: Long,
    subtitleIdStr: String,
    languageCode: String,
    subtitleUrl: String = ""
): String {
    return com.android.purebilibili.core.subtitle.buildSubtitleTrackKey(
        subtitleId, subtitleIdStr, languageCode, subtitleUrl
    )
}

fun shouldApplySubtitleTrackBinding(
    expectedTrackKey: String?,
    currentTrackKey: String?,
    expectedLanguage: String?,
    currentLanguage: String?
): Boolean {
    return resolveSubtitleTrackBindingMismatchReason(
        expectedTrackKey = expectedTrackKey,
        currentTrackKey = currentTrackKey,
        expectedLanguage = expectedLanguage,
        currentLanguage = currentLanguage
    ) == null
}

fun resolveSubtitleTrackBindingMismatchReason(
    expectedTrackKey: String?,
    currentTrackKey: String?,
    expectedLanguage: String?,
    currentLanguage: String?
): String? {
    val languageMatched = expectedLanguage.isNullOrBlank() || expectedLanguage == currentLanguage
    if (!languageMatched) {
        return "language-mismatch expected=$expectedLanguage current=$currentLanguage"
    }
    if (expectedTrackKey.isNullOrBlank()) return null
    if (expectedTrackKey == currentTrackKey) return null
    return "track-key-mismatch expected=$expectedTrackKey current=$currentTrackKey"
}

fun shouldRetrySubtitleLoadWithPlayerInfo(errorMessage: String?): Boolean {
    val msg = errorMessage?.lowercase().orEmpty()
    if (msg.isBlank()) return false
    return msg.contains("http 401") ||
        msg.contains("http 403") ||
        msg.contains("http 404") ||
        msg.contains("http 410") ||
        msg.contains("http 412")
}

fun shouldTreatAsSamePlaybackRequest(
    requestBvid: String,
    requestCid: Long,
    currentBvid: String,
    currentCid: Long,
    uiBvid: String?,
    uiCid: Long,
    miniPlayerBvid: String?,
    miniPlayerCid: Long,
    miniPlayerActive: Boolean
): Boolean {
    if (requestCid <= 0L) return false

    val effectiveBvid = currentBvid.takeIf { it.isNotBlank() }
        ?: uiBvid?.takeIf { it.isNotBlank() }
        ?: miniPlayerBvid?.takeIf { miniPlayerActive && it.isNotBlank() }
        ?: return false

    if (effectiveBvid != requestBvid) return false

    val effectiveCid = when {
        currentCid > 0L -> currentCid
        uiCid > 0L -> uiCid
        miniPlayerActive && miniPlayerCid > 0L -> miniPlayerCid
        else -> 0L
    }

    return effectiveCid > 0L && effectiveCid == requestCid
}

fun shouldRestoreAttachedPlayerFromLoadedUi(
    force: Boolean,
    requestBvid: String,
    requestCid: Long,
    requestAudioLang: String?,
    ignoreSavedProgress: Boolean,
    videoCodecOverride: String?,
    loadedBvid: String?,
    loadedCid: Long,
    loadedAudioLang: String?,
    loadedDirectPlayUrlAvailable: Boolean,
    loadedAdaptiveDashSourceAvailable: Boolean,
    attachedPlayerMediaItemCount: Int,
): Boolean {
    return shouldKeepLoadedVideoDetailUiWithoutSkeletonReload(
        force = force,
        requestBvid = requestBvid,
        requestCid = requestCid,
        requestAudioLang = requestAudioLang,
        ignoreSavedProgress = ignoreSavedProgress,
        videoCodecOverride = videoCodecOverride,
        loadedBvid = loadedBvid,
        loadedCid = loadedCid,
        loadedAudioLang = loadedAudioLang,
        loadedDirectPlayUrlAvailable = loadedDirectPlayUrlAvailable,
        loadedAdaptiveDashSourceAvailable = loadedAdaptiveDashSourceAvailable,
    ) && attachedPlayerMediaItemCount == 0
}

/**
 * 父详情 → 相关视频 → 返回父详情时，ViewModel 往往仍持有 Success，
 * 但播放器被换新实例。此时禁止再走 Loading.Initial 骨架，否则简介/相关列表
 * 被卸掉，滚动位置无法按直觉恢复。
 */
fun shouldKeepLoadedVideoDetailUiWithoutSkeletonReload(
    force: Boolean,
    requestBvid: String,
    requestCid: Long,
    requestAudioLang: String?,
    ignoreSavedProgress: Boolean,
    videoCodecOverride: String?,
    loadedBvid: String?,
    loadedCid: Long,
    loadedAudioLang: String?,
    loadedDirectPlayUrlAvailable: Boolean = true,
    loadedAdaptiveDashSourceAvailable: Boolean = false,
): Boolean {
    return !force &&
        !ignoreSavedProgress &&
        videoCodecOverride == null &&
        (loadedDirectPlayUrlAvailable || loadedAdaptiveDashSourceAvailable) &&
        loadedBvid == requestBvid &&
        (requestCid <= 0L || loadedCid == requestCid) &&
        (requestAudioLang == null || loadedAudioLang == requestAudioLang)
}

fun resolveExternalPlaylistSyncDecision(
    isExternalPlaylist: Boolean,
    playlist: List<PlaylistItem>,
    currentBvid: String
): ExternalPlaylistSyncDecision {
    if (!isExternalPlaylist || currentBvid.isBlank()) {
        return ExternalPlaylistSyncDecision(keepExternalPlaylist = false)
    }

    val matchIndex = playlist.indexOfFirst { it.bvid == currentBvid }
    return if (matchIndex >= 0) {
        ExternalPlaylistSyncDecision(
            keepExternalPlaylist = true,
            matchedIndex = matchIndex
        )
    } else {
        ExternalPlaylistSyncDecision(keepExternalPlaylist = false)
    }
}

fun clearSubtitleFields(state: VideoPlaybackUiState.Success): VideoPlaybackUiState.Success {
    return state.copy(
        subtitleEnabled = false,
        subtitleOwnerBvid = null,
        subtitleOwnerCid = 0L,
        subtitlePrimaryLanguage = null,
        subtitleSecondaryLanguage = null,
        subtitlePrimaryTrackKey = null,
        subtitleSecondaryTrackKey = null,
        subtitleTracks = emptyList(),
        subtitlePrimaryLikelyAi = false,
        subtitleSecondaryLikelyAi = false,
        subtitlePrimaryCues = emptyList(),
        subtitleSecondaryCues = emptyList()
    )
}

fun clearTransientPlaybackPreviewData(state: VideoPlaybackUiState.Success): VideoPlaybackUiState.Success {
    return if (state.videoshotData == null && state.aiSummary == null && state.aiSummaryPrompt == null) state
    else state.copy(videoshotData = null, aiSummary = null, aiSummaryPrompt = null)
}

fun shouldApplyVideoshotResult(
    currentState: VideoPlaybackUiState.Success,
    videoshotBvid: String,
    videoshotCid: Long
): Boolean {
    return currentState.info.bvid == videoshotBvid && currentState.info.cid == videoshotCid
}

data class SubtitleTrackLoadDecision(
    val primaryLanguage: String?,
    val secondaryLanguage: String?,
    val primaryLikelyAi: Boolean,
    val secondaryLikelyAi: Boolean,
    val primaryCues: List<SubtitleCue>,
    val secondaryCues: List<SubtitleCue>
)

fun isLikelyLowQualitySubtitleTrack(
    cues: List<SubtitleCue>,
    otherTrackCueCount: Int
): Boolean {
    if (cues.isEmpty()) return true
    if (otherTrackCueCount < 8) return false

    if (cues.size <= 2 && otherTrackCueCount >= 8) {
        return true
    }

    if (cues.size == 1) {
        val only = cues.first()
        val durationMs = (only.endMs - only.startMs).coerceAtLeast(0L)
        if (durationMs >= 20_000L && otherTrackCueCount >= 6) {
            return true
        }
    }

    return false
}

fun resolveSubtitleTrackLoadDecision(
    primaryLanguage: String,
    primaryCues: List<SubtitleCue>,
    primaryLikelyAi: Boolean = false,
    secondaryLanguage: String?,
    secondaryCues: List<SubtitleCue>,
    secondaryLikelyAi: Boolean = false
): SubtitleTrackLoadDecision {
    if (secondaryLanguage.isNullOrBlank()) {
        return SubtitleTrackLoadDecision(
            primaryLanguage = primaryLanguage.takeIf { primaryCues.isNotEmpty() },
            secondaryLanguage = null,
            primaryLikelyAi = primaryLikelyAi,
            secondaryLikelyAi = false,
            primaryCues = primaryCues,
            secondaryCues = emptyList()
        )
    }

    val primaryLowQuality = isLikelyLowQualitySubtitleTrack(
        cues = primaryCues,
        otherTrackCueCount = secondaryCues.size
    )
    val secondaryLowQuality = isLikelyLowQualitySubtitleTrack(
        cues = secondaryCues,
        otherTrackCueCount = primaryCues.size
    )

    return when {
        !primaryLowQuality && !secondaryLowQuality -> SubtitleTrackLoadDecision(
            primaryLanguage = primaryLanguage.takeIf { primaryCues.isNotEmpty() },
            secondaryLanguage = secondaryLanguage.takeIf { secondaryCues.isNotEmpty() },
            primaryLikelyAi = primaryLikelyAi,
            secondaryLikelyAi = secondaryLikelyAi,
            primaryCues = primaryCues,
            secondaryCues = secondaryCues
        )
        primaryLowQuality && !secondaryLowQuality -> SubtitleTrackLoadDecision(
            primaryLanguage = secondaryLanguage.takeIf { secondaryCues.isNotEmpty() },
            secondaryLanguage = null,
            primaryLikelyAi = secondaryLikelyAi,
            secondaryLikelyAi = false,
            primaryCues = secondaryCues,
            secondaryCues = emptyList()
        )
        !primaryLowQuality && secondaryLowQuality -> SubtitleTrackLoadDecision(
            primaryLanguage = primaryLanguage.takeIf { primaryCues.isNotEmpty() },
            secondaryLanguage = null,
            primaryLikelyAi = primaryLikelyAi,
            secondaryLikelyAi = false,
            primaryCues = primaryCues,
            secondaryCues = emptyList()
        )
        else -> {
            val usePrimary = primaryCues.size >= secondaryCues.size
            if (usePrimary) {
                SubtitleTrackLoadDecision(
                    primaryLanguage = primaryLanguage.takeIf { primaryCues.isNotEmpty() },
                    secondaryLanguage = null,
                    primaryLikelyAi = primaryLikelyAi,
                    secondaryLikelyAi = false,
                    primaryCues = primaryCues,
                    secondaryCues = emptyList()
                )
            } else {
                SubtitleTrackLoadDecision(
                    primaryLanguage = secondaryLanguage.takeIf { secondaryCues.isNotEmpty() },
                    secondaryLanguage = null,
                    primaryLikelyAi = secondaryLikelyAi,
                    secondaryLikelyAi = false,
                    primaryCues = secondaryCues,
                    secondaryCues = emptyList()
                )
            }
        }
    }
}

enum class QualityChangeReason {
    USER_EXPLICIT,
    INITIAL_AUTO_UPGRADE,
    NETWORK_RECOVERY,
}

fun buildPremiumAutoUpgradePlaybackKey(
    bvid: String,
    cid: Long,
    audioLang: String?
): String = "$bvid:$cid:${audioLang.orEmpty()}"

fun hasExplicitQualitySelectionForPlayback(
    playbackKey: String,
    explicitSelectionKeys: Set<String>
): Boolean = playbackKey in explicitSelectionKeys

fun shouldReplacePlaybackSourceForQualityChange(
    reason: QualityChangeReason,
    cdnSelectionChangedUrl: Boolean
): Boolean {
    return reason == QualityChangeReason.INITIAL_AUTO_UPGRADE || cdnSelectionChangedUrl
}

