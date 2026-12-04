package com.android.purebilibili.feature.login

import android.content.Context
import android.util.Xml
import com.android.purebilibili.core.platform.PlatformContext
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.io.StringWriter

internal actual fun serializeJsonRulePrefsXml(context: PlatformContext): String? {
    val entries = context.getSharedPreferences("json_plugins", Context.MODE_PRIVATE).all
        .filter { it.key.startsWith("enabled_") && it.value is Boolean }
    if (entries.isEmpty()) return null
    val output = StringWriter()
    Xml.newSerializer().apply {
        setOutput(output)
        startDocument("UTF-8", true)
        startTag(null, "map")
        entries.toSortedMap().forEach { (key, value) ->
            startTag(null, "boolean")
            attribute(null, "name", key)
            attribute(null, "value", value.toString())
            endTag(null, "boolean")
        }
        endTag(null, "map")
        endDocument()
    }
    return output.toString()
}

internal actual fun parseJsonRuleEnabledStates(xml: String?): Map<String, Boolean> {
    if (xml == null) return emptyMap()
    val parser = Xml.newPullParser().apply { setInput(StringReader(xml)) }
    val states = mutableMapOf<String, Boolean>()
    var event = parser.eventType
    var hasRoot = false
    while (event != XmlPullParser.END_DOCUMENT) {
        require(event != XmlPullParser.DOCDECL && event != XmlPullParser.ENTITY_REF) { "规则配置包含不支持的 XML" }
        if (event == XmlPullParser.START_TAG) {
            when {
                parser.depth == 1 && parser.name == "map" -> hasRoot = true
                parser.depth == 2 && parser.name == "boolean" -> {
                    val key = parser.getAttributeValue(null, "name").orEmpty()
                    val value = parser.getAttributeValue(null, "value")
                    require(key.startsWith("enabled_") && value in setOf("true", "false")) { "规则启用配置无效" }
                    states[key.removePrefix("enabled_")] = value == "true"
                }
                else -> error("规则配置格式无效")
            }
        }
        event = parser.nextToken()
    }
    require(hasRoot) { "规则配置缺少 map" }
    return states
}
