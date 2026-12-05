package com.android.purebilibili.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.store.CardTransitionMethod
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlin.concurrent.Volatile

/**
 * Decouples `:shared-feature` settings screens from `:app`-only components:
 * - PerformanceCaptureSection / PerformanceHistoryScreen / ProcessMemoryScreen
 * - GamepadControlSettingsBody / gamepadConnectedFlow
 * - BiliPaiIconLiveColorEditor
 * - MessageNotificationSettingsScreen / CustomPushSettingsScreen
 * - AppBuildVerificationRuntime
 *
 * Desktop provides rich JVM-based implementations (JVM memory stats, etc.).
 * Android `:app` registers its own platform implementations.
 */
@Stable
object SettingsPlatformHostBridge {

    // ---- Performance / Diagnostics ----

    /** Composable providing the platform-specific performance capture section (desktop = JVM memory). */
    @Volatile
    var performanceCaptureSection: (@Composable () -> Unit)? = null

    /** Parameterized performance capture section with memory/history navigation callbacks. */
    @Volatile
    var performanceCaptureCardSection: (@Composable (onOpenMemory: () -> Unit, onOpenHistory: () -> Unit) -> Unit)? = null

    /** Title of the performance capture section. */
    @Volatile
    var performanceCaptureSectionTitle: String = "性能调试"

    /** Emits whether frame/performance capture is currently recording. */
    @Volatile
    var performanceCaptureRunningFlow: StateFlow<Boolean> = MutableStateFlow(false)

    /** Composable providing the platform-specific process memory screen (desktop = JVM heap breakdown). */
    @Volatile
    var processMemorySection: (@Composable () -> Unit)? = null

    /** Composable providing the full performance history chart screen. */
    @Volatile
    var performanceHistorySection: (@Composable () -> Unit)? = null

    // ---- Gamepad ----

    /** Composable providing gamepad control settings body. */
    @Volatile
    var gamepadSettingsContent: (@Composable () -> Unit)? = null

    /** Parameterized gamepad control settings body used by both settings and plugin center. */
    @Volatile
    var gamepadSettingsBody: (@Composable (showMasterSwitch: Boolean, modifier: Modifier) -> Unit)? = null

    /** Flow emitting whether a gamepad is currently connected. */
    @Volatile
    var gamepadConnectedFlow: StateFlow<Boolean> = MutableStateFlow(false)

    // ---- Launcher Icon Editor ----

    /** Composable providing the launcher icon live color editor (Android only, null on Desktop). */
    @Volatile
    var biliPaiIconLiveColorEditor: (@Composable () -> Unit)? = null

    // ---- Notifications ----

    /** Composable providing the message notification settings section. */
    @Volatile
    var notificationSettingsSection: (@Composable () -> Unit)? = null

    /** Full parameterized message notification settings content with custom push navigation callback. */
    @Volatile
    var notificationSettingsScreenContent: (@Composable (onCustomPushClick: () -> Unit) -> Unit)? = null

    /** Flow providing the notification settings summary text. */
    @Volatile
    var notificationSummaryFlow: Flow<String?>? = null

    /** Composable providing the custom push settings section. */
    @Volatile
    var customPushSettingsSection: (@Composable () -> Unit)? = null

    /** Full custom push settings content hosted by `:app`. */
    @Volatile
    var customPushSettingsScreenContent: (@Composable () -> Unit)? = null

    // ---- Build Verification ----

    /** Provides extra build verification metadata text. Null means not available. */
    @Volatile
    var buildVerificationExtraProvider: (() -> String?)? = null

    /** Composable providing the full build verification section. */
    @Volatile
    var buildVerificationSection: (@Composable () -> Unit)? = null

    // ---- Agreement / Telemetry ----

    /** Called when the user accepts the user agreement (Android telemetry init, etc.). */
    @Volatile
    var onAgreementAccepted: (() -> Unit)? = null

    /** Analytics hook for setting changes (optional host-provided telemetry). */
    @Volatile
    var logSettingChange: ((settingName: String, value: String) -> Unit)? = null

    /** Analytics hook for feature-level UI actions (optional host-provided telemetry). */
    @Volatile
    var logFeatureAction: ((feature: String, action: String) -> Unit)? = null

    /** Analytics hook for scene recipe application (optional host-provided telemetry). */
    @Volatile
    var logRecipeApplied: ((category: String, recipeId: String) -> Unit)? = null

    /** Analytics hook for settings/WebDAV backup actions. */
    @Volatile
    var logBackupAction: ((backupType: String, action: String) -> Unit)? = null

    // ---- App Icon Settings ----

    /** Icon for the current app launcher theme (used in IconSettingsScreen). */
    @Volatile
    var currentAppIconVector: (() -> ImageVector?)? = null

    // ---- Update / Download ----

    /** Schedule an app update download task on this platform. */
    @Volatile
    var scheduleAppUpdateDownload: ((context: PlatformContext, downloadUrl: String, versionName: String) -> Unit)? = null

    // ---- Wallpaper (Android S+ only) ----

    /** Composable providing the wallpaper color compatibility settings (Android S+ only, null on Desktop). */
    @Volatile
    var wallpaperCompatibilitySettings: (@Composable () -> Unit)? = null

    // ---- Card Transition Capability ----

    data class VideoTransitionCapabilitySnapshot(
        val available: Boolean = false,
        val method: CardTransitionMethod = CardTransitionMethod.STANDARD,
        val configurableBlur: Boolean = false,
    )

    @Volatile
    var videoCardTransitionLastOpenedMethodFlow: StateFlow<CardTransitionMethod?> = MutableStateFlow(null)

    @Volatile
    var videoCardTransitionCapabilityProvider: ((context: PlatformContext, method: CardTransitionMethod) -> VideoTransitionCapabilitySnapshot)? = null

    // ---- Reset ----

    /** Reset to defaults (for testing). */
    fun reset() {
        performanceCaptureSection = null
        performanceCaptureCardSection = null
        performanceCaptureSectionTitle = "性能调试"
        performanceCaptureRunningFlow = MutableStateFlow(false)
        processMemorySection = null
        performanceHistorySection = null
        gamepadSettingsContent = null
        gamepadSettingsBody = null
        gamepadConnectedFlow = MutableStateFlow(false)
        biliPaiIconLiveColorEditor = null
        notificationSettingsSection = null
        notificationSettingsScreenContent = null
        notificationSummaryFlow = null
        customPushSettingsSection = null
        customPushSettingsScreenContent = null
        buildVerificationExtraProvider = null
        buildVerificationSection = null
        onAgreementAccepted = null
        logSettingChange = null
        logFeatureAction = null
        logRecipeApplied = null
        logBackupAction = null
        currentAppIconVector = null
        scheduleAppUpdateDownload = null
        wallpaperCompatibilitySettings = null
        videoCardTransitionLastOpenedMethodFlow = MutableStateFlow(null)
        videoCardTransitionCapabilityProvider = null
    }
}
