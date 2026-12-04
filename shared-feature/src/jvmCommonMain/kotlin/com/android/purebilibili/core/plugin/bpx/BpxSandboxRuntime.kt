package com.android.purebilibili.core.plugin.bpx

import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.data.model.response.VideoItem
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import okhttp3.Headers
import java.net.URI

/**
 * `.bpx` 隔离脚本运行时：
 * 1. 严格使用 CookieJar.NO_COOKIES 独立网络栈，物理级阻断 B 站登录 SESSDATA / bili_jct 泄露；
 * 2. 精确校验 `manifest.permissions.networkDomains` 二级域名白名单；
 * 3. 原生桥接 `BiliPai.http.{get, post, streamSse}`、`BiliPai.ws`、`BiliPai.html/dom`、`BiliPai.crypto`、`BiliPai.storage` 与增量 `emit()`；
 * 4. Android 使用隔离 WebView，Desktop 使用 QuickJS-kt + Jsoup + OkHttp 并支持 15s 空闲自动释放。
 */
expect object BpxSandboxRuntime {
    fun releaseWarmSandbox()

    suspend fun runCompanionSheet(
        context: PlatformContext,
        record: InstalledBpxRecord,
        mount: BpxMount,
        videoContextJson: JsonObject,
        onEmit: (BpxSheetDocument) -> Unit,
    ): Result<BpxSheetDocument>

    suspend fun runCommunityCraft(
        context: PlatformContext,
        record: InstalledBpxRecord,
        mount: BpxMount,
        commentsSnapshotJson: JsonObject,
    ): Result<BpxCommentCraftResult>

    suspend fun applyHomeLensIfEnabled(
        context: PlatformContext,
        videos: List<VideoItem>,
    ): List<VideoItem>

    suspend fun runPlayerTracks(
        context: PlatformContext,
        bvid: String,
        aid: Long,
        cid: Long,
        title: String,
        durationSec: Long,
    ): List<BpxExternalDanmakuItem>
}

@Serializable
internal data class BpxSandboxHttpResponse(
    val status: Int,
    val body: String,
    val headers: Map<String, String> = emptyMap(),
)

internal fun buildBpxSettingsJson(record: InstalledBpxRecord): JsonObject = buildJsonObject {
    record.settingValues.forEach { (k, v) -> put(k, JsonPrimitive(v)) }
}

internal fun validateBpxNetworkDomain(allowedDomains: Set<String>, rawUrl: String): URI {
    val trimmed = rawUrl.trim()
    val uri = URI(trimmed)
    val scheme = uri.scheme?.lowercase()
    require(scheme == "https" || scheme == "http" || scheme == "wss" || scheme == "ws") {
        "仅支持 HTTP(S)/WS(S) 请求: $rawUrl"
    }
    val host = uri.host?.lowercase()?.trim() ?: throw SecurityException("URL 缺少有效域名")
    val normalizedAllowed = allowedDomains
        .map { it.lowercase().trim() }
        .filter { it.isNotEmpty() && !it.contains("*") && !it.contains("/") }
        .toSet()
    if (host !in normalizedAllowed) {
        throw SecurityException("拦截未授权域名请求: $host（未在 permissions.networkDomains 中声明）")
    }
    return uri
}

internal fun parseBpxRequestHeaders(
    headersObj: JsonObject?,
    defaultUserAgent: String = "BiliPai-BPX-Sandbox/1.0",
): Headers {
    val builder = Headers.Builder()
    headersObj?.forEach { (k, v) ->
        (v as? JsonPrimitive)?.content?.takeIf { k.isNotBlank() }?.let { builder.add(k, it) }
    }
    if (builder["User-Agent"] == null) {
        builder.add("User-Agent", defaultUserAgent)
    }
    return builder.build()
}
