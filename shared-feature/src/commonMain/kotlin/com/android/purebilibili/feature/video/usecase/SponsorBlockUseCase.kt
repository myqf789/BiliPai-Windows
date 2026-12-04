// File: feature/video/usecase/SponsorBlockUseCase.kt
package com.android.purebilibili.feature.video.usecase

import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.PlatformLog
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.data.model.response.SponsorSegment
import com.android.purebilibili.data.repository.SponsorBlockRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first

/**
 * SponsorBlock UseCase
 *
 * Handles SponsorBlock logic:
 * - Load sponsor segments
 * - Check current playback position for segments
 * - Execute auto-skip or show skip button
 *
 * Requirement Reference: AC1.5 - SponsorBlock handled by independent UseCase
 */
class SponsorBlockUseCase {

    companion object {
        private const val TAG = "SponsorBlockUseCase"
    }

    private val _segments = MutableStateFlow<List<SponsorSegment>>(emptyList())
    val segments: StateFlow<List<SponsorSegment>> = _segments.asStateFlow()

    private val _currentSegment = MutableStateFlow<SponsorSegment?>(null)
    val currentSegment: StateFlow<SponsorSegment?> = _currentSegment.asStateFlow()

    private val _showSkipButton = MutableStateFlow(false)
    val showSkipButton: StateFlow<Boolean> = _showSkipButton.asStateFlow()

    private val skippedSegmentIds = mutableSetOf<String>()

    /** Load sponsor segments for a video. */
    suspend fun loadSegments(bvid: String) {
        try {
            val loadedSegments = SponsorBlockRepository.getSegments(bvid)
            _segments.value = loadedSegments
            skippedSegmentIds.clear()
            PlatformLog.d(TAG, "Loaded ${loadedSegments.size} segments for $bvid")
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            PlatformLog.w(TAG, "Load failed: ${e.message}")
            _segments.value = emptyList()
        }
    }

    /** Check current playback position for sponsor segments and decide whether to skip. */
    suspend fun checkAndSkip(
        context: PlatformContext,
        currentPositionMs: Long,
        onSeek: (Long) -> Unit,
    ): SkipResult {
        val segmentList = _segments.value
        if (segmentList.isEmpty()) return SkipResult.NO_SEGMENT

        val segment = SponsorBlockRepository.findSegmentAtPosition(segmentList, currentPositionMs)

        if (segment != null && segment.UUID !in skippedSegmentIds) {
            _currentSegment.value = segment

            val autoSkip = SettingsManager.getSponsorBlockAutoSkip(context).first()

            if (autoSkip) {
                onSeek(segment.endTimeMs)
                skippedSegmentIds.add(segment.UUID)
                _currentSegment.value = null
                _showSkipButton.value = false
                PlatformLog.d(TAG, "Auto-skipped: ${segment.categoryName}")
                return SkipResult.SKIPPED
            } else {
                _showSkipButton.value = true
                return SkipResult.SHOW_BUTTON
            }
        } else if (segment == null) {
            _currentSegment.value = null
            _showSkipButton.value = false
        }

        return SkipResult.NO_SEGMENT
    }

    /** Manually skip current sponsor segment. */
    fun skipCurrent(onSeek: (Long) -> Unit): SponsorSegment? {
        val segment = _currentSegment.value ?: return null

        onSeek(segment.endTimeMs)
        skippedSegmentIds.add(segment.UUID)
        _currentSegment.value = null
        _showSkipButton.value = false

        PlatformLog.d(TAG, "Manual skip: ${segment.categoryName}")
        return segment
    }

    /** Dismiss current sponsor segment (do not skip). */
    fun dismiss() {
        _currentSegment.value?.let {
            skippedSegmentIds.add(it.UUID)
        }
        _currentSegment.value = null
        _showSkipButton.value = false
    }

    /** Reset all state (call when switching videos). */
    fun reset() {
        _segments.value = emptyList()
        _currentSegment.value = null
        _showSkipButton.value = false
        skippedSegmentIds.clear()
    }
}

enum class SkipResult {
    NO_SEGMENT,
    SHOW_BUTTON,
    SKIPPED,
}
