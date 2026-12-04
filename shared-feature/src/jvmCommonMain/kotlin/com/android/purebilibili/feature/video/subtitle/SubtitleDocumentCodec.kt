// Migrated from :app to :shared-feature jvmCommonMain
// Pure Kotlin SRT / WebVTT / ASS / SSA / JSON / BCC parser & encoder (decoupled from Media3)
package com.android.purebilibili.feature.video.subtitle

import com.android.purebilibili.core.subtitle.SubtitleCue
import com.android.purebilibili.core.subtitle.parseBiliSubtitleBody
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.util.Locale

enum class SubtitleDocumentFormat(val extension: String, val mimeType: String) {
    JSON("json", "application/json"), WEBVTT("vtt", "text/vtt"), SRT("srt", "application/x-subrip")
}

data class SubtitleDocumentIdentity(val bvid: String, val cid: Long)

/** Positive offsets delay subtitles; this is unrelated to dragging their on-screen position. */
fun subtitlePositionForOffset(positionMs: Long, offsetMs: Long): Long = positionMs - offsetMs

fun subtitleDocumentResultBelongsTo(request: SubtitleDocumentIdentity, current: SubtitleDocumentIdentity): Boolean =
    request == current && request.bvid.isNotBlank() && request.cid > 0L

fun decodeSubtitleDocument(bytes: ByteArray): String {
    val charset = when {
        bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte() -> Charsets.UTF_16LE
        bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte() -> Charsets.UTF_16BE
        else -> Charsets.UTF_8
    }
    return bytes.toString(charset).removePrefix("\uFEFF")
}

private enum class StandardSubtitleKind {
    SRT,
    WEBVTT,
    ASS,
}

fun parseSubtitleDocument(fileName: String, source: String): List<SubtitleCue> {
    val raw = source.removePrefix("\uFEFF").replace("\r\n", "\n").replace('\r', '\n')
    val extension = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
    val cues = if (extension in setOf("json", "bcc") || raw.trimStart().startsWith("{")) {
        parseBiliSubtitleBody(raw)
    } else {
        val kind = when {
            extension in setOf("ass", "ssa") || raw.contains("[Events]", ignoreCase = true) -> StandardSubtitleKind.ASS
            extension == "vtt" || raw.trimStart().startsWith("WEBVTT") -> StandardSubtitleKind.WEBVTT
            else -> StandardSubtitleKind.SRT
        }
        parseStandardSubtitle(raw, kind)
    }.filter { it.endMs > it.startMs && it.content.isNotBlank() }.sortedBy { it.startMs }
    require(cues.isNotEmpty()) { "未找到有效字幕；支持 JSON/BCC、WEBVTT、SRT、ASS" }
    return cues
}

private fun parseStandardSubtitle(source: String, kind: StandardSubtitleKind): List<SubtitleCue> = when (kind) {
    StandardSubtitleKind.SRT -> parseSrtSubtitle(source)
    StandardSubtitleKind.WEBVTT -> parseWebVttSubtitle(source)
    StandardSubtitleKind.ASS -> parseAssSubtitle(source)
}

private val HTML_TAG_REGEX = Regex("""<[^>]+>""")
private val ASS_OVERRIDE_TAG_REGEX = Regex("""\{[^}]*\}""")
private val MULTI_BLANK_REGEX = Regex("""[ \t]+""")

private fun cleanInlineSubtitleText(text: String, isAss: Boolean = false): String {
    val normalized = if (isAss) {
        text
            .replace("\\N", "\n")
            .replace("\\n", "\n")
            .replace("\\h", " ")
            .replace(ASS_OVERRIDE_TAG_REGEX, "")
    } else {
        text
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace(HTML_TAG_REGEX, "")
            .replace(ASS_OVERRIDE_TAG_REGEX, "")
    }
    return normalized
        .replace('\u00A0', ' ')
        .lines()
        .map { it.replace(MULTI_BLANK_REGEX, " ").trim() }
        .filter { it.isNotBlank() }
        .joinToString("\n")
}

private fun parseSrtOrVttTimestampMs(token: String): Long? {
    val cleaned = token.trim().replace(',', '.')
    if (cleaned.isEmpty()) return null
    val parts = cleaned.split(':')
    if (parts.size !in 2..3) return null
    val hours: Long
    val minutes: Long
    val secPart: String
    if (parts.size == 3) {
        hours = parts[0].toLongOrNull() ?: return null
        minutes = parts[1].toLongOrNull() ?: return null
        secPart = parts[2]
    } else {
        hours = 0L
        minutes = parts[0].toLongOrNull() ?: return null
        secPart = parts[1]
    }
    val secPieces = secPart.split('.')
    val seconds = secPieces[0].toLongOrNull() ?: return null
    val millis = when (secPieces.size) {
        1 -> 0L
        2 -> secPieces[1].padEnd(3, '0').take(3).toLongOrNull() ?: return null
        else -> return null
    }
    if (hours < 0 || minutes !in 0..59 || seconds !in 0..59) return null
    return ((hours * 3600L) + (minutes * 60L) + seconds) * 1000L + millis
}

private fun parseTimingRangeLine(line: String): Pair<Long, Long>? {
    val arrowIndex = line.indexOf("-->")
    if (arrowIndex < 0) return null
    val left = line.substring(0, arrowIndex).trim()
    val rightRaw = line.substring(arrowIndex + 3).trim()
    val rightToken = rightRaw.split(Regex("""\s+"""), limit = 2).firstOrNull() ?: return null
    val startMs = parseSrtOrVttTimestampMs(left) ?: return null
    val endMs = parseSrtOrVttTimestampMs(rightToken) ?: return null
    return startMs to endMs
}

private fun parseSrtSubtitle(source: String): List<SubtitleCue> {
    val cues = mutableListOf<SubtitleCue>()
    val lines = source.lines()
    var index = 0
    while (index < lines.size) {
        while (index < lines.size && lines[index].isBlank()) index++
        if (index >= lines.size) break

        val current = lines[index].trim()
        val timing = if (current.contains("-->")) {
            parseTimingRangeLine(current).also { index++ }
        } else if (current.all { it.isDigit() } && index + 1 < lines.size && lines[index + 1].contains("-->")) {
            index++
            parseTimingRangeLine(lines[index].trim()).also { index++ }
        } else {
            index++
            null
        }
        if (timing == null) continue

        val textLines = mutableListOf<String>()
        while (index < lines.size && lines[index].isNotBlank()) {
            textLines += lines[index]
            index++
        }
        val text = cleanInlineSubtitleText(textLines.joinToString("\n"))
        if (text.isNotBlank() && timing.second > timing.first) {
            cues += SubtitleCue(startMs = timing.first, endMs = timing.second, content = text)
        }
    }
    return cues
}

private fun parseWebVttSubtitle(source: String): List<SubtitleCue> {
    val cues = mutableListOf<SubtitleCue>()
    val lines = source.lines()
    var index = 0
    // Skip WEBVTT header block
    if (index < lines.size && lines[index].trimStart().startsWith("WEBVTT")) {
        index++
        while (index < lines.size && lines[index].isNotBlank()) {
            index++
        }
    }
    while (index < lines.size) {
        while (index < lines.size && lines[index].isBlank()) index++
        if (index >= lines.size) break

        val firstLine = lines[index].trim()
        if (firstLine.startsWith("NOTE") || firstLine.startsWith("STYLE") || firstLine.startsWith("REGION")) {
            index++
            while (index < lines.size && lines[index].isNotBlank()) index++
            continue
        }

        val timing = if (firstLine.contains("-->")) {
            parseTimingRangeLine(firstLine).also { index++ }
        } else if (index + 1 < lines.size && lines[index + 1].contains("-->")) {
            index++
            parseTimingRangeLine(lines[index].trim()).also { index++ }
        } else {
            index++
            null
        }
        if (timing == null) continue

        val textLines = mutableListOf<String>()
        while (index < lines.size && lines[index].isNotBlank()) {
            textLines += lines[index]
            index++
        }
        val text = cleanInlineSubtitleText(textLines.joinToString("\n"))
        if (text.isNotBlank() && timing.second > timing.first) {
            cues += SubtitleCue(startMs = timing.first, endMs = timing.second, content = text)
        }
    }
    return cues
}

private fun parseAssTimestampMs(token: String): Long? {
    val cleaned = token.trim()
    val parts = cleaned.split(':')
    if (parts.size != 3) return null
    val hours = parts[0].toLongOrNull() ?: return null
    val minutes = parts[1].toLongOrNull() ?: return null
    val secParts = parts[2].split('.')
    val seconds = secParts[0].toLongOrNull() ?: return null
    val millis = when (secParts.size) {
        1 -> 0L
        2 -> {
            val frac = secParts[1]
            when (frac.length) {
                1 -> (frac.toLongOrNull() ?: return null) * 100L
                2 -> (frac.toLongOrNull() ?: return null) * 10L
                else -> frac.take(3).toLongOrNull() ?: return null
            }
        }
        else -> return null
    }
    if (hours < 0 || minutes !in 0..59 || seconds !in 0..59) return null
    return ((hours * 3600L) + (minutes * 60L) + seconds) * 1000L + millis
}

private fun parseAssSubtitle(source: String): List<SubtitleCue> {
    val cues = mutableListOf<SubtitleCue>()
    var inEvents = false
    var formatFields: List<String> = emptyList()
    var startIndex = 1
    var endIndex = 2
    var textIndex = 9

    for (rawLine in source.lines()) {
        val line = rawLine.trim()
        if (line.isEmpty() || line.startsWith(";")) continue
        if (line.startsWith("[") && line.endsWith("]")) {
            inEvents = line.equals("[Events]", ignoreCase = true)
            continue
        }
        if (!inEvents) continue

        if (line.startsWith("Format:", ignoreCase = true)) {
            formatFields = line.substringAfter(':')
                .split(',')
                .map { it.trim().lowercase(Locale.ROOT) }
            val resolvedStart = formatFields.indexOf("start")
            val resolvedEnd = formatFields.indexOf("end")
            val resolvedText = formatFields.indexOf("text")
            if (resolvedStart >= 0) startIndex = resolvedStart
            if (resolvedEnd >= 0) endIndex = resolvedEnd
            if (resolvedText >= 0) textIndex = resolvedText
            continue
        }

        if (line.startsWith("Dialogue:", ignoreCase = true)) {
            val payload = line.substringAfter(':').trimStart()
            val maxFieldCount = maxOf(textIndex + 1, formatFields.size.coerceAtLeast(10))
            val columns = payload.split(',', limit = maxFieldCount)
            val startRaw = columns.getOrNull(startIndex) ?: continue
            val endRaw = columns.getOrNull(endIndex) ?: continue
            val textRaw = columns.getOrNull(textIndex) ?: continue
            val startMs = parseAssTimestampMs(startRaw) ?: continue
            val endMs = parseAssTimestampMs(endRaw) ?: continue
            val text = cleanInlineSubtitleText(textRaw, isAss = true)
            if (text.isNotBlank() && endMs > startMs) {
                cues += SubtitleCue(startMs = startMs, endMs = endMs, content = text)
            }
        }
    }
    return cues
}

fun encodeSubtitleDocument(cues: List<SubtitleCue>, format: SubtitleDocumentFormat): String = when (format) {
    SubtitleDocumentFormat.JSON -> buildJsonObject {
        put("body", buildJsonArray {
            cues.forEach { cue ->
                add(buildJsonObject {
                    put("from", cue.startMs / 1000.0)
                    put("to", cue.endMs / 1000.0)
                    put("content", cue.content)
                })
            }
        })
    }.toString()
    SubtitleDocumentFormat.WEBVTT, SubtitleDocumentFormat.SRT -> buildString {
        if (format == SubtitleDocumentFormat.WEBVTT) append("WEBVTT\n\n")
        cues.forEachIndexed { index, cue ->
            if (format == SubtitleDocumentFormat.SRT) append(index + 1).append('\n')
            append(formatSubtitleTimestamp(cue.startMs, format)).append(" --> ")
                .append(formatSubtitleTimestamp(cue.endMs, format)).append('\n')
                .append(
                    if (format == SubtitleDocumentFormat.WEBVTT) {
                        cue.content.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                    } else {
                        cue.content
                    }
                )
                .append("\n\n")
        }
    }
}

private fun formatSubtitleTimestamp(ms: Long, format: SubtitleDocumentFormat): String {
    val time = ms.coerceAtLeast(0)
    return String.format(
        Locale.ROOT,
        "%02d:%02d:%02d%s%03d",
        time / 3_600_000,
        time / 60_000 % 60,
        time / 1000 % 60,
        if (format == SubtitleDocumentFormat.SRT) "," else ".",
        time % 1000,
    )
}
