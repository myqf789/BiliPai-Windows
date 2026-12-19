package com.android.purebilibili.desktop.shell

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.android.purebilibili.core.network.NetworkModule
import com.android.purebilibili.core.platform.AppRuntimeContext
import com.android.purebilibili.core.platform.LocalPlatformContext
import com.android.purebilibili.core.platform.PlatformToastBridge
import com.android.purebilibili.core.player.DefaultPlaybackHeaders
import com.android.purebilibili.core.player.PlaybackMediaSource
import com.android.purebilibili.core.plugin.skin.LocalUiSkinState
import com.android.purebilibili.core.store.HomeTopTabSettings
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.core.theme.rememberThemeAtmosphereSpec
import com.android.purebilibili.core.theme.themeAtmosphereBackground
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.AppThemeConfig
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import com.android.purebilibili.core.ui.LocalMainHazeState
import com.android.purebilibili.core.ui.LocalSystemReduceMotion
import com.android.purebilibili.core.ui.components.AppButton
import com.android.purebilibili.core.ui.components.AppCard
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.util.BilibiliNavigationTarget
import com.android.purebilibili.core.util.BilibiliNavigationTargetParser
import com.android.purebilibili.data.model.response.AicuCategory
import com.android.purebilibili.data.model.response.BangumiDetail
import com.android.purebilibili.data.model.response.BangumiEpisode
import com.android.purebilibili.data.model.response.Owner
import com.android.purebilibili.data.model.response.PlayUrlData
import com.android.purebilibili.data.model.response.RelatedVideo
import com.android.purebilibili.data.model.response.ReplyItem
import com.android.purebilibili.data.model.response.Stat
import com.android.purebilibili.data.model.response.VideoItem
import com.android.purebilibili.data.model.response.ViewInfo
import com.android.purebilibili.data.repository.ActionRepository
import com.android.purebilibili.data.repository.AudioRepository
import com.android.purebilibili.data.repository.BangumiRepository
import com.android.purebilibili.data.repository.CommentRepository
import com.android.purebilibili.data.repository.DanmakuContentRepository
import com.android.purebilibili.data.repository.FavoriteRepository
import com.android.purebilibili.data.repository.LiveRepository
import com.android.purebilibili.data.repository.SessionRepository
import com.android.purebilibili.data.repository.StoryRepository
import com.android.purebilibili.desktop.player.DesktopPlayerHostScreen
import com.android.purebilibili.desktop.player.DesktopPlayerSessionController
import com.android.purebilibili.desktop.power.DesktopPowerController
import com.android.purebilibili.feature.aicu.AicuRoute
import com.android.purebilibili.feature.article.ArticleCollectionScreen
import com.android.purebilibili.feature.article.ArticleDetailScreen
import com.android.purebilibili.feature.audio.bgm.BgmDetailScreen
import com.android.purebilibili.feature.audio.library.resolveListenVideoPlaybackSelection
import com.android.purebilibili.feature.audio.screen.ListenVideoNowPlaying
import com.android.purebilibili.feature.audio.screen.ListenVideoScreen
import com.android.purebilibili.feature.audio.viewmodel.ListenVideoViewModel
import com.android.purebilibili.feature.bangumi.BangumiDetailScreen
import com.android.purebilibili.feature.bangumi.BangumiReviewScreen
import com.android.purebilibili.feature.bangumi.BangumiScreen
import com.android.purebilibili.feature.category.CategoryScreen
import com.android.purebilibili.feature.comment.CommentDetailScreen
import com.android.purebilibili.feature.download.DownloadListScreen
import com.android.purebilibili.feature.download.DownloadManager
import com.android.purebilibili.feature.download.resolveOfflineDownloadPlaybackMediaSource
import com.android.purebilibili.feature.dynamic.DynamicDetailScreen
import com.android.purebilibili.feature.dynamic.DynamicScreen
import com.android.purebilibili.feature.following.FansListScreen
import com.android.purebilibili.feature.following.FollowingListScreen
import com.android.purebilibili.feature.home.HomeHeaderControl
import com.android.purebilibili.feature.home.HomeScreen
import com.android.purebilibili.feature.home.HomeViewModel
import com.android.purebilibili.feature.home.WeeklySeriesScreen
import com.android.purebilibili.feature.home.components.rememberDynamicPublishSkinDecoration
import com.android.purebilibili.feature.home.components.rememberHomeUiSkinDecoration
import com.android.purebilibili.feature.home.subscription.SubscriptionBottomTabScreen
import com.android.purebilibili.feature.list.BaseListViewModel
import com.android.purebilibili.feature.list.CommonListScreen
import com.android.purebilibili.feature.list.FavoriteCollectionRoute
import com.android.purebilibili.feature.list.FavoriteViewModel
import com.android.purebilibili.feature.list.HistoryNavigationKind
import com.android.purebilibili.feature.list.HistoryViewModel
import com.android.purebilibili.feature.list.LikedVideosViewModel
import com.android.purebilibili.feature.list.LikedVideosViewModelFactory
import com.android.purebilibili.feature.list.PersonalRecapScreen
import com.android.purebilibili.feature.list.PersonalRecapUpsScreen
import com.android.purebilibili.feature.list.resolveHistoryNavigationKind
import com.android.purebilibili.feature.list.resolveHistoryPlaybackCid
import com.android.purebilibili.feature.list.resolveHistoryResumePositionMs
import com.android.purebilibili.feature.live.LiveAreaDetailScreen
import com.android.purebilibili.feature.live.LiveAreaScreen
import com.android.purebilibili.feature.live.LiveFollowingScreen
import com.android.purebilibili.feature.live.LiveListScreen
import com.android.purebilibili.feature.live.LiveMatchScreen
import com.android.purebilibili.feature.live.LiveSearchScreen
import com.android.purebilibili.feature.login.LoginScreen
import com.android.purebilibili.feature.matchinfo.MatchInfoScreen
import com.android.purebilibili.feature.message.ChatScreen
import com.android.purebilibili.feature.message.InboxScreen
import com.android.purebilibili.feature.message.MessageCenterDestination
import com.android.purebilibili.feature.message.feed.AtMeScreen
import com.android.purebilibili.feature.message.feed.LikeMeScreen
import com.android.purebilibili.feature.message.feed.ReplyMeScreen
import com.android.purebilibili.feature.message.feed.SystemNoticeScreen
import com.android.purebilibili.feature.onboarding.OnboardingScreen
import com.android.purebilibili.feature.partition.PartitionScreen
import com.android.purebilibili.feature.plugin.js.BiliPaiJsPluginContentScreen
import com.android.purebilibili.feature.plugin.js.ExternalMediaPlayerScreen
import com.android.purebilibili.feature.profile.AccountLedgerScreen
import com.android.purebilibili.feature.profile.ProfileScreen
import com.android.purebilibili.feature.search.SearchScreen
import com.android.purebilibili.feature.search.SearchTrendingScreen
import com.android.purebilibili.feature.search.TopicDetailScreen
import com.android.purebilibili.feature.settings.AnimationSettingsScreen
import com.android.purebilibili.feature.settings.AppearanceSettingsScreen
import com.android.purebilibili.feature.settings.BottomBarSettingsScreen
import com.android.purebilibili.feature.settings.CustomPushSettingsScreen
import com.android.purebilibili.feature.settings.GamepadControlSettingsScreen
import com.android.purebilibili.feature.settings.HomeSettingsScreen
import com.android.purebilibili.feature.settings.IconSettingsScreen
import com.android.purebilibili.feature.settings.KeyboardShortcutsSettingsScreen
import com.android.purebilibili.feature.settings.LoginActivitySettingsScreen
import com.android.purebilibili.feature.settings.MessageNotificationSettingsScreen
import com.android.purebilibili.feature.settings.OpenSourceLicensesScreen
import com.android.purebilibili.feature.settings.PerformanceHistoryScreen
import com.android.purebilibili.feature.settings.PermissionSettingsScreen
import com.android.purebilibili.feature.settings.PlaybackSettingsScreen
import com.android.purebilibili.feature.settings.PluginCenterDetailScreen
import com.android.purebilibili.feature.settings.PluginsScreen
import com.android.purebilibili.feature.settings.ProcessMemoryScreen
import com.android.purebilibili.feature.settings.SettingsScreen
import com.android.purebilibili.feature.settings.SettingsViewModel
import com.android.purebilibili.feature.settings.SpacePrivacySettingsScreen
import com.android.purebilibili.feature.settings.TipsSettingsScreen
import com.android.purebilibili.feature.settings.isSettingsSubtreeRoute
import com.android.purebilibili.feature.settings.resolveSettingsCategoryNavKey
import com.android.purebilibili.feature.settings.resolveSettingsSearchNavigation
import com.android.purebilibili.feature.settings.screen.ContentFilterHistoryScreen
import com.android.purebilibili.feature.settings.screen.SettingsCategoryScreen
import com.android.purebilibili.feature.settings.screen.SettingsSearchScreen
import com.android.purebilibili.feature.settings.screen.SettingsTabletNavEntryShell
import com.android.purebilibili.feature.settings.screen.SkinCatalogScreen
import com.android.purebilibili.feature.settings.share.SettingsShareScreen
import com.android.purebilibili.feature.settings.webdav.WebDavBackupScreen
import com.android.purebilibili.feature.space.SpaceAccountPage
import com.android.purebilibili.feature.space.SpaceMemberGuardScreen
import com.android.purebilibili.feature.space.SpaceScreen
import com.android.purebilibili.feature.space.SpaceUpowerRankScreen
import com.android.purebilibili.feature.space.SpaceWebVideosScreen
import com.android.purebilibili.feature.video.player.ExternalPlaylistSource
import com.android.purebilibili.feature.video.player.PlayMode
import com.android.purebilibili.feature.video.player.PlaylistItem
import com.android.purebilibili.feature.video.player.PlaylistManager
import com.android.purebilibili.feature.video.viewmodel.VideoPlaybackUiState
import com.android.purebilibili.feature.video.viewmodel.VideoPlaybackViewModel
import com.android.purebilibili.feature.watchlater.WatchLaterScreen
import com.android.purebilibili.feature.web.WebViewScreen
import com.android.purebilibili.navigation3.BiliPaiNavKey
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

internal fun isDesktopPlayerRoute(key: BiliPaiNavKey): Boolean = when (key) {
    is BiliPaiNavKey.VideoDetail,
    is BiliPaiNavKey.BangumiPlayer,
    is BiliPaiNavKey.Live,
    is BiliPaiNavKey.OfflineVideoPlayer,
    is BiliPaiNavKey.AudioMode,
    is BiliPaiNavKey.Story,
    is BiliPaiNavKey.MusicDetail,
    is BiliPaiNavKey.NativeMusic -> true
    else -> false
}

internal fun mapBilibiliTargetToNavKey(target: BilibiliNavigationTarget): BiliPaiNavKey = when (target) {
    is BilibiliNavigationTarget.Video -> BiliPaiNavKey.VideoDetail(
        bvid = target.videoId,
        cid = target.cid,
        commentRootRpid = target.commentRootRpid,
        commentTargetRpid = target.commentTargetRpid,
        linkStartPositionMs = target.startPositionMs,
    )
    is BilibiliNavigationTarget.Dynamic -> BiliPaiNavKey.DynamicDetail(
        dynamicId = target.dynamicId,
        commentRootRpid = target.commentRootRpid,
        commentTargetRpid = target.commentTargetRpid,
        openComments = target.openComments,
    )
    is BilibiliNavigationTarget.CommentDetail -> BiliPaiNavKey.CommentDetail(
        oid = target.oid,
        rootId = target.rootReplyId,
        targetId = target.targetReplyId,
        type = target.businessId,
        enterUri = target.enterUri,
    )
    is BilibiliNavigationTarget.Search -> BiliPaiNavKey.Search(keyword = target.keyword)
    is BilibiliNavigationTarget.Space -> BiliPaiNavKey.Space(mid = target.mid)
    is BilibiliNavigationTarget.Live -> BiliPaiNavKey.Live(roomId = target.roomId.toString())
    is BilibiliNavigationTarget.BangumiSeason -> BiliPaiNavKey.BangumiDetail(
        seasonId = target.seasonId,
        mediaId = target.mediaId,
    )
    is BilibiliNavigationTarget.BangumiEpisode -> BiliPaiNavKey.BangumiDetail(
        seasonId = 0L,
        epId = target.epId,
    )
    is BilibiliNavigationTarget.Music -> BiliPaiNavKey.BgmDetail(musicId = target.musicId)
    is BilibiliNavigationTarget.Article -> BiliPaiNavKey.ArticleDetail(
        articleId = target.articleId,
        commentRootRpid = target.commentRootRpid,
        commentTargetRpid = target.commentTargetRpid,
    )
    is BilibiliNavigationTarget.ArticleCollection -> BiliPaiNavKey.ArticleCollection(collectionId = target.collectionId)
    is BilibiliNavigationTarget.Topic -> BiliPaiNavKey.TopicDetail(topicId = target.topicId)
    is BilibiliNavigationTarget.FavoriteFolder -> BiliPaiNavKey.SeasonSeriesDetail(
        type = "favorite",
        id = target.mediaId,
        mid = target.ownerMid,
    )
    is BilibiliNavigationTarget.Match -> BiliPaiNavKey.MatchInfo(cid = target.contestId)
    is BilibiliNavigationTarget.PopularFeed -> BiliPaiNavKey.WeeklySeries(number = target.weeklyNumber)
}

internal fun openBilibiliLinkOnDesktop(
    url: String,
    onNavigate: (BiliPaiNavKey) -> Unit,
    title: String = "",
): Boolean {
    val parsed = BilibiliNavigationTargetParser.parse(url)
    if (parsed != null) {
        onNavigate(mapBilibiliTargetToNavKey(parsed))
        return true
    }
    if (url.isNotBlank()) {
        onNavigate(BiliPaiNavKey.Web(url = url, title = title))
        return true
    }
    return false
}

@Composable
internal fun DesktopFeatureRouteHost(
    currentKey: BiliPaiNavKey,
    controller: DesktopPlayerSessionController,
    powerController: DesktopPowerController,
    layoutSpec: DesktopAdaptiveLayoutSpec,
    pipActive: Boolean,
    narrowPaneTab: DesktopNarrowPaneTab,
    onNarrowPaneTabChange: (DesktopNarrowPaneTab) -> Unit,
    dualPaneSideTab: DesktopDualPaneSideTab,
    onDualPaneSideTabChange: (DesktopDualPaneSideTab) -> Unit,
    onRestoreFromPiP: () -> Unit,
    onRequestFullscreenToggle: (Boolean) -> Unit,
    onNavigate: (BiliPaiNavKey) -> Unit,
    onReplaceTop: (BiliPaiNavKey) -> Unit,
    onBack: () -> Unit,
    appThemeConfig: AppThemeConfig = LocalAppThemeConfig.current,
) {
    val animationsEnabled = appThemeConfig.uiEntranceAnimationEnabled &&
        !LocalSystemReduceMotion.current

    AnimatedContent(
        targetState = currentKey,
        transitionSpec = {
            if (
                !animationsEnabled ||
                isDesktopPlayerRoute(targetState) ||
                isDesktopPlayerRoute(initialState)
            ) {
                EnterTransition.None togetherWith ExitTransition.None
            } else {
                (fadeIn(animationSpec = tween(180)) +
                    slideInHorizontally(animationSpec = tween(220)) { it / 16 }) togetherWith
                    fadeOut(animationSpec = tween(140))
            }
        },
        label = "desktopRouteContent",
    ) { routeKey ->
        if (isDesktopPlayerRoute(routeKey)) {
            DesktopPlayerRouteWorkspace(
                key = routeKey,
                controller = controller,
                powerController = powerController,
                layoutSpec = layoutSpec,
                pipActive = pipActive,
                narrowPaneTab = narrowPaneTab,
                onNarrowPaneTabChange = onNarrowPaneTabChange,
                dualPaneSideTab = dualPaneSideTab,
                onDualPaneSideTabChange = onDualPaneSideTabChange,
                onRestoreFromPiP = onRestoreFromPiP,
                onRequestFullscreenToggle = onRequestFullscreenToggle,
                onNavigate = onNavigate,
                onBack = onBack,
            )
        } else {
            DesktopNonPlayerRouteContent(
                currentKey = routeKey,
                controller = controller,
                layoutSpec = layoutSpec,
                onNavigate = onNavigate,
                onReplaceTop = onReplaceTop,
                onBack = onBack,
            )
        }
    }
}

@Composable
private fun DesktopNonPlayerRouteContent(
    currentKey: BiliPaiNavKey,
    controller: DesktopPlayerSessionController,
    layoutSpec: DesktopAdaptiveLayoutSpec,
    onNavigate: (BiliPaiNavKey) -> Unit,
    onReplaceTop: (BiliPaiNavKey) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalPlatformContext.current
    val scope = rememberCoroutineScope()
    val homeViewModel: HomeViewModel = viewModel()
    val settingsViewModel: SettingsViewModel = viewModel()
    val mainHazeState = LocalMainHazeState.current
    val homeTopTabSettings by remember(context) {
        SettingsManager.getHomeTopTabSettings(context)
    }.collectAsStateWithLifecycle(initialValue = HomeTopTabSettings())

    val content: @Composable () -> Unit = {
        when (currentKey) {
            is BiliPaiNavKey.MainHost,
            is BiliPaiNavKey.Home -> {
                HomeScreen(
                    viewModel = homeViewModel,
                    homeTopTabSettings = homeTopTabSettings,
                    onVideoClick = { request ->
                        onNavigate(
                            BiliPaiNavKey.VideoDetail(
                                bvid = request.bvid,
                                cid = request.cid,
                                coverUrl = request.coverUrl,
                                initialVertical = request.isVerticalVideo,
                                title = request.title,
                            )
                        )
                    },
                    onCompanionVideoClick = { request ->
                        onNavigate(
                            BiliPaiNavKey.VideoDetail(
                                bvid = request.bvid,
                                cid = request.cid,
                                coverUrl = request.coverUrl,
                                initialVertical = request.isVerticalVideo,
                                title = request.title,
                            )
                        )
                    },
                    onProfileClick = { onNavigate(BiliPaiNavKey.Profile) },
                    onDrawerProfileClick = { _ -> onNavigate(BiliPaiNavKey.Profile) },
                    onLogout = {
                        scope.launch {
                            SessionRepository.signOut(context)
                            homeViewModel.refresh()
                        }
                    },
                    onSettingsClick = { onNavigate(BiliPaiNavKey.Settings) },
                    headerReturn = null,
                    onHeaderNavigate = { target, control, _ ->
                        when (control) {
                            HomeHeaderControl.AVATAR -> onNavigate(
                                if (TokenManager.midCache != null) BiliPaiNavKey.Profile else BiliPaiNavKey.Login
                            )
                            HomeHeaderControl.SEARCH -> onNavigate(BiliPaiNavKey.Search())
                            HomeHeaderControl.END_ACTION -> onNavigate(target)
                        }
                    },
                    onWeeklySeriesClick = { onNavigate(BiliPaiNavKey.WeeklySeries()) },
                    onPluginsClick = { onNavigate(BiliPaiNavKey.PluginsSettings()) },
                    onDynamicClick = { onNavigate(BiliPaiNavKey.Dynamic) },
                    onHistoryClick = { onNavigate(BiliPaiNavKey.History) },
                    onPartitionClick = { onNavigate(BiliPaiNavKey.Partition) },
                    onPartitionVideoClick = { video ->
                        onNavigate(
                            BiliPaiNavKey.VideoDetail(
                                bvid = video.bvid,
                                cid = video.cid,
                                coverUrl = video.pic,
                                title = video.title,
                            )
                        )
                    },
                    onLiveClick = { roomId, title, uname ->
                        onNavigate(BiliPaiNavKey.Live(roomId = roomId.toString(), title = title, uname = uname))
                    },
                    onBangumiClick = { initialType ->
                        onNavigate(BiliPaiNavKey.Bangumi(initialType = initialType))
                    },
                    onCategoryClick = { tid, name ->
                        onNavigate(BiliPaiNavKey.Category(tid = tid, name = name))
                    },
                    onFavoriteClick = { onNavigate(BiliPaiNavKey.Favorite) },
                    onLikedVideosClick = { onNavigate(BiliPaiNavKey.LikedVideos()) },
                    onLiveListClick = { onNavigate(BiliPaiNavKey.LiveList) },
                    onLiveSearchClick = { onNavigate(BiliPaiNavKey.LiveSearch) },
                    onLiveMatchClick = { onNavigate(BiliPaiNavKey.LiveMatch) },
                    onLiveAreaClick = { onNavigate(BiliPaiNavKey.LiveArea) },
                    onLiveFollowingClick = { onNavigate(BiliPaiNavKey.LiveFollowing) },
                    onLiveAreaDetailClick = { parentAreaId, areaId, title ->
                        onNavigate(BiliPaiNavKey.LiveAreaDetail(parentAreaId = parentAreaId, areaId = areaId, title = title))
                    },
                    onBangumiSeasonClick = { seasonId ->
                        onNavigate(BiliPaiNavKey.BangumiDetail(seasonId = seasonId))
                    },
                    onBangumiEpisodeClick = { seasonId, epId ->
                        onNavigate(BiliPaiNavKey.BangumiDetail(seasonId = seasonId, epId = epId))
                    },
                    onWatchLaterClick = { onNavigate(BiliPaiNavKey.WatchLater) },
                    onDownloadClick = { onNavigate(BiliPaiNavKey.DownloadList) },
                    onInboxClick = { onNavigate(BiliPaiNavKey.Inbox) },
                    onStoryClick = { onNavigate(BiliPaiNavKey.Story()) },
                    onSpaceClick = { mid -> onNavigate(BiliPaiNavKey.Space(mid = mid)) },
                    globalHazeState = mainHazeState,
                )
            }

            is BiliPaiNavKey.Dynamic -> {
                val publishSkinDecoration = rememberDynamicPublishSkinDecoration(LocalUiSkinState.current)
                DynamicScreen(
                    onVideoClick = { bvid -> onNavigate(BiliPaiNavKey.VideoDetail(bvid = bvid)) },
                    onBangumiClick = { seasonId, epId ->
                        if (epId > 0L) {
                            onNavigate(BiliPaiNavKey.BangumiPlayer(seasonId = seasonId, epId = epId))
                        } else {
                            onNavigate(BiliPaiNavKey.BangumiDetail(seasonId = seasonId, epId = epId))
                        }
                    },
                    onArticleClick = { articleId, title ->
                        onNavigate(BiliPaiNavKey.ArticleDetail(articleId = articleId, title = title))
                    },
                    onDynamicDetailClick = { dynamicId ->
                        onNavigate(BiliPaiNavKey.DynamicDetail(dynamicId = dynamicId))
                    },
                    onUserClick = { mid -> onNavigate(BiliPaiNavKey.Space(mid = mid)) },
                    onTopicClick = { topicId -> onNavigate(BiliPaiNavKey.TopicDetail(topicId = topicId)) },
                    onTopicKeywordClick = { keyword -> onNavigate(BiliPaiNavKey.Search(keyword = keyword)) },
                    onLiveClick = { roomId, title, uname ->
                        onNavigate(BiliPaiNavKey.Live(roomId = roomId.toString(), title = title, uname = uname))
                    },
                    onMusicClick = { musicId -> onNavigate(BiliPaiNavKey.MusicDetail(sid = musicId)) },
                    onCollectionClick = { mediaId, ownerMid, title, _ ->
                        if (mediaId > 0L) {
                            onNavigate(BiliPaiNavKey.SeasonSeriesDetail(type = "favorite", id = mediaId, mid = ownerMid, title = title))
                        }
                    },
                    onOpenLink = { url -> openBilibiliLinkOnDesktop(url, onNavigate) },
                    onBack = onBack,
                    onLoginClick = { onNavigate(BiliPaiNavKey.Login) },
                    publishSkinDecoration = publishSkinDecoration,
                    globalHazeState = mainHazeState,
                )
            }

            is BiliPaiNavKey.DynamicDetail -> {
                DynamicDetailScreen(
                    dynamicId = currentKey.dynamicId,
                    openCommentRootRpid = currentKey.commentRootRpid,
                    openCommentTargetRpid = currentKey.commentTargetRpid,
                    openComments = currentKey.openComments,
                    onBack = onBack,
                    onVideoClick = { bvid -> onNavigate(BiliPaiNavKey.VideoDetail(bvid = bvid)) },
                    onBangumiClick = { seasonId, epId ->
                        onNavigate(BiliPaiNavKey.BangumiDetail(seasonId = seasonId, epId = epId))
                    },
                    onUserClick = { mid -> onNavigate(BiliPaiNavKey.Space(mid = mid)) },
                    onTopicClick = { topicId -> onNavigate(BiliPaiNavKey.TopicDetail(topicId = topicId)) },
                    onTopicKeywordClick = { keyword -> onNavigate(BiliPaiNavKey.Search(keyword = keyword)) },
                    onArticleClick = { articleId, title ->
                        onNavigate(BiliPaiNavKey.ArticleDetail(articleId = articleId, title = title))
                    },
                    onLiveClick = { roomId, title, uname ->
                        onNavigate(BiliPaiNavKey.Live(roomId = roomId.toString(), title = title, uname = uname))
                    },
                    onOpenLink = { url -> openBilibiliLinkOnDesktop(url, onNavigate) },
                )
            }

            is BiliPaiNavKey.ListenVideo -> {
                val listenViewModel: ListenVideoViewModel = viewModel()
                val listenState by listenViewModel.uiState.collectAsStateWithLifecycle()
                val playerState by controller.uiState.collectAsState()
                LaunchedEffect(listenViewModel) {
                    listenViewModel.resumeBackgroundLoading()
                }
                val nowPlaying = remember(playerState.bvid, playerState.title) {
                    if (playerState.bvid.isNotBlank()) {
                        ListenVideoNowPlaying(
                            bvid = playerState.bvid,
                            title = playerState.title,
                            artist = "BiliPai 听视频",
                            coverUrl = "",
                        )
                    } else {
                        null
                    }
                }
                ListenVideoScreen(
                    state = listenState,
                    nowPlaying = nowPlaying,
                    onNowPlayingClick = { bvid, _ ->
                        onNavigate(BiliPaiNavKey.AudioMode(sourceBvid = bvid))
                    },
                    onRefresh = { listenViewModel.refresh() },
                    onOpenHistory = { onNavigate(BiliPaiNavKey.History) },
                    onSectionSelected = { listenViewModel.selectSection(it) },
                    onPlaylistSelected = { listenViewModel.openPlaylist(it) },
                    onAlbumSelected = { listenViewModel.openAlbum(it) },
                    onArtistSelected = { listenViewModel.openArtist(it) },
                    onCloseDetail = { listenViewModel.closeDetail() },
                    onRetryDetail = { listenViewModel.retryDetail() },
                    onRetryIndex = { listenViewModel.retryFailedIndex() },
                    onTrackSelected = { tracks, clickedBvid ->
                        val selection = resolveListenVideoPlaybackSelection(tracks = tracks, clickedBvid = clickedBvid)
                        if (selection.items.isNotEmpty() && selection.startIndex >= 0) {
                            PlaylistManager.setExternalPlaylist(
                                items = selection.items,
                                startIndex = selection.startIndex,
                                source = ExternalPlaylistSource.FAVORITE,
                            )
                        }
                        val clicked = tracks.firstOrNull { it.bvid == clickedBvid }
                        onNavigate(
                            BiliPaiNavKey.AudioMode(
                                sourceBvid = clickedBvid,
                                sourceCid = clicked?.cid ?: 0L,
                            )
                        )
                    },
                    onLogin = { onNavigate(BiliPaiNavKey.Login) },
                )
            }

            is BiliPaiNavKey.Search -> {
                val homeUser by homeViewModel.user.collectAsStateWithLifecycle()
                SearchScreen(
                    userFace = homeUser.face,
                    initialKeyword = currentKey.keyword,
                    onBack = onBack,
                    onOpenTrending = { onNavigate(BiliPaiNavKey.SearchTrending) },
                    onNavigateSearchTarget = { target ->
                        onNavigate(mapBilibiliTargetToNavKey(target))
                        true
                    },
                    onOpenSearchLink = { url -> openBilibiliLinkOnDesktop(url, onNavigate) },
                    onVideoClick = { bvid, cid, coverUrl, isVertical ->
                        onNavigate(BiliPaiNavKey.VideoDetail(bvid = bvid, cid = cid, coverUrl = coverUrl, initialVertical = isVertical))
                    },
                    onWebClick = { url, title -> onNavigate(BiliPaiNavKey.Web(url = url, title = title)) },
                    onUpClick = { mid -> onNavigate(BiliPaiNavKey.Space(mid = mid)) },
                    onBangumiClick = { seasonId -> onNavigate(BiliPaiNavKey.BangumiDetail(seasonId = seasonId)) },
                    onLiveClick = { roomId, title, uname ->
                        onNavigate(BiliPaiNavKey.Live(roomId = roomId.toString(), title = title, uname = uname))
                    },
                    onTopicClick = { topicId -> onNavigate(BiliPaiNavKey.TopicDetail(topicId = topicId)) },
                    onArticleClick = { articleId, title ->
                        onNavigate(BiliPaiNavKey.ArticleDetail(articleId = articleId, title = title))
                    },
                    onWatchLaterClick = { onNavigate(BiliPaiNavKey.WatchLater) },
                    onAvatarClick = {
                        onNavigate(if (homeUser.isLogin) BiliPaiNavKey.Profile else BiliPaiNavKey.Login)
                    },
                )
            }

            is BiliPaiNavKey.SearchTrending -> {
                SearchTrendingScreen(
                    onBack = onBack,
                    onKeywordClick = { keyword -> onNavigate(BiliPaiNavKey.Search(keyword = keyword)) },
                )
            }

            is BiliPaiNavKey.TopicDetail -> {
                TopicDetailScreen(
                    topicId = currentKey.topicId,
                    onBack = onBack,
                    onVideoClick = { bvid -> onNavigate(BiliPaiNavKey.VideoDetail(bvid = bvid)) },
                    onBangumiClick = { seasonId, epId ->
                        onNavigate(BiliPaiNavKey.BangumiDetail(seasonId = seasonId, epId = epId))
                    },
                    onUserClick = { mid -> onNavigate(BiliPaiNavKey.Space(mid = mid)) },
                    onTopicClick = { topicId -> onNavigate(BiliPaiNavKey.TopicDetail(topicId = topicId)) },
                    onTopicKeywordClick = { keyword -> onNavigate(BiliPaiNavKey.Search(keyword = keyword)) },
                    onLiveClick = { roomId, title, uname ->
                        onNavigate(BiliPaiNavKey.Live(roomId = roomId.toString(), title = title, uname = uname))
                    },
                    onMusicClick = { sid -> onNavigate(BiliPaiNavKey.MusicDetail(sid = sid)) },
                    onArticleClick = { articleId, title ->
                        onNavigate(BiliPaiNavKey.ArticleDetail(articleId = articleId, title = title))
                    },
                    onDynamicDetailClick = { dynamicId ->
                        onNavigate(BiliPaiNavKey.DynamicDetail(dynamicId = dynamicId))
                    },
                    onMatchClick = { contestId -> onNavigate(BiliPaiNavKey.MatchInfo(cid = contestId)) },
                )
            }

            is BiliPaiNavKey.Space -> {
                SpaceScreen(
                    mid = currentKey.mid,
                    targetBvid = currentKey.targetBvid.ifBlank { null },
                    onBack = onBack,
                    onVideoClick = { bvid, cid, resumeMs ->
                        onNavigate(BiliPaiNavKey.VideoDetail(bvid = bvid, cid = cid, resumePositionMs = resumeMs))
                    },
                    onCommentLinkClick = { url -> openBilibiliLinkOnDesktop(url, onNavigate) },
                    onAudioClick = { sid -> onNavigate(BiliPaiNavKey.MusicDetail(sid = sid)) },
                    onBangumiClick = { seasonId -> onNavigate(BiliPaiNavKey.BangumiDetail(seasonId = seasonId)) },
                    onCheeseClick = { seasonId ->
                        onNavigate(BiliPaiNavKey.BangumiPlayer(seasonId = seasonId, epId = 0L, isCourse = true))
                    },
                    onWebClick = { url, title -> onNavigate(BiliPaiNavKey.Web(url = url, title = title)) },
                    onWebVideosClick = { name, type, id ->
                        onNavigate(BiliPaiNavKey.SpaceWebVideos(currentKey.mid, name, type, id))
                    },
                    onLiveClick = { roomId, title, uname ->
                        onNavigate(BiliPaiNavKey.Live(roomId = roomId.toString(), title = title, uname = uname))
                    },
                    onUserClick = { mid -> onNavigate(BiliPaiNavKey.Space(mid = mid)) },
                    onDynamicDetailClick = { dynamicId -> onNavigate(BiliPaiNavKey.DynamicDetail(dynamicId = dynamicId)) },
                    onTopicClick = { topicId -> onNavigate(BiliPaiNavKey.TopicDetail(topicId = topicId)) },
                    onTopicKeywordClick = { keyword -> onNavigate(BiliPaiNavKey.Search(keyword = keyword)) },
                    onArticleCollectionClick = { id, title ->
                        onNavigate(BiliPaiNavKey.ArticleCollection(collectionId = id, title = title))
                    },
                    onArticleClick = { id, title ->
                        onNavigate(BiliPaiNavKey.ArticleDetail(articleId = id, title = title))
                    },
                    onMatchClick = { cid -> onNavigate(BiliPaiNavKey.MatchInfo(cid = cid)) },
                    onFollowingClick = { mid -> onNavigate(BiliPaiNavKey.Following(mid = mid)) },
                    onFansClick = { mid -> onNavigate(BiliPaiNavKey.Following(mid = mid, fans = true)) },
                    onUpowerRankClick = { mid, name, count ->
                        onNavigate(BiliPaiNavKey.UpowerRank(mid = mid, name = name, count = count))
                    },
                    onMemberGuardClick = { mid, name, count ->
                        onNavigate(BiliPaiNavKey.MemberGuard(mid = mid, name = name, count = count))
                    },
                    onMessageClick = { talkerId, name, face ->
                        onNavigate(BiliPaiNavKey.Chat(talkerId = talkerId, sessionType = 1, userName = name, userFace = face))
                    },
                    onAccountPageClick = { page ->
                        onNavigate(
                            when (page) {
                                SpaceAccountPage.EDIT_PROFILE -> BiliPaiNavKey.ProfileAccountEdit
                                SpaceAccountPage.LOGIN_ACTIVITY -> BiliPaiNavKey.LoginActivitySettings
                                SpaceAccountPage.COINS -> BiliPaiNavKey.AccountLedger(com.android.purebilibili.data.model.AccountLedgerKind.COINS)
                                SpaceAccountPage.EXPERIENCE -> BiliPaiNavKey.AccountLedger(com.android.purebilibili.data.model.AccountLedgerKind.EXPERIENCE)
                                SpaceAccountPage.PRIVACY -> BiliPaiNavKey.SpacePrivacySettings
                            }
                        )
                    },
                    onViewAllClick = { type, id, mid, title, ownerName ->
                        when {
                            type.equals("coin", ignoreCase = true) -> onNavigate(BiliPaiNavKey.LikedVideos(mid = mid, ownerName = ownerName, isCoinArchive = true))
                            type.equals("like", ignoreCase = true) || type.equals("liked", ignoreCase = true) -> onNavigate(BiliPaiNavKey.LikedVideos(mid = mid, ownerName = ownerName))
                            else -> onNavigate(BiliPaiNavKey.SeasonSeriesDetail(type = type, id = id, mid = mid, title = title, ownerName = ownerName))
                        }
                    },
                    onLikedVideosClick = { mid, name -> onNavigate(BiliPaiNavKey.LikedVideos(mid = mid, ownerName = name)) },
                )
            }

            is BiliPaiNavKey.Profile,
            is BiliPaiNavKey.ProfileAccountEdit -> {
                val homeUiSkinDecoration = rememberHomeUiSkinDecoration(LocalUiSkinState.current)
                ProfileScreen(
                    initialEditAccount = currentKey is BiliPaiNavKey.ProfileAccountEdit,
                    onBack = onBack,
                    onGoToLogin = { onNavigate(BiliPaiNavKey.Login) },
                    onLogoutSuccess = { homeViewModel.refresh() },
                    onAccountSwitchSuccess = { homeViewModel.refresh() },
                    onSettingsClick = { onNavigate(BiliPaiNavKey.Settings) },
                    onAccountLedgerClick = { kind -> onNavigate(BiliPaiNavKey.AccountLedger(kind)) },
                    onCommentSourceClick = { url -> openBilibiliLinkOnDesktop(url, onNavigate) },
                    onSearchClick = { onNavigate(BiliPaiNavKey.Search()) },
                    onHistoryClick = { onNavigate(BiliPaiNavKey.History) },
                    onPersonalRecapClick = { onNavigate(BiliPaiNavKey.PersonalRecap) },
                    onFavoriteClick = { onNavigate(BiliPaiNavKey.Favorite) },
                    onSubscriptionClick = { onNavigate(BiliPaiNavKey.FavoriteSubscribed) },
                    onFavoriteFolderClick = { mediaId, ownerMid, title ->
                        onNavigate(BiliPaiNavKey.SeasonSeriesDetail(type = "favorite", id = mediaId, mid = ownerMid, title = title))
                    },
                    onFollowingClick = { mid -> onNavigate(BiliPaiNavKey.Following(mid = mid)) },
                    onFansClick = { mid -> onNavigate(BiliPaiNavKey.Following(mid = mid, fans = true)) },
                    onDownloadClick = { onNavigate(BiliPaiNavKey.DownloadList) },
                    onWatchLaterClick = { onNavigate(BiliPaiNavKey.WatchLater) },
                    onInboxClick = { onNavigate(BiliPaiNavKey.Inbox) },
                    onVideoClick = { bvid -> onNavigate(BiliPaiNavKey.VideoDetail(bvid = bvid)) },
                    onBangumiClick = { seasonId, epId ->
                        onNavigate(BiliPaiNavKey.BangumiDetail(seasonId = seasonId, epId = epId))
                    },
                    onBangumiMoreClick = { onNavigate(BiliPaiNavKey.Bangumi(initialType = 1)) },
                    skinBackgroundImagePath = homeUiSkinDecoration?.profileBackgroundImagePath,
                    skinSquaredBackgroundImagePath = homeUiSkinDecoration?.profileSquaredBackgroundImagePath,
                    skinVideoBackgroundPath = homeUiSkinDecoration?.profileVideoBackgroundPath,
                    skinVideoPlayMode = homeUiSkinDecoration?.profileVideoPlayMode,
                )
            }

            is BiliPaiNavKey.WeeklySeries -> {
                WeeklySeriesScreen(
                    initialNumber = currentKey.number,
                    onBack = onBack,
                    onVideoClick = { video, videos ->
                        PlaylistManager.setExternalPlaylist(
                            items = videos.map { item ->
                                PlaylistItem(
                                    bvid = item.bvid,
                                    cid = item.cid,
                                    title = item.title,
                                    cover = item.pic,
                                    owner = item.owner.name,
                                    ownerFace = item.owner.face,
                                    duration = item.duration.toLong(),
                                )
                            },
                            startIndex = videos.indexOfFirst { it.bvid == video.bvid }.coerceAtLeast(0),
                        )
                        PlaylistManager.setPlayMode(PlayMode.SEQUENTIAL)
                        onNavigate(
                            BiliPaiNavKey.VideoDetail(
                                bvid = video.bvid,
                                cid = video.cid,
                                coverUrl = video.pic,
                                title = video.title,
                            )
                        )
                    },
                )
            }

            is BiliPaiNavKey.AccountLedger -> {
                AccountLedgerScreen(
                    initialKind = currentKey.kind,
                    onBack = onBack,
                )
            }

            is BiliPaiNavKey.AicuQuery -> {
                AicuRoute(
                    uid = currentKey.uid.takeIf { it > 0L },
                    initialCategory = AicuCategory.fromRoute(currentKey.category),
                    onBack = onBack,
                    onOpenTarget = onNavigate,
                    onOpenLink = { url -> openBilibiliLinkOnDesktop(url, onNavigate) },
                )
            }

            BiliPaiNavKey.PersonalRecap -> {
                PersonalRecapScreen(
                    onBack = onBack,
                    onUpClick = { mid -> onNavigate(BiliPaiNavKey.Space(mid = mid)) },
                    onShowAllUps = { window, stats ->
                        onNavigate(
                            BiliPaiNavKey.PersonalRecapUps(
                                window = window,
                                stats = stats.copy(watchTimestampsMs = emptyList()),
                            )
                        )
                    },
                    onVideoClick = { bvid, cid, coverUrl ->
                        onNavigate(BiliPaiNavKey.VideoDetail(bvid = bvid, cid = cid, coverUrl = coverUrl))
                    },
                    onBangumiClick = { seasonId ->
                        onNavigate(BiliPaiNavKey.BangumiDetail(seasonId = seasonId))
                    },
                )
            }

            is BiliPaiNavKey.PersonalRecapUps -> {
                PersonalRecapUpsScreen(
                    window = currentKey.window,
                    stats = currentKey.stats,
                    onBack = onBack,
                    onUpClick = { mid -> onNavigate(BiliPaiNavKey.Space(mid = mid)) },
                )
            }

            is BiliPaiNavKey.Following -> {
                if (currentKey.fans) {
                    FansListScreen(
                        mid = currentKey.mid,
                        onBack = onBack,
                        onUserClick = { mid -> onNavigate(BiliPaiNavKey.Space(mid = mid)) },
                        onFansClick = { mid -> onNavigate(BiliPaiNavKey.Following(mid = mid, fans = true)) },
                    )
                } else {
                    FollowingListScreen(
                        mid = currentKey.mid,
                        onBack = onBack,
                        onUserClick = { mid -> onNavigate(BiliPaiNavKey.Space(mid = mid)) },
                        onFansClick = { mid -> onNavigate(BiliPaiNavKey.Following(mid = mid, fans = true)) },
                    )
                }
            }

            is BiliPaiNavKey.UpowerRank -> {
                SpaceUpowerRankScreen(
                    mid = currentKey.mid,
                    name = currentKey.name,
                    count = currentKey.count,
                    onBack = onBack,
                    onUserClick = { mid -> onNavigate(BiliPaiNavKey.Space(mid = mid)) },
                )
            }

            is BiliPaiNavKey.MemberGuard -> {
                SpaceMemberGuardScreen(
                    mid = currentKey.mid,
                    name = currentKey.name,
                    count = currentKey.count,
                    onBack = onBack,
                    onUserClick = { mid -> onNavigate(BiliPaiNavKey.Space(mid = mid)) },
                )
            }

            is BiliPaiNavKey.SpaceWebVideos -> {
                SpaceWebVideosScreen(
                    mid = currentKey.mid,
                    ownerName = currentKey.ownerName,
                    collectionType = currentKey.collectionType,
                    collectionId = currentKey.collectionId,
                    onBack = onBack,
                    onVideoClick = { video ->
                        onNavigate(
                            BiliPaiNavKey.VideoDetail(
                                bvid = video.bvid,
                                cid = video.cid,
                                coverUrl = video.pic,
                                title = video.title,
                            )
                        )
                    },
                )
            }

            is BiliPaiNavKey.Login -> {
                LoginScreen(
                    onLoginSuccess = {
                        homeViewModel.refresh()
                        onBack()
                    },
                    onClose = onBack,
                )
            }

            is BiliPaiNavKey.Inbox -> {
                InboxScreen(
                    onBack = onBack,
                    paneWidth = layoutSpec.widthDp,
                    onTopItemClick = { dest ->
                        when (dest) {
                            MessageCenterDestination.ReplyMe -> onNavigate(BiliPaiNavKey.ReplyMe)
                            MessageCenterDestination.AtMe -> onNavigate(BiliPaiNavKey.AtMe)
                            MessageCenterDestination.LikeMe -> onNavigate(BiliPaiNavKey.LikeMe)
                            MessageCenterDestination.SystemNotice -> onNavigate(BiliPaiNavKey.SystemNotice)
                        }
                    },
                    onSessionClick = { talkerId, sessionType, userName ->
                        onNavigate(BiliPaiNavKey.Chat(talkerId = talkerId, sessionType = sessionType, userName = userName))
                    },
                    onOpenLink = { url -> openBilibiliLinkOnDesktop(url, onNavigate) },
                )
            }

            is BiliPaiNavKey.ReplyMe -> {
                ReplyMeScreen(
                    onBack = onBack,
                    onOpenLink = { url -> openBilibiliLinkOnDesktop(url, onNavigate) },
                    onOpenSpace = { mid -> onNavigate(BiliPaiNavKey.Space(mid = mid)) },
                )
            }

            is BiliPaiNavKey.AtMe -> {
                AtMeScreen(
                    onBack = onBack,
                    onOpenLink = { url -> openBilibiliLinkOnDesktop(url, onNavigate) },
                    onOpenSpace = { mid -> onNavigate(BiliPaiNavKey.Space(mid = mid)) },
                )
            }

            is BiliPaiNavKey.LikeMe -> {
                LikeMeScreen(
                    onBack = onBack,
                    onOpenLink = { url -> openBilibiliLinkOnDesktop(url, onNavigate) },
                    onOpenSpace = { mid -> onNavigate(BiliPaiNavKey.Space(mid = mid)) },
                )
            }

            is BiliPaiNavKey.SystemNotice -> {
                SystemNoticeScreen(
                    onBack = onBack,
                    onOpenLink = { url -> openBilibiliLinkOnDesktop(url, onNavigate) },
                )
            }

            is BiliPaiNavKey.Chat -> {
                ChatScreen(
                    talkerId = currentKey.talkerId,
                    sessionType = currentKey.sessionType,
                    userName = currentKey.userName.ifBlank { "用户${currentKey.talkerId}" },
                    userFace = currentKey.userFace,
                    onBack = onBack,
                    onNavigateToVideo = { bvid -> onNavigate(BiliPaiNavKey.VideoDetail(bvid = bvid)) },
                    onOpenBilibiliLink = { url -> openBilibiliLinkOnDesktop(url, onNavigate) },
                )
            }

            is BiliPaiNavKey.DownloadList -> {
                DownloadListScreen(
                    onBack = onBack,
                    onVideoClick = { bvid -> onNavigate(BiliPaiNavKey.VideoDetail(bvid = bvid)) },
                    onOfflineVideoClick = { taskId -> onNavigate(BiliPaiNavKey.OfflineVideoPlayer(taskId = taskId)) },
                )
            }

            is BiliPaiNavKey.WatchLater,
            is BiliPaiNavKey.WatchLaterSearch -> {
                val searchKey = currentKey as? BiliPaiNavKey.WatchLaterSearch
                WatchLaterScreen(
                    onBack = onBack,
                    initialSearchQuery = searchKey?.query.orEmpty(),
                    isSearchDestination = searchKey != null,
                    onOpenSearchDestination = if (searchKey == null) {
                        { query -> onNavigate(BiliPaiNavKey.WatchLaterSearch(query = query)) }
                    } else null,
                    onVideoClick = { bvid, cid, resumeMs ->
                        onNavigate(BiliPaiNavKey.VideoDetail(bvid = bvid, cid = cid, resumePositionMs = resumeMs))
                    },
                    onPlayAllAudioClick = { bvid, cid, resumeMs ->
                        onNavigate(BiliPaiNavKey.AudioMode(sourceBvid = bvid, sourceCid = cid, sourceResumePositionMs = resumeMs))
                    },
                )
            }

            is BiliPaiNavKey.History,
            is BiliPaiNavKey.HistorySearch -> {
                val historyViewModel: HistoryViewModel = viewModel()
                val searchKey = currentKey as? BiliPaiNavKey.HistorySearch
                LaunchedEffect(historyViewModel) {
                    historyViewModel.enterBrowsingSession()
                }
                CommonListScreen(
                    viewModel = historyViewModel,
                    onBack = onBack,
                    initialSearchQuery = searchKey?.query.orEmpty(),
                    isSearchDestination = searchKey != null,
                    onOpenSearchDestination = null,
                    onRecapUpsClick = { window, stats ->
                        onNavigate(
                            BiliPaiNavKey.PersonalRecapUps(
                                window = window,
                                stats = stats.copy(watchTimestampsMs = emptyList()),
                            )
                        )
                    },
                    onOpenPersonalRecap = { onNavigate(BiliPaiNavKey.PersonalRecap) },
                    onUpClick = { mid -> onNavigate(BiliPaiNavKey.Space(mid = mid)) },
                    onVideoClick = { lookupKey, cid, cover, isVertical ->
                        val item = historyViewModel.getHistoryItem(lookupKey)
                        val resolvedCid = resolveHistoryPlaybackCid(clickedCid = cid, historyItem = item)
                        val resumeMs = resolveHistoryResumePositionMs(item)
                        when (resolveHistoryNavigationKind(item)) {
                            HistoryNavigationKind.LIVE -> if (item != null && item.roomId > 0L) {
                                onNavigate(BiliPaiNavKey.Live(roomId = item.roomId.toString(), title = item.videoItem.title, uname = item.videoItem.owner.name))
                            } else {
                                onNavigate(BiliPaiNavKey.VideoDetail(bvid = lookupKey, cid = resolvedCid, coverUrl = cover, resumePositionMs = resumeMs, initialVertical = isVertical))
                            }
                            HistoryNavigationKind.ARTICLE -> onNavigate(
                                BiliPaiNavKey.ArticleDetail(articleId = item?.videoItem?.id ?: 0L, title = item?.videoItem?.title.orEmpty())
                            )
                            HistoryNavigationKind.CHEESE -> if (item != null && (item.seasonId > 0 || item.epid > 0)) {
                                onNavigate(BiliPaiNavKey.BangumiPlayer(seasonId = item.seasonId, epId = item.epid, resumePositionMs = resumeMs, isCourse = true))
                            } else {
                                onNavigate(BiliPaiNavKey.VideoDetail(bvid = lookupKey, cid = resolvedCid, coverUrl = cover, resumePositionMs = resumeMs, initialVertical = isVertical))
                            }
                            HistoryNavigationKind.PGC,
                            HistoryNavigationKind.VIDEO -> onNavigate(
                                BiliPaiNavKey.VideoDetail(bvid = lookupKey, cid = resolvedCid, coverUrl = cover, resumePositionMs = resumeMs, initialVertical = isVertical)
                            )
                        }
                    },
                )
            }

            is BiliPaiNavKey.Favorite,
            is BiliPaiNavKey.FavoritePgc,
            is BiliPaiNavKey.FavoriteSubscribed,
            is BiliPaiNavKey.FavoriteSearch -> {
                val favoriteViewModel: FavoriteViewModel = viewModel()
                val searchKey = currentKey as? BiliPaiNavKey.FavoriteSearch
                CommonListScreen(
                    viewModel = favoriteViewModel,
                    onBack = onBack,
                    initialSearchQuery = searchKey?.query.orEmpty(),
                    initialFavoriteSubscribed = currentKey == BiliPaiNavKey.FavoriteSubscribed || searchKey?.subscribed == true,
                    isSearchDestination = searchKey != null,
                    onOpenSearchDestination = if (searchKey == null) {
                        { query, subscribed -> onNavigate(BiliPaiNavKey.FavoriteSearch(query = query, subscribed = subscribed)) }
                    } else null,
                    onVideoClick = { bvid, cid, cover, isVertical ->
                        onNavigate(BiliPaiNavKey.VideoDetail(bvid = bvid, cid = cid, coverUrl = cover, initialVertical = isVertical))
                    },
                    onUpClick = { mid -> onNavigate(BiliPaiNavKey.Space(mid = mid)) },
                    onFavoriteBangumiClick = { seasonId -> onNavigate(BiliPaiNavKey.BangumiDetail(seasonId = seasonId)) },
                    onFavoriteCheeseClick = { seasonId ->
                        onNavigate(BiliPaiNavKey.BangumiPlayer(seasonId = seasonId, epId = 0L, isCourse = true))
                    },
                    onFavoriteArticleClick = { opusId, _ ->
                        if (opusId > 0L) onNavigate(BiliPaiNavKey.DynamicDetail(opusId.toString()))
                    },
                    onFavoriteTopicClick = { topicId -> onNavigate(BiliPaiNavKey.TopicDetail(topicId = topicId)) },
                    onFavoriteFolderClick = { mediaId, ownerMid, title, ownerName ->
                        onNavigate(BiliPaiNavKey.SeasonSeriesDetail(type = "favorite", id = mediaId, mid = ownerMid, title = title, ownerName = ownerName))
                    },
                    onCollectionClick = { route ->
                        onNavigate(BiliPaiNavKey.SeasonSeriesDetail(type = route.type, id = route.id, mid = route.mid, title = route.title, ownerName = route.ownerName))
                    },
                    onPlayAllAudioClick = { bvid, cid ->
                        onNavigate(BiliPaiNavKey.AudioMode(sourceBvid = bvid, sourceCid = cid))
                    },
                )
            }

            is BiliPaiNavKey.LikedVideos -> {
                val likedVm: LikedVideosViewModel = viewModel(
                    key = "${if (currentKey.isCoinArchive) "coin" else "liked"}_${currentKey.mid}",
                    factory = LikedVideosViewModelFactory(
                        targetMid = currentKey.mid.takeIf { it > 0L },
                        ownerName = currentKey.ownerName.takeIf { it.isNotBlank() },
                        isCoinArchive = currentKey.isCoinArchive,
                    ),
                )
                CommonListScreen(
                    viewModel = likedVm,
                    onBack = onBack,
                    onVideoClick = { bvid, cid, cover, isVertical ->
                        onNavigate(BiliPaiNavKey.VideoDetail(bvid = bvid, cid = cid, coverUrl = cover, initialVertical = isVertical))
                    },
                )
            }

            is BiliPaiNavKey.SeasonSeriesDetail -> {
                val seasonVm = remember(currentKey.type, currentKey.id, currentKey.mid, currentKey.title, currentKey.ownerName) {
                    DesktopSeasonSeriesViewModel(
                        type = currentKey.type,
                        id = currentKey.id,
                        mid = currentKey.mid,
                        title = currentKey.title,
                        ownerName = currentKey.ownerName,
                    )
                }
                CommonListScreen(
                    viewModel = seasonVm,
                    onBack = onBack,
                    favoriteCollectionSharedElementRoute = FavoriteCollectionRoute(
                        type = currentKey.type,
                        id = currentKey.id,
                        mid = currentKey.mid,
                        title = currentKey.title,
                        ownerName = currentKey.ownerName,
                        sharedElementTransition = currentKey.sharedElementTransition,
                    ),
                    onVideoClick = { bvid, cid, cover, isVertical ->
                        onNavigate(BiliPaiNavKey.VideoDetail(bvid = bvid, cid = cid, coverUrl = cover, initialVertical = isVertical))
                    },
                    onUpClick = { mid -> onNavigate(BiliPaiNavKey.Space(mid = mid)) },
                )
            }

            is BiliPaiNavKey.Subscriptions -> {
                SubscriptionBottomTabScreen(
                    pageActive = true,
                    isBottomPagerHosted = false,
                    onBack = onBack,
                    onOpenPluginSettings = { onNavigate(BiliPaiNavKey.PluginsSettings()) },
                )
            }

            is BiliPaiNavKey.Partition -> {
                PartitionScreen(
                    onBack = onBack,
                    onVideoClick = { bvid, cid, cover ->
                        onNavigate(BiliPaiNavKey.VideoDetail(bvid = bvid, cid = cid, coverUrl = cover))
                    },
                    onBangumiClick = { type -> onNavigate(BiliPaiNavKey.Bangumi(initialType = type)) },
                    onBangumiSeasonClick = { seasonId -> onNavigate(BiliPaiNavKey.BangumiDetail(seasonId = seasonId)) },
                )
            }

            is BiliPaiNavKey.Category -> {
                CategoryScreen(
                    tid = currentKey.tid,
                    name = currentKey.name,
                    onBack = onBack,
                    onVideoClick = { bvid, cid, cover, isVertical ->
                        onNavigate(BiliPaiNavKey.VideoDetail(bvid = bvid, cid = cid, coverUrl = cover, initialVertical = isVertical))
                    },
                )
            }

            is BiliPaiNavKey.Bangumi -> {
                BangumiScreen(
                    onBack = onBack,
                    onBangumiClick = { seasonId -> onNavigate(BiliPaiNavKey.BangumiDetail(seasonId = seasonId)) },
                    onBangumiEpisodeClick = { seasonId, epId ->
                        onNavigate(BiliPaiNavKey.BangumiDetail(seasonId = seasonId, epId = epId))
                    },
                    initialType = currentKey.initialType,
                    onPlayEpisode = { seasonId, episode ->
                        onNavigate(
                            BiliPaiNavKey.BangumiPlayer(
                                seasonId = seasonId,
                                epId = episode.id,
                                preferredAid = episode.aid,
                                isCourse = episode.from == "pugv" || episode.playable || episode.episodeCanView,
                            )
                        )
                    },
                    onReviewsClick = { mediaId, title ->
                        if (mediaId > 0L) onNavigate(BiliPaiNavKey.BangumiReview(mediaId = mediaId, title = title))
                    },
                    onUserClick = { mid -> onNavigate(BiliPaiNavKey.Space(mid = mid)) },
                )
            }

            is BiliPaiNavKey.BangumiDetail -> {
                BangumiDetailScreen(
                    seasonId = currentKey.seasonId,
                    epId = currentKey.epId,
                    mediaId = currentKey.mediaId,
                    onBack = onBack,
                    onEpisodeClick = { seasonId, episode ->
                        onNavigate(
                            BiliPaiNavKey.BangumiPlayer(
                                seasonId = seasonId,
                                epId = episode.id,
                                preferredAid = episode.aid,
                                isCourse = episode.from == "pugv" || episode.playable || episode.episodeCanView,
                            )
                        )
                    },
                    onSeasonClick = { seasonId -> onReplaceTop(BiliPaiNavKey.BangumiDetail(seasonId = seasonId)) },
                    onReviewsClick = { mediaId, title ->
                        if (mediaId > 0L) onNavigate(BiliPaiNavKey.BangumiReview(mediaId = mediaId, title = title))
                    },
                    onUserClick = { mid -> onNavigate(BiliPaiNavKey.Space(mid = mid)) },
                )
            }

            is BiliPaiNavKey.BangumiReview -> {
                BangumiReviewScreen(
                    mediaId = currentKey.mediaId,
                    title = currentKey.title,
                    onBack = onBack,
                    onOpenWeb = { url, title -> onNavigate(BiliPaiNavKey.Web(url = url, title = title)) },
                    onOpenArticle = { id, title -> onNavigate(BiliPaiNavKey.ArticleDetail(articleId = id, title = title)) },
                    onUserClick = { mid -> onNavigate(BiliPaiNavKey.Space(mid = mid)) },
                )
            }

            is BiliPaiNavKey.LiveList -> {
                val user by homeViewModel.user.collectAsStateWithLifecycle()
                LiveListScreen(
                    onBack = onBack,
                    onLiveClick = { roomId, title, uname ->
                        onNavigate(BiliPaiNavKey.Live(roomId = roomId.toString(), title = title, uname = uname))
                    },
                    onSearchClick = { onNavigate(BiliPaiNavKey.LiveSearch) },
                    onAreaListClick = { onNavigate(BiliPaiNavKey.LiveArea) },
                    onFollowingClick = { onNavigate(BiliPaiNavKey.LiveFollowing) },
                    onAreaDetailClick = { parentAreaId, areaId, title ->
                        onNavigate(BiliPaiNavKey.LiveAreaDetail(parentAreaId = parentAreaId, areaId = areaId, title = title))
                    },
                    onMatchClick = { onNavigate(BiliPaiNavKey.LiveMatch) },
                    matchTarget = null,
                    onUserClick = { mid -> onNavigate(BiliPaiNavKey.Space(mid = mid)) },
                    showNavigationBack = false,
                    user = user,
                    onAvatarClick = {
                        onNavigate(if (user.isLogin) BiliPaiNavKey.Profile else BiliPaiNavKey.Login)
                    },
                )
            }

            is BiliPaiNavKey.LiveSearch -> {
                LiveSearchScreen(
                    onBack = onBack,
                    onLiveClick = { roomId, title, uname ->
                        onNavigate(BiliPaiNavKey.Live(roomId = roomId.toString(), title = title, uname = uname))
                    },
                    onUserClick = { mid -> onNavigate(BiliPaiNavKey.Space(mid = mid)) },
                )
            }

            is BiliPaiNavKey.LiveArea -> {
                LiveAreaScreen(
                    onBack = onBack,
                    onAreaClick = { parentAreaId, areaId, title ->
                        onNavigate(BiliPaiNavKey.LiveAreaDetail(parentAreaId = parentAreaId, areaId = areaId, title = title))
                    },
                )
            }

            is BiliPaiNavKey.LiveAreaDetail -> {
                LiveAreaDetailScreen(
                    parentAreaId = currentKey.parentAreaId,
                    areaId = currentKey.areaId,
                    title = currentKey.title,
                    onBack = onBack,
                    onAreaClick = { parentAreaId, areaId, title ->
                        onNavigate(BiliPaiNavKey.LiveAreaDetail(parentAreaId = parentAreaId, areaId = areaId, title = title))
                    },
                    onLiveClick = { roomId, title, uname ->
                        onNavigate(BiliPaiNavKey.Live(roomId = roomId.toString(), title = title, uname = uname))
                    },
                    onSearchClick = { onNavigate(BiliPaiNavKey.LiveSearch) },
                )
            }

            is BiliPaiNavKey.LiveMatch -> {
                LiveMatchScreen(
                    onBack = onBack,
                    onLiveClick = { roomId, title, uname ->
                        onNavigate(BiliPaiNavKey.Live(roomId = roomId.toString(), title = title, uname = uname))
                    },
                    onVideoClick = { bvid -> onNavigate(BiliPaiNavKey.VideoDetail(bvid = bvid)) },
                    onLoginClick = { onNavigate(BiliPaiNavKey.Login) },
                    onCommentClick = { aid, root -> onNavigate(BiliPaiNavKey.CommentDetail(oid = aid, rootId = root, type = 1)) },
                )
            }

            is BiliPaiNavKey.LiveFollowing -> {
                LiveFollowingScreen(
                    onBack = onBack,
                    onLiveClick = { roomId, title, uname ->
                        onNavigate(BiliPaiNavKey.Live(roomId = roomId.toString(), title = title, uname = uname))
                    },
                )
            }

            is BiliPaiNavKey.MatchInfo -> {
                MatchInfoScreen(
                    cid = currentKey.cid,
                    onBack = onBack,
                    onLiveClick = { roomId -> onNavigate(BiliPaiNavKey.Live(roomId = roomId.toString())) },
                    onVideoClick = { bvid -> onNavigate(BiliPaiNavKey.VideoDetail(bvid = bvid)) },
                    onOpenLink = { url -> openBilibiliLinkOnDesktop(url, onNavigate) },
                    onUserClick = { mid -> onNavigate(BiliPaiNavKey.Space(mid = mid)) },
                )
            }

            is BiliPaiNavKey.ArticleDetail -> {
                ArticleDetailScreen(
                    articleId = currentKey.articleId,
                    initialTitle = currentKey.title,
                    openCommentRootRpid = currentKey.commentRootRpid,
                    openCommentTargetRpid = currentKey.commentTargetRpid,
                    onBack = { onBack() },
                    onUserClick = { mid -> onNavigate(BiliPaiNavKey.Space(mid = mid)) },
                    onArticleClick = { id, title -> onNavigate(BiliPaiNavKey.ArticleDetail(articleId = id, title = title)) },
                    onLinkClick = { url -> openBilibiliLinkOnDesktop(url, onNavigate) },
                    onOpenWeb = { url -> onNavigate(BiliPaiNavKey.Web(url = url, title = "专栏")) },
                    onCollectionClick = { id, title, currentId ->
                        onNavigate(BiliPaiNavKey.ArticleCollection(collectionId = id, title = title, currentArticleId = currentId))
                    },
                )
            }

            is BiliPaiNavKey.ArticleCollection -> {
                ArticleCollectionScreen(
                    collectionId = currentKey.collectionId,
                    initialTitle = currentKey.title,
                    currentArticleId = currentKey.currentArticleId,
                    onBack = onBack,
                    onUserClick = { mid -> if (mid > 0L) onNavigate(BiliPaiNavKey.Space(mid = mid)) },
                    onArticleClick = { id, title ->
                        onReplaceTop(BiliPaiNavKey.ArticleDetail(articleId = id, title = title))
                    },
                    onOpenWeb = { url -> onNavigate(BiliPaiNavKey.Web(url = url, title = currentKey.title)) },
                )
            }

            is BiliPaiNavKey.CommentDetail -> {
                CommentDetailScreen(
                    oid = currentKey.oid,
                    rootId = currentKey.rootId,
                    targetId = currentKey.targetId,
                    type = currentKey.type,
                    enterUri = currentKey.enterUri,
                    onBack = onBack,
                    onOpenLink = { url -> openBilibiliLinkOnDesktop(url, onNavigate) },
                    onUserClick = { mid -> onNavigate(BiliPaiNavKey.Space(mid = mid)) },
                )
            }

            is BiliPaiNavKey.BgmDetail -> {
                BgmDetailScreen(
                    musicId = currentKey.musicId,
                    aid = currentKey.aid,
                    cid = currentKey.cid,
                    showVideos = currentKey.showVideos,
                    onBack = onBack,
                    onVideosClick = { onNavigate(currentKey.copy(showVideos = true)) },
                    onVideoClick = { bvid, cid, cover ->
                        onNavigate(BiliPaiNavKey.VideoDetail(bvid = bvid, cid = cid, coverUrl = cover))
                    },
                    onUserClick = { mid -> onNavigate(BiliPaiNavKey.Space(mid = mid)) },
                    onCommentClick = { oid, root, target, type ->
                        onNavigate(BiliPaiNavKey.CommentDetail(oid = oid, rootId = root, targetId = target, type = type))
                    },
                    onLinkClick = { url -> openBilibiliLinkOnDesktop(url, onNavigate) },
                    onLogin = { onNavigate(BiliPaiNavKey.Login) },
                )
            }

            is BiliPaiNavKey.Web -> {
                WebViewScreen(
                    url = currentKey.url,
                    title = currentKey.title.ifBlank { null },
                    onBack = onBack,
                    mobileUserAgent = currentKey.mobileUserAgent,
                    onVideoClick = { bvid -> onNavigate(BiliPaiNavKey.VideoDetail(bvid = bvid)) },
                    onSpaceClick = { mid -> onNavigate(BiliPaiNavKey.Space(mid = mid)) },
                    onLiveClick = { roomId -> onNavigate(BiliPaiNavKey.Live(roomId = roomId.toString())) },
                    onDynamicClick = { dynamicId -> onNavigate(BiliPaiNavKey.DynamicDetail(dynamicId = dynamicId)) },
                    onBangumiClick = { seasonId, epId, mediaId ->
                        onNavigate(BiliPaiNavKey.BangumiDetail(seasonId = seasonId, epId = epId, mediaId = mediaId))
                    },
                    onMusicClick = { musicId -> onNavigate(BiliPaiNavKey.BgmDetail(musicId = musicId)) },
                    onMatchClick = { contestId -> onNavigate(BiliPaiNavKey.MatchInfo(cid = contestId)) },
                    onArticleCollectionClick = { id -> onNavigate(BiliPaiNavKey.ArticleCollection(collectionId = id)) },
                    onNativeLink = { url -> openBilibiliLinkOnDesktop(url, onNavigate) },
                )
            }

            is BiliPaiNavKey.Onboarding -> {
                OnboardingScreen(onBack = onBack)
            }

            is BiliPaiNavKey.ExternalMedia -> {
                ExternalMediaPlayerScreen(launchId = currentKey.launchId, onBack = onBack)
            }

            is BiliPaiNavKey.JsPluginContent -> {
                BiliPaiJsPluginContentScreen(
                    pluginId = currentKey.pluginId,
                    onBack = onBack,
                    onPlayMedia = { url ->
                        controller.loadMediaSource(
                            source = PlaybackMediaSource.Single(url = url, headers = DefaultPlaybackHeaders.bilibili()),
                            title = "插件媒体流",
                        )
                        onNavigate(BiliPaiNavKey.VideoDetail(bvid = "plugin-media"))
                    },
                )
            }

            is BiliPaiNavKey.PluginsSettings -> {
                PluginsScreen(
                    onBack = onBack,
                    onNavigate = onNavigate,
                    initialImportUrl = currentKey.importUrl,
                )
            }

            is BiliPaiNavKey.BuiltinPluginSettings,
            is BiliPaiNavKey.JsonPluginEditor -> {
                PluginCenterDetailScreen(
                    key = currentKey,
                    onBack = onBack,
                    onOpenFilterHistory = { onNavigate(BiliPaiNavKey.ContentFilterHistory) },
                )
            }

            is BiliPaiNavKey.ContentFilterHistory -> {
                ContentFilterHistoryScreen(
                    onBack = onBack,
                    onVideoClick = { bvid -> onNavigate(BiliPaiNavKey.VideoDetail(bvid = bvid)) },
                    onDynamicClick = { dynamicId -> onNavigate(BiliPaiNavKey.DynamicDetail(dynamicId = dynamicId)) },
                )
            }

            BiliPaiNavKey.PluginSkinCatalog -> {
                SkinCatalogScreen(
                    onBack = onBack,
                    onInstalled = onBack,
                )
            }

            is BiliPaiNavKey.Settings -> {
                SettingsScreen(
                    viewModel = settingsViewModel,
                    onBack = onBack,
                    onOpenSourceLicensesClick = { onNavigate(BiliPaiNavKey.OpenSourceLicenses) },
                    onAppearanceClick = { onNavigate(BiliPaiNavKey.AppearanceSettings) },
                    onHomeClick = { onNavigate(BiliPaiNavKey.HomeSettings) },
                    onPlaybackClick = { onNavigate(BiliPaiNavKey.PlaybackSettings) },
                    onPermissionClick = { onNavigate(BiliPaiNavKey.PermissionSettings) },
                    onSpacePrivacyClick = { onNavigate(BiliPaiNavKey.SpacePrivacySettings) },
                    onLoginActivityClick = { onNavigate(BiliPaiNavKey.LoginActivitySettings) },
                    onMessageNotificationClick = { onNavigate(BiliPaiNavKey.MessageNotificationSettings) },
                    onPluginsClick = { onNavigate(BiliPaiNavKey.PluginsSettings()) },
                    onSettingsShareClick = { onNavigate(BiliPaiNavKey.SettingsShare) },
                    onWebDavBackupClick = { onNavigate(BiliPaiNavKey.WebDavBackup) },
                    onNavigateToBottomBarSettings = { onNavigate(BiliPaiNavKey.BottomBarSettings) },
                    onTipsClick = { onNavigate(BiliPaiNavKey.TipsSettings) },
                    onKeyboardShortcutsClick = { onNavigate(BiliPaiNavKey.KeyboardShortcutsSettings) },
                    onProcessMemoryClick = { onNavigate(BiliPaiNavKey.ProcessMemory) },
                    onPerformanceHistoryClick = { onNavigate(BiliPaiNavKey.PerformanceHistory) },
                    onReplayOnboardingClick = { onNavigate(BiliPaiNavKey.Onboarding) },
                    onCategoryClick = { cat -> onNavigate(resolveSettingsCategoryNavKey(cat)) },
                    onSearchOpen = { onNavigate(BiliPaiNavKey.SettingsSearch) },
                    forceSinglePaneContent = true,
                )
            }

            is BiliPaiNavKey.SettingsCategory -> {
                SettingsCategoryScreen(
                    category = currentKey.category,
                    viewModel = settingsViewModel,
                    onBack = onBack,
                    onSettingsHome = { onReplaceTop(BiliPaiNavKey.Settings) },
                    onOpenSourceLicensesClick = { onNavigate(BiliPaiNavKey.OpenSourceLicenses) },
                    onAppearanceClick = { onNavigate(BiliPaiNavKey.AppearanceSettings) },
                    onHomeClick = { onNavigate(BiliPaiNavKey.HomeSettings) },
                    onPlaybackClick = { onNavigate(BiliPaiNavKey.PlaybackSettings) },
                    onPermissionClick = { onNavigate(BiliPaiNavKey.PermissionSettings) },
                    onSpacePrivacyClick = { onNavigate(BiliPaiNavKey.SpacePrivacySettings) },
                    onLoginActivityClick = { onNavigate(BiliPaiNavKey.LoginActivitySettings) },
                    onMessageNotificationClick = { onNavigate(BiliPaiNavKey.MessageNotificationSettings) },
                    onPluginsClick = { onNavigate(BiliPaiNavKey.PluginsSettings()) },
                    onSettingsShareClick = { onNavigate(BiliPaiNavKey.SettingsShare) },
                    onWebDavBackupClick = { onNavigate(BiliPaiNavKey.WebDavBackup) },
                    onNavigateToBottomBarSettings = { onNavigate(BiliPaiNavKey.BottomBarSettings) },
                    onTipsClick = { onNavigate(BiliPaiNavKey.TipsSettings) },
                    onKeyboardShortcutsClick = { onNavigate(BiliPaiNavKey.KeyboardShortcutsSettings) },
                    onProcessMemoryClick = { onNavigate(BiliPaiNavKey.ProcessMemory) },
                    onPerformanceHistoryClick = { onNavigate(BiliPaiNavKey.PerformanceHistory) },
                    onReplayOnboardingClick = { onNavigate(BiliPaiNavKey.Onboarding) },
                    onCategoryClick = { cat -> onNavigate(resolveSettingsCategoryNavKey(cat)) },
                    onSearchOpen = { onNavigate(BiliPaiNavKey.SettingsSearch) },
                    forceSinglePaneContent = true,
                )
            }

            is BiliPaiNavKey.SettingsSearch -> {
                SettingsSearchScreen(
                    viewModel = settingsViewModel,
                    onBack = onBack,
                    onSearchResultClick = { result ->
                        resolveSettingsSearchNavigation(result)?.let(onNavigate)
                    },
                    onCategoryClick = { cat -> onNavigate(resolveSettingsCategoryNavKey(cat)) },
                    mainHazeState = mainHazeState,
                )
            }

            is BiliPaiNavKey.AppearanceSettings -> {
                AppearanceSettingsScreen(
                    viewModel = settingsViewModel,
                    onBack = onBack,
                    onNavigateToIconSettings = { onNavigate(BiliPaiNavKey.IconSettings) },
                    onOpenSkinCatalog = { onNavigate(BiliPaiNavKey.PluginSkinCatalog) },
                )
            }

            is BiliPaiNavKey.HomeSettings -> HomeSettingsScreen(viewModel = settingsViewModel, onBack = onBack)
            is BiliPaiNavKey.IconSettings -> IconSettingsScreen(viewModel = settingsViewModel, onBack = onBack)
            is BiliPaiNavKey.AnimationSettings -> AnimationSettingsScreen(viewModel = settingsViewModel, onBack = onBack)
            is BiliPaiNavKey.PlaybackSettings -> PlaybackSettingsScreen(viewModel = settingsViewModel, onBack = onBack)
            is BiliPaiNavKey.PermissionSettings -> PermissionSettingsScreen(onBack = onBack)
            is BiliPaiNavKey.SpacePrivacySettings -> SpacePrivacySettingsScreen(onBack = onBack)
            is BiliPaiNavKey.LoginActivitySettings -> LoginActivitySettingsScreen(onBack = onBack)
            is BiliPaiNavKey.MessageNotificationSettings -> {
                MessageNotificationSettingsScreen(
                    onBack = onBack,
                    onCustomPushClick = { onNavigate(BiliPaiNavKey.CustomPushSettings) },
                )
            }
            is BiliPaiNavKey.CustomPushSettings -> CustomPushSettingsScreen(onBack = onBack)
            is BiliPaiNavKey.BottomBarSettings -> BottomBarSettingsScreen(viewModel = settingsViewModel, onBack = onBack)
            is BiliPaiNavKey.SettingsShare -> SettingsShareScreen(onBack = onBack)
            is BiliPaiNavKey.WebDavBackup -> WebDavBackupScreen(onBack = onBack)
            is BiliPaiNavKey.TipsSettings -> TipsSettingsScreen(onBack = onBack, onNavigate = onNavigate)
            is BiliPaiNavKey.KeyboardShortcutsSettings -> KeyboardShortcutsSettingsScreen(onBack = onBack)
            is BiliPaiNavKey.GamepadControlSettings -> GamepadControlSettingsScreen(onBack = onBack)
            is BiliPaiNavKey.ProcessMemory -> ProcessMemoryScreen(onBack = onBack)
            is BiliPaiNavKey.PerformanceHistory -> PerformanceHistoryScreen(onBack = onBack)
            is BiliPaiNavKey.OpenSourceLicenses -> OpenSourceLicensesScreen(onBack = onBack)

            is BiliPaiNavKey.VideoDetail,
            is BiliPaiNavKey.BangumiPlayer,
            is BiliPaiNavKey.Live,
            is BiliPaiNavKey.OfflineVideoPlayer,
            is BiliPaiNavKey.AudioMode,
            is BiliPaiNavKey.Story,
            is BiliPaiNavKey.MusicDetail,
            is BiliPaiNavKey.NativeMusic -> Unit

            BiliPaiNavKey.UpowerRank.Companion,
            BiliPaiNavKey.MemberGuard.Companion,
            is BiliPaiNavKey.Unknown -> {
                DesktopRouteFallbackPanel(
                    key = currentKey,
                    onBack = onBack,
                    onNavigate = onNavigate,
                )
            }
        }
    }

    if (isSettingsSubtreeRoute(currentKey.routeBase)) {
        SettingsTabletNavEntryShell(
            key = currentKey,
            onSystemBack = onBack,
            onPushKey = onNavigate,
            content = content,
        )
    } else {
        content()
    }
}

@Composable
private fun DesktopRouteFallbackPanel(
    key: BiliPaiNavKey,
    onBack: () -> Unit,
    onNavigate: (BiliPaiNavKey) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppSurfaceTokens.chromeBackground())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AppText(
            text = "页面路由: ${key.routeBase}",
            style = MaterialTheme.typography.titleLarge,
            color = AppContentColors.primaryText(),
            fontWeight = FontWeight.SemiBold,
        )
        AppText(
            text = key.toString(),
            style = MaterialTheme.typography.bodyMedium,
            color = AppContentColors.secondaryText(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AppButton(onClick = onBack) {
                AppText("返回上一页")
            }
            OutlinedButton(onClick = { onNavigate(BiliPaiNavKey.MainHost) }) {
                Text("回到首页")
            }
        }
    }
}

@Composable
private fun DesktopPlayerRouteWorkspace(
    key: BiliPaiNavKey,
    controller: DesktopPlayerSessionController,
    powerController: DesktopPowerController,
    layoutSpec: DesktopAdaptiveLayoutSpec,
    pipActive: Boolean,
    narrowPaneTab: DesktopNarrowPaneTab,
    onNarrowPaneTabChange: (DesktopNarrowPaneTab) -> Unit,
    dualPaneSideTab: DesktopDualPaneSideTab,
    onDualPaneSideTabChange: (DesktopDualPaneSideTab) -> Unit,
    onRestoreFromPiP: () -> Unit,
    onRequestFullscreenToggle: (Boolean) -> Unit,
    onNavigate: (BiliPaiNavKey) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalPlatformContext.current
    val playerState by controller.uiState.collectAsState()
    val videoViewModel: VideoPlaybackViewModel = viewModel()
    val vmState by videoViewModel.uiState.collectAsStateWithLifecycle()

    var mediaLoading by remember(key) { mutableStateOf(false) }
    var mediaError by remember(key) { mutableStateOf<String?>(null) }
    var videoInfo by remember(key) { mutableStateOf<ViewInfo?>(null) }
    var relatedVideos by remember(key) { mutableStateOf<List<RelatedVideo>>(emptyList()) }
    var bangumiDetail by remember(key) { mutableStateOf<BangumiDetail?>(null) }
    var comments by remember(key) { mutableStateOf<List<ReplyItem>>(emptyList()) }
    var commentsLoading by remember(key) { mutableStateOf(false) }
    var commentSortMode by remember(key) { mutableIntStateOf(3) }
    var lastLoadedPlayIdentity by remember(key) { mutableStateOf<String?>(null) }

    LaunchedEffect(key) {
        videoViewModel.attachPlayerEngine(controller.engine, context)
        mediaError = null
        when (key) {
            is BiliPaiNavKey.VideoDetail -> {
                if (key.bvid.isNotBlank() && key.bvid != "desktop-player" && key.bvid != "plugin-media") {
                    mediaLoading = true
                    if (key.startAudio) {
                        controller.setListenMode(true)
                    }
                    videoViewModel.loadVideo(
                        bvid = key.bvid,
                        cid = key.cid,
                        context = context,
                    )
                }
            }
            is BiliPaiNavKey.BangumiPlayer -> {
                mediaLoading = true
                runCatching {
                    val detail = BangumiRepository.getSeasonDetail(seasonId = key.seasonId, epId = key.epId).getOrNull()
                    bangumiDetail = detail
                    val targetEp = detail?.episodes?.firstOrNull { it.id == key.epId }
                        ?: detail?.episodes?.firstOrNull()
                    val resolvedEpId = targetEp?.id ?: key.epId
                    val resolvedCid = targetEp?.cid ?: 0L
                    val playInfo = BangumiRepository.getBangumiPlayUrl(
                        epId = resolvedEpId,
                        cid = resolvedCid,
                        seasonId = detail?.seasonId ?: key.seasonId,
                        aid = targetEp?.aid ?: key.preferredAid,
                        isCourse = key.isCourse,
                    ).getOrThrow()
                    val playUrlData = PlayUrlData(
                        quality = playInfo.quality,
                        format = playInfo.format,
                        timelength = playInfo.timelength.takeIf { it > 0L } ?: playInfo.timeLengthAlt,
                        acceptDescription = playInfo.acceptDescription ?: emptyList(),
                        acceptQuality = playInfo.acceptQuality ?: emptyList(),
                        durl = playInfo.durl ?: playInfo.durls,
                        dash = playInfo.dash,
                        supportFormats = playInfo.supportFormats,
                    )
                    val epTitle = buildString {
                        append(detail?.title.orEmpty().ifBlank { "番剧" })
                        if (targetEp != null) {
                            append(" - ")
                            append(targetEp.longTitle.ifBlank { targetEp.title })
                        }
                    }
                    controller.loadPlayUrlData(
                        playUrlData = playUrlData,
                        title = epTitle,
                        bvid = targetEp?.bvid.orEmpty(),
                        cid = resolvedCid,
                        startPositionMs = key.resumePositionMs,
                    )
                    if (resolvedCid > 0L) {
                        DanmakuContentRepository.getDanmakuRawData(resolvedCid)?.let { xml ->
                            controller.loadDanmakuXml(xml)
                        }
                    }
                    val aid = targetEp?.aid ?: key.preferredAid
                    if (aid > 0L) {
                        commentsLoading = true
                        comments = CommentRepository.getComments(aid = aid, page = 1, mode = commentSortMode)
                            .getOrNull()?.replies.orEmpty()
                        commentsLoading = false
                    }
                }.onFailure { err ->
                    if (err is CancellationException) throw err
                    mediaError = err.message ?: "番剧加载失败"
                }
                mediaLoading = false
            }
            is BiliPaiNavKey.Live -> {
                mediaLoading = true
                val roomId = key.roomId.toLongOrNull() ?: 0L
                if (roomId > 0L) {
                    runCatching {
                        val liveUrl = LiveRepository.getLivePlayUrl(roomId).getOrThrow()
                        controller.loadMediaSource(
                            source = PlaybackMediaSource.Single(
                                url = liveUrl,
                                headers = DefaultPlaybackHeaders.bilibili(),
                            ),
                            title = key.title.ifBlank { "直播间 $roomId" },
                            bvid = "live:$roomId",
                            cid = roomId,
                        )
                    }.onFailure { err ->
                        if (err is CancellationException) throw err
                        mediaError = err.message ?: "直播流获取失败"
                    }
                }
                mediaLoading = false
            }
            is BiliPaiNavKey.OfflineVideoPlayer -> {
                mediaLoading = true
                val task = DownloadManager.tasks.value[key.taskId]
                val source = task?.let { resolveOfflineDownloadPlaybackMediaSource(it) }
                if (task != null && source != null) {
                    controller.loadMediaSource(
                        source = source,
                        title = task.title,
                        bvid = task.bvid,
                        cid = task.cid,
                    )
                    controller.setListenMode(task.isAudioOnly)
                } else {
                    mediaError = "未找到离线缓存文件"
                }
                mediaLoading = false
            }
            is BiliPaiNavKey.AudioMode -> {
                controller.setListenMode(true)
                if (key.sourceBvid.isNotBlank()) {
                    mediaLoading = true
                    videoViewModel.loadVideo(bvid = key.sourceBvid, cid = key.sourceCid, context = context)
                }
            }
            is BiliPaiNavKey.Story -> {
                mediaLoading = true
                if (key.seedBvid.isNotBlank()) {
                    videoViewModel.loadVideo(bvid = key.seedBvid, cid = key.seedCid, context = context)
                } else {
                    runCatching {
                        val firstStory = StoryRepository.getStoryFeed().getOrNull()?.firstOrNull()
                        if (firstStory != null && firstStory.bvid.isNotBlank()) {
                            videoViewModel.loadVideo(
                                bvid = firstStory.bvid,
                                cid = firstStory.playerArgs?.cid ?: 0L,
                                context = context,
                            )
                        } else {
                            mediaError = "暂无竖屏视频流"
                        }
                    }.onFailure {
                        if (it is CancellationException) throw it
                        mediaError = it.message ?: "竖屏视频加载失败"
                    }
                    mediaLoading = false
                }
            }
            is BiliPaiNavKey.MusicDetail -> {
                controller.setListenMode(true)
                mediaLoading = true
                runCatching {
                    val info = AudioRepository.getSongInfo(key.sid)
                    val stream = AudioRepository.getSongStream(key.sid)
                    val streamUrl = stream.data?.cdns?.firstOrNull { it.isNotBlank() }
                    if (!streamUrl.isNullOrBlank()) {
                        controller.loadMediaSource(
                            source = PlaybackMediaSource.Single(url = streamUrl, headers = DefaultPlaybackHeaders.bilibili()),
                            title = info.data?.title?.ifBlank { "音频 ${key.sid}" } ?: "音频 ${key.sid}",
                        )
                    } else {
                        mediaError = "音频流地址不可用"
                    }
                }.onFailure {
                    if (it is CancellationException) throw it
                    mediaError = it.message ?: "音频加载失败"
                }
                mediaLoading = false
            }
            is BiliPaiNavKey.NativeMusic -> {
                controller.setListenMode(true)
                mediaLoading = true
                runCatching {
                    val streamUrl = AudioRepository.getAudioStreamFromVideo(key.bvid, key.cid)
                    if (!streamUrl.isNullOrBlank()) {
                        controller.loadMediaSource(
                            source = PlaybackMediaSource.Single(url = streamUrl, headers = DefaultPlaybackHeaders.bilibili()),
                            title = key.title.ifBlank { "背景音乐" },
                            bvid = key.bvid,
                            cid = key.cid,
                        )
                    } else {
                        mediaError = "未能提取背景音乐流"
                    }
                }.onFailure {
                    if (it is CancellationException) throw it
                    mediaError = it.message ?: "背景音乐加载失败"
                }
                mediaLoading = false
            }
            else -> Unit
        }
    }

    // Bridge VideoPlaybackViewModel Success / Error into DesktopPlayerSessionController & sidebar state
    LaunchedEffect(vmState, key) {
        when (val st = vmState) {
            is VideoPlaybackUiState.Loading -> Unit
            is VideoPlaybackUiState.Error -> {
                mediaLoading = false
                mediaError = st.error.toString()
            }
            is VideoPlaybackUiState.Success -> {
                mediaLoading = false
                mediaError = null
                videoInfo = st.info
                relatedVideos = st.related
                val playIdentity = "${st.info.bvid}:${st.info.cid}"
                if (lastLoadedPlayIdentity != playIdentity) {
                    lastLoadedPlayIdentity = playIdentity
                    val playUrlData = PlayUrlData(
                        quality = st.currentQuality,
                        timelength = st.videoDurationMs,
                        durl = null,
                        dash = st.cachedDash,
                        supportFormats = st.qualityIds.zip(st.qualityLabels).map { (id, label) ->
                            com.android.purebilibili.data.model.response.FormatItem(quality = id, newDescription = label)
                        },
                    )
                    val cachedDash = st.cachedDash
                    if (cachedDash != null && cachedDash.video.isNotEmpty()) {
                        controller.loadPlayUrlData(
                            playUrlData = playUrlData,
                            title = st.info.title,
                            bvid = st.info.bvid,
                            cid = st.info.cid,
                            startPositionMs = st.startPosition,
                            preferredQualityId = st.currentQuality,
                        )
                    } else if (st.playUrl.isNotBlank()) {
                        val source = if (!st.audioUrl.isNullOrBlank()) {
                            PlaybackMediaSource.Dash(
                                videoUrl = st.playUrl,
                                audioUrl = st.audioUrl,
                                headers = DefaultPlaybackHeaders.bilibili(),
                                startPositionMs = st.startPosition,
                                videoQualityId = st.currentQuality,
                            )
                        } else {
                            PlaybackMediaSource.Single(
                                url = st.playUrl,
                                headers = DefaultPlaybackHeaders.bilibili(),
                                startPositionMs = st.startPosition,
                            )
                        }
                        controller.loadMediaSource(
                            source = source,
                            title = st.info.title,
                            bvid = st.info.bvid,
                            cid = st.info.cid,
                        )
                    }
                    if (st.info.cid > 0L) {
                        DanmakuContentRepository.getDanmakuRawData(st.info.cid)?.let { xml ->
                            controller.loadDanmakuXml(xml)
                        }
                    }
                    if (st.info.aid > 0L) {
                        commentsLoading = true
                        comments = CommentRepository.getComments(aid = st.info.aid, page = 1, mode = commentSortMode)
                            .getOrNull()?.replies.orEmpty()
                        commentsLoading = false
                    }
                }
            }
        }
    }

    if (pipActive) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                AppText(
                    text = "当前视频正在置顶画中画小窗播放",
                    style = MaterialTheme.typography.titleMedium,
                    color = AppContentColors.primaryText(),
                )
                AppText(
                    text = playerState.title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = AppContentColors.secondaryText(),
                )
                Button(
                    onClick = onRestoreFromPiP,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                ) {
                    Text("关闭小窗并恢复主窗口画面")
                }
            }
        }
        return
    }

    val sidebarContent: @Composable (Modifier) -> Unit = { sidebarModifier ->
        DesktopPlayerCompanionPanel(
            selectedTab = dualPaneSideTab,
            onSelectTab = onDualPaneSideTabChange,
            playerTitle = playerState.title,
            bvid = playerState.bvid,
            videoInfo = videoInfo,
            relatedVideos = relatedVideos,
            bangumiDetail = bangumiDetail,
            comments = comments,
            commentsLoading = commentsLoading,
            commentSortMode = commentSortMode,
            mediaLoading = mediaLoading,
            mediaError = mediaError,
            powerController = powerController,
            onSwitchSortMode = { nextMode ->
                commentSortMode = nextMode
            },
            onSelectRelatedVideo = { related ->
                onNavigate(
                    BiliPaiNavKey.VideoDetail(
                        bvid = related.bvid,
                        cid = related.cid,
                        coverUrl = related.pic,
                        title = related.title,
                    )
                )
            },
            onSelectEpisode = { episode ->
                val seasonId = bangumiDetail?.seasonId ?: 0L
                onNavigate(
                    BiliPaiNavKey.BangumiPlayer(
                        seasonId = seasonId,
                        epId = episode.id,
                        preferredAid = episode.aid,
                    )
                )
            },
            onOpenUpSpace = { mid -> onNavigate(BiliPaiNavKey.Space(mid = mid)) },
            onOpenCommentDetail = { item ->
                onNavigate(BiliPaiNavKey.CommentDetail(oid = item.oid, rootId = item.rpid, type = 1))
            },
            onBack = onBack,
            modifier = sidebarModifier,
        )
    }

    // Keep DesktopPlayerHostScreen at a single persistent Compose call site across
    // Fullscreen <-> DualPane <-> NarrowPane transitions so Win32MpvVideoCanvas (HWND / wid)
    // is never disposed or recreated on fullscreen toggle.
    Column(modifier = Modifier.fillMaxSize()) {
        if (!playerState.isFullscreen && !layoutSpec.isDualPane) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(AppSurfaceTokens.cardContainer())
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DesktopNarrowPaneTab.entries.forEach { tab ->
                    val active = tab == narrowPaneTab
                    Box(
                        modifier = Modifier
                            .clip(AppShapes.container(ContainerLevel.Chip))
                            .background(
                                if (active) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceContainerHigh
                            )
                            .clickable { onNarrowPaneTabChange(tab) }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        Text(
                            text = tab.label,
                            color = if (active) MaterialTheme.colorScheme.onPrimary else AppContentColors.primaryText(),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                Text(
                    text = "单栏适配 (<960dp)",
                    color = AppContentColors.secondaryText(),
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }

        val showVideoPane = playerState.isFullscreen ||
            layoutSpec.isDualPane ||
            narrowPaneTab == DesktopNarrowPaneTab.VIDEO

        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            if (showVideoPane) {
                DesktopPlayerHostScreen(
                    controller = controller,
                    onRequestFullscreenToggle = onRequestFullscreenToggle,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                )
            }
            if (!playerState.isFullscreen) {
                if (layoutSpec.isDualPane) {
                    sidebarContent(
                        Modifier
                            .width(layoutSpec.sidebarWidthDp)
                            .fillMaxHeight()
                    )
                } else if (narrowPaneTab == DesktopNarrowPaneTab.COMMENTS_AND_RECS) {
                    sidebarContent(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DesktopPlayerCompanionPanel(
    selectedTab: DesktopDualPaneSideTab,
    onSelectTab: (DesktopDualPaneSideTab) -> Unit,
    playerTitle: String,
    bvid: String,
    videoInfo: ViewInfo?,
    relatedVideos: List<RelatedVideo>,
    bangumiDetail: BangumiDetail?,
    comments: List<ReplyItem>,
    commentsLoading: Boolean,
    commentSortMode: Int,
    mediaLoading: Boolean,
    mediaError: String?,
    powerController: DesktopPowerController,
    onSwitchSortMode: (Int) -> Unit,
    onSelectRelatedVideo: (RelatedVideo) -> Unit,
    onSelectEpisode: (BangumiEpisode) -> Unit,
    onOpenUpSpace: (Long) -> Unit,
    onOpenCommentDetail: (ReplyItem) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalPlatformContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    var actionStatus by remember(bvid) { mutableStateOf<String?>(null) }

    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress }
            .distinctUntilChanged()
            .collect { scrolling ->
                powerController.setListScrolling(scrolling)
            }
    }

    val atmosphereSpec = rememberThemeAtmosphereSpec()
    Column(
        modifier = modifier
            .themeAtmosphereBackground(
                spec = atmosphereSpec,
                baseColor = AppSurfaceTokens.chromeBackground(),
            )
            .border(width = 0.5.dp, color = AppSurfaceTokens.divider()),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            DesktopDualPaneSideTab.entries.forEach { tab ->
                val selected = tab == selectedTab
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(AppShapes.container(ContainerLevel.Chip))
                        .background(
                            if (selected) MaterialTheme.colorScheme.primaryContainer
                            else AppSurfaceTokens.cardContainer()
                        )
                        .border(
                            width = 0.5.dp,
                            color = if (selected) MaterialTheme.colorScheme.primary else AppSurfaceTokens.divider(),
                            shape = AppShapes.container(ContainerLevel.Chip),
                        )
                        .clickable { onSelectTab(tab) }
                        .padding(vertical = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = tab.label,
                        color = if (selected) MaterialTheme.colorScheme.primary else AppContentColors.primaryText(),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                    )
                }
            }
        }
        HorizontalDivider(color = AppSurfaceTokens.divider())

        if (mediaLoading) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                AppText("正在解析媒体流与弹幕...", style = MaterialTheme.typography.bodySmall)
            }
        }
        if (!mediaError.isNullOrBlank()) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth().padding(12.dp),
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    AppText(
                        text = mediaError,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodySmall,
                    )
                    TextButton(onClick = onBack, contentPadding = PaddingValues(0.dp)) {
                        Text("返回")
                    }
                }
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                AppCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        AppText(
                            text = videoInfo?.title ?: bangumiDetail?.title ?: playerTitle.ifBlank { "等待加载媒体" },
                            color = AppContentColors.primaryText(),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val ownerMid = videoInfo?.owner?.mid ?: 0L
                        if (videoInfo != null && ownerMid > 0L) {
                            Text(
                                text = "UP主: ${videoInfo.owner.name} · 播放 ${videoInfo.stat.view}",
                                color = MaterialTheme.colorScheme.primary,
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.clickable { onOpenUpSpace(ownerMid) },
                            )
                        } else if (bvid.isNotBlank()) {
                            AppText(
                                text = bvid,
                                color = AppContentColors.secondaryText(),
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                        if (videoInfo != null && videoInfo.aid > 0L) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            ActionRepository.likeVideo(videoInfo.aid, true)
                                            actionStatus = "已点赞"
                                            PlatformToastBridge.show(context, "已点赞")
                                        }
                                    },
                                ) { Text("点赞 (${videoInfo.stat.like})") }
                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            ActionRepository.coinVideo(videoInfo.aid, 1, alsoLike = false)
                                            actionStatus = "已投币"
                                            PlatformToastBridge.show(context, "已投币")
                                        }
                                    },
                                ) { Text("投币 (${videoInfo.stat.coin})") }
                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            ActionRepository.toggleWatchLater(aid = videoInfo.aid, add = true)
                                            actionStatus = "已加入稍后再看"
                                            PlatformToastBridge.show(context, "已加入稍后再看")
                                        }
                                    },
                                ) { Text("稍后再看") }
                            }
                            if (!actionStatus.isNullOrBlank()) {
                                AppText(
                                    text = actionStatus.orEmpty(),
                                    color = AppContentColors.accent(),
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                        }
                    }
                }
            }

            when (selectedTab) {
                DesktopDualPaneSideTab.COMMENTS -> {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AppText("评论 (${comments.size})", style = MaterialTheme.typography.labelLarge)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilterChip(
                                    selected = commentSortMode == 3,
                                    onClick = { onSwitchSortMode(3) },
                                    label = { Text("最热") },
                                )
                                FilterChip(
                                    selected = commentSortMode == 2,
                                    onClick = { onSwitchSortMode(2) },
                                    label = { Text("最新") },
                                )
                            }
                        }
                    }
                    if (commentsLoading) {
                        item {
                            AppText("评论加载中...", color = AppContentColors.secondaryText(), style = MaterialTheme.typography.bodySmall)
                        }
                    } else if (comments.isEmpty()) {
                        item {
                            AppText("暂无评论或当前播放无评论区", color = AppContentColors.secondaryText(), style = MaterialTheme.typography.bodySmall)
                        }
                    } else {
                        items(comments, key = { it.rpid }) { item ->
                            AppSurface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenCommentDetail(item) },
                                shape = AppShapes.container(ContainerLevel.Card),
                                color = AppSurfaceTokens.cardContainer(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            text = item.member.uname,
                                            color = MaterialTheme.colorScheme.primary,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Medium,
                                        )
                                        Text(
                                            text = "赞 ${item.like} · 回复 ${item.rcount}",
                                            color = AppContentColors.secondaryText(),
                                            style = MaterialTheme.typography.labelSmall,
                                        )
                                    }
                                    AppText(
                                        text = item.content.message,
                                        color = AppContentColors.primaryText(),
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                            }
                        }
                    }
                }

                DesktopDualPaneSideTab.RECOMMENDATIONS -> {
                    val episodes = bangumiDetail?.episodes.orEmpty()
                    if (episodes.isNotEmpty()) {
                        item {
                            AppText("剧集选集 (${episodes.size})", style = MaterialTheme.typography.labelLarge)
                        }
                        items(episodes, key = { it.id }) { ep ->
                            AppSurface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectEpisode(ep) },
                                shape = AppShapes.container(ContainerLevel.Card),
                                color = AppSurfaceTokens.cardContainer(),
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    AppText(
                                        text = "${ep.title} ${ep.longTitle}".trim(),
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                    if (relatedVideos.isNotEmpty()) {
                        item {
                            AppText("相关推荐 (${relatedVideos.size})", style = MaterialTheme.typography.labelLarge)
                        }
                        items(relatedVideos, key = { it.bvid }) { rel ->
                            AppSurface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectRelatedVideo(rel) },
                                shape = AppShapes.container(ContainerLevel.Card),
                                color = AppSurfaceTokens.cardContainer(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    AppText(
                                        text = rel.title,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    AppText(
                                        text = "${rel.owner.name} · 播放 ${rel.stat.view}",
                                        color = AppContentColors.secondaryText(),
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                }
                            }
                        }
                    } else if (episodes.isEmpty()) {
                        item {
                            AppText("暂无相关推荐视频", color = AppContentColors.secondaryText(), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }

                DesktopDualPaneSideTab.CONTROLS -> {
                    item {
                        AppText(
                            text = "播放画布右侧抽屉包含倍速、Anime4K 超分、画质/音轨/CDN 选线、SRT/VTT/ASS/BCC/JSON 字幕导入导出及 libass GPU 弹幕调节；顶部支持置顶小窗 (PiP) 与自动低开销省电策略。",
                            color = AppContentColors.secondaryText(),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }
    }
}

private class DesktopSeasonSeriesViewModel(
    private val type: String,
    private val id: Long,
    private val mid: Long,
    private val title: String,
    private val ownerName: String,
) : BaseListViewModel(title.ifBlank { "合集/收藏" }) {
    override suspend fun fetchItems(): List<VideoItem> {
        if (id <= 0L) return emptyList()
        return when (type) {
            "season" -> {
                val res = NetworkModule.spaceApi.getSeasonArchives(mid = mid, seasonId = id, pageNum = 1, pageSize = 50)
                check(res.code == 0) { res.message.ifBlank { "加载合集失败 (${res.code})" } }
                res.data?.archives.orEmpty().map { item ->
                    VideoItem(
                        id = item.aid,
                        aid = item.aid,
                        bvid = item.bvid,
                        title = item.title,
                        pic = item.pic,
                        duration = item.duration,
                        pubdate = item.pubdate,
                        owner = Owner(mid = mid, name = item.author.ifBlank { ownerName }),
                        stat = Stat(
                            view = item.stat.view.toInt(),
                            danmaku = item.stat.danmaku.toInt(),
                            reply = item.stat.reply.toInt(),
                        ),
                    )
                }
            }
            "series" -> {
                val res = NetworkModule.spaceApi.getSeriesArchives(mid = mid, seriesId = id, pn = 1, ps = 50)
                check(res.code == 0) { res.message.ifBlank { "加载系列失败 (${res.code})" } }
                res.data?.archives.orEmpty().map { item ->
                    VideoItem(
                        id = item.aid,
                        aid = item.aid,
                        bvid = item.bvid,
                        title = item.title,
                        pic = item.pic,
                        duration = item.duration,
                        pubdate = item.pubdate,
                        owner = Owner(mid = mid, name = item.author.ifBlank { ownerName }),
                        stat = Stat(
                            view = item.stat.view.toInt(),
                            danmaku = item.stat.danmaku.toInt(),
                            reply = item.stat.reply.toInt(),
                        ),
                    )
                }
            }
            "favorite_season" -> {
                val data = FavoriteRepository.getFavoriteSeasonList(seasonId = id, pn = 1).getOrThrow()
                data.medias.orEmpty().map { it.toVideoItem(ownerFallbackMid = mid, ownerFallbackName = ownerName) }
            }
            else -> {
                val data = FavoriteRepository.getFavoriteList(mediaId = id, pn = 1).getOrThrow()
                data.medias.orEmpty().map { it.toVideoItem(ownerFallbackMid = mid, ownerFallbackName = ownerName) }
            }
        }
    }

    init {
        loadData()
    }
}
