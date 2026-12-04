package com.android.purebilibili.core.plugin.bpx

import com.android.purebilibili.core.bridge.AppLifecycleHooks
import com.android.purebilibili.core.network.NetworkModule
import com.android.purebilibili.core.network.buildAppDns
import com.android.purebilibili.core.platform.AppPaths
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.appScopeContext
import com.android.purebilibili.core.plugin.js.JSOUP_JS_WRAPPER_SCRIPT
import com.android.purebilibili.core.plugin.js.JsoupDomSession
import com.android.purebilibili.core.util.Logger
import com.android.purebilibili.data.model.response.VideoItem
import com.dokar.quickjs.QuickJs
import com.dokar.quickjs.binding.AsyncFunctionBinding
import com.dokar.quickjs.binding.FunctionBinding
import com.dokar.quickjs.binding.define
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import okhttp3.CookieJar
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.io.File
import java.security.MessageDigest
import java.util.Base64
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

private const val BPX_IDLE_CLOSE_MS = 15_000L

actual object BpxSandboxRuntime {
    private const val TAG = "BpxSandboxDesktop"
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
    private val mutex = Mutex()
    private val lifecycleScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val isolatedHttpClient by lazy {
        OkHttpClient.Builder()
            .cookieJar(CookieJar.NO_COOKIES)
            .dns(buildAppDns())
            .protocols(NetworkModule.resolveSharedNetworkProtocols())
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .build()
    }

    @Volatile
    private var idleCloseJob: Job? = null
    @Volatile
    private var lastActivityMs: Long = 0L
    @Volatile
    private var activeQuickJs: QuickJs? = null
    @Volatile
    private var lifecycleObserverRegistered = false

    private val activeRuns = ConcurrentHashMap<String, ActiveRunContext>()

    private data class ActiveRunContext(
        val extensionId: String,
        val allowedDomains: Set<String>,
        val storageDir: File,
        val domSession: JsoupDomSession = JsoupDomSession(),
        val openSockets: MutableList<WebSocket> = mutableListOf(),
        val onEmit: ((String) -> Unit)? = null,
    )

    actual fun releaseWarmSandbox() {
        idleCloseJob?.cancel()
        idleCloseJob = null
        val qjs = activeQuickJs ?: return
        activeQuickJs = null
        runCatching { qjs.close() }
    }

    private fun ensureLifecycleObserver() {
        if (lifecycleObserverRegistered) return
        lifecycleObserverRegistered = true
        lifecycleScope.launch {
            AppLifecycleHooks.isInBackgroundFlow.collectLatest { inBg ->
                if (inBg) releaseWarmSandbox()
            }
        }
    }

    private fun scheduleIdleClose(idleTimeoutMs: Long = BPX_IDLE_CLOSE_MS) {
        lastActivityMs = System.currentTimeMillis()
        idleCloseJob?.cancel()
        idleCloseJob = lifecycleScope.launch {
            delay(idleTimeoutMs)
            if (System.currentTimeMillis() - lastActivityMs >= idleTimeoutMs && activeRuns.isEmpty()) {
                mutex.withLock {
                    if (activeRuns.isEmpty()) releaseWarmSandbox()
                }
            }
        }
    }

    actual suspend fun runCompanionSheet(
        context: PlatformContext,
        record: InstalledBpxRecord,
        mount: BpxMount,
        videoContextJson: JsonObject,
        onEmit: (BpxSheetDocument) -> Unit,
    ): Result<BpxSheetDocument> = runCatching {
        val script = BpxInstaller.readScriptSource(context, record)
            ?: throw IllegalStateException("找不到扩展源码文件")
        val entryFn = mount.entry?.takeIf { it.isNotBlank() } ?: "onOpenSheet"
        val settingsJson = buildBpxSettingsJson(record)
        val rawResult = executeInSandbox(
            context = context,
            record = record,
            script = script,
            entryFunction = entryFn,
            arg1Json = json.encodeToString(JsonObject.serializer(), videoContextJson),
            arg2Json = json.encodeToString(JsonObject.serializer(), settingsJson),
            timeoutMs = 25_000L,
            onEmit = { partialJson ->
                runCatching { json.decodeFromString(BpxSheetDocument.serializer(), partialJson) }
                    .getOrNull()
                    ?.let(onEmit)
            },
        )
        json.decodeFromString(BpxSheetDocument.serializer(), rawResult)
    }.onFailure { err ->
        Logger.w(TAG, "Companion extension ${record.manifest.id} failed: ${err.message}")
        BpxInstaller.recordCircuitBreakerFailure(context, record.manifest.id)
    }

    actual suspend fun runCommunityCraft(
        context: PlatformContext,
        record: InstalledBpxRecord,
        mount: BpxMount,
        commentsSnapshotJson: JsonObject,
    ): Result<BpxCommentCraftResult> = runCatching {
        val script = BpxInstaller.readScriptSource(context, record)
            ?: throw IllegalStateException("找不到扩展源码文件")
        val entryFn = mount.entry?.takeIf { it.isNotBlank() } ?: "enhanceComments"
        val settingsJson = buildBpxSettingsJson(record)
        val rawResult = executeInSandbox(
            context = context,
            record = record,
            script = script,
            entryFunction = entryFn,
            arg1Json = json.encodeToString(JsonObject.serializer(), commentsSnapshotJson),
            arg2Json = json.encodeToString(JsonObject.serializer(), settingsJson),
            timeoutMs = 2_500L,
            onEmit = null,
        )
        json.decodeFromString(BpxCommentCraftResult.serializer(), rawResult)
    }.onFailure { err ->
        Logger.w(TAG, "Community craft extension ${record.manifest.id} failed: ${err.message}")
        BpxInstaller.recordCircuitBreakerFailure(context, record.manifest.id)
    }

    actual suspend fun applyHomeLensIfEnabled(
        context: PlatformContext,
        videos: List<VideoItem>,
    ): List<VideoItem> {
        if (videos.size <= 1) return videos
        BpxInstaller.ensureLoaded(context)
        val lensExtensions = BpxInstaller.extensionsFlow.value.filter { rec ->
            rec.enabled && rec.format == "js" && rec.manifest.mounts.any { it.slot == "home.lens" }
        }
        if (lensExtensions.isEmpty()) return videos

        var current = videos
        for (rec in lensExtensions) {
            val mount = rec.manifest.mounts.firstOrNull { it.slot == "home.lens" } ?: continue
            val reranked = runSingleHomeLens(context, rec, mount, current).getOrNull() ?: continue
            if (reranked.isEmpty()) continue
            val byBvid = current.associateBy { it.bvid }
            val ordered = mutableListOf<VideoItem>()
            val placed = HashSet<String>()
            for (scored in reranked) {
                val item = byBvid[scored.bvid] ?: continue
                if (!placed.add(scored.bvid)) continue
                val badge = scored.reasonBadge?.trim().orEmpty()
                val decorated = if (badge.isNotEmpty() && !item.title.startsWith("[$badge]")) {
                    item.copy(title = "[$badge] ${item.title}")
                } else item
                ordered.add(decorated)
            }
            for (item in current) {
                if (placed.add(item.bvid)) ordered.add(item)
            }
            current = ordered
        }
        return current
    }

    private suspend fun runSingleHomeLens(
        context: PlatformContext,
        record: InstalledBpxRecord,
        mount: BpxMount,
        videos: List<VideoItem>,
    ): Result<List<BpxLensScoreItem>> = runCatching {
        val script = BpxInstaller.readScriptSource(context, record)
            ?: throw IllegalStateException("找不到扩展源码文件")
        val entryFn = mount.entry?.takeIf { it.isNotBlank() } ?: "rerankCandidates"
        val reqJson = buildJsonObject {
            put(
                "candidates",
                buildJsonArray {
                    videos.take(60).forEach { v ->
                        add(
                            buildJsonObject {
                                put("bvid", JsonPrimitive(v.bvid))
                                put("title", JsonPrimitive(v.title))
                                put("durationSec", JsonPrimitive(v.duration))
                                put("playCount", JsonPrimitive(v.stat.view))
                                put("likeCount", JsonPrimitive(v.stat.like))
                                put("ownerName", JsonPrimitive(v.owner.name))
                            }
                        )
                    }
                }
            )
            put("consumedBvids", buildJsonArray {})
        }
        val settingsJson = buildBpxSettingsJson(record)
        val rawResult = executeInSandbox(
            context = context,
            record = record,
            script = script,
            entryFunction = entryFn,
            arg1Json = json.encodeToString(JsonObject.serializer(), reqJson),
            arg2Json = json.encodeToString(JsonObject.serializer(), settingsJson),
            timeoutMs = 2_500L,
            onEmit = null,
        )
        json.decodeFromString(
            kotlinx.serialization.builtins.ListSerializer(BpxLensScoreItem.serializer()),
            rawResult,
        )
    }.onFailure { err ->
        Logger.w(TAG, "Home lens extension ${record.manifest.id} failed: ${err.message}")
        BpxInstaller.recordCircuitBreakerFailure(context, record.manifest.id)
    }

    actual suspend fun runPlayerTracks(
        context: PlatformContext,
        bvid: String,
        aid: Long,
        cid: Long,
        title: String,
        durationSec: Long,
    ): List<BpxExternalDanmakuItem> {
        BpxInstaller.ensureLoaded(context)
        val trackExtensions = BpxInstaller.extensionsFlow.value.filter { rec ->
            rec.enabled && rec.format == "js" && rec.manifest.mounts.any { it.slot == "player.track" }
        }
        if (trackExtensions.isEmpty()) return emptyList()

        val ctxJson = buildJsonObject {
            put("bvid", JsonPrimitive(bvid))
            put("aid", JsonPrimitive(aid))
            put("cid", JsonPrimitive(cid))
            put("title", JsonPrimitive(title))
            put("durationSec", JsonPrimitive(durationSec))
        }
        val merged = mutableListOf<BpxExternalDanmakuItem>()
        for (rec in trackExtensions) {
            val mount = rec.manifest.mounts.firstOrNull { it.slot == "player.track" } ?: continue
            runCatching {
                val script = BpxInstaller.readScriptSource(context, rec)
                    ?: throw IllegalStateException("找不到扩展源码文件")
                val entryFn = mount.entry?.takeIf { it.isNotBlank() } ?: "loadTracks"
                val settingsJson = buildBpxSettingsJson(rec)
                val raw = executeInSandbox(
                    context = context,
                    record = rec,
                    script = script,
                    entryFunction = entryFn,
                    arg1Json = json.encodeToString(JsonObject.serializer(), ctxJson),
                    arg2Json = json.encodeToString(JsonObject.serializer(), settingsJson),
                    timeoutMs = 12_000L,
                    onEmit = null,
                )
                json.decodeFromString(BpxPlayerTrackResult.serializer(), raw)
            }.onSuccess { result ->
                merged.addAll(result.danmaku.take(2_500))
            }.onFailure { err ->
                Logger.w(TAG, "Player track extension ${rec.manifest.id} failed: ${err.message}")
                BpxInstaller.recordCircuitBreakerFailure(context, rec.manifest.id)
            }
        }
        return merged
    }

    /** Exposed for unit tests to exercise direct QuickJS .bpx.js execution with custom network/storage config. */
    internal suspend fun executeBpxScriptDirect(
        extensionId: String,
        allowedDomains: Set<String>,
        storageDir: File,
        script: String,
        entryFunction: String,
        arg1Json: String = "{}",
        arg2Json: String = "{}",
        timeoutMs: Long = 10_000L,
        onEmit: ((String) -> Unit)? = null,
    ): String = executeRawInSandbox(
        extensionId = extensionId,
        allowedDomains = allowedDomains,
        storageDir = storageDir,
        script = script,
        entryFunction = entryFunction,
        arg1Json = arg1Json,
        arg2Json = arg2Json,
        timeoutMs = timeoutMs,
        onEmit = onEmit,
    )

    private suspend fun executeInSandbox(
        context: PlatformContext,
        record: InstalledBpxRecord,
        script: String,
        entryFunction: String,
        arg1Json: String,
        arg2Json: String,
        timeoutMs: Long,
        onEmit: ((String) -> Unit)?,
    ): String {
        val safeId = record.manifest.id.replace(Regex("[^A-Za-z0-9_.-]"), "_")
        val storageDir = File(AppPaths.filesDir(context.appScopeContext(), "bpx_storage"), safeId).also { it.mkdirs() }
        val allowedDomains = record.manifest.permissions.networkDomains.map { it.lowercase().trim() }.toSet()
        return executeRawInSandbox(
            extensionId = record.manifest.id,
            allowedDomains = allowedDomains,
            storageDir = storageDir,
            script = script,
            entryFunction = entryFunction,
            arg1Json = arg1Json,
            arg2Json = arg2Json,
            timeoutMs = timeoutMs,
            onEmit = onEmit,
        )
    }

    private suspend fun executeRawInSandbox(
        extensionId: String,
        allowedDomains: Set<String>,
        storageDir: File,
        script: String,
        entryFunction: String,
        arg1Json: String,
        arg2Json: String,
        timeoutMs: Long,
        onEmit: ((String) -> Unit)?,
    ): String = mutex.withLock {
        ensureLifecycleObserver()
        idleCloseJob?.cancel()
        val runId = UUID.randomUUID().toString()
        storageDir.mkdirs()
        val run = ActiveRunContext(
            extensionId = extensionId,
            allowedDomains = allowedDomains,
            storageDir = storageDir,
            onEmit = onEmit,
        )
        activeRuns[runId] = run

        var quickJs: QuickJs? = null
        try {
            withTimeout(timeoutMs) {
                withContext(Dispatchers.IO) {
                    // Fresh QuickJs instance per isolation run OR close previous warm instance cleanly
                    releaseWarmSandbox()
                    val qjs = QuickJs.create(Dispatchers.Default)
                    quickJs = qjs
                    activeQuickJs = qjs
                    bindBpxHostFunctions(qjs, runId, run)
                    val harness = buildDesktopHarnessJs(runId, script, entryFunction, arg1Json, arg2Json)
                    val evalResult = qjs.evaluate<Any?>(harness)?.toString()
                    evalResult ?: "{}"
                }
            }
        } catch (err: Throwable) {
            releaseWarmSandbox()
            throw err
        } finally {
            activeRuns.remove(runId)
            run.domSession.clear()
            run.openSockets.forEach { runCatching { it.close(1000, "sandbox-finished") } }
            run.openSockets.clear()
            if (activeQuickJs != null) {
                scheduleIdleClose()
            }
        }
    }

    private fun bindBpxHostFunctions(
        qjs: QuickJs,
        runId: String,
        run: ActiveRunContext,
    ) {
        qjs.define("__bpDom") {
            function("parse", FunctionBinding<Int> { args ->
                run.domSession.parseDocument(args.getOrNull(0)?.toString().orEmpty())
            })
            function("title", FunctionBinding<String> { args ->
                run.domSession.title((args.getOrNull(0) as? Number)?.toInt() ?: -1)
            })
            function("bodyId", FunctionBinding<Int> { args ->
                run.domSession.bodyId((args.getOrNull(0) as? Number)?.toInt() ?: -1)
            })
            function("tagName", FunctionBinding<String> { args ->
                run.domSession.tagName((args.getOrNull(0) as? Number)?.toInt() ?: -1)
            })
            function("text", FunctionBinding<String> { args ->
                run.domSession.text((args.getOrNull(0) as? Number)?.toInt() ?: -1)
            })
            function("html", FunctionBinding<String> { args ->
                run.domSession.html((args.getOrNull(0) as? Number)?.toInt() ?: -1)
            })
            function("attr", FunctionBinding<String> { args ->
                val nodeId = (args.getOrNull(0) as? Number)?.toInt() ?: -1
                val name = args.getOrNull(1)?.toString().orEmpty()
                run.domSession.attr(nodeId, name) ?: "__BP_NULL__"
            })
            function("selectIds", FunctionBinding<String> { args ->
                val nodeId = (args.getOrNull(0) as? Number)?.toInt() ?: -1
                val selector = args.getOrNull(1)?.toString().orEmpty()
                json.encodeToString(run.domSession.selectIds(nodeId, selector))
            })
            function("selectOneId", FunctionBinding<Int> { args ->
                val nodeId = (args.getOrNull(0) as? Number)?.toInt() ?: -1
                val selector = args.getOrNull(1)?.toString().orEmpty()
                run.domSession.selectOneId(nodeId, selector)
            })
        }

        val sseBuffers = ConcurrentHashMap<String, MutableList<String>>()
        val sseErrors = ConcurrentHashMap<String, String>()
        val wsEvents = ConcurrentHashMap<String, MutableList<Pair<String, String>>>()

        qjs.define("BpxNativeBridge") {
            asyncFunction("httpGet", AsyncFunctionBinding<String> { args ->
                val url = args.getOrNull(1)?.toString().orEmpty()
                val headersJson = args.getOrNull(2)?.toString().orEmpty()
                validateHttpDomain(run, url)
                withContext(Dispatchers.IO) {
                    val req = Request.Builder()
                        .url(url)
                        .headers(parseHeadersJson(headersJson))
                        .get()
                        .build()
                    isolatedHttpClient.newCall(req).execute().use { resp ->
                        json.encodeToString(
                            BpxSandboxHttpResponse(
                                status = resp.code,
                                body = resp.body.string(),
                                headers = resp.headers.toMap(),
                            )
                        )
                    }
                }
            })
            asyncFunction("httpPost", AsyncFunctionBinding<String> { args ->
                val url = args.getOrNull(1)?.toString().orEmpty()
                val body = args.getOrNull(2)?.toString().orEmpty()
                val headersJson = args.getOrNull(3)?.toString().orEmpty()
                validateHttpDomain(run, url)
                withContext(Dispatchers.IO) {
                    val headers = parseHeadersJson(headersJson)
                    val contentType = headers["Content-Type"] ?: "application/json; charset=utf-8"
                    val req = Request.Builder()
                        .url(url)
                        .headers(headers)
                        .post(body.toRequestBody(contentType.toMediaTypeOrNull()))
                        .build()
                    isolatedHttpClient.newCall(req).execute().use { resp ->
                        json.encodeToString(
                            BpxSandboxHttpResponse(
                                status = resp.code,
                                body = resp.body.string(),
                                headers = resp.headers.toMap(),
                            )
                        )
                    }
                }
            })
            asyncFunction("httpStreamSse", AsyncFunctionBinding<String> { args ->
                val streamId = args.getOrNull(1)?.toString().orEmpty()
                val url = args.getOrNull(2)?.toString().orEmpty()
                val initJson = args.getOrNull(3)?.toString().orEmpty()
                val events = mutableListOf<String>()
                sseBuffers[streamId] = events
                withContext(Dispatchers.IO) {
                    try {
                        validateHttpDomain(run, url)
                        val initObj = json.parseToJsonElement(initJson) as? JsonObject ?: JsonObject(emptyMap())
                        val method = (initObj["method"] as? JsonPrimitive)?.content?.uppercase() ?: "POST"
                        val bodyStr = (initObj["body"] as? JsonPrimitive)?.content.orEmpty()
                        val headers = parseBpxRequestHeaders(initObj["headers"] as? JsonObject)
                        val reqBuilder = Request.Builder().url(url).headers(headers)
                        if (method == "GET") {
                            reqBuilder.get()
                        } else {
                            val ct = headers["Content-Type"] ?: "application/json; charset=utf-8"
                            reqBuilder.post(bodyStr.toRequestBody(ct.toMediaTypeOrNull()))
                        }
                        isolatedHttpClient.newCall(reqBuilder.build()).execute().use { resp ->
                            if (!resp.isSuccessful) {
                                return@use "HTTP ${resp.code}: ${resp.body.string().take(180)}"
                            }
                            val source = resp.body.source()
                            while (!source.exhausted() && activeRuns.containsKey(runId)) {
                                val line = source.readUtf8Line() ?: break
                                if (line.startsWith("data:")) {
                                    val dataPayload = line.removePrefix("data:").trim()
                                    if (dataPayload.isNotEmpty()) {
                                        events.add(dataPayload)
                                    }
                                }
                            }
                            ""
                        }
                    } catch (e: Exception) {
                        val msg = e.message ?: "SSE 请求失败"
                        sseErrors[streamId] = msg
                        msg
                    }
                }
            })
            function("drainSseEvents", FunctionBinding<String> { args ->
                val streamId = args.getOrNull(0)?.toString().orEmpty()
                val list = sseBuffers.remove(streamId).orEmpty()
                json.encodeToString(list)
            })
            asyncFunction("wsExchange", AsyncFunctionBinding<String> { args ->
                val url = args.getOrNull(1)?.toString().orEmpty()
                val sendMessage = args.getOrNull(2)?.toString()
                val timeoutMs = (args.getOrNull(3) as? Number)?.toLong()?.coerceIn(200L, 15_000L) ?: 3_000L
                val headersJson = args.getOrNull(4)?.toString().orEmpty()
                val uri = validateBpxNetworkDomain(run.allowedDomains, url)
                val scheme = uri.scheme?.lowercase()
                require(scheme == "ws" || scheme == "wss") { "WebSocket 仅支持 ws/wss 协议: $url" }
                withContext(Dispatchers.IO) {
                    val queue = mutableListOf<String>()
                    val latch = CountDownLatch(1)
                    var failureMsg: String? = null
                    val req = Request.Builder()
                        .url(url)
                        .headers(parseHeadersJson(headersJson))
                        .build()
                    val ws = isolatedHttpClient.newWebSocket(
                        req,
                        object : WebSocketListener() {
                            override fun onOpen(webSocket: WebSocket, response: Response) {
                                if (!sendMessage.isNullOrEmpty()) {
                                    webSocket.send(sendMessage)
                                }
                            }

                            override fun onMessage(webSocket: WebSocket, text: String) {
                                synchronized(queue) { queue.add(text) }
                                latch.countDown()
                            }

                            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                                latch.countDown()
                            }

                            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                                failureMsg = t.message ?: "WebSocket error"
                                latch.countDown()
                            }
                        }
                    )
                    run.openSockets.add(ws)
                    latch.await(timeoutMs, TimeUnit.MILLISECONDS)
                    ws.close(1000, "done")
                    failureMsg?.let { throw IllegalStateException(it) }
                    json.encodeToString(synchronized(queue) { queue.toList() })
                }
            })
            function("emitPartial", FunctionBinding<Unit> { args ->
                run.onEmit?.invoke(args.getOrNull(1)?.toString().orEmpty())
            })
            function("storageGet", FunctionBinding<String> { args ->
                val key = args.getOrNull(1)?.toString().orEmpty()
                val f = File(run.storageDir, key.replace(Regex("[^A-Za-z0-9_.-]"), "_"))
                if (f.isFile) runCatching { f.readText() }.getOrNull() ?: "__BP_NULL__" else "__BP_NULL__"
            })
            function("storageSet", FunctionBinding<Unit> { args ->
                val key = args.getOrNull(1)?.toString().orEmpty()
                val value = args.getOrNull(2)?.toString().orEmpty()
                if (key.isNotBlank() && value.length <= 65536) {
                    val f = File(run.storageDir, key.replace(Regex("[^A-Za-z0-9_.-]"), "_"))
                    runCatching { f.writeText(value) }
                }
            })
            function("storageRemove", FunctionBinding<Unit> { args ->
                val key = args.getOrNull(1)?.toString().orEmpty()
                File(run.storageDir, key.replace(Regex("[^A-Za-z0-9_.-]"), "_")).delete()
            })
            function("md5", FunctionBinding<String> { args ->
                digestHex("MD5", args.getOrNull(0)?.toString().orEmpty())
            })
            function("sha256", FunctionBinding<String> { args ->
                digestHex("SHA-256", args.getOrNull(0)?.toString().orEmpty())
            })
            function("hmacSha256", FunctionBinding<String> { args ->
                val key = args.getOrNull(0)?.toString().orEmpty()
                val msg = args.getOrNull(1)?.toString().orEmpty()
                val mac = Mac.getInstance("HmacSHA256")
                mac.init(SecretKeySpec(key.toByteArray(Charsets.UTF_8), "HmacSHA256"))
                mac.doFinal(msg.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
            })
            function("base64Encode", FunctionBinding<String> { args ->
                Base64.getEncoder().encodeToString(args.getOrNull(0)?.toString().orEmpty().toByteArray(Charsets.UTF_8))
            })
            function("base64Decode", FunctionBinding<String> { args ->
                Base64.getDecoder().decode(args.getOrNull(0)?.toString().orEmpty()).toString(Charsets.UTF_8)
            })
            function("log", FunctionBinding<Unit> { args ->
                val level = args.getOrNull(1)?.toString().orEmpty()
                val msg = args.getOrNull(2)?.toString().orEmpty()
                Logger.d(TAG, "[${run.extensionId}][$level] $msg")
            })
        }
    }

    private fun validateHttpDomain(run: ActiveRunContext, rawUrl: String) {
        val uri = validateBpxNetworkDomain(run.allowedDomains, rawUrl)
        val scheme = uri.scheme?.lowercase()
        require(scheme == "https" || scheme == "http") { "仅支持 HTTP(S) 请求: $rawUrl" }
    }

    private fun parseHeadersJson(headersJson: String): okhttp3.Headers {
        val obj = runCatching { json.parseToJsonElement(headersJson) as? JsonObject }.getOrNull()
        return parseBpxRequestHeaders(obj)
    }

    private fun digestHex(algorithm: String, text: String): String =
        MessageDigest.getInstance(algorithm)
            .digest(text.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    private fun buildDesktopHarnessJs(
        runId: String,
        userScript: String,
        entryFn: String,
        arg1Json: String,
        arg2Json: String,
    ): String {
        val rid = json.encodeToString(runId)
        val fnName = json.encodeToString(entryFn)
        return """
        (async function() {
          const __runId = $rid;
          // Shadow browser-only globals in QuickJS sandbox
          globalThis.window = undefined;
          globalThis.document = undefined;
          globalThis.fetch = undefined;
          globalThis.XMLHttpRequest = undefined;
          globalThis.localStorage = undefined;
          globalThis.sessionStorage = undefined;
          globalThis.WebSocket = undefined;
          globalThis.BPX = undefined;
          $JSOUP_JS_WRAPPER_SCRIPT
          globalThis.BiliPai = {
            http: {
              get: async (url, headers) => JSON.parse(await BpxNativeBridge.httpGet(__runId, String(url), JSON.stringify(headers || {}))),
              post: async (url, body, headers) => JSON.parse(await BpxNativeBridge.httpPost(__runId, String(url), String(body || ''), JSON.stringify(headers || {}))),
              streamSse: async (url, init, onEvent) => {
                const streamId = 'sse_' + Math.random().toString(36).slice(2);
                const err = await BpxNativeBridge.httpStreamSse(__runId, streamId, String(url), JSON.stringify(init || {}));
                const list = JSON.parse(BpxNativeBridge.drainSseEvents(streamId) || '[]');
                if (typeof onEvent === 'function') {
                  for (var i = 0; i < list.length; i++) {
                    try { onEvent({ data: list[i] }); } catch (_) {}
                  }
                }
                if (err) throw new Error(err);
              }
            },
            ws: {
              connect: async (url, options) => {
                const opts = options || {};
                const raw = await BpxNativeBridge.wsExchange(
                  __runId,
                  String(url),
                  opts.message == null ? '' : String(opts.message),
                  Number(opts.timeoutMs || 3000),
                  JSON.stringify(opts.headers || {})
                );
                const msgs = JSON.parse(raw || '[]');
                if (typeof opts.onMessage === 'function') {
                  for (var i = 0; i < msgs.length; i++) {
                    try { opts.onMessage(msgs[i]); } catch (_) {}
                  }
                }
                return msgs;
              }
            },
            html: {
              parse: (html) => __parseDom(html)
            },
            dom: {
              parse: (html) => __parseDom(html)
            },
            crypto: {
              md5: (s) => String(BpxNativeBridge.md5(String(s))),
              sha256: (s) => String(BpxNativeBridge.sha256(String(s))),
              hmacSha256: (k, m) => String(BpxNativeBridge.hmacSha256(String(k), String(m))),
              base64Encode: (s) => String(BpxNativeBridge.base64Encode(String(s))),
              base64Decode: (s) => String(BpxNativeBridge.base64Decode(String(s)))
            },
            storage: {
              get: (k) => {
                const v = BpxNativeBridge.storageGet(__runId, String(k));
                return Promise.resolve(v === '__BP_NULL__' ? null : v);
              },
              set: (k, v) => { BpxNativeBridge.storageSet(__runId, String(k), String(v)); return Promise.resolve(); },
              remove: (k) => { BpxNativeBridge.storageRemove(__runId, String(k)); return Promise.resolve(); }
            },
            log: (lvl, msg) => BpxNativeBridge.log(__runId, String(lvl), String(msg))
          };
          $userScript
          const pkg = globalThis.BPX;
          const fn = pkg && pkg.handlers && pkg.handlers[$fnName];
          if (typeof fn !== 'function') throw new Error('未找到插槽处理函数: ' + $fnName);
          const emit = (doc) => BpxNativeBridge.emitPartial(__runId, JSON.stringify(doc || {}));
          const out = await fn($arg1Json, $arg2Json, emit);
          return JSON.stringify(out == null ? {} : out);
        })();
        """.trimIndent()
    }
}
