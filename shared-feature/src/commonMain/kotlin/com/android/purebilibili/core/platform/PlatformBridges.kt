package com.android.purebilibili.core.platform

import com.android.purebilibili.core.bridge.PluginFeatureHooks
import kotlinx.coroutines.flow.Flow

/** Re-exported scheduler contract from `:core-data` for `:shared-feature` and feature modules. */
typealias SharedBackgroundTaskScheduler = BackgroundTaskScheduler

object SharedTaskSchedulerBridge {
    fun default(context: PlatformContext = AppRuntimeContext.require()): BackgroundTaskScheduler =
        PlatformBackgroundTaskScheduler.default(context)
}

/** Platform-neutral JS sandbox execution contract for `.bpx.js` and `.bilipai.js` plugins. */
data class JsExecutionRequest(
    val script: String,
    val entryCall: String,
    val timeoutMs: Long = 10_000L,
    val networkDomains: List<String> = emptyList(),
    val storageNamespace: String = "default",
    val pluginId: String = "",
)

data class JsExecutionResult(
    val success: Boolean,
    val jsonPayload: String? = null,
    val errorMessage: String? = null,
    val logs: List<String> = emptyList(),
)

interface JsSandboxHostBridge {
    suspend fun httpGet(url: String, headers: Map<String, String> = emptyMap()): String
    suspend fun httpPost(url: String, body: String, headers: Map<String, String> = emptyMap()): String
    fun parseHtmlJson(html: String, cssSelector: String? = null): String
    fun storageGet(namespace: String, key: String): String?
    fun storageSet(namespace: String, key: String, value: String)
    fun storageRemove(namespace: String, key: String)
    fun log(level: String, message: String)
    fun emitPartial(jsonPayload: String) {}
}

interface JsSandboxEngine {
    val engineName: String
    suspend fun evaluate(
        request: JsExecutionRequest,
        hostBridge: JsSandboxHostBridge? = null,
    ): JsExecutionResult
    fun disposeIdleContexts() {}
}

expect object PlatformJsSandboxEngine {
    fun registerAndroidDelegate(factory: (PlatformContext) -> JsSandboxEngine)
    fun create(context: PlatformContext = AppRuntimeContext.require()): JsSandboxEngine
}

/** Platform file picker & save dialog abstraction (SAF on Android, AWT/Win32 on Desktop). */
data class PickedFileResult(
    val name: String,
    val path: String?,
    val mimeType: String?,
    val source: PlatformInputSource,
)

data class SaveFileRequest(
    val suggestedName: String,
    val mimeType: String = "application/octet-stream",
    val allowedExtensions: List<String> = emptyList(),
)

interface PlatformFilePickerDelegate {
    suspend fun pickOpenFile(mimeTypes: List<String> = listOf("*/*")): PickedFileResult?
    suspend fun pickSaveTarget(request: SaveFileRequest): String?
    suspend fun pickDirectory(): String?
}

expect object PlatformFilePicker {
    fun registerDelegate(delegate: PlatformFilePickerDelegate?)
    suspend fun pickOpenFile(mimeTypes: List<String> = listOf("*/*")): PickedFileResult?
    suspend fun pickSaveTarget(request: SaveFileRequest): String?
    suspend fun pickDirectory(): String?
}

/** Platform share & clipboard bridge (Intent.ACTION_SEND on Android, Clipboard + export on Desktop). */
expect object PlatformShareBridge {
    fun shareText(context: PlatformContext, text: String, title: String? = null): Boolean
    fun shareFile(context: PlatformContext, filePath: String, mimeType: String, title: String? = null): Boolean
    fun shareImageBytes(context: PlatformContext, imageBytes: ByteArray, fileName: String, title: String? = null): Boolean
    fun copyToClipboard(context: PlatformContext, label: String, text: String): Boolean
}

/** Platform toast / transient message bridge. */
data class PlatformToastEvent(
    val message: String,
    val isLong: Boolean = false,
    val timestampMs: Long = monotonicElapsedMs(),
)

expect object PlatformToastBridge {
    fun show(context: PlatformContext, message: String, isLong: Boolean = false)
    fun observeEvents(): Flow<PlatformToastEvent>
}

/** External browser & on-demand embedded web presentation (WebView on Android, Browser/WebView2 on Desktop). */
data class WebPresentationRequest(
    val url: String,
    val title: String = "",
    val mobileUserAgent: Boolean = false,
    val preferEmbedded: Boolean = false,
)

expect object ExternalWebPresenter {
    fun registerEmbeddedHandler(handler: ((PlatformContext, WebPresentationRequest) -> Boolean)?)
    fun open(context: PlatformContext, request: WebPresentationRequest): Boolean
}

/** Local network discovery & LAN IPv4 selection (ConnectivityManager on Android, NetworkInterface on Desktop). */
data class LocalNetworkInterfaceInfo(
    val name: String,
    val displayName: String,
    val ipv4Address: String,
    val supportsMulticast: Boolean,
    val isVirtualOrTunnel: Boolean,
)

expect object LocalNetworkDiscovery {
    fun listIpv4Interfaces(context: PlatformContext = AppRuntimeContext.require()): List<LocalNetworkInterfaceInfo>
    fun selectPrimaryLanIpv4(context: PlatformContext = AppRuntimeContext.require()): String?
    fun hasRawLocalNetworkAccess(context: PlatformContext = AppRuntimeContext.require()): Boolean
}

/** On-device frame OCR contract (ML Kit on Android, Windows.Media.Ocr on Desktop). */
data class OcrTextBlock(
    val text: String,
    val left: Float = 0f,
    val top: Float = 0f,
    val right: Float = 0f,
    val bottom: Float = 0f,
)

data class OcrRecognitionResult(
    val fullText: String,
    val blocks: List<OcrTextBlock> = emptyList(),
    val engineName: String,
    val available: Boolean = true,
    val errorMessage: String? = null,
)

interface FrameOcrDelegate {
    fun isAvailable(context: PlatformContext): Boolean
    suspend fun recognizeImageBytes(
        context: PlatformContext,
        imageBytes: ByteArray,
        languageTag: String,
    ): OcrRecognitionResult
}

expect object FrameOcrEngine {
    fun registerDelegate(delegate: FrameOcrDelegate?)
    fun isAvailable(context: PlatformContext = AppRuntimeContext.require()): Boolean
    suspend fun recognizeImageBytes(
        context: PlatformContext = AppRuntimeContext.require(),
        imageBytes: ByteArray,
        languageTag: String = "zh-Hans",
    ): OcrRecognitionResult
}

/** Local biometric / Windows Hello / PIN authentication bridge. */
data class LocalAuthCapabilities(
    val available: Boolean,
    val methodLabel: String,
    val requiresFallbackPin: Boolean = false,
)

data class LocalAuthOutcome(
    val authenticated: Boolean,
    val cancelled: Boolean = false,
    val errorMessage: String? = null,
)

interface LocalAuthDelegate {
    fun capabilities(context: PlatformContext): LocalAuthCapabilities
    suspend fun authenticate(context: PlatformContext, title: String, subtitle: String): LocalAuthOutcome
}

expect object LocalAuthBridge {
    fun registerDelegate(delegate: LocalAuthDelegate?)
    fun capabilities(context: PlatformContext = AppRuntimeContext.require()): LocalAuthCapabilities
    suspend fun authenticate(
        context: PlatformContext = AppRuntimeContext.require(),
        title: String,
        subtitle: String = "",
    ): LocalAuthOutcome
}

/** Push & local notification dispatch bridge (NotificationCompat/FCM on Android, SystemTray/Toast on Desktop). */
data class PushNotificationPayload(
    val id: String,
    val title: String,
    val body: String,
    val channelId: String = "general",
    val deepLinkRoute: String? = null,
)

fun interface PushNotificationPoster {
    fun post(context: PlatformContext, payload: PushNotificationPayload): Boolean
}

expect object PushNotificationBridge {
    fun registerPoster(poster: PushNotificationPoster?)
    fun hasPermission(context: PlatformContext = AppRuntimeContext.require()): Boolean
    fun post(context: PlatformContext = AppRuntimeContext.require(), payload: PushNotificationPayload): Boolean
    fun observeDesktopNotifications(): Flow<PushNotificationPayload>
}

/** Platform string lookup bridge (`R.string.*` mapper on Android, key-based UTF-8 table on Desktop). */
expect object PlatformStringResolver {
    fun registerKeyTable(entries: Map<String, String>)
    fun registerResIdLookup(lookup: (PlatformContext, Int, Array<out Any>) -> String)
    fun resolve(context: PlatformContext = AppRuntimeContext.require(), key: String, fallback: String = key, vararg args: Any): String
    fun resolveByResId(context: PlatformContext = AppRuntimeContext.require(), resId: Int, fallback: String = "", vararg args: Any): String
}

internal fun defaultCdnPreferenceFallback(): String = PluginFeatureHooks.defaultCdnServiceStorageValueProvider()
