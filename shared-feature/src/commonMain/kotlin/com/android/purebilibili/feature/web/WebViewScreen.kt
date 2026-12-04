package com.android.purebilibili.feature.web

import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.material3.ExperimentalMaterial3Api

@OptIn(ExperimentalMaterial3Api::class)
@Composable
expect fun WebViewScreen(
    url: String,
    title: String? = null,
    onBack: () -> Unit,
    mobileUserAgent: Boolean = false,
    onVideoClick: ((bvid: String) -> Unit)? = null,
    onSpaceClick: ((mid: Long) -> Unit)? = null,
    onLiveClick: ((roomId: Long) -> Unit)? = null,
    onDynamicClick: ((dynamicId: String) -> Unit)? = null,
    onBangumiClick: ((seasonId: Long, epId: Long, mediaId: Long) -> Unit)? = null,
    onMusicClick: ((musicId: String) -> Unit)? = null,
    onMatchClick: ((contestId: Long) -> Unit)? = null,
    onArticleCollectionClick: ((collectionId: Long) -> Unit)? = null,
    onNativeLink: ((url: String) -> Unit)? = null,
    topBarActions: (@Composable RowScope.() -> Unit)? = null,
)
