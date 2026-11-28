package com.android.purebilibili.core.platform

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.core.content.FileProvider
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import java.io.File
import java.net.Inet4Address
import java.net.NetworkInterface
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicReference

actual object PlatformJsSandboxEngine {
    private val delegateRef = AtomicReference<((PlatformContext) -> JsSandboxEngine)?>(null)

    actual fun registerAndroidDelegate(factory: (PlatformContext) -> JsSandboxEngine) {
        delegateRef.set(factory)
    }

    actual fun create(context: PlatformContext): JsSandboxEngine {
        val factory = delegateRef.get()
        if (factory != null) return factory(context.appScopeContext())
        return object : JsSandboxEngine {
            override val engineName: String = "android-unregistered"
            override suspend fun evaluate(
                request: JsExecutionRequest,
                hostBridge: JsSandboxHostBridge?,
            ): JsExecutionResult = JsExecutionResult(
                success = false,
                errorMessage = "Android JsSandboxEngine delegate not registered yet",
            )
        }
    }
}

actual object PlatformFilePicker {
    private val delegateRef = AtomicReference<PlatformFilePickerDelegate?>(null)

    actual fun registerDelegate(delegate: PlatformFilePickerDelegate?) {
        delegateRef.set(delegate)
    }

    actual suspend fun pickOpenFile(mimeTypes: List<String>): PickedFileResult? =
        delegateRef.get()?.pickOpenFile(mimeTypes)

    actual suspend fun pickSaveTarget(request: SaveFileRequest): String? =
        delegateRef.get()?.pickSaveTarget(request)

    actual suspend fun pickDirectory(): String? =
        delegateRef.get()?.pickDirectory()
}

actual object PlatformShareBridge {
    actual fun shareText(context: PlatformContext, text: String, title: String?): Boolean = runCatching {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
            if (!title.isNullOrBlank()) putExtra(Intent.EXTRA_SUBJECT, title)
        }
        val chooser = Intent.createChooser(intent, title ?: "分享").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
        true
    }.getOrElse {
        PlatformLog.w("PlatformShareBridge", "shareText failed: ${it.message}", it)
        false
    }

    actual fun shareFile(context: PlatformContext, filePath: String, mimeType: String, title: String?): Boolean =
        runCatching {
            val file = File(filePath)
            if (!file.isFile) return false
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                if (!title.isNullOrBlank()) putExtra(Intent.EXTRA_SUBJECT, title)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, title ?: "分享").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        }.getOrElse {
            PlatformLog.w("PlatformShareBridge", "shareFile failed: ${it.message}", it)
            false
        }

    actual fun shareImageBytes(
        context: PlatformContext,
        imageBytes: ByteArray,
        fileName: String,
        title: String?,
    ): Boolean = runCatching {
        val dir = File(context.cacheDir, "shared_images").apply { mkdirs() }
        val file = File(dir, fileName.ifBlank { "share_${System.currentTimeMillis()}.png" })
        file.writeBytes(imageBytes)
        shareFile(context, file.absolutePath, "image/png", title)
    }.getOrElse { false }

    actual fun copyToClipboard(context: PlatformContext, label: String, text: String): Boolean = runCatching {
        val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return false
        manager.setPrimaryClip(ClipData.newPlainText(label, text))
        true
    }.getOrElse { false }
}

actual object PlatformToastBridge {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val events = MutableSharedFlow<PlatformToastEvent>(extraBufferCapacity = 16)

    actual fun show(context: PlatformContext, message: String, isLong: Boolean) {
        events.tryEmit(PlatformToastEvent(message = message, isLong = isLong))
        val appCtx = context.appScopeContext()
        val duration = if (isLong) Toast.LENGTH_LONG else Toast.LENGTH_SHORT
        if (Looper.myLooper() == Looper.getMainLooper()) {
            Toast.makeText(appCtx, message, duration).show()
        } else {
            mainHandler.post { Toast.makeText(appCtx, message, duration).show() }
        }
    }

    actual fun observeEvents(): Flow<PlatformToastEvent> = events.asSharedFlow()
}

actual object ExternalWebPresenter {
    private val embeddedHandler = AtomicReference<((PlatformContext, WebPresentationRequest) -> Boolean)?>(null)

    actual fun registerEmbeddedHandler(handler: ((PlatformContext, WebPresentationRequest) -> Boolean)?) {
        embeddedHandler.set(handler)
    }

    actual fun open(context: PlatformContext, request: WebPresentationRequest): Boolean {
        if (request.preferEmbedded) {
            embeddedHandler.get()?.invoke(context, request)?.let { if (it) return true }
        }
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(request.url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrElse { false }
    }
}

actual object LocalNetworkDiscovery {
    actual fun listIpv4Interfaces(context: PlatformContext): List<LocalNetworkInterfaceInfo> = runCatching {
        NetworkInterface.getNetworkInterfaces()?.toList().orEmpty().flatMap { nif ->
            if (!nif.isUp || nif.isLoopback) return@flatMap emptyList()
            val virtual = nif.isVirtual || nif.isPointToPoint
            val multicast = runCatching { nif.supportsMulticast() }.getOrDefault(false)
            nif.inetAddresses.toList()
                .filterIsInstance<Inet4Address>()
                .filter { !it.isLoopbackAddress && !it.isLinkLocalAddress }
                .mapNotNull { addr ->
                    addr.hostAddress?.let { ip ->
                        LocalNetworkInterfaceInfo(
                            name = nif.name.orEmpty(),
                            displayName = nif.displayName.orEmpty(),
                            ipv4Address = ip,
                            supportsMulticast = multicast,
                            isVirtualOrTunnel = virtual,
                        )
                    }
                }
        }
    }.getOrDefault(emptyList())

    actual fun selectPrimaryLanIpv4(context: PlatformContext): String? {
        val interfaces = listIpv4Interfaces(context)
        return interfaces.firstOrNull { !it.isVirtualOrTunnel && it.supportsMulticast }?.ipv4Address
            ?: interfaces.firstOrNull { !it.isVirtualOrTunnel }?.ipv4Address
            ?: interfaces.firstOrNull()?.ipv4Address
    }

    actual fun hasRawLocalNetworkAccess(context: PlatformContext): Boolean = runCatching {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    }.getOrDefault(false)
}

actual object FrameOcrEngine {
    private val delegateRef = AtomicReference<FrameOcrDelegate?>(null)

    actual fun registerDelegate(delegate: FrameOcrDelegate?) {
        delegateRef.set(delegate)
    }

    actual fun isAvailable(context: PlatformContext): Boolean =
        delegateRef.get()?.isAvailable(context) == true

    actual suspend fun recognizeImageBytes(
        context: PlatformContext,
        imageBytes: ByteArray,
        languageTag: String,
    ): OcrRecognitionResult {
        val delegate = delegateRef.get()
            ?: return OcrRecognitionResult(
                fullText = "",
                engineName = "android-unregistered",
                available = false,
                errorMessage = "Android FrameOcrDelegate not registered",
            )
        return delegate.recognizeImageBytes(context, imageBytes, languageTag)
    }
}

actual object LocalAuthBridge {
    private val delegateRef = AtomicReference<LocalAuthDelegate?>(null)

    actual fun registerDelegate(delegate: LocalAuthDelegate?) {
        delegateRef.set(delegate)
    }

    actual fun capabilities(context: PlatformContext): LocalAuthCapabilities =
        delegateRef.get()?.capabilities(context)
            ?: LocalAuthCapabilities(available = false, methodLabel = "PIN", requiresFallbackPin = true)

    actual suspend fun authenticate(
        context: PlatformContext,
        title: String,
        subtitle: String,
    ): LocalAuthOutcome {
        val delegate = delegateRef.get()
            ?: return LocalAuthOutcome(authenticated = false, errorMessage = "LocalAuthDelegate not registered")
        return delegate.authenticate(context, title, subtitle)
    }
}

actual object PushNotificationBridge {
    private val posterRef = AtomicReference<PushNotificationPoster?>(null)
    private val events = MutableSharedFlow<PushNotificationPayload>(extraBufferCapacity = 32)

    actual fun registerPoster(poster: PushNotificationPoster?) {
        posterRef.set(poster)
    }

    actual fun hasPermission(context: PlatformContext): Boolean = true

    actual fun post(context: PlatformContext, payload: PushNotificationPayload): Boolean {
        events.tryEmit(payload)
        return posterRef.get()?.post(context, payload) ?: false
    }

    actual fun observeDesktopNotifications(): Flow<PushNotificationPayload> = events.asSharedFlow()
}

actual object PlatformStringResolver {
    private val keyTable = ConcurrentHashMap<String, String>()
    private val resIdLookup = AtomicReference<((PlatformContext, Int, Array<out Any>) -> String)?>(null)

    actual fun registerKeyTable(entries: Map<String, String>) {
        keyTable.putAll(entries)
    }

    actual fun registerResIdLookup(lookup: (PlatformContext, Int, Array<out Any>) -> String) {
        resIdLookup.set(lookup)
    }

    actual fun resolve(context: PlatformContext, key: String, fallback: String, vararg args: Any): String {
        val pattern = keyTable[key] ?: fallback
        return if (args.isEmpty()) pattern else runCatching { String.format(pattern, *args) }.getOrDefault(pattern)
    }

    actual fun resolveByResId(context: PlatformContext, resId: Int, fallback: String, vararg args: Any): String {
        resIdLookup.get()?.let { lookup ->
            return runCatching { lookup(context, resId, args) }.getOrDefault(fallback)
        }
        return runCatching {
            if (args.isEmpty()) context.getString(resId) else context.getString(resId, *args)
        }.getOrDefault(fallback)
    }
}
