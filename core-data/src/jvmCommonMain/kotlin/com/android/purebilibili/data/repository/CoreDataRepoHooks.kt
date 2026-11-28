package com.android.purebilibili.data.repository

import com.android.purebilibili.data.model.response.DynamicItem
import com.android.purebilibili.data.model.response.PlayUrlData
import kotlin.concurrent.Volatile

/**
 * Decouples `:core-data` repositories (`AudioRepository`, `StoryRepository`, `TopicRepository`)
 * from `VideoRepository` / `DynamicCommentPreviewRepository` until those feature-coupled repos migrate.
 */
object CoreDataRepoHooks {
    @Volatile
    var playUrlDataProvider: (suspend (bvid: String, cid: Long, qn: Int) -> PlayUrlData?)? = null

    @Volatile
    var dynamicCommentPreviewEnricher: (suspend (List<DynamicItem>) -> List<DynamicItem>)? = null
}
