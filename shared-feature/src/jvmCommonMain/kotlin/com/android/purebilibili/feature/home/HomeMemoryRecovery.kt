package com.android.purebilibili.feature.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.Density
import com.android.purebilibili.data.model.response.VideoItem
import com.android.purebilibili.data.repository.HomeStartupFeedKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.serialization.Serializable

@Serializable
data class HomeFeedMemorySnapshot(
    val id: String,
    val category: String,
    val popularSubCategory: String,
    val videos: List<VideoItem>,
    val pageIndex: Int,
    val hasMore: Boolean,
    val recommendRequestIndex: Int,
    val followOffset: String? = null,
    val followBaseline: String? = null,
    val anchor: HomeFeedScrollAnchor? = null,
    val headerOffsetDp: Float = 0f,
    val tabsCollapsed: Boolean = false,
    val recommendationFeedKey: HomeStartupFeedKey? = null,
    val recommendSourceCursors: Map<String, Int> = emptyMap(),
)

fun supportsHomeFeedMemoryRecovery(category: HomeCategory): Boolean =
    category != HomeCategory.LIVE && category != HomeCategory.ANIME

/** 大列表只进入本地持久化与 ViewModel，不进入 Activity 保存的 Bundle。 */
object HomeMemoryRecoveryRuntime {
    private val _pending = MutableStateFlow<Pair<Long, HomeFeedMemorySnapshot>?>(null)
    val pending = _pending.asStateFlow()

    fun install(accountMid: Long, snapshot: HomeFeedMemorySnapshot?) {
        _pending.value = snapshot?.let { accountMid to it }
    }

    fun take(accountMid: Long): HomeFeedMemorySnapshot? {
        val saved = _pending.value
        _pending.value = null
        return saved?.takeIf { it.first == accountMid }?.second
    }
}

fun resolveHomeMemoryAnchorIndex(
    anchor: HomeFeedScrollAnchor,
    videoKeys: List<String>,
    headerItemCount: Int,
    dividerIndex: Int?,
): Int? = resolveHomeOldContentGridItemIndex(
    anchorVideoIndex = videoKeys.indexOf(anchor.key),
    itemCount = videoKeys.size,
    dividerIndex = dividerIndex,
    headerItemCount = headerItemCount,
)

/** 版式变化后只恢复内容身份，不把旧卡片的像素偏移套到新尺寸上。 */
fun resolveHomeMemoryScrollOffsetPx(
    anchor: HomeFeedScrollAnchor,
    regularLayout: Boolean,
    viewportWidthPx: Int,
    columns: Int,
    density: Density,
): Int = if (anchor.regularLayout == regularLayout && anchor.viewportWidthPx == viewportWidthPx &&
    anchor.columns == columns && anchor.density == density.density && anchor.fontScale == density.fontScale
) {
    with(density) { androidx.compose.ui.unit.Dp(anchor.scrollOffsetDp).roundToPx() }
} else 0