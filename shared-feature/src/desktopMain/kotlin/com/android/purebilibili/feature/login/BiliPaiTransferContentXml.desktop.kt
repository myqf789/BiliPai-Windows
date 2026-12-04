package com.android.purebilibili.feature.login

import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.store.AppPreferencesStoreFactory
import org.xml.sax.InputSource
import java.io.StringReader
import javax.xml.parsers.DocumentBuilderFactory

internal actual fun serializeJsonRulePrefsXml(context: PlatformContext): String? {
    val store = AppPreferencesStoreFactory.create(context, "json_plugins")
    val entries = store.allKeys().filter { it.startsWith("enabled_") }
        .associateWith { store.getBoolean(it, false) }
    if (entries.isEmpty()) return null
    val sb = StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n<map>\n")
    entries.toSortedMap().forEach { (k, v) ->
        val escaped = k.replace("&", "&amp;").replace("\"", "&quot;").replace("<", "&lt;").replace(">", "&gt;")
        sb.append("  <boolean name=\"").append(escaped).append("\" value=\"").append(v).append("\" />\n")
    }
    sb.append("</map>\n")
    return sb.toString()
}

internal actual fun parseJsonRuleEnabledStates(xml: String?): Map<String, Boolean> {
    if (xml == null) return emptyMap()
    val factory = DocumentBuilderFactory.newInstance().apply {
        setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
        setFeature("http://xml.org/sax/features/external-general-entities", false)
        setFeature("http://xml.org/sax/features/external-parameter-entities", false)
        isXIncludeAware = false
        isExpandEntityReferences = false
    }
    val doc = factory.newDocumentBuilder().parse(InputSource(StringReader(xml)))
    val root = doc.documentElement
    require(root != null && root.tagName == "map") { "规则配置缺少 map" }
    val states = mutableMapOf<String, Boolean>()
    val children = root.childNodes
    for (i in 0 until children.length) {
        val node = children.item(i)
        if (node.nodeType != org.w3c.dom.Node.ELEMENT_NODE) continue
        val el = node as org.w3c.dom.Element
        require(el.tagName == "boolean") { "规则配置格式无效" }
        val key = el.getAttribute("name")
        val value = el.getAttribute("value")
        require(key.startsWith("enabled_") && value in setOf("true", "false")) { "规则启用配置无效" }
        states[key.removePrefix("enabled_")] = value == "true"
    }
    return states
}
