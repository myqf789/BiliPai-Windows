package com.android.purebilibili.desktop.player

import com.android.purebilibili.core.subtitle.SubtitleCue
import com.android.purebilibili.core.subtitle.parseBiliSubtitleBody
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.util.Locale
import kotlin.math.roundToInt

enum class SubtitleDocumentFormat(val extension: String, val mimeType: String) {
    JSON("json", "application/json"),
    BCC("bcc", "application/json"),
    WEBVTT("vtt", "text/vtt"),
    SRT("srt", "application/x-subrip"),
    ASS("ass", "text/x-ssa"),
}

/** Positive offsets delay subtitles; this is unrelated to dragging their on-screen position. */
fun subtitlePositionForOffset(positionMs: Long, offsetMs: Long): Long = positionMs - offsetMs

fun decodeSubtitleDocument(bytes: ByteArray): String {
    val charset = when {
        bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte() -> Charsets.UTF_16LE
        bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte() -> Charsets.UTF_16BE
        else -> Charsets.UTF_8
    }
    return bytes.toString(charset).removePrefix("\uFEFF")
}

object DesktopSubtitleCodec {

    fun parse(fileName: String, source: String): List<SubtitleCue> {
        val raw = source.removePrefix("\uFEFF").replace("\r\n", "\n").replace('\r', '\n')
        val extension = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
        val cues = when {
            extension in setOf("json", "bcc") || raw.trimStart().startsWith("{") -> {
                parseBiliSubtitleBody(raw)
            }
            extension in setOf("ass", "ssa") || raw.contains("[Events]", ignoreCase = true) -> {
                parseAss(raw)
            }
            extension == "vtt" || raw.trimStart().startsWith("WEBVTT") -> {
                parseVtt(raw)
            }
            else -> {
                parseSrt(raw)
            }
        }.filter { it.endMs > it.startMs && it.content.isNotBlank() }
            .sortedBy { it.startMs }
        require(cues.isNotEmpty()) { "未找到有效字幕；支持 JSON/BCC、WEBVTT、SRT、ASS" }
        return cues
    }

    fun encode(cues: List<SubtitleCue>, format: SubtitleDocumentFormat): String = when (format) {
        SubtitleDocumentFormat.JSON,
        SubtitleDocumentFormat.BCC -> buildJsonObject {
            put(
                "body",
                buildJsonArray {
                    cues.forEach { cue ->
                        add(
                            buildJsonObject {
                                put("from", cue.startMs / 1000.0)
                                put("to", cue.endMs / 1000.0)
                                put("content", cue.content)
                            }
                        )
                    }
                },
            )
        }.toString()

        SubtitleDocumentFormat.WEBVTT,
        SubtitleDocumentFormat.SRT -> buildString {
            if (format == SubtitleDocumentFormat.WEBVTT) append("WEBVTT\n\n")
            cues.forEachIndexed { index, cue ->
                if (format == SubtitleDocumentFormat.SRT) append(index + 1).append('\n')
                append(formatSrtOrVttTimestamp(cue.startMs, isSrt = format == SubtitleDocumentFormat.SRT))
                    .append(" --> ")
                    .append(formatSrtOrVttTimestamp(cue.endMs, isSrt = format == SubtitleDocumentFormat.SRT))
                    .append('\n')
                    .append(
                        if (format == SubtitleDocumentFormat.WEBVTT) {
                            cue.content
                                .replace("&", "&amp;")
                                .replace("<", "&lt;")
                                .replace(">", "&gt;")
                        } else {
                            cue.content
                        }
                    )
                    .append("\n\n")
            }
        }

        SubtitleDocumentFormat.ASS -> buildString {
            append("[Script Info]\n")
            append("Title: BiliPai Exported Subtitle\n")
            append("ScriptType: v4.00+\n")
            append("PlayResX: 1920\n")
            append("PlayResY: 1080\n")
            append("WrapStyle: 2\n\n")
            append("[V4+ Styles]\n")
            append("Format: Name, Fontname, Fontsize, PrimaryColour, SecondaryColour, OutlineColour, BackColour, Bold, Italic, Underline, StrikeOut, ScaleX, ScaleY, Spacing, Angle, BorderStyle, Outline, Shadow, Alignment, MarginL, MarginR, MarginV, Encoding\n")
            append("Style: Default,Microsoft YaHei UI,48,&H00FFFFFF,&H000000FF,&H00000000,&H80000000,0,0,0,0,100,100,0,0,1,2,0,2,20,20,30,1\n\n")
            append("[Events]\n")
            append("Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text\n")
            cues.forEach { cue ->
                val text = cue.content
                    .replace("\r\n", "\n")
                    .replace('\r', '\n')
                    .replace("\n", "\\N")
                append("Dialogue: 0,")
                    .append(formatAssTimestamp(cue.startMs))
                    .append(',')
                    .append(formatAssTimestamp(cue.endMs))
                    .append(",Default,,0,0,0,,")
                    .append(text)
                    .append('\n')
            }
        }
    }

    fun writeMpvPlayableFile(
        fileName: String,
        cues: List<SubtitleCue>,
        cacheDir: Path,
        rawSource: String? = null,
    ): Path {
        Files.createDirectories(cacheDir)
        val ext = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
        val safeStem = fileName.substringBeforeLast('.')
            .replace(Regex("""[\\/:*?"<>|\r\n]+"""), "_")
            .ifBlank { "external_subtitle" }
        return if (ext in setOf("ass", "ssa") && !rawSource.isNullOrBlank()) {
            val out = cacheDir.resolve("$safeStem.ass").toAbsolutePath().normalize()
            Files.writeString(out, rawSource, StandardCharsets.UTF_8)
            out
        } else {
            val out = cacheDir.resolve("$safeStem.srt").toAbsolutePath().normalize()
            Files.writeString(out, encode(cues, SubtitleDocumentFormat.SRT), StandardCharsets.UTF_8)
            out
        }
    }

    private fun parseSrt(source: String): List<SubtitleCue> {
        val blocks = source.split(Regex("""\n\s*\n+"""))
        val cues = ArrayList<SubtitleCue>(blocks.size)
        for (block in blocks) {
            val lines = block.lines().map { it.trimEnd() }.filter { it.isNotBlank() }
            if (lines.isEmpty()) continue
            val timingLineIndex = lines.indexOfFirst { it.contains("-->") }
            if (timingLineIndex < 0) continue
            val (startMs, endMs) = parseCueTimingRange(lines[timingLineIndex]) ?: continue
            val text = lines.drop(timingLineIndex + 1)
                .joinToString("\n")
                .replace('\u00A0', ' ')
                .trim()
            if (text.isNotBlank() && endMs > startMs) {
                cues.add(SubtitleCue(startMs = startMs, endMs = endMs, content = text))
            }
        }
        return cues
    }

    private fun parseVtt(source: String): List<SubtitleCue> {
        val blocks = source.split(Regex("""\n\s*\n+"""))
        val cues = ArrayList<SubtitleCue>(blocks.size)
        for (block in blocks) {
            val lines = block.lines().map { it.trimEnd() }.filter { it.isNotBlank() }
            if (lines.isEmpty()) continue
            val firstUpper = lines.first().trim().uppercase(Locale.ROOT)
            if (firstUpper.startsWith("WEBVTT") ||
                firstUpper.startsWith("NOTE") ||
                firstUpper.startsWith("STYLE") ||
                firstUpper.startsWith("REGION")
            ) {
                continue
            }
            val timingLineIndex = lines.indexOfFirst { it.contains("-->") }
            if (timingLineIndex < 0) continue
            val (startMs, endMs) = parseCueTimingRange(lines[timingLineIndex]) ?: continue
            val rawBody = lines.drop(timingLineIndex + 1).joinToString("\n")
            val text = cleanVttMarkup(rawBody)
            if (text.isNotBlank() && endMs > startMs) {
                cues.add(SubtitleCue(startMs = startMs, endMs = endMs, content = text))
            }
        }
        return cues
    }

    private fun parseAss(source: String): List<SubtitleCue> {
        val cues = ArrayList<SubtitleCue>()
        var inEvents = false
        var startIndex = 1
        var endIndex = 2
        var textIndex = 9
        var columnCount = 10

        for (rawLine in source.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith(";")) continue
            if (line.startsWith("[") && line.endsWith("]")) {
                inEvents = line.equals("[Events]", ignoreCase = true)
                continue
            }
            if (!inEvents) continue
            if (line.startsWith("Format:", ignoreCase = true)) {
                val columns = line.substringAfter(':').split(',').map { it.trim().lowercase(Locale.ROOT) }
                if (columns.isNotEmpty()) {
                    columnCount = columns.size
                    columns.indexOf("start").takeIf { it >= 0 }?.let { startIndex = it }
                    columns.indexOf("end").takeIf { it >= 0 }?.let { endIndex = it }
                    columns.indexOf("text").takeIf { it >= 0 }?.let { textIndex = it }
                }
                continue
            }
            if (line.startsWith("Dialogue:", ignoreCase = true)) {
                val payload = line.substringAfter(':').trimStart()
                val parts = payload.split(',', limit = columnCount)
                if (parts.size <= textIndex) continue
                val startMs = parseAssTimestampMs(parts[startIndex].trim()) ?: continue
                val endMs = parseAssTimestampMs(parts[endIndex].trim()) ?: continue
                val rawText = parts[textIndex]
                val text = rawText
                    .replace(Regex("""\{[^}]*\}"""), "")
                    .replace("\\N", "\n")
                    .replace("\\n", "\n")
                    .replace("\\h", " ")
                    .trim()
                if (text.isNotBlank() && endMs > startMs) {
                    cues.add(SubtitleCue(startMs = startMs, endMs = endMs, content = text))
                }
            }
        }
        return cues
    }

    private fun parseCueTimingRange(line: String): Pair<Long, Long>? {
        val arrowIdx = line.indexOf("-->")
        if (arrowIdx < 0) return null
        val left = line.substring(0, arrowIdx).trim()
        val right = line.substring(arrowIdx + 3).trim().split(Regex("""\s+"""), limit = 2).firstOrNull().orEmpty()
        val startMs = parseStandardTimestampMs(left) ?: return null
        val endMs = parseStandardTimestampMs(right) ?: return null
        return startMs to endMs
    }

    private fun parseStandardTimestampMs(raw: String): Long? {
        val normalized = raw.trim().replace(',', '.')
        val parts = normalized.split(':')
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
        val secPieces = secPart.split('.', limit = 2)
        val seconds = secPieces[0].toLongOrNull() ?: return null
        val millis = if (secPieces.size == 2) {
            secPieces[1].padEnd(3, '0').take(3).toLongOrNull() ?: return null
        } else {
            0L
        }
        return ((hours * 3600L + minutes * 60L + seconds) * 1000L) + millis
    }

    private fun parseAssTimestampMs(raw: String): Long? {
        val parts = raw.trim().split(':')
        if (parts.size != 3) return null
        val hours = parts[0].toLongOrNull() ?: return null
        val minutes = parts[1].toLongOrNull() ?: return null
        val secPieces = parts[2].split('.', limit = 2)
        val seconds = secPieces[0].toLongOrNull() ?: return null
        val centis = if (secPieces.size == 2) {
            secPieces[1].padEnd(2, '0').take(2).toLongOrNull() ?: return null
        } else {
            0L
        }
        return ((hours * 3600L + minutes * 60L + seconds) * 1000L) + centis * 10L
    }

    private fun cleanVttMarkup(raw: String): String {
        return raw
            .replace(Regex("""<rt[^>]*>.*?</rt>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), "")
            .replace(Regex("""<rp[^>]*>.*?</rp>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), "")
            .replace(Regex("""<[^>]+>"""), "")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&nbsp;", " ")
            .replace('\u00A0', ' ')
            .lines()
            .joinToString("\n") { it.trim() }
            .trim()
    }

    private fun formatSrtOrVttTimestamp(ms: Long, isSrt: Boolean): String {
        val time = ms.coerceAtLeast(0L)
        val hours = time / 3_600_000L
        val minutes = (time / 60_000L) % 60L
        val seconds = (time / 1000L) % 60L
        val millis = time % 1000L
        val separator = if (isSrt) ',' else '.'
        return String.format(Locale.ROOT, "%02d:%02d:%02d%c%03d", hours, minutes, seconds, separator, millis)
    }

    private fun formatAssTimestamp(ms: Long): String {
        val totalCentis = ms.coerceAtLeast(0L) / 10L
        val centis = totalCentis % 100L
        val totalSec = totalCentis / 100L
        val sec = totalSec % 60L
        val totalMin = totalSec / 60L
        val min = totalMin % 60L
        val hour = totalMin / 60L
        return String.format(Locale.ROOT, "%d:%02d:%02d.%02d", hour, min, sec, centis)
    }
}
