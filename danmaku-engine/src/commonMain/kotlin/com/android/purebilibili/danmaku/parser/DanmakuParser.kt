// 文件路径: danmaku-engine/.../danmaku/parser/DanmakuParser.kt(自 app 抽取,两端共用)
package com.android.purebilibili.danmaku.parser

import com.android.purebilibili.danmaku.engine.DANMAKU_LAYER_BOTTOM
import com.android.purebilibili.danmaku.engine.DANMAKU_LAYER_REVERSE
import com.android.purebilibili.danmaku.engine.DANMAKU_LAYER_SCROLL
import com.android.purebilibili.danmaku.engine.DANMAKU_LAYER_TOP
import com.android.purebilibili.danmaku.engine.DanmakuItem
import com.android.purebilibili.danmaku.engine.DanmakuPlatformLog
import com.android.purebilibili.danmaku.engine.parseDanmakuXmlStream
import com.android.purebilibili.danmaku.parser.bas.BasDanmaku
import com.android.purebilibili.danmaku.parser.bas.BasParseException
import com.android.purebilibili.danmaku.parser.bas.BasScriptParser

/**
 * 弹幕解析器
 *
 * 支持两种格式：
 * 1. XML 格式 (旧版 API)
 * 2. Protobuf 格式 (新版 seg.so API)
 */
object DanmakuParser {

    private const val TAG = "DanmakuParser"

    /**
     * 解析 Protobuf 弹幕数据 (推荐)
     *
     * @param segments Protobuf 分段数据列表
     * @return ParsedDanmaku (标准弹幕 + 高级弹幕)
     */
    fun parseProtobuf(segments: List<ByteArray>): ParsedDanmaku {
        val standardList = mutableListOf<DanmakuItem>()
        val advancedList = mutableListOf<AdvancedDanmakuData>()
        val basList = mutableListOf<BasDanmaku>()

        if (segments.isEmpty()) {
            DanmakuPlatformLog.w(TAG, " No segments to parse")
            return ParsedDanmaku(standardList, advancedList)
        }

        DanmakuPlatformLog.d(TAG, " Parsing ${segments.size} Protobuf segments...")

        var totalParsed = 0
        var serverDisabled = false
        var failedSegmentCount = 0
        for ((index, segment) in segments.withIndex()) {
            try {
                val reply = DanmakuProto.parseReply(segment)
                if (reply.parseFailed) {
                    failedSegmentCount++
                    continue
                }
                val elems = reply.elems
                if (reply.state == 1) {
                    serverDisabled = true
                }
                DanmakuPlatformLog.d(TAG, " Segment ${index + 1}: parsed ${elems.size} danmakus")

                for (elem in elems) {
                    totalParsed += appendElement(elem, standardList, advancedList, basList)
                }
            } catch (e: Exception) {
                failedSegmentCount++
                DanmakuPlatformLog.e(TAG, " Failed to parse segment ${index + 1}: ${e.message}", e)
            }
        }

        // 按时间排序 - 渲染引擎与 ASS 生成均依赖有序数据
        standardList.sortBy { it.showAtTime }
        advancedList.sortBy { it.startTimeMs }
        basList.sortBy { it.startTimeMs }

        if (totalParsed > 0) {
            val minTime = standardList.minOfOrNull { it.showAtTime } ?: 0L
            val maxTime = standardList.maxOfOrNull { it.showAtTime } ?: 0L
            DanmakuPlatformLog.w(
                TAG,
                " Parsed result: Standard=${standardList.size}, Advanced=${advancedList.size}, BAS=${basList.size} | Time: ${minTime}ms ~ ${maxTime}ms"
            )
        } else {
            DanmakuPlatformLog.w(TAG, " No danmakus parsed from Protobuf!")
        }

        return ParsedDanmaku(
            standardList = standardList,
            advancedList = advancedList,
            serverDisabled = serverDisabled,
            basList = basList,
            failedSegmentCount = failedSegmentCount
        )
    }

    /** Parse an already decoded element without copying its protobuf content again. */
    fun parseElement(elem: DanmakuProto.DanmakuElem): ParsedDanmaku {
        val standard = mutableListOf<DanmakuItem>()
        val advanced = mutableListOf<AdvancedDanmakuData>()
        val bas = mutableListOf<BasDanmaku>()
        appendElement(elem, standard, advanced, bas)
        return ParsedDanmaku(standard, advanced, basList = bas)
    }

    private fun appendElement(
        elem: DanmakuProto.DanmakuElem,
        standard: MutableList<DanmakuItem>,
        advanced: MutableList<AdvancedDanmakuData>,
        bas: MutableList<BasDanmaku>
    ): Int {
        if (elem.mode == 9) {
            val item = parseBasDanmaku(
                source = elem.content,
                startTimeMs = elem.progress.toLong(),
                color = elem.color,
                id = elem.id,
                userHash = elem.midHash,
                weight = elem.weight,
                isSelf = elem.isSelf
            ) ?: return 0
            bas.add(item)
            return 1
        }
        if (elem.mode == 7) {
            val item = parseAdvancedDanmaku(elem.content, elem.progress.toLong(), elem.color)
            if (item != null) {
                advanced.add(item)
                return 1
            }
        }
        if (elem.mode == 8) return 0
        val item = createTextDataFromProto(elem) ?: return 0
        standard.add(item)
        return 1
    }

    /**
     * 从 Protobuf DanmakuElem 创建 TextData
     */
    private fun createTextDataFromProto(elem: DanmakuProto.DanmakuElem): DanmakuItem? {
        if (elem.content.isEmpty()) return null

        // Script modes never fall back to displaying their source as ordinary text.
        if (elem.mode >= 8) return null

        val layerType = mapLayerType(elem.mode)
        val colorWithAlpha = elem.color or 0xFF000000.toInt()

        return WeightedTextData().apply {
            this.danmakuId = elem.id
            this.userHash = elem.midHash
            this.text = formatDanmakuTextWithCount(
                content = elem.content,
                duplicateCount = elem.count
            )
            this.showAtTime = elem.progress.toLong()
            this.layerType = layerType
            this.textColor = colorWithAlpha
            this.textSizeScale = resolveBilibiliDanmakuFontScale(elem.fontsize.toFloat())

            this.weight = elem.weight
            this.pool = elem.pool
            this.attr = elem.attr
            this.likeCount = elem.like
            this.isVipGradualColor = elem.colorful == DanmakuProto.DmColorfulTypeVipGradualColor
            this.duplicateCount = elem.count
            this.isSelf = elem.isSelf
        }
    }

    /**
     * 解析 XML 弹幕数据 (旧版 API，作为后备方案)
     *
     * @param rawData 原始 XML 数据
     * @return ParsedDanmaku (标准弹幕 + 高级弹幕)
     */
    fun parse(rawData: ByteArray): ParsedDanmaku {
        val standardList = mutableListOf<DanmakuItem>()
        val advancedList = mutableListOf<AdvancedDanmakuData>()
        val basList = mutableListOf<BasDanmaku>()

        if (rawData.isEmpty()) {
            return ParsedDanmaku(standardList, advancedList, basList = basList)
        }

        parseDanmakuXmlStream(rawData) { pAttr, content ->
            if (pAttr.isNotEmpty() && content.isNotEmpty()) {
                val parts = pAttr.split(",")
                if (parts.size >= 2) {
                    val mode = parts[1].toIntOrNull() ?: 1
                    val timeMs = ((parts[0].toFloatOrNull() ?: 0f) * 1000).toLong()
                    val colorInt = (parts.getOrNull(3)?.toLongOrNull() ?: 0xFFFFFF).toInt()

                    when (mode) {
                        9 -> {
                            parseBasDanmaku(
                                source = content,
                                startTimeMs = timeMs,
                                color = colorInt,
                                id = parts.getOrNull(7)?.toLongOrNull() ?: 0L,
                                userHash = parts.getOrNull(6).orEmpty()
                            )?.let { basList.add(it) }
                        }
                        7 -> {
                            val advanced = parseAdvancedDanmaku(content, timeMs, colorInt)
                            if (advanced != null) {
                                advancedList.add(advanced)
                            } else {
                                createTextData(pAttr, content)?.let { standardList.add(it) }
                            }
                        }
                        else -> {
                            createTextData(pAttr, content)?.let { standardList.add(it) }
                        }
                    }
                }
            }
        }

        standardList.sortBy { it.showAtTime }
        advancedList.sortBy { it.startTimeMs }
        basList.sortBy { it.startTimeMs }

        DanmakuPlatformLog.w(
            TAG,
            " XML Parsed: Standard=${standardList.size}, Advanced=${advancedList.size}, BAS=${basList.size}"
        )

        return ParsedDanmaku(standardList, advancedList, basList = basList)
    }

    private fun parseBasDanmaku(
        source: String,
        startTimeMs: Long,
        color: Int,
        id: Long,
        userHash: String = "",
        weight: Int = 0,
        isSelf: Boolean = false
    ): BasDanmaku? = try {
        val program = BasScriptParser.parse(source)
        if (program.elements.isEmpty()) null else BasDanmaku(
            id = id,
            startTimeMs = startTimeMs,
            source = source,
            program = program,
            userHash = userHash,
            weight = weight,
            isSelf = isSelf,
            color = color
        )
    } catch (error: BasParseException) {
        DanmakuPlatformLog.w(TAG, "Invalid BAS danmaku $id: ${error.message}")
        null
    }

    /**
     * 解析 DanmakuView 元数据 (x/v2/dm/web/view)
     */
    fun parseWebViewReply(data: ByteArray): DanmakuProto.DmWebViewReply {
        return DanmakuProto.parseWebViewReply(data)
    }

    /**
     * 从 Mode 7 JSON 数组解析单文本高级弹幕。
     * [beginX, beginY, alphaRange, duration, content, rotateZ, rotateY,
     *  endX, endY, translationDuration, delay, noStroke, font, easing, pathData]
     */
    internal fun parseAdvancedDanmaku(jsonContent: String, startTimeMs: Long, color: Int): AdvancedDanmakuData? {
        try {
            if (!jsonContent.trim().startsWith("[")) return null

            val jsonArray = Mode7JsonArray.parse(jsonContent) ?: return null
            if (jsonArray.length < 5) return null

            val beginX = normalizeBasCoordinate(jsonArray, 0, 672)
            val beginY = normalizeBasCoordinate(jsonArray, 1, 438)
            val alphaRange = parseBasAlphaRange(jsonArray)
            val duration = (jsonArray.optDouble(3, 1.0) * 1000).toLong()
            val content = jsonArray.optString(4, "")
            val rotateZ = jsonArray.optDouble(5, 0.0).toFloat()
            val rotateY = jsonArray.optDouble(6, 0.0).toFloat()

            // 位移终点：缺省时与起点相同（无位移）
            val endX = normalizeBasCoordinate(jsonArray, 7, 672, fallback = beginX)
            val endY = normalizeBasCoordinate(jsonArray, 8, 438, fallback = beginY)

            // 位移动画时长：缺省等于总时长
            val translationDurationMs = optBasDouble(jsonArray, 9)
                ?.let { (it * 1000).toLong() }
                ?: duration
            // delay 按官方格式为毫秒（区别于 index 9 的秒），直接取整
            val translationDelayMs = (optBasDouble(jsonArray, 10) ?: 0.0).toLong()
            val noStroke = jsonArray.optString(11, "") == "true"
            // index 12 = font，官方引擎未处理，忽略
            val easing = if (jsonArray.optString(13, "1") == "0") {
                BasEasing.QUADRATIC_EASE_OUT
            } else {
                BasEasing.LINEAR
            }
            val path = parseBasPath(jsonArray.optString(14, ""))
            // 路径首点与定位起点不一致时，前置起点，避免弹幕从画面原点跳变
            val effectivePath = if (path.isNotEmpty() && (path[0].x != beginX || path[0].y != beginY)) {
                listOf(BasPathPoint(beginX, beginY)) + path
            } else {
                path
            }

            val (alphaStart, alphaEnd) = alphaRange

            return AdvancedDanmakuData(
                content = content,
                startTimeMs = startTimeMs,
                durationMs = duration,
                startX = beginX,
                startY = beginY,
                endX = endX,
                endY = endY,
                alpha = alphaStart,
                alphaStart = alphaStart,
                alphaEnd = alphaEnd,
                rotateZ = rotateZ,
                rotateY = rotateY,
                translationDurationMs = translationDurationMs,
                translationDelayMs = translationDelayMs,
                noStroke = noStroke,
                easing = easing,
                path = effectivePath,
                color = color
            )
        } catch (_: Exception) {
            return null
        }
    }

    /**
     * BAS 坐标归一化（与官方引擎 BiliDanmukuParser 一致）：
     * - 含小数点 → 百分比 (0~1)，直接作为相对值（官方基准 672x438 下与百分比等价）
     * - 整数 → 像素，除以官方基准 (X=672, Y=438) 得到 0~1 相对值
     */
    private fun normalizeBasCoordinate(
        jsonArray: Mode7JsonArray,
        index: Int,
        base: Int,
        fallback: Float = 0f
    ): Float {
        val value = optBasDouble(jsonArray, index) ?: return fallback
        return if (value % 1.0 != 0.0) {
            value.toFloat().coerceIn(0f, 1f)
        } else {
            (value / base).toFloat().coerceIn(0f, 1f)
        }
    }

    private fun optBasDouble(jsonArray: Mode7JsonArray, index: Int): Double? {
        if (index >= jsonArray.length) return null
        return jsonArray.optDouble(index, Double.NaN).takeIf { !it.isNaN() }
    }

    /**
     * 解析透明度范围 "1-0.5"（起-止，0~1）；缺省或非法时返回 (1.0, 1.0)
     */
    private fun parseBasAlphaRange(jsonArray: Mode7JsonArray): Pair<Float, Float> {
        val raw = jsonArray.optString(2, "")
        if (raw.isBlank()) return 1.0f to 1.0f
        val parts = raw.split("-")
        if (parts.size != 2) return 1.0f to 1.0f
        val start = parts[0].toFloatOrNull() ?: return 1.0f to 1.0f
        val end = parts[1].toFloatOrNull() ?: return 1.0f to 1.0f
        return start.coerceIn(0f, 1f) to end.coerceIn(0f, 1f)
    }

    /**
     * 解析 SVG 路径 (如 "M0,0L100,100L200,0") 为归一化点列表。
     * 支持 M/m (move) 与 L/l (line) 命令；坐标按 672x438 基准归一化。
     */
    private fun parseBasPath(raw: String): List<BasPathPoint> {
        if (raw.isBlank()) return emptyList()
        val points = mutableListOf<BasPathPoint>()
        var currentX = 0.0
        var currentY = 0.0
        var command = 'M'
        var isRelative = false

        val tokens = Regex("[MLml]|-?\\d+(?:\\.\\d+)?")
            .findAll(raw)
            .map { it.value }
            .toList()

        var index = 0
        while (index < tokens.size) {
            val token = tokens[index]
            if (token[0] == 'M' || token[0] == 'm' || token[0] == 'L' || token[0] == 'l') {
                command = token[0]
                isRelative = command.isLowerCase()
                index++
                continue
            }
            val params = mutableListOf<Double>()
            while (index < tokens.size) {
                val next = tokens[index]
                if (next[0] == 'M' || next[0] == 'm' || next[0] == 'L' || next[0] == 'l') break
                val parsed = next.toDoubleOrNull()
                if (parsed == null || !parsed.isFinite() || kotlin.math.abs(parsed) > 100_000.0) {
                    return points
                }
                params.add(parsed)
                index++
            }
            var p = 0
            while (p + 1 < params.size) {
                val rawX = params[p]
                val rawY = params[p + 1]
                val absX = if (isRelative) currentX + rawX else rawX
                val absY = if (isRelative) currentY + rawY else rawY
                currentX = absX
                currentY = absY
                points.add(BasPathPoint((absX / 672.0).toFloat().coerceIn(0f, 1f), (absY / 438.0).toFloat().coerceIn(0f, 1f)))
                p += 2
            }
        }
        return points
    }

    private fun formatDanmakuTextWithCount(
        content: String,
        duplicateCount: Int
    ): String {
        return if (duplicateCount > 1) {
            "$content x$duplicateCount"
        } else {
            content
        }
    }

    /**
     * 从属性字符串创建 TextData
     */
    private fun createTextData(pAttr: String, content: String): DanmakuItem? {
        return try {
            val parts = pAttr.split(",")
            if (parts.size < 4) return null

            val biliType = parts[1].toIntOrNull() ?: 1
            if (biliType >= 7) return null

            val timeSeconds = parts[0].toFloatOrNull() ?: 0f
            val timeMs = (timeSeconds * 1000).toLong()
            val fontSize = parts[2].toFloatOrNull() ?: 25f
            val colorInt = parts[3].toLongOrNull() ?: 0xFFFFFF
            val pool = parts.getOrNull(5)?.toIntOrNull() ?: 0
            val userHash = parts.getOrNull(6).orEmpty()
            val danmakuId = parts.getOrNull(7)?.toLongOrNull() ?: 0L

            val layerType = mapLayerType(biliType)

            WeightedTextData().apply {
                this.danmakuId = danmakuId
                this.userHash = userHash
                this.pool = pool
                this.text = content
                this.showAtTime = timeMs
                this.layerType = layerType
                this.textColor = (colorInt.toInt() or 0xFF000000.toInt())
                this.textSizeScale = resolveBilibiliDanmakuFontScale(fontSize)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun mapLayerType(biliType: Int): Int = when (biliType) {
        1, 2, 3 -> DANMAKU_LAYER_SCROLL
        4 -> DANMAKU_LAYER_BOTTOM
        5 -> DANMAKU_LAYER_TOP
        6 -> DANMAKU_LAYER_REVERSE
        else -> DANMAKU_LAYER_SCROLL
    }
}

/**
 * Pure-Kotlin lightweight JSON array reader tailored for Bilibili Mode 7 danmaku arrays,
 * preserving `org.json.JSONArray` `optDouble` / `optString` coercion without Android/external deps.
 */
private class Mode7JsonArray private constructor(private val items: List<Any?>) {
    val length: Int get() = items.size

    fun optDouble(index: Int, fallback: Double): Double {
        if (index !in items.indices) return fallback
        return when (val v = items[index]) {
            is Number -> v.toDouble()
            is String -> v.trim().toDoubleOrNull() ?: fallback
            else -> fallback
        }
    }

    fun optString(index: Int, fallback: String): String {
        if (index !in items.indices) return fallback
        return when (val v = items[index]) {
            null -> fallback
            is String -> v
            is Double -> if (v % 1.0 == 0.0 && v in Long.MIN_VALUE.toDouble()..Long.MAX_VALUE.toDouble()) {
                v.toLong().toString()
            } else {
                v.toString()
            }
            else -> v.toString()
        }
    }

    companion object {
        fun parse(raw: String): Mode7JsonArray? {
            val parser = Parser(raw)
            val result = parser.parseArray() ?: return null
            parser.skipWhitespace()
            return if (parser.isAtEnd()) Mode7JsonArray(result) else null
        }

        private class Parser(private val src: String) {
            private var pos = 0

            fun isAtEnd(): Boolean = pos >= src.length

            fun skipWhitespace() {
                while (pos < src.length && src[pos].isWhitespace()) pos++
            }

            fun parseArray(): List<Any?>? {
                skipWhitespace()
                if (pos >= src.length || src[pos] != '[') return null
                pos++
                skipWhitespace()
                val items = mutableListOf<Any?>()
                if (pos < src.length && src[pos] == ']') {
                    pos++
                    return items
                }
                while (pos < src.length) {
                    val value = parseValue() ?: if (wasParsedNull) null else return null
                    items.add(value)
                    skipWhitespace()
                    if (pos >= src.length) return null
                    when (src[pos]) {
                        ',' -> {
                            pos++
                            skipWhitespace()
                        }
                        ']' -> {
                            pos++
                            return items
                        }
                        else -> return null
                    }
                }
                return null
            }

            private var wasParsedNull = false

            private fun parseValue(): Any? {
                wasParsedNull = false
                skipWhitespace()
                if (pos >= src.length) return null
                return when (src[pos]) {
                    '"' -> parseString()
                    't' -> if (src.startsWith("true", pos)) { pos += 4; true } else null
                    'f' -> if (src.startsWith("false", pos)) { pos += 5; false } else null
                    'n' -> if (src.startsWith("null", pos)) { pos += 4; wasParsedNull = true; null } else null
                    '[' -> skipNested('[', ']')
                    '{' -> skipNested('{', '}')
                    '-', in '0'..'9' -> parseNumber()
                    else -> null
                }
            }

            private fun parseString(): String? {
                if (src[pos] != '"') return null
                pos++
                val sb = StringBuilder()
                while (pos < src.length) {
                    val ch = src[pos++]
                    when (ch) {
                        '"' -> return sb.toString()
                        '\\' -> {
                            if (pos >= src.length) return null
                            when (val esc = src[pos++]) {
                                '"', '\\', '/' -> sb.append(esc)
                                'b' -> sb.append('\b')
                                'f' -> sb.append('\u000C')
                                'n' -> sb.append('\n')
                                'r' -> sb.append('\r')
                                't' -> sb.append('\t')
                                'u' -> {
                                    if (pos + 4 > src.length) return null
                                    val code = src.substring(pos, pos + 4).toIntOrNull(16) ?: return null
                                    sb.append(code.toChar())
                                    pos += 4
                                }
                                else -> return null
                            }
                        }
                        else -> sb.append(ch)
                    }
                }
                return null
            }

            private fun parseNumber(): Double? {
                val start = pos
                if (src[pos] == '-') pos++
                if (pos >= src.length || src[pos] !in '0'..'9') return null
                while (pos < src.length && src[pos] in '0'..'9') pos++
                if (pos < src.length && src[pos] == '.') {
                    pos++
                    if (pos >= src.length || src[pos] !in '0'..'9') return null
                    while (pos < src.length && src[pos] in '0'..'9') pos++
                }
                if (pos < src.length && (src[pos] == 'e' || src[pos] == 'E')) {
                    pos++
                    if (pos < src.length && (src[pos] == '+' || src[pos] == '-')) pos++
                    if (pos >= src.length || src[pos] !in '0'..'9') return null
                    while (pos < src.length && src[pos] in '0'..'9') pos++
                }
                return src.substring(start, pos).toDoubleOrNull()?.takeIf { it.isFinite() }
            }

            private fun skipNested(open: Char, close: Char): String? {
                if (src[pos] != open) return null
                val start = pos
                var depth = 0
                while (pos < src.length) {
                    when (val ch = src[pos]) {
                        '"' -> {
                            parseString() ?: return null
                            continue
                        }
                        open -> depth++
                        close -> {
                            depth--
                            if (depth == 0) {
                                pos++
                                return src.substring(start, pos)
                            }
                        }
                    }
                    pos++
                }
                return null
            }
        }
    }
}

/** B 站标准弹幕字号 (seg.so fontsize 字段的基准值)。 */
const val BILIBILI_STANDARD_DANMAKU_FONT_SIZE = 25f

/** Converts Bilibili's 18/25/36 size grades into a renderer-independent multiplier. */
fun resolveBilibiliDanmakuFontScale(fontSize: Float): Float {
    if (!fontSize.isFinite() || fontSize <= 0f) return 1f
    return (fontSize / BILIBILI_STANDARD_DANMAKU_FONT_SIZE).coerceIn(0.48f, 2.56f)
}
