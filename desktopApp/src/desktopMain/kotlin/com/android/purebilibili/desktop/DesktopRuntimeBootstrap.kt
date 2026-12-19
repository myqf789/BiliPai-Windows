package com.android.purebilibili.desktop

import com.android.purebilibili.core.bridge.CoreFeatureRuntime
import com.android.purebilibili.core.bridge.SharedFeatureInit
import com.android.purebilibili.core.network.CoreNetworkConfig
import com.android.purebilibili.core.network.NetworkModule
import com.android.purebilibili.core.network.WbiKeyManager
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.PlatformLog
import com.android.purebilibili.core.plugin.PluginManager
import com.android.purebilibili.core.plugin.json.JsonPluginManager
import com.android.purebilibili.core.store.ContentFilterRules
import com.android.purebilibili.core.store.PlayerSettingsCache
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.data.repository.BlockedUpRepository
import com.android.purebilibili.data.repository.VideoRepository
import com.android.purebilibili.feature.plugin.AdFilterPlugin
import com.android.purebilibili.feature.plugin.Anime4KPlugin
import com.android.purebilibili.feature.plugin.BiliPaiFeedFilterPlugin
import com.android.purebilibili.feature.plugin.CdnRegionPlugin
import com.android.purebilibili.feature.plugin.DanmakuEnhancePlugin
import com.android.purebilibili.feature.plugin.EyeProtectionPlugin
import com.android.purebilibili.feature.plugin.HomeFeedAnonymizerPlugin
import com.android.purebilibili.feature.plugin.SponsorBlockPlugin
import com.android.purebilibili.feature.plugin.SubscriptionFeedPlugin
import com.android.purebilibili.feature.plugin.TodayWatchPlugin
import com.android.purebilibili.feature.plugin.dlna.DlnaCastPlugin
import com.android.purebilibili.feature.plugin.googlecast.GoogleCastPlugin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Shared Desktop startup runtime bootstrapper aligning `:desktopApp` initialization
 * with Android's [PureApplication] startup sequence so plugins, repositories, network,
 * content filter rules, and Liquid Glass defaults are ready before UI mounts.
 */
object DesktopRuntimeBootstrap {
    private val bootstrapScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var initializedContextKey: String? = null

    fun initialize(
        appPlatformContext: PlatformContext,
        appVersionName: String = "0.11.9",
        appVersionCode: Int = 643,
        githubRepoSlug: String = "myqf789/BiliPai-Windows",
        applyVisualDefaults: Boolean = true,
        collectContentFilterRulesFlow: Boolean = true,
        prewarmNetworkStorage: Boolean = true,
    ) {
        val contextKey = appPlatformContext.storageConfig.configDir
        synchronized(this) {
            CoreFeatureRuntime.isDebugBuild = false
            CoreFeatureRuntime.isDesktopRuntime = true
            CoreFeatureRuntime.versionName = appVersionName
            CoreFeatureRuntime.versionCode = appVersionCode
            CoreFeatureRuntime.githubRepoSlug = githubRepoSlug
            SharedFeatureInit.ensureWired()
            PluginManager.initialize(appPlatformContext)
            NetworkModule.init(
                appPlatformContext,
                CoreNetworkConfig(
                    debug = false,
                    allowHardcodedDnsFallback = true,
                    appVersionName = appVersionName,
                    log = { level, tag, message, error ->
                        when (level) {
                            "D" -> PlatformLog.d(tag, message)
                            "W" -> PlatformLog.w(tag, message, error)
                            "E" -> PlatformLog.e(tag, message, error)
                        }
                    },
                    isPrivacyModeEnabled = SettingsManager::isPrivacyModeEnabledSync,
                ),
            )
            TokenManager.init(appPlatformContext)
            WbiKeyManager.restoreFromStorage(appPlatformContext)
            VideoRepository.init(appPlatformContext)
            PlayerSettingsCache.init(appPlatformContext)
            registerBuiltinPlugins()
            ContentFilterRules.prepareProcessCollector()
            ContentFilterRules.seedDefaultIfUnset()

            runBlocking(Dispatchers.IO) {
                TokenManager.awaitRestore(2_000L)
                withTimeoutOrNull(500L) {
                    runCatching {
                        val initialRules = ContentFilterRules.observeSettings(appPlatformContext).first()
                        ContentFilterRules.seedDefaultIfUnset(initialRules)
                    }
                }
                if (applyVisualDefaults) {
                    runCatching {
                        SettingsManager.applyDesktopRecommendedVisualDefaultsIfNeeded(appPlatformContext)
                    }.onFailure { err ->
                        PlatformLog.w("DesktopBootstrap", "Failed applying desktop visual defaults", err)
                    }
                }
                withTimeoutOrNull(2_000L) {
                    PluginManager.awaitPluginReady(
                        "bilipai_feed_filter",
                        awaitContentRules = false,
                    )
                }
                if (!collectContentFilterRulesFlow) {
                    withTimeoutOrNull(500L) {
                        ContentFilterRules.collect(appPlatformContext, flowOf(emptySet()))
                    }
                }
            }

            if (initializedContextKey != contextKey) {
                initializedContextKey = contextKey
                bootstrapScope.launch {
                    if (collectContentFilterRulesFlow) {
                        launch {
                            val blockedMidsFlow = BlockedUpRepository(appPlatformContext)
                                .getAllBlockedUps()
                                .onStart { emit(emptyList()) }
                                .catch { err ->
                                    PlatformLog.w("DesktopBootstrap", "BlockedUpRepository flow fallback", err)
                                    emit(emptyList())
                                }
                                .map { users -> users.map { it.mid }.toSet() }
                            runCatching {
                                ContentFilterRules.collect(appPlatformContext, blockedMidsFlow)
                            }.onFailure { err ->
                                PlatformLog.w("DesktopBootstrap", "ContentFilterRules collector stopped", err)
                                ContentFilterRules.seedDefaultIfUnset()
                            }
                        }
                    }
                    if (prewarmNetworkStorage) {
                        launch {
                            runCatching { NetworkModule.prewarmHomeHosts() }
                                .onFailure { err -> PlatformLog.w("DesktopBootstrap", "Host DNS prewarm failed", err) }
                        }
                        launch {
                            runCatching { WbiKeyManager.prewarmStorage(appPlatformContext) }
                                .onFailure { err -> PlatformLog.w("DesktopBootstrap", "WBI storage prewarm failed", err) }
                        }
                    }
                    launch {
                        runCatching { JsonPluginManager.initialize(appPlatformContext) }
                            .onFailure { err -> PlatformLog.w("DesktopBootstrap", "JsonPluginManager init failed", err) }
                    }
                }
            }
        }
    }

    private fun registerBuiltinPlugins() {
        PluginManager.register(SponsorBlockPlugin())
        PluginManager.register(AdFilterPlugin())
        PluginManager.register(Anime4KPlugin())
        PluginManager.register(DanmakuEnhancePlugin())
        PluginManager.register(EyeProtectionPlugin())
        PluginManager.register(TodayWatchPlugin())
        PluginManager.register(CdnRegionPlugin())
        PluginManager.register(HomeFeedAnonymizerPlugin())
        PluginManager.register(DlnaCastPlugin())
        PluginManager.register(GoogleCastPlugin())
        PluginManager.register(BiliPaiFeedFilterPlugin())
        PluginManager.register(SubscriptionFeedPlugin())
    }
}
