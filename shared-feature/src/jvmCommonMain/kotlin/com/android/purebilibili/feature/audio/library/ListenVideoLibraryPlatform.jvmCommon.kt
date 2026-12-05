package com.android.purebilibili.feature.audio.library

import com.android.purebilibili.data.model.response.FavFolder
import com.android.purebilibili.data.model.response.FavoriteResourceData
import com.android.purebilibili.data.repository.FavoriteRepository
import com.android.purebilibili.feature.list.isFavoriteRiskControlError

private const val LISTEN_VIDEO_PLATFORM_PAGE_SIZE = 20

class BilibiliListenVideoLibraryDataSource : ListenVideoLibraryDataSource {
    override suspend fun ownedFolders(mid: Long): Result<List<FavFolder>> {
        return FavoriteRepository.getFavFolders(mid)
    }

    override suspend fun collectedFolders(
        mid: Long,
        page: Int,
    ): Result<ListenVideoCollectedFoldersPage> {
        return FavoriteRepository.getCollectedFavFolders(
            mid = mid,
            pn = page,
            ps = LISTEN_VIDEO_PLATFORM_PAGE_SIZE,
            platform = "web",
        ).map { result ->
            ListenVideoCollectedFoldersPage(
                folders = result.folders,
                hasMore = if (result.totalCount > 0) {
                    page * LISTEN_VIDEO_PLATFORM_PAGE_SIZE < result.totalCount
                } else {
                    result.folders.size >= LISTEN_VIDEO_PLATFORM_PAGE_SIZE
                },
            )
        }
    }

    override suspend fun folderPage(
        mediaId: Long,
        page: Int,
    ): Result<FavoriteResourceData> {
        return FavoriteRepository.getFavoriteList(
            mediaId = mediaId,
            pn = page,
            ps = LISTEN_VIDEO_PLATFORM_PAGE_SIZE,
        )
    }

    override suspend fun albumPage(
        seasonId: Long,
        page: Int,
    ): Result<FavoriteResourceData> {
        return FavoriteRepository.getFavoriteSeasonList(seasonId = seasonId, pn = page)
    }
}

internal actual fun createDefaultListenVideoLibraryDataSource(): ListenVideoLibraryDataSource =
    BilibiliListenVideoLibraryDataSource()

internal actual fun isListenVideoRiskControlError(throwable: Throwable): Boolean =
    isFavoriteRiskControlError(throwable)
