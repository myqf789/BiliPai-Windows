package com.android.purebilibili.core.plugin.js

import com.android.purebilibili.core.platform.AppPaths
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.appScopeContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

expect class BiliPaiJsRuntime(
    context: PlatformContext,
    storageRoot: File = File(AppPaths.filesDir(context.appScopeContext(), "bilipai_js_plugin_storage")),
    timeoutMillis: Long = 15_000L,
    moduleCache: BiliPaiJsModuleResultCache = BiliPaiJsModuleResultCache.createDefault(context),
) {
    suspend fun previewManifest(script: String): Result<BiliPaiJsPluginManifest>

    suspend fun loadModuleItems(
        installed: InstalledBiliPaiJsPlugin,
        module: BiliPaiJsModule,
        paramsJson: String = "{}",
    ): Result<List<BiliPaiJsMediaItem>>

    fun clearPluginCache(pluginId: String)

    suspend fun loadDetailItems(
        installed: InstalledBiliPaiJsPlugin,
        link: String,
    ): Result<List<BiliPaiJsMediaItem>>

    suspend fun loadDanmuComments(
        installed: InstalledBiliPaiJsPlugin,
        title: String,
    ): Result<List<BiliPaiJsDanmuComment>>
}

internal const val BILIPAI_JS_DETAIL_CACHE_MODULE_ID = "__detail__"
internal const val BILIPAI_JS_DANMAKU_CACHE_MODULE_ID = "__danmaku__"

internal fun String.safeBiliPaiJsStorageName(): String =
    replace(Regex("[^A-Za-z0-9_.-]"), "_").take(96)

internal fun buildBiliPaiJsPreviewExpression(): String = """
    const plugin = window.BiliPaiPlugin || globalThis.BiliPaiPlugin;
    if (!plugin) {
      throw new Error('未找到 BiliPaiPlugin，请使用 BiliPai 原生 JS 插件格式');
    }
    return plugin;
""".trimIndent()

internal fun buildBiliPaiJsModuleExpression(
    functionName: String,
    paramsJson: String,
): String = """
    const plugin = window.BiliPaiPlugin || globalThis.BiliPaiPlugin || {};
    const functionName = ${Json.encodeToString(functionName)};
    const fn = plugin[functionName] || window[functionName] || globalThis[functionName];
    if (typeof fn !== 'function') {
      throw new Error('未找到模块函数: ' + functionName);
    }
    return fn(${paramsJson.ifBlank { "{}" }});
""".trimIndent()

internal fun buildBiliPaiJsExecutionScript(
    callId: String,
    pluginScript: String,
    expression: String,
): String = """
    (function() {
      const callId = ${Json.encodeToString(callId)};
      function biliPaiWrapDomNode(node) {
        if (!node) return null;
        return {
          node: node,
          get tagName() { return node.tagName ? String(node.tagName).toLowerCase() : ''; },
          get text() { return String(node.textContent == null ? '' : node.textContent).trim(); },
          get html() { return String(node.innerHTML == null ? '' : node.innerHTML); },
          attr: function(name) { return node.getAttribute ? node.getAttribute(String(name)) : null; },
          select: function(selector) { return biliPaiWrapDomAll(node.querySelectorAll(String(selector))); },
          selectOne: function(selector) { return biliPaiWrapDomNode(node.querySelector(String(selector))); }
        };
      }
      function biliPaiWrapDomAll(nodeList) {
        var wrapped = [];
        for (var i = 0; i < nodeList.length; i++) {
          wrapped.push(biliPaiWrapDomNode(nodeList[i]));
        }
        return wrapped;
      }
      window.BiliPai = {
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
            var parsed = new DOMParser().parseFromString(String(html == null ? '' : html), 'text/html');
            var root = biliPaiWrapDomNode(parsed);
            root.title = String(parsed.title == null ? '' : parsed.title);
            root.body = biliPaiWrapDomNode(parsed.body);
            return root;
          }
        },
        storage: {
          get: function(key) { return BiliPaiStorageNative.get(String(key)); },
          set: function(key, value) { BiliPaiStorageNative.set(String(key), String(value)); },
          remove: function(key) { BiliPaiStorageNative.remove(String(key)); }
        },
        log: function(message) { BiliPaiLogNative.write(String(message)); }
      };
      globalThis.BiliPai = window.BiliPai;
      const finish = function(value) {
        BiliPaiNative.resolve(callId, JSON.stringify(value == null ? null : value));
      };
      const fail = function(error) {
        const message = error && error.message ? error.message : String(error);
        BiliPaiNative.reject(callId, message);
      };
      try {
        $pluginScript
        const value = (function() {
          $expression
        })();
        Promise.resolve(value).then(finish).catch(fail);
      } catch (error) {
        fail(error);
      }
    })();
""".trimIndent()
