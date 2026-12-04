package com.android.purebilibili.feature.download

import com.android.purebilibili.core.platform.AppPaths
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.PortableStorageConfig
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.InetSocketAddress
import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets
import java.nio.file.Path

class ResumableAssetDownloaderDesktopTest {

    @Test
    fun `resumes from partial file with Range bytes and probes ISO BMFF track`(@TempDir tempDir: Path) = runTest {
        val payload = buildMinimalIsoBmffVideoBytes(extraPadBytes = 2048)
        val etag = "\"bilipai-range-test\""
        val requestedRanges = mutableListOf<String>()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
            createContext("/media/video.m4s") { exchange ->
                val rangeHeader = exchange.requestHeaders.getFirst("Range")
                if (rangeHeader != null) {
                    requestedRanges += rangeHeader
                }
                exchange.responseHeaders.add("Accept-Ranges", "bytes")
                exchange.responseHeaders.add("ETag", etag)
                if (exchange.requestMethod == "HEAD") {
                    exchange.responseHeaders.add("Content-Length", payload.size.toString())
                    exchange.sendResponseHeaders(200, -1)
                    exchange.close()
                    return@createContext
                }
                if (rangeHeader != null && rangeHeader.startsWith("bytes=")) {
                    val spec = rangeHeader.removePrefix("bytes=")
                    val parts = spec.split('-', limit = 2)
                    val start = parts[0].toInt()
                    val end = parts.getOrNull(1)?.takeIf { it.isNotBlank() }?.toInt() ?: (payload.size - 1)
                    val slice = payload.copyOfRange(start, end + 1)
                    exchange.responseHeaders.add("Content-Range", "bytes $start-$end/${payload.size}")
                    exchange.sendResponseHeaders(206, slice.size.toLong())
                    exchange.responseBody.use { it.write(slice) }
                } else {
                    exchange.sendResponseHeaders(200, payload.size.toLong())
                    exchange.responseBody.use { it.write(payload) }
                }
            }
            start()
        }

        try {
            val port = server.address.port
            val url = "http://127.0.0.1:$port/media/video.m4s"
            val root = tempDir.resolve("portable-data").toAbsolutePath().normalize()
            val config = AppPaths.resolve(overrideDataDir = root.toString())
            val context = PlatformContext(config)
            val coordinator = SharedDownloadCoordinator(
                context = context,
                client = OkHttpClient(),
                validateTrack = true,
            )

            val outputFile = coordinator.resolveOutputFile("test_video.m4s").apply {
                parentFile?.mkdirs()
            }
            val partFile = File(outputFile.parentFile, "${outputFile.name}.part")
            val splitOffset = 512
            partFile.writeBytes(payload.copyOfRange(0, splitOffset))

            // Write matching source fingerprint by triggering or let prepareResumeFiles match when clean:
            // First ensure resume from clean .part with matching identity file created by downloader:
            val downloader = ResumableAssetDownloader(OkHttpClient())
            val identitySource = downloadSourceFile(outputFile)
            val digestInput = "$url\n$etag\n${payload.size}\n4"
            val digest = java.security.MessageDigest.getInstance("SHA-256")
                .digest(digestInput.toByteArray(Charsets.UTF_8))
            identitySource.writeBytes(digest)

            val result = downloader.download(
                request = HttpDownloadAssetRequest(
                    url = url,
                    outputFile = outputFile,
                    headers = emptyMap(),
                ),
                ensureActive = {},
                onProgress = { _, _ -> },
            )
            assertEquals(payload.size.toLong(), result.totalBytes)
            assertArrayEquals(payload, outputFile.readBytes())
            assertTrue(requestedRanges.any { it.startsWith("bytes=$splitOffset-") })

            requireReadableDownloadTrack(outputFile, DownloadAssetKind.VIDEO)
            val corrupt = tempDir.resolve("corrupt.m4s").toFile().apply { writeBytes(ByteArray(64) { 0x11 }) }
            assertThrows(DownloadTrackIntegrityException::class.java) {
                requireReadableDownloadTrack(corrupt, DownloadAssetKind.VIDEO)
            }
        } finally {
            server.stop(0)
        }
    }

    private fun buildMinimalIsoBmffVideoBytes(extraPadBytes: Int): ByteArray {
        val out = ByteArrayOutputStream()
        fun writeBox(type: String, body: ByteArray) {
            val header = ByteBuffer.allocate(8)
                .putInt(8 + body.size)
                .put(type.toByteArray(StandardCharsets.US_ASCII))
                .array()
            out.write(header)
            out.write(body)
        }
        writeBox("ftyp", "isom\u0000\u0000\u0002\u0000isomiso2".toByteArray(StandardCharsets.US_ASCII))
        writeBox("moov", "vide".toByteArray(StandardCharsets.US_ASCII))
        writeBox("mdat", ByteArray(extraPadBytes) { 0x2A })
        return out.toByteArray()
    }
}
