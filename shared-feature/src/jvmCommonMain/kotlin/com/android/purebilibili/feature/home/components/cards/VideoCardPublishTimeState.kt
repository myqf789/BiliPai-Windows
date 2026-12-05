package com.android.purebilibili.feature.home.components.cards

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.ui.components.LocalPageImageLoadingAllowed
import com.android.purebilibili.core.ui.rememberVisualWorkActive
import com.android.purebilibili.data.model.response.VideoItem
import com.android.purebilibili.feature.home.homeAccountIdentityFlow
import com.android.purebilibili.feature.home.homeCachedDetailPubdate
import com.android.purebilibili.feature.home.homeFetchDetailPubdate
import com.android.purebilibili.feature.video.ui.section.resolveCompactPublishTimeRowText
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

private val publishTimeRequests = Semaphore(2)

fun VideoItem.canFetchVideoCardPublishTime(): Boolean =
    contentType.isBlank() || contentType == "av"

@Composable
actual fun rememberVideoCardPublishTimeText(
    video: VideoItem,
    enabled: Boolean,
    isVisibleInWindow: Boolean,
): String {
    if (!enabled) return ""
    if (video.pubdate > 0L) return resolveCompactPublishTimeRowText(video.pubdate)
    return rememberMissingVideoCardPublishTimeText(video, isVisibleInWindow)
}

@Composable
private fun rememberMissingVideoCardPublishTimeText(
    video: VideoItem,
    isVisibleInWindow: Boolean,
): String {
    val accountIdentity by homeAccountIdentityFlow().collectAsStateWithLifecycle()
    var fetchedPubdate by remember(video.bvid, video.aid, accountIdentity) { mutableLongStateOf(0L) }
    var attempted by remember(video.bvid, video.aid, accountIdentity) { mutableStateOf(false) }
    val cachedPubdate = homeCachedDetailPubdate(video.bvid, video.aid)
    val pubdate = cachedPubdate.takeIf { it > 0L } ?: fetchedPubdate
    val pageAllowsWork = LocalPageImageLoadingAllowed.current
    val visualWorkActive = rememberVisualWorkActive()
    val workAllowed = video.canFetchVideoCardPublishTime() && isVisibleInWindow &&
        pageAllowsWork && visualWorkActive && LocalHomeCardAuxiliaryWorkAllowed.current

    LaunchedEffect(video.bvid, video.aid, accountIdentity, pubdate, workAllowed) {
        if (!workAllowed || pubdate > 0L || attempted) return@LaunchedEffect
        delay(150)
        val result = publishTimeRequests.withPermit {
            homeFetchDetailPubdate(video.bvid, video.aid)
        }
        fetchedPubdate = result ?: 0L
        attempted = true
    }
    return resolveCompactPublishTimeRowText(pubdate)
}
