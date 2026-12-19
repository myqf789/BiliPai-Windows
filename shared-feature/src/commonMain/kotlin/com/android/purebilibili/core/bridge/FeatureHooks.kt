package com.android.purebilibili.core.bridge

import com.android.purebilibili.core.platform.PlatformContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlin.concurrent.Volatile

/**
 * Runtime metadata and cross-layer callbacks provided by the entry application (:app / :desktopApp)
 * so `:shared-feature` stays decoupled from `BuildConfig` and `feature` packages.
 */
object CoreFeatureRuntime {
    @Volatile
    var isDebugBuild: Boolean = false

    @Volatile
    var versionName: String = "0.10.6"

    @Volatile
    var versionCode: Int = 624

    @Volatile
    var isDesktopRuntime: Boolean = false

    @Volatile
    var githubRepoSlug: String = "jay3-yy/BiliPai"

    @Volatile
    var isLargeScreenOverride: Boolean? = null

    @Volatile
    var buildType: String = "release"

    @Volatile
    var buildCommitSha: String = ""

    @Volatile
    var verboseDebugLogsEnabled: Boolean = false

    @Volatile
    var verboseRuntimeLogPersistenceEnabled: Boolean = false
}

/**
 * Decouples `:shared-feature` (`SettingsManager`, `core/ui`) from `core/plugin` and `feature/plugin`
 * while plugin implementations remain in `:app` (or are migrated by feature workers).
 */
object PluginFeatureHooks {
    @Volatile
    var onSponsorBlockEnabledChanged: ((Boolean) -> Unit)? = null

    @Volatile
    var defaultCdnServiceStorageValueProvider: () -> String = { "default" }

    @Volatile
    var lottiePlaybackAllowedProvider: () -> Boolean = { true }
}

/**
 * Decouples `:shared-feature` components from `feature/home`, `feature/video`, `feature/settings`.
 */
object HomeEntryHooks {
    @Volatile
    var onHomeMemoryTrimRequested: ((Int) -> Unit)? = null

    @Volatile
    var onOpenVideoRequested: ((bvid: String, cid: Long) -> Unit)? = null

    @Volatile
    var onThemeConfigurationChanged: (() -> Unit)? = null
}

/**
 * Decouples `core/theme/AppThemeLauncherIcon.kt` from `:app`'s `AppLauncherIconSync`.
 */
object AppThemeLauncherHooks {
    @Volatile
    var onSyncThemeIcon: (PlatformContext, Int) -> Unit = { _, _ -> }
}

/**
 * Decouples `core/util/WindowSizeUtils.kt` from `:app`'s `GamepadControlEngine`.
 */
object GamepadInputHooks {
    @Volatile
    var hasConnectedGamepad: (PlatformContext) -> Boolean = { false }
}

data class AbnormalExitDiagnosticMeta(
    val exitTimestampMillis: Long? = null,
    val nativeTraceSummary: String? = null,
    val rawTraceBytes: ByteArray? = null,
)

/**
 * Decouples `core/util/Logger.kt` from `:app`'s `core/performance` native/exit diagnostics.
 */
object DiagnosticExportHooks {
    @Volatile
    var collectDiagnosticLines: (PlatformContext) -> List<String> = { emptyList() }

    @Volatile
    var onStartupStage: (String) -> Unit = {}

    @Volatile
    var extractAbnormalExitMeta: (Throwable) -> AbnormalExitDiagnosticMeta? = { null }

    @Volatile
    var recentProcessExitSummaries: (PlatformContext) -> List<String> = { emptyList() }

    @Volatile
    var retainedProfileArtifacts: (PlatformContext) -> List<String> = { emptyList() }

    @Volatile
    var copyRetainedProfileArtifactsToDir: (PlatformContext, String) -> List<String> = { _, _ -> emptyList() }
}

/**
 * Decouples `core/ui/blur/RecoverableVisualEffects.kt` from `:app`'s `BackgroundManager`.
 */
object AppLifecycleHooks {
    @Volatile
    var isInBackgroundFlow: StateFlow<Boolean> = MutableStateFlow(false)
}

/**
 * Decouples `core/ui/performance/RuntimeVisualGuardLocals.kt` from `:app`'s `DeviceThermalMonitor`.
 */
object ThermalMonitorHooks {
    @Volatile
    var ensureStarted: (PlatformContext) -> Unit = {}
}

/**
 * Decouples `core/ui/transition/VideoCardTransitionDiagnostics.kt` from `:app`'s `PerformanceCapture`.
 */
object PerformanceTraceHooks {
    @Volatile
    var beginNavigationWork: (String) -> Any? = { null }

    @Volatile
    var finishNavigationWork: (Any?) -> Unit = {}
}

/**
 * Decouples `core/util/ShareUtils.kt` from `:app`'s `AnalyticsHelper`.
 */
object AnalyticsShareHooks {
    @Volatile
    var logShare: (bvid: String, channel: String) -> Unit = { _, _ -> }
}

/**
 * Decouples `:shared-feature` screens/stores from `:app`'s `AnalyticsHelper`.
 */
object AnalyticsTelemetryHooks {
    @Volatile
    var setEnabled: (Boolean) -> Unit = {}

    @Volatile
    var syncUserContext: (mid: Long?, isVip: Boolean?, privacyModeEnabled: Boolean?) -> Unit = { _, _, _ -> }

    @Volatile
    var logScreenView: (screenName: String, screenClass: String?) -> Unit = { _, _ -> }

    @Volatile
    var logSearch: (query: String) -> Unit = {}

    @Volatile
    var logSearchResultClick: (position: Int, resultSection: String) -> Unit = { _, _ -> }

    @Volatile
    var logLike: (videoId: String, isLiked: Boolean) -> Unit = { _, _ -> }

    @Volatile
    var logDislike: (videoId: String, isDisliked: Boolean) -> Unit = { _, _ -> }

    @Volatile
    var logFavorite: (videoId: String, isFavorited: Boolean) -> Unit = { _, _ -> }

    @Volatile
    var logFollow: (userId: String, isFollowed: Boolean) -> Unit = { _, _ -> }

    @Volatile
    var logCoin: (videoId: String, coinCount: Int) -> Unit = { _, _ -> }

    @Volatile
    var logLogin: (method: String) -> Unit = {}

    @Volatile
    var logLogout: () -> Unit = {}

    @Volatile
    var logSponsorBlockSkip: (videoId: String, segmentType: String) -> Unit = { _, _ -> }
}

/**
 * Decouples `SettingsManager` privacy-mode toggle from Android Quick Settings Tile updates.
 */
object PrivacyModeTileHooks {
    @Volatile
    var onPrivacyModeChanged: (PlatformContext) -> Unit = {}
}

/**
 * Decouples `AppLanguage` and `SettingsManager` from Android `AppCompatDelegate` locale/night-mode APIs.
 */
object AppLocaleAndNightModeHooks {
    @Volatile
    var onApplyLanguageValue: (Int) -> Unit = {}

    @Volatile
    var onApplyNightModeValue: (Int) -> Unit = {}
}

/**
 * Decouples `CardPositionManager` from Android-only `VideoCardSourceInstances`.
 */
object VideoCardSourceInstancesHooks {
    @Volatile
    var onRecordClick: (bvid: String, bounds: androidx.compose.ui.geometry.Rect) -> Unit = { _, _ -> }
}

/**
 * Decouples `CacheUtils` from Android-only Media3 `PlaybackMediaCache`.
 */
object PlaybackMediaCacheHooks {
    @Volatile
    var estimateBytes: (PlatformContext) -> Long = { 0L }

    @Volatile
    var clear: (PlatformContext) -> Result<Unit> = { Result.success(Unit) }
}
