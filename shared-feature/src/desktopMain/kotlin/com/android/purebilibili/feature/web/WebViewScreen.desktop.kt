package com.android.purebilibili.feature.web

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.platform.ExternalWebPresenter
import com.android.purebilibili.core.platform.LocalPlatformContext
import com.android.purebilibili.core.platform.PlatformToastBridge
import com.android.purebilibili.core.platform.WebPresentationRequest
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppScaffold
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppTopBar
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.components.AppButton
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppOutlinedButton
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.rememberAppBackIcon
import com.android.purebilibili.core.util.BilibiliNavigationTarget
import com.android.purebilibili.core.util.BilibiliNavigationTargetParser

@OptIn(ExperimentalMaterial3Api::class)
@Composable
actual fun WebViewScreen(
    url: String,
    title: String?,
    onBack: () -> Unit,
    mobileUserAgent: Boolean,
    onVideoClick: ((bvid: String) -> Unit)?,
    onSpaceClick: ((mid: Long) -> Unit)?,
    onLiveClick: ((roomId: Long) -> Unit)?,
    onDynamicClick: ((dynamicId: String) -> Unit)?,
    onBangumiClick: ((seasonId: Long, epId: Long, mediaId: Long) -> Unit)?,
    onMusicClick: ((musicId: String) -> Unit)?,
    onMatchClick: ((contestId: Long) -> Unit)?,
    onArticleCollectionClick: ((collectionId: Long) -> Unit)?,
    onNativeLink: ((url: String) -> Unit)?,
    topBarActions: (@Composable RowScope.() -> Unit)?,
) {
    val context = LocalPlatformContext.current
    var launchedOnce by remember(url) { mutableStateOf(false) }

    val handledNative = remember(url) {
        val action = resolveWebViewNavigationAction(urlString = url, hasUserGesture = true)
        if (action is WebViewNavigationAction.DispatchTarget) {
            dispatchDesktopNativeTarget(
                target = action.target,
                onVideoClick = onVideoClick,
                onSpaceClick = onSpaceClick,
                onLiveClick = onLiveClick,
                onDynamicClick = onDynamicClick,
                onBangumiClick = onBangumiClick,
                onMusicClick = onMusicClick,
                onMatchClick = onMatchClick,
                onArticleCollectionClick = onArticleCollectionClick,
                onNativeLink = onNativeLink,
                fallbackUrl = url,
            )
        } else {
            BilibiliNavigationTargetParser.parse(url)?.let { parsed ->
                dispatchDesktopNativeTarget(
                    target = parsed,
                    onVideoClick = onVideoClick,
                    onSpaceClick = onSpaceClick,
                    onLiveClick = onLiveClick,
                    onDynamicClick = onDynamicClick,
                    onBangumiClick = onBangumiClick,
                    onMusicClick = onMusicClick,
                    onMatchClick = onMatchClick,
                    onArticleCollectionClick = onArticleCollectionClick,
                    onNativeLink = onNativeLink,
                    fallbackUrl = url,
                )
            } ?: false
        }
    }

    LaunchedEffect(url, handledNative) {
        if (handledNative) {
            onBack()
            return@LaunchedEffect
        }
        if (!launchedOnce) {
            launchedOnce = true
            syncBilibiliLoginCookies()
            ExternalWebPresenter.open(
                context,
                WebPresentationRequest(
                    url = url.trim(),
                    title = title.orEmpty(),
                    mobileUserAgent = mobileUserAgent,
                    preferEmbedded = true,
                ),
            )
        }
    }

    AppScaffold(
        topBar = {
            AppTopBar(
                title = title?.takeIf { it.isNotBlank() } ?: "外部网页",
                navigationIcon = {
                    AppIconButton(onClick = onBack) {
                        AppIcon(rememberAppBackIcon(), contentDescription = "返回")
                    }
                },
                actions = topBarActions ?: {},
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            AppSurface(
                shape = AppShapes.container(ContainerLevel.Card),
                modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AppIcon(Icons.Outlined.Public, contentDescription = null)
                        AppText(
                            text = title?.takeIf { it.isNotBlank() } ?: "已在系统网页视图打开",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    AppText(
                        text = url,
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText(),
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        AppButton(
                            onClick = {
                                val ok = ExternalWebPresenter.open(
                                    context,
                                    WebPresentationRequest(
                                        url = url.trim(),
                                        title = title.orEmpty(),
                                        mobileUserAgent = mobileUserAgent,
                                        preferEmbedded = true,
                                    ),
                                )
                                if (!ok) PlatformToastBridge.show(context, "未能打开 WebView2 窗口")
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            AppText("WebView2 窗口")
                        }
                        AppOutlinedButton(
                            onClick = {
                                val ok = ExternalWebPresenter.open(
                                    context,
                                    WebPresentationRequest(
                                        url = url.trim(),
                                        title = title.orEmpty(),
                                        mobileUserAgent = mobileUserAgent,
                                        preferEmbedded = false,
                                    ),
                                )
                                if (!ok) PlatformToastBridge.show(context, "没有可打开此链接的浏览器")
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            AppIcon(Icons.Outlined.OpenInBrowser, contentDescription = null)
                            AppText("系统浏览器")
                        }
                    }
                }
            }
        }
    }
}

private fun dispatchDesktopNativeTarget(
    target: BilibiliNavigationTarget,
    onVideoClick: ((bvid: String) -> Unit)?,
    onSpaceClick: ((mid: Long) -> Unit)?,
    onLiveClick: ((roomId: Long) -> Unit)?,
    onDynamicClick: ((dynamicId: String) -> Unit)?,
    onBangumiClick: ((seasonId: Long, epId: Long, mediaId: Long) -> Unit)?,
    onMusicClick: ((musicId: String) -> Unit)?,
    onMatchClick: ((contestId: Long) -> Unit)?,
    onArticleCollectionClick: ((collectionId: Long) -> Unit)?,
    onNativeLink: ((url: String) -> Unit)?,
    fallbackUrl: String,
): Boolean {
    return when (target) {
        is BilibiliNavigationTarget.Video -> if (onVideoClick != null && target.videoId.isNotBlank()) {
            onVideoClick(target.videoId); true
        } else false
        is BilibiliNavigationTarget.Space -> if (onSpaceClick != null) {
            onSpaceClick(target.mid); true
        } else false
        is BilibiliNavigationTarget.Live -> if (onLiveClick != null) {
            onLiveClick(target.roomId); true
        } else false
        is BilibiliNavigationTarget.Dynamic -> if (onDynamicClick != null) {
            onDynamicClick(target.dynamicId); true
        } else false
        is BilibiliNavigationTarget.BangumiSeason -> if (onBangumiClick != null) {
            onBangumiClick(target.seasonId, 0L, target.mediaId); true
        } else false
        is BilibiliNavigationTarget.BangumiEpisode -> if (onBangumiClick != null) {
            onBangumiClick(0L, target.epId, 0L); true
        } else false
        is BilibiliNavigationTarget.Music -> if (onMusicClick != null) {
            onMusicClick(target.musicId); true
        } else false
        is BilibiliNavigationTarget.Match -> if (onMatchClick != null) {
            onMatchClick(target.contestId); true
        } else false
        is BilibiliNavigationTarget.ArticleCollection -> if (onArticleCollectionClick != null) {
            onArticleCollectionClick(target.collectionId); true
        } else false
        else -> {
            if (onNativeLink != null) {
                onNativeLink(fallbackUrl); true
            } else false
        }
    }
}
