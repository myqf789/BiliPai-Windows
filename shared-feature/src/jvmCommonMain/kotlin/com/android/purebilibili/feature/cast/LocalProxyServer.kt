package com.android.purebilibili.feature.cast

import com.android.purebilibili.core.network.buildAppDns
import com.android.purebilibili.core.platform.LocalNetworkDiscovery
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.util.Logger
import fi.iki.elonen.NanoHTTPD
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.InputStream
import java.net.Inet4Address
import java.net.InetAddress
import java.net.URLEncoder
import java.security.MessageDigest

/**
 * 轻量级 HTTP 代理服务器（NanoHTTPD 2.3.1）：
 * 拦截 DLNA 设备的播放请求，转发给 Bilibili 服务器并附加 User-Agent/Referer，绕过防盗链 403。
 */
class LocalProxyServer(port: Int = PORT) : NanoHTTPD(port) {

    private val client = OkHttpClient.Builder()
        .dns(buildAppDns())
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    override fun serve(session: IHTTPSession): Response {
        val uri = session.uri ?: "/"

        if (session.method == Method.OPTIONS) {
            val corsHeaders = corsHeaders()
            return newFixedLengthResponse(Response.Status.OK, MIME_PLAINTEXT, "").also { resp ->
                corsHeaders.forEach { (key, value) -> resp.addHeader(key, value) }
            }
        }

        if (uri.startsWith("/dash/") && uri.endsWith(".mpd")) {
            val key = uri.removePrefix("/dash/").removeSuffix(".mpd")
            val manifest = manifestStore[key]
            if (manifest != null) {
                val resp = if (session.method == Method.HEAD) {
                    newFixedLengthResponse(Response.Status.OK, DASH_CONTENT_TYPE, "").apply {
                        addHeader("Content-Length", manifest.toByteArray(Charsets.UTF_8).size.toString())
                    }
                } else {
                    newFixedLengthResponse(Response.Status.OK, DASH_CONTENT_TYPE, manifest)
                }
                corsHeaders().forEach { (key, value) -> resp.addHeader(key, value) }
                return resp
            }
            return newFixedLengthResponse(Response.Status.NOT_FOUND, MIME_PLAINTEXT, "Manifest not found")
        }

        if (uri == "/proxy") {
            return serveProxy(session)
        }

        return newFixedLengthResponse(Response.Status.NOT_FOUND, MIME_PLAINTEXT, "Not Found")
    }

    private fun serveProxy(session: IHTTPSession): Response {
        val params = session.parameters.mapValues { (_, values) -> values.firstOrNull().orEmpty() }
        val targetUrl = params["url"]

        if (targetUrl.isNullOrEmpty()) {
            return newFixedLengthResponse(Response.Status.BAD_REQUEST, MIME_PLAINTEXT, "Missing 'url' parameter")
        }
        if (!isSupportedTargetUrl(targetUrl)) {
            return newFixedLengthResponse(Response.Status.BAD_REQUEST, MIME_PLAINTEXT, "Unsupported target URL")
        }
        val parsedTargetUrl = targetUrl.toHttpUrlOrNull()
            ?: return newFixedLengthResponse(Response.Status.BAD_REQUEST, MIME_PLAINTEXT, "Invalid target URL")

        Logger.d("LocalProxyServer", "📺 [Proxy] 正在代理请求: $targetUrl")

        try {
            val referer = params["referer"] ?: "https://www.bilibili.com"
            val userAgent =
                params["ua"] ?: "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/91.0.4472.124 Safari/537.36"

            val request = Request.Builder()
                .url(parsedTargetUrl)
                .header("User-Agent", userAgent)
                .header("Referer", referer)
            session.headers["range"]?.takeIf { it.isNotBlank() }?.let { rangeHeader ->
                request.header("Range", rangeHeader)
            }
            if (session.method == Method.HEAD) {
                request.head()
            }
            val upstreamRequest = request.build()

            val upstreamResponse = client.newCall(upstreamRequest).execute()

            if (!upstreamResponse.isSuccessful) {
                val body = upstreamResponse.body.string()
                upstreamResponse.close()
                return newFixedLengthResponse(
                    mapToNanoStatus(upstreamResponse.code),
                    MIME_PLAINTEXT,
                    "Upstream Error: ${upstreamResponse.code} ${body.take(120)}"
                )
            }

            val contentType = upstreamResponse.header("Content-Type") ?: "video/mp4"
            val status = mapToNanoStatus(upstreamResponse.code)
            val contentLength = upstreamResponse.header("Content-Length")?.toLongOrNull()
                ?: upstreamResponse.body.contentLength()
            val contentRange = upstreamResponse.header("Content-Range")
            val acceptRanges = upstreamResponse.header("Accept-Ranges")

            if (session.method == Method.HEAD) {
                upstreamResponse.close()
                return newFixedLengthResponse(status, contentType, "").apply {
                    if (contentLength >= 0L) addHeader("Content-Length", contentLength.toString())
                    contentRange?.let { addHeader("Content-Range", it) }
                    acceptRanges?.let { addHeader("Accept-Ranges", it) }
                    corsHeaders().forEach { (key, value) -> addHeader(key, value) }
                }
            }

            val body = upstreamResponse.body
            val inputStream = UpstreamRelayInputStream(upstreamResponse, body.byteStream())
            val nanoResponse = if (contentLength >= 0L) {
                // Known length: use fixed-length response so NanoHTTPD does not mix Content-Length with chunked.
                newFixedLengthResponse(status, contentType, inputStream, contentLength)
            } else {
                newChunkedResponse(status, contentType, inputStream)
            }

            contentRange?.let { nanoResponse.addHeader("Content-Range", it) }
            acceptRanges?.let { nanoResponse.addHeader("Accept-Ranges", it) }
            corsHeaders().forEach { (key, value) -> nanoResponse.addHeader(key, value) }

            return nanoResponse
        } catch (e: Exception) {
            Logger.e("LocalProxyServer", "📺 [Proxy] 代理请求处理失败", e)
            return newFixedLengthResponse(Response.Status.INTERNAL_ERROR, MIME_PLAINTEXT, "Error: ${e.message}")
        }
    }

    companion object {
        const val PORT = 8901
        const val DASH_CONTENT_TYPE = "application/dash+xml"

        private const val MAX_CACHED_MANIFESTS = 8
        @Volatile private var sharedServer: LocalProxyServer? = null
        @Volatile private var activePort: Int = PORT
        private val bootstrapLock = Any()
        private val manifestStore = java.util.Collections.synchronizedMap(
            object : LinkedHashMap<String, String>(12, 0.75f, true) {
                override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?): Boolean =
                    size > MAX_CACHED_MANIFESTS
            }
        )

        @JvmStatic
        fun ensureStarted(): Boolean {
            synchronized(bootstrapLock) {
                if (sharedServer != null) return false
                val server = try {
                    LocalProxyServer(PORT).apply { start() }
                } catch (_: java.net.BindException) {
                    LocalProxyServer(0).apply { start() }
                }
                sharedServer = server
                activePort = server.listeningPort.takeIf { it > 0 } ?: PORT
                return true
            }
        }

        fun stopAndClear() {
            synchronized(bootstrapLock) {
                sharedServer?.stop()
                sharedServer = null
                activePort = PORT
                manifestStore.clear()
            }
        }

        fun dashManifestPath(key: String): String = "/dash/$key.mpd"

        fun corsHeaders(): Map<String, String> = mapOf(
            "Access-Control-Allow-Origin" to "*",
            "Access-Control-Allow-Methods" to "GET, HEAD, OPTIONS",
            "Access-Control-Allow-Headers" to "Range, Content-Type, Origin, Accept",
            "Access-Control-Max-Age" to "3600"
        )

        fun registerDashManifest(context: PlatformContext, manifest: String): String {
            ensureStarted()
            val digest = MessageDigest.getInstance("SHA-256").digest(manifest.toByteArray(Charsets.UTF_8))
            val key = digest.joinToString("") { "%02x".format(it) }.take(12)
            manifestStore[key] = manifest
            val ipAddress = resolveLocalIpv4Address(context)
            return "http://$ipAddress:$activePort${dashManifestPath(key)}"
        }

        fun getProxyUrl(context: PlatformContext, targetUrl: String): String {
            ensureStarted()
            val ipAddress = resolveLocalIpv4Address(context)
            val encodedUrl = URLEncoder.encode(targetUrl, "UTF-8")
            return "http://$ipAddress:$activePort/proxy?url=$encodedUrl"
        }

        fun pickBestIpv4Address(addresses: List<InetAddress>): String? {
            return addresses.asSequence()
                .filterIsInstance<Inet4Address>()
                .firstOrNull { !it.isLoopbackAddress }
                ?.hostAddress
        }

        fun isSupportedTargetUrl(url: String): Boolean {
            val scheme = url.toHttpUrlOrNull()?.scheme ?: return false
            return scheme.equals("http", ignoreCase = true) || scheme.equals("https", ignoreCase = true)
        }

        private fun resolveLocalIpv4Address(context: PlatformContext): String =
            LocalNetworkDiscovery.selectPrimaryLanIpv4(context) ?: "127.0.0.1"

        private fun mapToNanoStatus(code: Int): Response.Status {
            return when (code) {
                200 -> Response.Status.OK
                206 -> Response.Status.PARTIAL_CONTENT
                400 -> Response.Status.BAD_REQUEST
                401 -> Response.Status.UNAUTHORIZED
                403 -> Response.Status.FORBIDDEN
                404 -> Response.Status.NOT_FOUND
                else -> Response.Status.INTERNAL_ERROR
            }
        }
    }

    private class UpstreamRelayInputStream(
        private val upstreamResponse: okhttp3.Response,
        private val delegate: InputStream
    ) : InputStream() {
        override fun read(): Int = delegate.read()

        override fun read(b: ByteArray): Int = delegate.read(b)

        override fun read(b: ByteArray, off: Int, len: Int): Int = delegate.read(b, off, len)

        override fun close() {
            try {
                delegate.close()
            } finally {
                upstreamResponse.close()
            }
        }
    }
}
