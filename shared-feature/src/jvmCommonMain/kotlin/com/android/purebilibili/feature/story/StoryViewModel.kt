package com.android.purebilibili.feature.story

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.data.repository.StoryRepository
import com.android.purebilibili.data.repository.VideoRepository
import com.android.purebilibili.data.repository.recommendationAccountScope
import com.android.purebilibili.data.repository.videoMetadataAccountScope

/** Owns the Story queue and its cursor; the pager only requests more near the visible tail. */
class StoryViewModel : ViewModel() {
    private val session = StoryFeedSession(
        scope = viewModelScope,
        loadStory = { seed, page -> StoryRepository.getStoryFeed(bvid = seed, displayId = page) },
        loadHome = { page -> VideoRepository.getHomeVideos(idx = page).map(::videoItemsToStoryItems) },
        store = StoryContinuationStore.shared,
        accountKey = { "${videoMetadataAccountScope()}:${recommendationAccountScope()}" },
        filterVerticalItems = { items ->
            val ratio = SettingsManager.getCurrentVerticalVideoRatio()
            filterVerticalStoryItems(
                items = items,
                minVerticalRatio = ratio,
                isVerticalLookup = { bvid, aid ->
                    VideoRepository.isVerticalVideo(bvid = bvid, aid = aid, minVerticalRatio = ratio)
                },
            )
        },
    )

    val uiState = session.state

    fun startFeed(bvid: String = "", onlyVertical: Boolean = false) =
        session.startFeed(bvid = bvid, onlyVertical = onlyVertical)

    fun stopFeed() = session.stopFeed()

    fun refresh() = session.refresh()

    fun loadMoreStories() = session.loadMoreStories()

    fun updateCurrentVideo(bvid: String) = session.updateCurrentVideo(bvid)

    override fun onCleared() {
        session.stopFeed()
        super.onCleared()
    }
}
