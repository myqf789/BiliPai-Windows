package com.android.purebilibili.core.plugin.js

import com.android.purebilibili.core.bridge.AppLifecycleHooks
import com.android.purebilibili.core.network.NetworkModule
import com.android.purebilibili.core.network.buildAppDns
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.util.Logger
import com.android.purebilibili.plugin.sdk.PluginCapability
import com.dokar.quickjs.QuickJs
import com.dokar.quickjs.binding.FunctionBinding
import com.dokar.quickjs.binding.define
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
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.CookieJar
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.net.URI
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

private const val BILIPAI_JS_IDLE_CLOSE_MS = 15_000L

/**
 * Desktop `.bilipai.js` QuickJS-kt + Jsoup sandbox runtime:
 * - Isolated OkHttpClient with CookieJar.NO_COOKIES
 * - Jsoup-backed `BiliPai.dom.parse(html)`
 * - Scoped storage under `AppPaths.filesDir(..., "bilipai_js_plugin_storage")`
 * - Idle 15s auto-close + background lifecycle release
 */
actual class BiliPaiJsRuntime actual constructor(
    context: PlatformContext,
    private val storageRoot: File,
    private val timeoutMillis: Long,
    private val moduleCache: BiliPaiJsModuleResultCache,
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
    private val execMutex = Mutex()
    private val idleScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var idleJob: Job? = null
    @Volatile
    private var lastActivityMs: Long = 0L
    @Volatile
    private var pooledQuickJs: QuickJs? = null

    init {
        idleScope.launch {
            AppLifecycleHooks.isInBackgroundFlow.collectLatest { inBg ->
                if (inBg) closePool()
            }
        }
    }

    private val sandboxHttpClient by lazy {
        OkHttpClient.Builder()
            .cookieJar(CookieJar.NO_COOKIES)
            .dns(buildAppDns())
            .protocols(NetworkModule.resolveSharedNetworkProtocols())
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    fun closePool() {
        idleJob?.cancel()
        idleJob = null
        val qjs = pooledQuickJs ?: return
        pooledQuickJs = null
        runCatching { qjs.close() }
    }

    private fun scheduleIdleClose() {
        lastActivityMs = System.currentTimeMillis()
        idleJob?.cancel()
        idleJob = idleScope.launch {
            delay(BILIPAI_JS_IDLE_CLOSE_MS)
            if (System.currentTimeMillis() - lastActivityMs >= BILIPAI_JS_IDLE_CLOSE_MS) {
                execMutex.withLock { closePool() }
            }
        }
    }

    actual suspend fun previewManifest(script: String): Result<BiliPaiJsPluginManifest> = runCatching {
        val payload = runScript(
            pluginId = "preview",
            script = script,
            expression = buildBiliPaiJsPreviewExpression()
        )
        val manifest = json.decodeFromString(BiliPaiJsPluginManifest.serializer(), payload)
        validateBiliPaiJsPluginManifest(manifest)?.let { error ->
            throw IllegalArgumentException(error)
        }
        manifest
    }

    actual suspend fun loadModuleItems(
        installed: InstalledBiliPaiJsPlugin,
        module: BiliPaiJsModule,
        paramsJson: String,
    ): Result<List<BiliPaiJsMediaItem>> = runCatching {
        val normalizedParams = paramsJson.ifBlank { "{}" }
        val moduleId = module.id.ifBlank { module.functionName }
        moduleCache.read(
            pluginId = installed.manifest.id,
            moduleId = moduleId,
            paramsJson = normalizedParams,
            cacheDurationSeconds = module.cacheDuration
        )?.let { cachedPayload ->
            return@runCatching decodeMediaItems(cachedPayload)
        }
        val script = File(installed.scriptPath).readText(Charsets.UTF_8)
        val expression = buildBiliPaiJsModuleExpression(
            functionName = module.functionName,
            paramsJson = normalizedParams
        )
        val payload = runScript(
            pluginId = installed.manifest.id,
            script = script,
            expression = expression
        )
        moduleCache.write(
            pluginId = installed.manifest.id,
            moduleId = moduleId,
            paramsJson = normalizedParams,
            cacheDurationSeconds = module.cacheDuration,
            payload = payload
        )
        decodeMediaItems(payload)
    }

    actual fun clearPluginCache(pluginId: String) {
        moduleCache.clearPlugin(pluginId)
    }

    actual suspend fun loadDetailItems(
        installed: InstalledBiliPaiJsPlugin,
        link: String,
    ): Result<List<BiliPaiJsMediaItem>> = runCatching {
        val functionName = installed.manifest.detailFunctionName
        if (functionName.isBlank()) {
            throw IllegalArgumentException("插件未声明详情函数（detailFunctionName）")
        }
        val cacheKey = """{"link":${Json.encodeToString(link)}}"""
        moduleCache.read(
            pluginId = installed.manifest.id,
            moduleId = BILIPAI_JS_DETAIL_CACHE_MODULE_ID,
            paramsJson = cacheKey,
            cacheDurationSeconds = installed.manifest.detailCacheDuration
        )?.let { cachedPayload ->
            return@runCatching decodeMediaItems(cachedPayload)
        }
        val script = File(installed.scriptPath).readText(Charsets.UTF_8)
        val expression = buildBiliPaiJsModuleExpression(
            functionName = functionName,
            paramsJson = cacheKey
        )
        val payload = runScript(
            pluginId = installed.manifest.id,
            script = script,
            expression = expression
        )
        moduleCache.write(
            pluginId = installed.manifest.id,
            moduleId = BILIPAI_JS_DETAIL_CACHE_MODULE_ID,
            paramsJson = cacheKey,
            cacheDurationSeconds = installed.manifest.detailCacheDuration,
            payload = payload
        )
        decodeMediaItems(payload)
    }

    actual suspend fun loadDanmuComments(
        installed: InstalledBiliPaiJsPlugin,
        title: String,
    ): Result<List<BiliPaiJsDanmuComment>> = runCatching {
        val functionName = installed.manifest.danmakuFunctionName
        if (functionName.isBlank()) {
            throw IllegalArgumentException("插件未声明弹幕函数（danmakuFunctionName）")
        }
        if (PluginCapability.DANMAKU_STREAM !in installed.grantedCapabilities) {
            throw SecurityException("插件未获得 DANMAKU_STREAM 弹幕流权限")
        }
        val cacheKey = """{"title":${Json.encodeToString(title)}}"""
        moduleCache.read(
            pluginId = installed.manifest.id,
            moduleId = BILIPAI_JS_DANMAKU_CACHE_MODULE_ID,
            paramsJson = cacheKey,
            cacheDurationSeconds = installed.manifest.danmakuCacheDuration
        )?.let { cachedPayload ->
            return@runCatching decodeDanmuComments(cachedPayload)
        }
        val script = File(installed.scriptPath).readText(Charsets.UTF_8)
        val expression = buildBiliPaiJsModuleExpression(
            functionName = functionName,
            paramsJson = cacheKey
        )
        val payload = runScript(
            pluginId = installed.manifest.id,
            script = script,
            expression = expression
        )
        moduleCache.write(
            pluginId = installed.manifest.id,
            moduleId = BILIPAI_JS_DANMAKU_CACHE_MODULE_ID,
            paramsJson = cacheKey,
            cacheDurationSeconds = installed.manifest.danmakuCacheDuration,
            payload = payload
        )
        decodeDanmuComments(payload)
    }

    private fun decodeMediaItems(payload: String): List<BiliPaiJsMediaItem> =
        json.decodeFromString(ListSerializer(BiliPaiJsMediaItem.serializer()), payload)

    private fun decodeDanmuComments(payload: String): List<BiliPaiJsDanmuComment> =
        json.decodeFromString(ListSerializer(BiliPaiJsDanmuComment.serializer()), payload)

    private suspend fun runScript(
        pluginId: String,
        script: String,
        expression: String,
    ): String = execMutex.withLock {
        idleJob?.cancel()
        try {
            withTimeout(timeoutMillis) {
                withContext(Dispatchers.IO) {
                    val storageBridge = StorageBridge.load(File(storageRoot, pluginId.safeBiliPaiJsStorageName()))
                    val domSession = JsoupDomSession()
                    closePool()
                    val qjs = QuickJs.create(Dispatchers.Default)
                    pooledQuickJs = qjs
                    try {
                        qjs.define("__bpDom") {
                            function("parse", FunctionBinding<Int> { args ->
                                domSession.parseDocument(args.getOrNull(0)?.toString().orEmpty())
                            })
                            function("title", FunctionBinding<String> { args ->
                                domSession.title((args.getOrNull(0) as? Number)?.toInt() ?: -1)
                            })
                            function("bodyId", FunctionBinding<Int> { args ->
                                domSession.bodyId((args.getOrNull(0) as? Number)?.toInt() ?: -1)
                            })
                            function("tagName", FunctionBinding<String> { args ->
                                domSession.tagName((args.getOrNull(0) as? Number)?.toInt() ?: -1)
                            })
                            function("text", FunctionBinding<String> { args ->
                                domSession.text((args.getOrNull(0) as? Number)?.toInt() ?: -1)
                            })
                            function("html", FunctionBinding<String> { args ->
                                domSession.html((args.getOrNull(0) as? Number)?.toInt() ?: -1)
                            })
                            function("attr", FunctionBinding<String> { args ->
                                val nodeId = (args.getOrNull(0) as? Number)?.toInt() ?: -1
                                val name = args.getOrNull(1)?.toString().orEmpty()
                                domSession.attr(nodeId, name) ?: "__BP_NULL__"
                            })
                            function("selectIds", FunctionBinding<String> { args ->
                                val nodeId = (args.getOrNull(0) as? Number)?.toInt() ?: -1
                                val selector = args.getOrNull(1)?.toString().orEmpty()
                                json.encodeToString(domSession.selectIds(nodeId, selector))
                            })
                            function("selectOneId", FunctionBinding<Int> { args ->
                                val nodeId = (args.getOrNull(0) as? Number)?.toInt() ?: -1
                                val selector = args.getOrNull(1)?.toString().orEmpty()
                                domSession.selectOneId(nodeId, selector)
                            })
                        }

                        qjs.define("BiliPaiHttpNative") {
                            function("get", FunctionBinding<String> { args ->
                                val url = args.getOrNull(0)?.toString().orEmpty()
                                val headersJson = args.getOrNull(1)?.toString().orEmpty()
                                httpGet(url, headersJson)
                            })
                            function("post", FunctionBinding<String> { args ->
                                val url = args.getOrNull(0)?.toString().orEmpty()
                                val body = args.getOrNull(1)?.toString().orEmpty()
                                val headersJson = args.getOrNull(2)?.toString().orEmpty()
                                httpPost(url, body, headersJson)
                            })
                        }

                        qjs.define("BiliPaiStorageNative") {
                            function("get", FunctionBinding<String> { args ->
                                storageBridge.get(args.getOrNull(0)?.toString().orEmpty()) ?: "__BP_NULL__"
                            })
                            function("set", FunctionBinding<Unit> { args ->
                                storageBridge.set(
                                    args.getOrNull(0)?.toString().orEmpty(),
                                    args.getOrNull(1)?.toString().orEmpty(),
                                )
                            })
                            function("remove", FunctionBinding<Unit> { args ->
                                storageBridge.remove(args.getOrNull(0)?.toString().orEmpty())
                            })
                        }

                        qjs.define("BiliPaiLogNative") {
                            function("write", FunctionBinding<Unit> { args ->
                                Logger.d("BiliPaiJsPlugin", "[$pluginId] ${args.getOrNull(0)?.toString().orEmpty()}")
                            })
                        }

                        val wrappedScript = buildDesktopJsExecutionScript(script, expression)
                        qjs.evaluate<Any?>(wrappedScript)?.toString() ?: "null"
                    } finally {
                        domSession.clear()
                    }
                }
            }
        } catch (_: kotlinx.coroutines.TimeoutCancellationException) {
            closePool()
            throw IllegalStateException(
                "执行超时（${timeoutMillis / 1000} 秒）：数据源未在时限内返回，请检查网络或数据源地址是否可达"
            )
        } catch (err: Throwable) {
            closePool()
            throw err
        } finally {
            if (pooledQuickJs != null) {
                scheduleIdleClose()
            }
        }
    }

    private fun buildDesktopJsExecutionScript(
        pluginScript: String,
        expression: String,
    ): String = """
        (async function() {
          globalThis.window = globalThis;
          globalThis.BiliPaiPlugin = undefined;
          $JSOUP_JS_WRAPPER_SCRIPT
          globalThis.BiliPai = {
            http: {
              get: function(url, headers) {
                return JSON.parse(BiliPaiHttpNative.get(String(url), JSON.stringify(headers || {})));
              },
              post: function(url, body, headers) {
                return JSON.parse(BiliPaiHttpNative.post(String(url), String(body || ''), JSON.stringify(headers || {})));
              }
            },
            dom: {
              parse: function(html) {
                return __parseDom(html);
              }
            },
            storage: {
              get: function(key) {
                var v = BiliPaiStorageNative.get(String(key));
                return v === '__BP_NULL__' ? null : v;
              },
              set: function(key, value) { BiliPaiStorageNative.set(String(key), String(value)); },
              remove: function(key) { BiliPaiStorageNative.remove(String(key)); }
            },
            log: function(message) { BiliPaiLogNative.write(String(message)); }
          };
          window.BiliPai = globalThis.BiliPai;
          $pluginScript
          const value = await (async function() {
            $expression
          })();
          return JSON.stringify(value == null ? null : value);
        })();
    """.trimIndent()

    private fun validateHttpUrl(rawUrl: String) {
        val uri = URI(rawUrl.trim())
        val scheme = uri.scheme?.lowercase()
        require(scheme == "http" || scheme == "https") { "仅支持 http/https 请求: $rawUrl" }
        require(!uri.host.isNullOrBlank()) { "请求 URL 缺少有效域名: $rawUrl" }
    }

    private fun httpGet(url: String, headersJson: String): String {
        validateHttpUrl(url)
        val request = Request.Builder()
            .url(url)
            .headers(parseHeaders(headersJson))
            .apply { if (build().header("User-Agent") == null) header("User-Agent", "BiliPai JS Plugin") }
            .get()
            .build()
        return executeRequest(request)
    }

    private fun httpPost(url: String, body: String, headersJson: String): String {
        validateHttpUrl(url)
        val requestBody = body.toRequestBody("application/json; charset=utf-8".toMediaTypeOrNull())
        val request = Request.Builder()
            .url(url)
            .headers(parseHeaders(headersJson))
            .apply { if (build().header("User-Agent") == null) header("User-Agent", "BiliPai JS Plugin") }
            .post(requestBody)
            .build()
        return executeRequest(request)
    }

    private fun executeRequest(request: Request): String {
        sandboxHttpClient.newCall(request).execute().use { response ->
            return json.encodeToString(
                HttpResponse.serializer(),
                HttpResponse(
                    code = response.code,
                    body = response.body.string(),
                    headers = response.headers.toMap(),
                )
            )
        }
    }

    private fun parseHeaders(headersJson: String): okhttp3.Headers {
        val map = runCatching {
            json.decodeFromString<Map<String, String>>(headersJson)
        }.getOrDefault(emptyMap())
        return okhttp3.Headers.Builder().apply {
            map.forEach { (name, value) ->
                if (name.isNotBlank()) add(name, value)
            }
        }.build()
    }

    private class StorageBridge private constructor(
        private val storageDir: File,
        private val values: ConcurrentHashMap<String, String>,
    ) {
        companion object {
            fun load(storageDir: File): StorageBridge {
                val loaded = ConcurrentHashMap<String, String>()
                storageDir.mkdirs()
                storageDir.listFiles { file -> file.isFile }?.forEach { file ->
                    loaded[file.name] = file.readText(Charsets.UTF_8)
                }
                return StorageBridge(storageDir, loaded)
            }
        }

        fun get(key: String): String? = values[key]

        fun set(key: String, value: String) {
            if (key.isBlank()) return
            values[key] = value
            File(storageDir, key.safeBiliPaiJsStorageName()).writeText(value, Charsets.UTF_8)
        }

        fun remove(key: String) {
            values.remove(key)
            File(storageDir, key.safeBiliPaiJsStorageName()).delete()
        }
    }

    @Serializable
    private data class HttpResponse(
        val code: Int,
        val body: String,
        val headers: Map<String, String>,
    )
}
