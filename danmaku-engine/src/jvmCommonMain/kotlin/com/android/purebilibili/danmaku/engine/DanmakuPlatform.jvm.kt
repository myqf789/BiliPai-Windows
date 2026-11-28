package com.android.purebilibili.danmaku.engine

import org.xml.sax.Attributes
import org.xml.sax.helpers.DefaultHandler
import java.io.ByteArrayInputStream
import java.util.UUID
import javax.xml.parsers.SAXParserFactory

actual typealias PlatformLongSupplier = java.util.function.LongSupplier

internal actual class DanmakuLock actual constructor() {
    private val lock = Any()

    actual fun <T> withLock(block: () -> T): T = synchronized(lock) { block() }
}

internal actual fun randomUuidString(): String = UUID.randomUUID().toString()

internal actual fun parseDanmakuXmlStream(
    rawData: ByteArray,
    onElement: (pAttr: String, content: String) -> Unit,
) {
    try {
        val factory = SAXParserFactory.newInstance().apply {
            isNamespaceAware = false
            runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
            runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
            runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
        }
        val parser = factory.newSAXParser()
        val handler = object : DefaultHandler() {
            private var inDanmakuTag = false
            private var currentPAttr: String? = null
            private val textBuffer = StringBuilder()

            override fun startElement(
                uri: String?,
                localName: String?,
                qName: String?,
                attributes: Attributes?,
            ) {
                if (qName == "d" || localName == "d") {
                    inDanmakuTag = true
                    currentPAttr = attributes?.getValue("p")
                    textBuffer.clear()
                }
            }

            override fun characters(ch: CharArray?, start: Int, length: Int) {
                if (inDanmakuTag && ch != null && length > 0) {
                    textBuffer.append(ch, start, length)
                }
            }

            override fun endElement(uri: String?, localName: String?, qName: String?) {
                if (inDanmakuTag && (qName == "d" || localName == "d")) {
                    val pAttr = currentPAttr
                    val content = textBuffer.toString()
                    inDanmakuTag = false
                    currentPAttr = null
                    textBuffer.clear()
                    if (!pAttr.isNullOrEmpty() && content.isNotEmpty()) {
                        onElement(pAttr, content)
                    }
                }
            }
        }
        parser.parse(ByteArrayInputStream(rawData), handler)
    } catch (e: Exception) {
        DanmakuPlatformLog.e("DanmakuParser", " XML parse error: ${e.message}", e)
    }
}
