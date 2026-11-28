package com.android.purebilibili.core.platform

import com.dokar.quickjs.QuickJs
import com.dokar.quickjs.binding.AsyncFunctionBinding
import com.dokar.quickjs.binding.FunctionBinding
import com.dokar.quickjs.binding.define
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.jsoup.Jsoup
import java.util.concurrent.atomic.AtomicReference

actual object PlatformJsSandboxEngine {
    private val androidDelegateRef = AtomicReference<((PlatformContext) -> JsSandboxEngine)?>(null)

    actual fun registerAndroidDelegate(factory: (PlatformContext) -> JsSandboxEngine) {
        androidDelegateRef.set(factory)
    }

    actual fun create(context: PlatformContext): JsSandboxEngine = DesktopQuickJsSandboxEngine
}

/**
 * Desktop JsSandboxEngine backed by quickjs-kt and Jsoup.
 * Uses a fresh QuickJs context per evaluation for isolation.
 */
private object DesktopQuickJsSandboxEngine : JsSandboxEngine {
    override val engineName: String = "quickjs-kt-desktop"

    override suspend fun evaluate(
        request: JsExecutionRequest,
        hostBridge: JsSandboxHostBridge?,
    ): JsExecutionResult = withContext(Dispatchers.IO) {
        val logs = mutableListOf<String>()
        try {
            val result = withTimeoutOrNull(request.timeoutMs) {
                val quickJs = QuickJs.create(Dispatchers.Default)
                try {
                    quickJs.define("console") {
                        function("log", FunctionBinding<Unit> { args ->
                            val msg = args.joinToString(" ") { it?.toString() ?: "null" }
                            logs.add(msg)
                            hostBridge?.log("info", msg)
                        })
                        function("warn", FunctionBinding<Unit> { args ->
                            val msg = args.joinToString(" ") { it?.toString() ?: "null" }
                            logs.add("[WARN] $msg")
                            hostBridge?.log("warn", msg)
                        })
                        function("error", FunctionBinding<Unit> { args ->
                            val msg = args.joinToString(" ") { it?.toString() ?: "null" }
                            logs.add("[ERROR] $msg")
                            hostBridge?.log("error", msg)
                        })
                    }

                    if (hostBridge != null) {
                        quickJs.define("__host") {
                            asyncFunction("httpGet", AsyncFunctionBinding<String> { args ->
                                hostBridge.httpGet(args.getOrNull(0)?.toString().orEmpty())
                            })
                            asyncFunction("httpPost", AsyncFunctionBinding<String> { args ->
                                val url = args.getOrNull(0)?.toString().orEmpty()
                                val body = args.getOrNull(1)?.toString().orEmpty()
                                hostBridge.httpPost(url, body)
                            })
                            function("parseHtml", FunctionBinding<String> { args ->
                                val html = args.getOrNull(0)?.toString().orEmpty()
                                val selector = args.getOrNull(1)?.toString()
                                hostBridge.parseHtmlJson(html, selector)
                            })
                            function("storageGet", FunctionBinding<String> { args ->
                                val ns = args.getOrNull(0)?.toString() ?: request.storageNamespace
                                val key = args.getOrNull(1)?.toString().orEmpty()
                                hostBridge.storageGet(ns, key).orEmpty()
                            })
                            function("storageSet", FunctionBinding<Unit> { args ->
                                val ns = args.getOrNull(0)?.toString() ?: request.storageNamespace
                                val key = args.getOrNull(1)?.toString().orEmpty()
                                val value = args.getOrNull(2)?.toString().orEmpty()
                                hostBridge.storageSet(ns, key, value)
                            })
                            function("storageRemove", FunctionBinding<Unit> { args ->
                                val ns = args.getOrNull(0)?.toString() ?: request.storageNamespace
                                val key = args.getOrNull(1)?.toString().orEmpty()
                                hostBridge.storageRemove(ns, key)
                            })
                            function("emitPartial", FunctionBinding<Unit> { args ->
                                hostBridge.emitPartial(args.getOrNull(0)?.toString().orEmpty())
                            })
                        }
                    }

                    quickJs.define("__jsoup") {
                        function("parse", FunctionBinding<String> { args ->
                            Jsoup.parse(args.getOrNull(0)?.toString().orEmpty()).text()
                        })
                        function("select", FunctionBinding<String> { args ->
                            val html = args.getOrNull(0)?.toString().orEmpty()
                            val selector = args.getOrNull(1)?.toString().orEmpty().ifBlank { "body" }
                            Jsoup.parse(html).select(selector).joinToString("\n") { it.text() }
                        })
                    }

                    quickJs.evaluate<Any?>(request.script)?.toString()
                } finally {
                    quickJs.close()
                }
            }

            if (result == null && request.timeoutMs > 0) {
                JsExecutionResult(
                    success = false,
                    errorMessage = "Script execution timed out after ${request.timeoutMs}ms",
                    logs = logs,
                )
            } else {
                JsExecutionResult(
                    success = true,
                    jsonPayload = result,
                    logs = logs,
                )
            }
        } catch (e: Exception) {
            JsExecutionResult(
                success = false,
                errorMessage = "${e::class.simpleName}: ${e.message}",
                logs = logs,
            )
        }
    }

    override fun disposeIdleContexts() = Unit
}
