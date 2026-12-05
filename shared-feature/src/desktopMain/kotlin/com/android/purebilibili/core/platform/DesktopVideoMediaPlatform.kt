package com.android.purebilibili.core.platform

import com.android.purebilibili.core.player.Anime4KShaderCatalog
import com.android.purebilibili.core.player.Anime4KPresetMode
import com.android.purebilibili.feature.download.DownloadAssetKind
import com.android.purebilibili.feature.download.DownloadTrackIntegrityException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.util.Base64
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Desktop media & OCR platform registration for `:shared-feature` (`desktopMain`).
 *
 * - Registers [WindowsMediaOcrDelegate] with [FrameOcrEngine] using Windows 10 WinRT `Windows.Media.Ocr`.
 * - Provides [DesktopMediaContainerProbe] for [requireReadableDownloadTrack] without MediaExtractor.
 * - Provides [DesktopAnime4KShaderResolver] for locating `assets/anime4k/` GLSL shaders.
 */
object DesktopVideoMediaPlatform {
    private val registered = AtomicBoolean(false)

    fun ensureRegistered() {
        if (registered.compareAndSet(false, true)) {
            FrameOcrEngine.registerDelegate(WindowsMediaOcrDelegate)
        }
    }

    /** Explicit hook for entrypoints or tests. */
    fun register() {
        registered.set(true)
        FrameOcrEngine.registerDelegate(WindowsMediaOcrDelegate)
    }
}

/**
 * Windows 10 built-in WinRT `Windows.Media.Ocr.OcrEngine` bridge invoked out-of-process
 * (zero permanent RAM/VRAM footprint; only spawned when the user pauses & triggers frame OCR).
 */
object WindowsMediaOcrDelegate : FrameOcrDelegate {
    private val json = Json { ignoreUnknownKeys = true }

    @Volatile
    private var cachedWindowsAvailability: Boolean? = null

    override fun isAvailable(context: PlatformContext): Boolean {
        if (!isWindowsHost()) return false
        cachedWindowsAvailability?.let { return it }
        val available = File(System.getenv("SystemRoot") ?: "C:\\Windows", "System32\\WindowsPowerShell\\v1.0\\powershell.exe")
            .exists()
        cachedWindowsAvailability = available
        return available
    }

    override suspend fun recognizeImageBytes(
        context: PlatformContext,
        imageBytes: ByteArray,
        languageTag: String,
    ): OcrRecognitionResult = withContext(Dispatchers.IO) {
        if (!isWindowsHost()) {
            return@withContext OcrRecognitionResult(
                fullText = "",
                engineName = "windows-media-ocr",
                available = false,
                errorMessage = "Windows.Media.Ocr is only supported on Windows 10+",
            )
        }
        if (imageBytes.isEmpty()) {
            return@withContext OcrRecognitionResult(
                fullText = "",
                engineName = "windows-media-ocr",
                available = true,
                errorMessage = "Empty image bytes",
            )
        }

        val ocrCacheDir = Paths.get(context.storageConfig.cacheDir, "ocr").toAbsolutePath().normalize()
        AppPaths.rejectUserAppDataPath(ocrCacheDir)
        Files.createDirectories(ocrCacheDir)
        val extension = detectImageExtension(imageBytes)
        val tempImage = ocrCacheDir.resolve("frame_${UUID.randomUUID()}.$extension").toFile()
        try {
            tempImage.writeBytes(imageBytes)
            invokeWinRtOcr(imageFile = tempImage, languageTag = languageTag)
        } finally {
            runCatching { tempImage.delete() }
        }
    }

    internal fun buildWinRtOcrPowerShellScript(
        imagePath: String,
        languageTag: String,
    ): String {
        val safePath = imagePath.replace("'", "''")
        val safeLang = languageTag.ifBlank { "zh-Hans" }.replace("'", "''")
        return """
            [Console]::OutputEncoding = [System.Text.Encoding]::UTF8
            ${'$'}ErrorActionPreference = 'Stop'
            Add-Type -AssemblyName System.Runtime.WindowsRuntime
            ${'$'}asTaskGeneric = ([System.WindowsRuntimeSystemExtensions].GetMethods() | Where-Object {
                ${'$'}_.Name -eq 'AsTask' -and ${'$'}_.GetParameters().Count -eq 1 -and ${'$'}_.GetParameters()[0].ParameterType.Name -eq 'IAsyncOperation`1'
            })[0]
            function Await-WinRt(${'$'}op, [Type]${'$'}resultType) {
                ${'$'}task = ${'$'}asTaskGeneric.MakeGenericMethod(${'$'}resultType).Invoke(${'$'}null, @(${'$'}op))
                ${'$'}task.Wait()
                return ${'$'}task.Result
            }
            [void][Windows.Storage.StorageFile, Windows.Storage, ContentType=WindowsRuntime]
            [void][Windows.Graphics.Imaging.BitmapDecoder, Windows.Graphics.Imaging, ContentType=WindowsRuntime]
            [void][Windows.Graphics.Imaging.SoftwareBitmap, Windows.Graphics.Imaging, ContentType=WindowsRuntime]
            [void][Windows.Media.Ocr.OcrEngine, Windows.Media.Ocr, ContentType=WindowsRuntime]
            [void][Windows.Media.Ocr.OcrResult, Windows.Media.Ocr, ContentType=WindowsRuntime]
            [void][Windows.Globalization.Language, Windows.Globalization, ContentType=WindowsRuntime]
            [void][Windows.Storage.Streams.IRandomAccessStream, Windows.Storage.Streams, ContentType=WindowsRuntime]

            ${'$'}engine = ${'$'}null
            foreach (${'$'}tag in @('$safeLang', 'zh-Hans-CN', 'zh-CN', 'zh-Hant', 'en-US')) {
                try {
                    ${'$'}lang = New-Object Windows.Globalization.Language(${'$'}tag)
                    if ([Windows.Media.Ocr.OcrEngine]::IsLanguageSupported(${'$'}lang)) {
                        ${'$'}engine = [Windows.Media.Ocr.OcrEngine]::TryCreateFromLanguage(${'$'}lang)
                        if (${'$'}engine -ne ${'$'}null) { break }
                    }
                } catch {}
            }
            if (${'$'}engine -eq ${'$'}null) {
                ${'$'}engine = [Windows.Media.Ocr.OcrEngine]::TryCreateFromUserProfileLanguages()
            }
            if (${'$'}engine -eq ${'$'}null) {
                [PSCustomObject]@{ ok = ${'$'}false; error = 'No Windows.Media.Ocr language pack installed'; lines = @() } | ConvertTo-Json -Compress
                exit 0
            }
            ${'$'}file = Await-WinRt ([Windows.Storage.StorageFile]::GetFileFromPathAsync('$safePath')) ([Windows.Storage.StorageFile])
            ${'$'}stream = Await-WinRt (${'$'}file.OpenAsync([Windows.Storage.FileAccessMode]::Read)) ([Windows.Storage.Streams.IRandomAccessStream])
            try {
                ${'$'}decoder = Await-WinRt ([Windows.Graphics.Imaging.BitmapDecoder]::CreateAsync(${'$'}stream)) ([Windows.Graphics.Imaging.BitmapDecoder])
                ${'$'}bitmap = Await-WinRt (${'$'}decoder.GetSoftwareBitmapAsync()) ([Windows.Graphics.Imaging.SoftwareBitmap])
                ${'$'}ocr = Await-WinRt (${'$'}engine.RecognizeAsync(${'$'}bitmap)) ([Windows.Media.Ocr.OcrResult])
                ${'$'}lines = @()
                foreach (${'$'}line in ${'$'}ocr.Lines) {
                    ${'$'}left = [double]::MaxValue; ${'$'}top = [double]::MaxValue
                    ${'$'}right = 0.0; ${'$'}bottom = 0.0
                    foreach (${'$'}w in ${'$'}line.Words) {
                        ${'$'}r = ${'$'}w.BoundingRect
                        if (${'$'}r.X -lt ${'$'}left) { ${'$'}left = ${'$'}r.X }
                        if (${'$'}r.Y -lt ${'$'}top) { ${'$'}top = ${'$'}r.Y }
                        if ((${'$'}r.X + ${'$'}r.Width) -gt ${'$'}right) { ${'$'}right = ${'$'}r.X + ${'$'}r.Width }
                        if ((${'$'}r.Y + ${'$'}r.Height) -gt ${'$'}bottom) { ${'$'}bottom = ${'$'}r.Y + ${'$'}r.Height }
                    }
                    if (${'$'}left -eq [double]::MaxValue) { ${'$'}left = 0.0; ${'$'}top = 0.0 }
                    ${'$'}lines += [PSCustomObject]@{
                        text = ${'$'}line.Text
                        left = ${'$'}left
                        top = ${'$'}top
                        right = ${'$'}right
                        bottom = ${'$'}bottom
                    }
                }
                [PSCustomObject]@{
                    ok = ${'$'}true
                    fullText = ${'$'}ocr.Text
                    lines = ${'$'}lines
                } | ConvertTo-Json -Depth 4 -Compress
            } finally {
                if (${'$'}stream -ne ${'$'}null) { ${'$'}stream.Dispose() }
            }
        """.trimIndent()
    }

    internal fun parseWinRtOcrJson(rawJson: String): OcrRecognitionResult {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty()) {
            return OcrRecognitionResult(
                fullText = "",
                engineName = "windows-media-ocr",
                available = false,
                errorMessage = "Empty OCR output",
            )
        }
        val root = runCatching { json.parseToJsonElement(trimmed).jsonObject }.getOrElse { error ->
            return OcrRecognitionResult(
                fullText = "",
                engineName = "windows-media-ocr",
                available = false,
                errorMessage = error.message ?: "Invalid OCR JSON output",
            )
        }
        val ok = root["ok"]?.jsonPrimitive?.content == "true"
        if (!ok) {
            val err = root["error"]?.jsonPrimitive?.content ?: "Windows.Media.Ocr unavailable"
            return OcrRecognitionResult(
                fullText = "",
                engineName = "windows-media-ocr",
                available = false,
                errorMessage = err,
            )
        }
        val blocks = root["lines"]?.jsonArray?.mapNotNull { el ->
            val obj = el.jsonObject
            val text = obj["text"]?.jsonPrimitive?.content?.trim().orEmpty()
            if (text.isEmpty()) return@mapNotNull null
            OcrTextBlock(
                text = text,
                left = obj["left"]?.jsonPrimitive?.floatOrNull ?: 0f,
                top = obj["top"]?.jsonPrimitive?.floatOrNull ?: 0f,
                right = obj["right"]?.jsonPrimitive?.floatOrNull ?: 0f,
                bottom = obj["bottom"]?.jsonPrimitive?.floatOrNull ?: 0f,
            )
        }.orEmpty()
        val fullText = root["fullText"]?.jsonPrimitive?.content?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: blocks.joinToString("\n") { it.text }
        return OcrRecognitionResult(
            fullText = fullText,
            blocks = blocks,
            engineName = "windows-media-ocr",
            available = true,
        )
    }

    private fun invokeWinRtOcr(imageFile: File, languageTag: String): OcrRecognitionResult {
        val script = buildWinRtOcrPowerShellScript(imageFile.absolutePath, languageTag)
        val encoded = Base64.getEncoder().encodeToString(script.toByteArray(StandardCharsets.UTF_16LE))
        val psExe = File(System.getenv("SystemRoot") ?: "C:\\Windows", "System32\\WindowsPowerShell\\v1.0\\powershell.exe")
            .takeIf { it.exists() }?.absolutePath ?: "powershell.exe"
        return try {
            val process = ProcessBuilder(
                psExe,
                "-NoProfile",
                "-NonInteractive",
                "-ExecutionPolicy",
                "Bypass",
                "-EncodedCommand",
                encoded,
            )
                .redirectErrorStream(false)
                .start()
            val stdout = process.inputStream.bufferedReader(StandardCharsets.UTF_8).readText()
            val stderr = process.errorStream.bufferedReader(StandardCharsets.UTF_8).readText()
            val finished = process.waitFor(15, TimeUnit.SECONDS)
            if (!finished) {
                process.destroyForcibly()
                return OcrRecognitionResult(
                    fullText = "",
                    engineName = "windows-media-ocr",
                    available = true,
                    errorMessage = "Windows.Media.Ocr timed out",
                )
            }
            if (process.exitValue() != 0) {
                return OcrRecognitionResult(
                    fullText = "",
                    engineName = "windows-media-ocr",
                    available = false,
                    errorMessage = stderr.trim().ifEmpty { "PowerShell WinRT OCR exited with ${process.exitValue()}" },
                )
            }
            parseWinRtOcrJson(stdout)
        } catch (error: Exception) {
            PlatformLog.w("WindowsMediaOcr", "OCR execution failed: ${error.message}", error)
            OcrRecognitionResult(
                fullText = "",
                engineName = "windows-media-ocr",
                available = false,
                errorMessage = error.message ?: "Windows.Media.Ocr failed",
            )
        }
    }

    private fun isWindowsHost(): Boolean =
        System.getProperty("os.name").orEmpty().lowercase(Locale.ROOT).contains("windows")

    private fun detectImageExtension(bytes: ByteArray): String = when {
        bytes.size >= 8 &&
            bytes[0] == 0x89.toByte() && bytes[1] == 0x50.toByte() &&
            bytes[2] == 0x4E.toByte() && bytes[3] == 0x47.toByte() -> "png"
        bytes.size >= 3 &&
            bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte() && bytes[2] == 0xFF.toByte() -> "jpg"
        bytes.size >= 12 &&
            bytes[0] == 'R'.code.toByte() && bytes[1] == 'I'.code.toByte() &&
            bytes[8] == 'W'.code.toByte() && bytes[9] == 'E'.code.toByte() -> "webp"
        else -> "png"
    }
}

/**
 * Pure JVM media container header & atom integrity probe for Desktop offline cache validation.
 * Validates ISO BMFF (`ftyp` + `moov`/`moof` + `hdlr` `vide`/`soun` when present), Matroska/WebM,
 * FLV, MPEG-TS, and elementary audio containers (ADTS/MP3/FLAC/OGG) without spawning native extractors.
 */
object DesktopMediaContainerProbe {
    private val EBML_MAGIC = byteArrayOf(0x1A, 0x45, 0xDF.toByte(), 0xA3.toByte())

    fun requireReadableTrack(file: File, kind: DownloadAssetKind) {
        if (!file.exists() || !file.isFile) {
            throw DownloadTrackIntegrityException(kind, "媒体文件不存在")
        }
        val length = file.length()
        if (length < 16L) {
            throw DownloadTrackIntegrityException(kind, "媒体文件过小或为空")
        }
        val probeSize = minOf(length, 512L * 1024L).toInt()
        val header = ByteArray(probeSize)
        try {
            RandomAccessFile(file, "r").use { raf ->
                raf.readFully(header)
            }
        } catch (error: IOException) {
            throw DownloadTrackIntegrityException(kind, "无法读取媒体文件", error)
        }

        if (looksLikeIsoBmff(header)) {
            validateIsoBmffTrack(file, header, kind)
            return
        }
        if (startsWithBytes(header, EBML_MAGIC)) {
            return
        }
        if (header.size >= 3 && header[0] == 'F'.code.toByte() && header[1] == 'L'.code.toByte() && header[2] == 'V'.code.toByte()) {
            return
        }
        if (header[0] == 0x47.toByte() && header.size > 188 && header[188] == 0x47.toByte()) {
            return
        }
        if (kind == DownloadAssetKind.AUDIO && looksLikeElementaryAudio(header)) {
            return
        }
        throw DownloadTrackIntegrityException(kind, "无法识别或已损坏的媒体容器")
    }

    private fun looksLikeIsoBmff(bytes: ByteArray): Boolean {
        if (bytes.size < 12) return false
        return bytes[4] == 'f'.code.toByte() &&
            bytes[5] == 't'.code.toByte() &&
            bytes[6] == 'y'.code.toByte() &&
            bytes[7] == 'p'.code.toByte()
    }

    private fun validateIsoBmffTrack(file: File, prefix: ByteArray, kind: DownloadAssetKind) {
        val topBoxes = scanTopLevelBoxes(file)
        if ("ftyp" !in topBoxes) {
            throw DownloadTrackIntegrityException(kind, "缺少 ftyp 头部")
        }
        val hasMediaPayload = "moov" in topBoxes || "moof" in topBoxes || "mdat" in topBoxes
        if (!hasMediaPayload) {
            throw DownloadTrackIntegrityException(kind, "缺少媒体索引或数据块")
        }
        val hasVide = containsAsciiMarker(prefix, "vide")
        val hasSoun = containsAsciiMarker(prefix, "soun")
        if (kind == DownloadAssetKind.VIDEO && !hasVide && hasSoun) {
            throw DownloadTrackIntegrityException(kind, "缺少所需媒体轨")
        }
        if (kind == DownloadAssetKind.AUDIO && !hasSoun && hasVide) {
            throw DownloadTrackIntegrityException(kind, "缺少所需媒体轨")
        }
    }

    private fun scanTopLevelBoxes(file: File): Set<String> {
        val boxes = LinkedHashSet<String>()
        val len = file.length()
        RandomAccessFile(file, "r").use { raf ->
            var offset = 0L
            val header = ByteArray(8)
            var iterations = 0
            while (offset + 8L <= len && iterations < 512) {
                iterations++
                raf.seek(offset)
                raf.readFully(header)
                val size32 = ((header[0].toLong() and 0xFF) shl 24) or
                    ((header[1].toLong() and 0xFF) shl 16) or
                    ((header[2].toLong() and 0xFF) shl 8) or
                    (header[3].toLong() and 0xFF)
                val type = String(header, 4, 4, StandardCharsets.ISO_8859_1)
                boxes += type
                val boxSize = when (size32) {
                    0L -> len - offset
                    1L -> {
                        if (offset + 16L > len) break
                        raf.readLong()
                    }
                    else -> size32
                }
                if (boxSize < 8L || offset + boxSize > len) break
                offset += boxSize
            }
        }
        return boxes
    }

    private fun looksLikeElementaryAudio(bytes: ByteArray): Boolean {
        if (bytes.size >= 4 && bytes[0] == 'f'.code.toByte() && bytes[1] == 'L'.code.toByte() &&
            bytes[2] == 'a'.code.toByte() && bytes[3] == 'C'.code.toByte()
        ) return true
        if (bytes.size >= 4 && bytes[0] == 'O'.code.toByte() && bytes[1] == 'g'.code.toByte() &&
            bytes[2] == 'g'.code.toByte() && bytes[3] == 'S'.code.toByte()
        ) return true
        if (bytes.size >= 3 && bytes[0] == 'I'.code.toByte() && bytes[1] == 'D'.code.toByte() && bytes[2] == '3'.code.toByte()) {
            return true
        }
        // ADTS AAC or MPEG audio sync word
        return (bytes[0] == 0xFF.toByte() && (bytes[1].toInt() and 0xF0) == 0xF0) ||
            (bytes[0] == 0xFF.toByte() && (bytes[1].toInt() and 0xE0) == 0xE0)
    }

    private fun startsWithBytes(target: ByteArray, prefix: ByteArray): Boolean {
        if (target.size < prefix.size) return false
        for (i in prefix.indices) {
            if (target[i] != prefix[i]) return false
        }
        return true
    }

    private fun containsAsciiMarker(bytes: ByteArray, marker: String): Boolean {
        val needle = marker.toByteArray(StandardCharsets.US_ASCII)
        if (bytes.size < needle.size) return false
        outer@ for (i in 0..(bytes.size - needle.size)) {
            for (j in needle.indices) {
                if (bytes[i + j] != needle[j]) continue@outer
            }
            return true
        }
        return false
    }
}

/**
 * Resolves `assets/anime4k/` GLSL shader files for Desktop `libmpv` `glsl-shaders`.
 */
object DesktopAnime4KShaderResolver {
    fun resolveShaderPaths(
        mode: Anime4KPresetMode,
        overrideDir: String? = null,
        cacheDir: Path = AppRuntimeContext.getOrNull()?.let {
            Paths.get(AppPaths.cacheDir(it, "shaders"))
        } ?: Paths.get("data", "cache", "shaders"),
    ): List<String> {
        val fileNames = Anime4KShaderCatalog.resolveShaderFiles(mode)
        if (fileNames.isEmpty()) return emptyList()

        val candidateDirs = buildList<Path> {
            overrideDir?.takeIf { it.isNotBlank() }?.let { add(Paths.get(it)) }
            System.getProperty("bilipai.anime4k.dir")?.takeIf { it.isNotBlank() }?.let { add(Paths.get(it)) }
            val userDir = Paths.get(System.getProperty("user.dir", "."))
            add(userDir.resolve("app/src/main/assets/anime4k"))
            add(userDir.resolve("../app/src/main/assets/anime4k"))
            add(userDir.resolve("assets/anime4k"))
            add(userDir.resolve("anime4k"))
        }.map { it.toAbsolutePath().normalize() }

        val existingDir = candidateDirs.firstOrNull { dir ->
            fileNames.all { Files.isRegularFile(dir.resolve(it)) }
        }
        if (existingDir != null) {
            return fileNames.map { existingDir.resolve(it).toAbsolutePath().normalize().toString() }
        }

        val targetDir = cacheDir.resolve("anime4k").toAbsolutePath().normalize()
        Files.createDirectories(targetDir)
        return fileNames.mapNotNull { name ->
            val outFile = targetDir.resolve(name)
            if (!Files.isRegularFile(outFile)) {
                val stream = DesktopAnime4KShaderResolver::class.java.classLoader
                    .getResourceAsStream("anime4k/$name")
                    ?: DesktopAnime4KShaderResolver::class.java.classLoader
                        .getResourceAsStream("assets/anime4k/$name")
                    ?: return@mapNotNull null
                stream.use { Files.write(outFile, it.readBytes()) }
            }
            outFile.toAbsolutePath().normalize().toString()
        }
    }
}
