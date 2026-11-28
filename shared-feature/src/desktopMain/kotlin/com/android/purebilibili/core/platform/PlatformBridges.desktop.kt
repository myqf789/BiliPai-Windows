package com.android.purebilibili.core.platform

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.withContext
import java.awt.Desktop
import java.awt.FileDialog
import java.awt.Frame
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection
import java.io.File
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.URI
import java.nio.file.Files
import java.nio.file.Paths
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicReference
import javax.swing.JFileChooser
import javax.swing.SwingUtilities
import javax.swing.filechooser.FileNameExtensionFilter

actual object PlatformFilePicker {
    private val delegateRef = AtomicReference<PlatformFilePickerDelegate?>(null)

    actual fun registerDelegate(delegate: PlatformFilePickerDelegate?) {
        delegateRef.set(delegate)
    }

    actual suspend fun pickOpenFile(mimeTypes: List<String>): PickedFileResult? {
        delegateRef.get()?.let { return it.pickOpenFile(mimeTypes) }
        return withContext(Dispatchers.IO) {
            var selected: File? = null
            runCatching {
                SwingUtilities.invokeAndWait {
                    val dialog = FileDialog(null as Frame?, "选择文件", FileDialog.LOAD)
                    dialog.isVisible = true
                    val dir = dialog.directory
                    val file = dialog.file
                    if (!dir.isNullOrBlank() && !file.isNullOrBlank()) {
                        selected = File(dir, file)
                    }
                }
            }
            val file = selected ?: return@withContext null
            PickedFileResult(
                name = file.name,
                path = file.absolutePath,
                mimeType = Files.probeContentType(file.toPath()),
                source = FilePlatformInputSource(file, Files.probeContentType(file.toPath()) ?: "application/octet-stream"),
            )
        }
    }

    actual suspend fun pickSaveTarget(request: SaveFileRequest): String? {
        delegateRef.get()?.let { return it.pickSaveTarget(request) }
        return withContext(Dispatchers.IO) {
            var target: String? = null
            runCatching {
                SwingUtilities.invokeAndWait {
                    val chooser = JFileChooser().apply {
                        dialogTitle = "保存文件"
                        selectedFile = File(request.suggestedName)
                        if (request.allowedExtensions.isNotEmpty()) {
                            fileFilter = FileNameExtensionFilter(
                                request.allowedExtensions.joinToString(", "),
                                *request.allowedExtensions.toTypedArray(),
                            )
                        }
                    }
                    if (chooser.showSaveDialog(null) == JFileChooser.APPROVE_OPTION) {
                        target = chooser.selectedFile?.absolutePath
                    }
                }
            }
            target
        }
    }

    actual suspend fun pickDirectory(): String? {
        delegateRef.get()?.let { return it.pickDirectory() }
        return withContext(Dispatchers.IO) {
            var target: String? = null
            runCatching {
                SwingUtilities.invokeAndWait {
                    val chooser = JFileChooser().apply {
                        dialogTitle = "选择文件夹"
                        fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
                        isAcceptAllFileFilterUsed = false
                    }
                    if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
                        target = chooser.selectedFile?.absolutePath
                    }
                }
            }
            target
        }
    }
}

actual object PlatformShareBridge {
    actual fun shareText(context: PlatformContext, text: String, title: String?): Boolean =
        copyToClipboard(context, title ?: "BiliPai", text)

    actual fun shareFile(context: PlatformContext, filePath: String, mimeType: String, title: String?): Boolean =
        runCatching {
            val file = File(filePath)
            if (!file.exists()) return false
            if (System.getProperty("os.name").orEmpty().contains("Windows", ignoreCase = true)) {
                ProcessBuilder("explorer.exe", "/select,${file.absolutePath}").start()
                true
            } else if (Desktop.isDesktopSupported()) {
                Desktop.getDesktop().open(file.parentFile ?: file)
                true
            } else {
                false
            }
        }.getOrElse { false }

    actual fun shareImageBytes(
        context: PlatformContext,
        imageBytes: ByteArray,
        fileName: String,
        title: String?,
    ): Boolean = runCatching {
        val exportDir = Paths.get(context.storageConfig.rootDir, "exports").toAbsolutePath().normalize()
        AppPaths.rejectUserAppDataPath(exportDir)
        Files.createDirectories(exportDir)
        val outFile = exportDir.resolve(fileName.ifBlank { "bilipai_${System.currentTimeMillis()}.png" }).toFile()
        outFile.writeBytes(imageBytes)
        shareFile(context, outFile.absolutePath, "image/png", title)
    }.getOrElse { false }

    actual fun copyToClipboard(context: PlatformContext, label: String, text: String): Boolean = runCatching {
        val clipboard = Toolkit.getDefaultToolkit().systemClipboard
        clipboard.setContents(StringSelection(text), null)
        true
    }.getOrElse { false }
}

actual object PlatformToastBridge {
    private val events = MutableSharedFlow<PlatformToastEvent>(extraBufferCapacity = 32)

    actual fun show(context: PlatformContext, message: String, isLong: Boolean) {
        PlatformLog.d("PlatformToast", message)
        events.tryEmit(PlatformToastEvent(message = message, isLong = isLong))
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
            val uri = URI(request.url)
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                Desktop.getDesktop().browse(uri)
                true
            } else if (System.getProperty("os.name").orEmpty().contains("Windows", ignoreCase = true)) {
                ProcessBuilder("rundll32", "url.dll,FileProtocolHandler", request.url).start()
                true
            } else {
                false
            }
        }.getOrElse {
            PlatformLog.w("ExternalWebPresenter", "Failed to open URL ${request.url}: ${it.message}", it)
            false
        }
    }
}

actual object LocalNetworkDiscovery {
    private val VIRTUAL_ADAPTER_TOKENS = listOf(
        "vmware", "virtualbox", "vbox", "hyper-v", "vethernet", "docker",
        "wsl", "tailscale", "zerotier", "wireguard", "tun", "tap", "vpn", "loopback",
    )

    actual fun listIpv4Interfaces(context: PlatformContext): List<LocalNetworkInterfaceInfo> = runCatching {
        NetworkInterface.getNetworkInterfaces()?.toList().orEmpty().flatMap { nif ->
            if (!nif.isUp || nif.isLoopback) return@flatMap emptyList()
            val label = "${nif.name.orEmpty()} ${nif.displayName.orEmpty()}".lowercase()
            val isVirtual = nif.isVirtual || nif.isPointToPoint || VIRTUAL_ADAPTER_TOKENS.any { it in label }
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
                            isVirtualOrTunnel = isVirtual,
                        )
                    }
                }
        }
    }.getOrDefault(emptyList())

    actual fun selectPrimaryLanIpv4(context: PlatformContext): String? {
        val candidates = listIpv4Interfaces(context)
        return candidates.firstOrNull { !it.isVirtualOrTunnel && it.supportsMulticast && it.ipv4Address.startsWith("192.168.") }?.ipv4Address
            ?: candidates.firstOrNull { !it.isVirtualOrTunnel && it.supportsMulticast }?.ipv4Address
            ?: candidates.firstOrNull { !it.isVirtualOrTunnel }?.ipv4Address
            ?: candidates.firstOrNull()?.ipv4Address
    }

    actual fun hasRawLocalNetworkAccess(context: PlatformContext): Boolean = true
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
                engineName = "windows-media-ocr-unregistered",
                available = false,
                errorMessage = "Windows.Media.Ocr delegate not registered",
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
            ?: LocalAuthCapabilities(available = true, methodLabel = "本地 PIN", requiresFallbackPin = true)

    actual suspend fun authenticate(
        context: PlatformContext,
        title: String,
        subtitle: String,
    ): LocalAuthOutcome {
        val delegate = delegateRef.get()
            ?: return LocalAuthOutcome(authenticated = false, errorMessage = "LocalAuthDelegate not configured")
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
        return posterRef.get()?.post(context, payload) ?: true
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
        return if (args.isEmpty()) fallback else runCatching { String.format(fallback, *args) }.getOrDefault(fallback)
    }
}
