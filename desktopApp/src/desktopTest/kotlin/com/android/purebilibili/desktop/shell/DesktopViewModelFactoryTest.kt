package com.android.purebilibili.desktop.shell

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.CreationExtras
import com.android.purebilibili.core.bridge.CoreFeatureRuntime
import com.android.purebilibili.core.bridge.SharedFeatureInit
import com.android.purebilibili.core.platform.AppRuntimeContext
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.PortableStorageConfig
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.desktop.PortableDataPaths
import com.android.purebilibili.feature.audio.bgm.BgmDetailViewModel
import com.android.purebilibili.feature.audio.viewmodel.ListenVideoViewModel
import com.android.purebilibili.feature.bangumi.BangumiHubViewModel
import com.android.purebilibili.feature.bangumi.BangumiViewModel
import com.android.purebilibili.feature.category.CategoryViewModel
import com.android.purebilibili.feature.comment.CommentDetailViewModel
import com.android.purebilibili.feature.dynamic.DynamicDetailViewModel
import com.android.purebilibili.feature.dynamic.DynamicViewModel
import com.android.purebilibili.feature.following.FollowingListViewModel
import com.android.purebilibili.feature.home.HomeViewModel
import com.android.purebilibili.feature.home.WeeklySeriesViewModel
import com.android.purebilibili.feature.list.FavoriteViewModel
import com.android.purebilibili.feature.list.HistoryViewModel
import com.android.purebilibili.feature.live.LiveListViewModel
import com.android.purebilibili.feature.login.LoginViewModel
import com.android.purebilibili.feature.message.InboxViewModel
import com.android.purebilibili.feature.message.feed.AtMeViewModel
import com.android.purebilibili.feature.message.feed.LikeMeViewModel
import com.android.purebilibili.feature.message.feed.ReplyMeViewModel
import com.android.purebilibili.feature.message.feed.SystemNoticeViewModel
import com.android.purebilibili.feature.partition.PartitionFeedViewModel
import com.android.purebilibili.feature.profile.AccountLedgerViewModel
import com.android.purebilibili.feature.profile.ProfileViewModel
import com.android.purebilibili.feature.search.SearchTrendingViewModel
import com.android.purebilibili.feature.search.SearchViewModel
import com.android.purebilibili.feature.search.TopicDetailViewModel
import com.android.purebilibili.feature.settings.LoginActivityViewModel
import com.android.purebilibili.feature.settings.SettingsViewModel
import com.android.purebilibili.feature.settings.SpacePrivacyViewModel
import com.android.purebilibili.feature.settings.share.SettingsShareViewModel
import com.android.purebilibili.feature.settings.webdav.WebDavBackupViewModel
import com.android.purebilibili.feature.space.SpaceViewModel
import com.android.purebilibili.feature.space.SpaceWebVideosViewModel
import com.android.purebilibili.feature.story.StoryViewModel
import com.android.purebilibili.feature.video.viewmodel.VideoCommentViewModel
import com.android.purebilibili.feature.video.viewmodel.VideoEngagementViewModel
import com.android.purebilibili.feature.video.viewmodel.VideoPlaybackViewModel
import com.android.purebilibili.feature.watchlater.WatchLaterViewModel
import java.nio.file.Files
import java.nio.file.Paths
import kotlin.reflect.KClass
import kotlin.test.Test
import kotlin.test.assertNotNull

class DesktopViewModelFactoryTest {

    @Test
    fun `reflective desktop factory instantiates all route ViewModels without crashing`() {
        val buildTmp = Paths.get("build", "tmp").also { Files.createDirectories(it) }
        val tempRoot = Files.createTempDirectory(buildTmp, "bilipai-vm-test")
        try {
            val storage = PortableDataPaths.resolve(overrideDataDir = tempRoot.toString())
            PortableDataPaths.loadOrInitialize(storage)
            AppRuntimeContext.set(
                PlatformContext(
                    PortableStorageConfig(
                        rootDir = storage.rootDir.toString(),
                        configDir = storage.configDir.toString(),
                        dbDir = storage.dbDir.toString(),
                        cacheDir = storage.cacheDir.toString(),
                        imageCacheDir = storage.imageCacheDir.toString(),
                        downloadsDir = storage.downloadsDir.toString(),
                        logsDir = storage.logsDir.toString(),
                        configFile = storage.configFile.toString(),
                    )
                )
            )
            CoreFeatureRuntime.isDebugBuild = false
            SharedFeatureInit.ensureWired()
            TokenManager.init(AppRuntimeContext.require())

            val store = ViewModelStore()
            val provider = ViewModelProvider.create(
                store = store,
                factory = DesktopReflectiveViewModelFactory,
                extras = CreationExtras.Empty,
            )

            val classes: List<KClass<out ViewModel>> = listOf(
                HomeViewModel::class,
                WeeklySeriesViewModel::class,
                ProfileViewModel::class,
                AccountLedgerViewModel::class,
                SettingsViewModel::class,
                SettingsShareViewModel::class,
                WebDavBackupViewModel::class,
                SpacePrivacyViewModel::class,
                LoginActivityViewModel::class,
                DynamicViewModel::class,
                DynamicDetailViewModel::class,
                SearchViewModel::class,
                SearchTrendingViewModel::class,
                TopicDetailViewModel::class,
                PartitionFeedViewModel::class,
                CategoryViewModel::class,
                ListenVideoViewModel::class,
                BgmDetailViewModel::class,
                VideoPlaybackViewModel::class,
                VideoEngagementViewModel::class,
                VideoCommentViewModel::class,
                CommentDetailViewModel::class,
                StoryViewModel::class,
                SpaceViewModel::class,
                SpaceWebVideosViewModel::class,
                FollowingListViewModel::class,
                HistoryViewModel::class,
                FavoriteViewModel::class,
                WatchLaterViewModel::class,
                BangumiViewModel::class,
                BangumiHubViewModel::class,
                LiveListViewModel::class,
                LoginViewModel::class,
                InboxViewModel::class,
                AtMeViewModel::class,
                LikeMeViewModel::class,
                ReplyMeViewModel::class,
                SystemNoticeViewModel::class,
            )

            for (vmClass in classes) {
                val instance = provider[vmClass]
                assertNotNull(instance, "Expected non-null ViewModel for ${vmClass.simpleName}")
            }
            store.clear()
        } finally {
            tempRoot.toFile().deleteRecursively()
        }
    }
}
