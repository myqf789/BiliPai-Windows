package com.android.purebilibili.core.plugin.js

import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/**
 * Desktop Jsoup DOM bridge backing `BiliPai.dom.parse(html)` and `BiliPai.html.parse(html)`
 * inside QuickJS-kt without allocating full browser DOM trees.
 */
internal class JsoupDomSession {
    private val nextId = AtomicInteger(1)
    private val elements = ConcurrentHashMap<Int, Element>()
    private val documents = ConcurrentHashMap<Int, Document>()

    fun parseDocument(html: String): Int {
        val doc = Jsoup.parse(html)
        val id = nextId.getAndIncrement()
        documents[id] = doc
        elements[id] = doc
        return id
    }

    fun title(nodeId: Int): String = documents[nodeId]?.title().orEmpty()

    fun bodyId(nodeId: Int): Int {
        val body = documents[nodeId]?.body() ?: return -1
        return register(body)
    }

    fun tagName(nodeId: Int): String = elements[nodeId]?.tagName()?.lowercase().orEmpty()

    fun text(nodeId: Int): String = elements[nodeId]?.text()?.trim().orEmpty()

    fun html(nodeId: Int): String = elements[nodeId]?.html().orEmpty()

    fun attr(nodeId: Int, attrName: String): String? {
        val el = elements[nodeId] ?: return null
        return if (el.hasAttr(attrName)) el.attr(attrName) else null
    }

    fun selectIds(nodeId: Int, cssSelector: String): List<Int> {
        val el = elements[nodeId] ?: return emptyList()
        if (cssSelector.isBlank()) return emptyList()
        return runCatching {
            el.select(cssSelector).map { register(it) }
        }.getOrDefault(emptyList())
    }

    fun selectOneId(nodeId: Int, cssSelector: String): Int {
        val el = elements[nodeId] ?: return -1
        if (cssSelector.isBlank()) return -1
        return runCatching {
            el.selectFirst(cssSelector)?.let { register(it) } ?: -1
        }.getOrDefault(-1)
    }

    fun clear() {
        elements.clear()
        documents.clear()
    }

    private fun register(element: Element): Int {
        val id = nextId.getAndIncrement()
        elements[id] = element
        return id
    }
}

internal const val JSOUP_JS_WRAPPER_SCRIPT = """
  function __wrapDomNode(nodeId) {
    if (nodeId == null || nodeId < 0) return null;
    return {
      __id: nodeId,
      get tagName() { return String(__bpDom.tagName(nodeId) || ''); },
      get text() { return String(__bpDom.text(nodeId) || ''); },
      get html() { return String(__bpDom.html(nodeId) || ''); },
      attr: function(name) {
        var v = __bpDom.attr(nodeId, String(name));
        return v === '__BP_NULL__' ? null : String(v);
      },
      select: function(selector) {
        var ids = JSON.parse(__bpDom.selectIds(nodeId, String(selector)));
        var out = [];
        for (var i = 0; i < ids.length; i++) {
          var wrapped = __wrapDomNode(ids[i]);
          if (wrapped) out.push(wrapped);
        }
        return out;
      },
      selectOne: function(selector) {
        return __wrapDomNode(__bpDom.selectOneId(nodeId, String(selector)));
      }
    };
  }
  function __parseDom(html) {
    var rootId = __bpDom.parse(String(html == null ? '' : html));
    var root = __wrapDomNode(rootId);
    if (root) {
      root.title = String(__bpDom.title(rootId) || '');
      root.body = __wrapDomNode(__bpDom.bodyId(rootId));
    }
    return root;
  }
"""
