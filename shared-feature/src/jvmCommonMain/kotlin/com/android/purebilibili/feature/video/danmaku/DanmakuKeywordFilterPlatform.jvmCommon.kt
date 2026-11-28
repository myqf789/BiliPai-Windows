package com.android.purebilibili.feature.video.danmaku

import org.w3c.dom.Element
import org.xml.sax.InputSource
import java.io.StringReader
import java.util.zip.CRC32
import javax.xml.parsers.DocumentBuilderFactory

actual fun parseDanmakuBlockRuleXmlImport(raw: String): DanmakuBlockRuleImportResult {
    if (raw.contains("<!DOCTYPE", ignoreCase = true)) {
        return DanmakuBlockRuleImportResult(errorMessage = "XML 屏蔽规则不支持 DOCTYPE")
    }
    val candidates = mutableListOf<String>()
    var skippedDisabledCount = 0
    return try {
        val document = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = false
            isExpandEntityReferences = false
            isXIncludeAware = false
        }.newDocumentBuilder().parse(InputSource(StringReader(raw)))
        val nodes = document.getElementsByTagName("*")
        for (index in 0 until nodes.length) {
            val element = nodes.item(index) as? Element ?: continue
            if (!element.tagName.equals("item", ignoreCase = true) &&
                !element.tagName.equals("filter", ignoreCase = true)
            ) {
                continue
            }
            val enabled = element.getAttribute("enabled").trim().lowercase()
            val value = element.textContent.orEmpty().trim()
            if (enabled == "false" || enabled == "0") {
                skippedDisabledCount++
            } else if (value.isNotEmpty()) {
                candidates += value
            }
        }
        buildDanmakuBlockRuleImportResult(
            candidates = candidates,
            skippedDisabledCount = skippedDisabledCount,
        )
    } catch (error: Exception) {
        DanmakuBlockRuleImportResult(
            skippedDisabledCount = skippedDisabledCount,
            errorMessage = "XML 屏蔽规则格式无效：${error.message.orEmpty()}".trimEnd('：'),
        )
    }
}

actual fun platformDanmakuCrc32Hex(input: String): String {
    val crc = CRC32()
    crc.update(input.toByteArray(Charsets.US_ASCII))
    return java.lang.Long.toHexString(crc.value)
}
