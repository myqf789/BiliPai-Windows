package com.android.purebilibili.feature.video.viewmodel

import com.android.purebilibili.core.store.AccountSessionIdentity
import com.android.purebilibili.data.model.response.FavFolder
import com.android.purebilibili.data.model.response.ReplyItem
import com.android.purebilibili.feature.video.playback.policy.OnlineCountMediaKey
import com.android.purebilibili.feature.video.playback.policy.VideoUiWorkConsumer
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/**
 * Multiplatform contract for [VideoPlaybackViewModel]:
 * - `androidMain`: `actual class VideoPlaybackViewModel(application: Application) : AndroidViewModel(application)`
 * - `desktopMain`: `actual class VideoPlaybackViewModel() : ViewModel()` backed by `VideoPlaybackUseCase` & `BiliPlayerEngine`
 */
expect class VideoPlaybackViewModel {
    class CommentSentEvent(
        aid: Long,
        account: AccountSessionIdentity,
        reply: ReplyItem?,
    ) {
        val aid: Long
        val account: AccountSessionIdentity
        val reply: ReplyItem?
    }

    val uiState: StateFlow<VideoPlaybackUiState>
    val commentSentEvent: Flow<CommentSentEvent>

    val favoriteFolderDialogVisible: StateFlow<Boolean>
    val favoriteFolders: StateFlow<List<FavFolder>>
    val isFavoriteFoldersLoading: StateFlow<Boolean>
    val favoriteSelectedFolderIds: StateFlow<Set<Long>>
    val isSavingFavoriteFolders: StateFlow<Boolean>

    fun dismissFavoriteFolderDialog()
    fun toggleFavoriteFolderSelection(folderId: Long)
    fun toggleFavoriteFolderSelection(folder: FavFolder)
    fun saveFavoriteFolderSelection()
    fun createFavoriteFolder(title: String, intro: String = "", isPrivate: Boolean = false)

    fun setOnlineCountConsumer(owner: Any, media: OnlineCountMediaKey?)
    fun setVideoUiWorkConsumer(owner: Any, consumer: VideoUiWorkConsumer?)
}
