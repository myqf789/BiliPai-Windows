// Migrated from :app to :shared-feature jvmCommonMain
// Replaced Media3 HttpDataSource / OkHttpDataSource with pure OkHttpClient Range streaming
package com.android.purebilibili.feature.download

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.EOFException
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicLong

data class HttpDownloadAssetRequest(
    val url: String,
    val outputFile: File,
    val headers: Map<String, String>,
    val parallelThresholdBytes: Long = 8L * 1024L * 1024L,
    val maxParallelChunks: Int = 4
)

data class HttpDownloadAssetResult(
    val totalBytes: Long,
    val downloadedBytes: Long,
    val segmentCount: Int,
    val reusedCompletedFile: Boolean = false,
)

class DownloadRangeMismatchException(message: String) : IOException(message)

class HttpStatusException(
    val statusCode: Int,
    message: String,
) : IOException(message)

class ResumableAssetDownloader(
    private val client: OkHttpClient
) {
    suspend fun download(
        request: HttpDownloadAssetRequest,
        ensureActive: () -> Unit,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit
    ): HttpDownloadAssetResult = withContext(Dispatchers.IO) {
        val transferContext = coroutineContext
        val checkActive = {
            transferContext.ensureActive()
            ensureActive()
        }
        checkActive()
        request.outputFile.parentFile?.mkdirs()
        val probe = probe(request)
        checkActive()
        val parallel = shouldUseParallelChunks(
            totalBytes = probe.totalBytes,
            supportsRanges = probe.supportsRanges,
            thresholdBytes = request.parallelThresholdBytes,
            maxChunks = request.maxParallelChunks,
        )
        prepareResumeFiles(request, probe)
        if (probe.totalBytes > 0L && request.outputFile.exists()) {
            val outputBytes = request.outputFile.length()
            if (shouldReuseCompletedAsset(outputBytes, probe.totalBytes)) {
                onProgress(probe.totalBytes, probe.totalBytes)
                return@withContext HttpDownloadAssetResult(
                    totalBytes = probe.totalBytes,
                    downloadedBytes = probe.totalBytes,
                    segmentCount = 1,
                    reusedCompletedFile = true,
                )
            }
            if (shouldDiscardCompletedAsset(outputBytes, probe.totalBytes)) {
                request.outputFile.delete()
            }
        }

        val useChunks = parallel && !partFileFor(request.outputFile).exists()
        val result = try {
            if (useChunks) downloadChunked(request, probe, checkActive, onProgress)
            else downloadSingle(request, probe, checkActive, onProgress)
        } catch (error: DownloadRangeMismatchException) {
            checkActive()
            discardPartialFiles(request.outputFile)
            downloadSingle(request, probe.copy(supportsRanges = false), checkActive, onProgress)
        }
        discardPartialFiles(request.outputFile)
        result
    }

    private fun prepareResumeFiles(request: HttpDownloadAssetRequest, probe: DownloadRangeProbe) {
        // 没有强校验标识时只信任同一个完整地址，换签名也重新下载该流。
        val resource = if (probe.strongETag != null) request.url.substringBefore('?') else request.url
        val identity = "$resource\n${probe.strongETag.orEmpty()}\n${probe.totalBytes}\n${request.maxParallelChunks}"
        val fingerprint = MessageDigest.getInstance("SHA-256").digest(identity.toByteArray(Charsets.UTF_8))
        val sourceFile = downloadSourceFile(request.outputFile)
        if (sourceFile.exists() && sourceFile.readBytes().contentEquals(fingerprint)) return
        discardPartialFiles(request.outputFile)
        deleteResumeFile(request.outputFile)
        sourceFile.writeBytes(fingerprint)
    }

    fun discardTrackFiles(outputFile: File) {
        discardPartialFiles(outputFile)
        deleteResumeFile(downloadSourceFile(outputFile))
        deleteResumeFile(outputFile)
    }

    private fun discardPartialFiles(outputFile: File) {
        val part = partFileFor(outputFile)
        deleteResumeFile(part)
        part.parentFile?.listFiles { file -> file.name.startsWith("${part.name}.chunk") }
            ?.forEach(::deleteResumeFile)
    }

    private fun deleteResumeFile(file: File) {
        if (file.exists() && !file.delete()) throw IOException("无法清理下载文件：${file.name}")
    }

    private fun probe(request: HttpDownloadAssetRequest): DownloadRangeProbe {
        val headRequest = buildOkHttpRequest(request) { head() }
        try {
            client.newCall(headRequest).execute().use { response ->
                if (response.isSuccessful) {
                    val totalBytes = response.header("Content-Length")?.toLongOrNull() ?: 0L
                    if (totalBytes > 0L) {
                        return DownloadRangeProbe(
                            totalBytes = totalBytes,
                            supportsRanges = response.header("Accept-Ranges").equals("bytes", ignoreCase = true),
                            strongETag = response.strongETag(),
                        )
                    }
                } else if (response.code !in setOf(400, 403, 405, 501)) {
                    throw HttpStatusException(response.code, "HEAD 探测失败: HTTP ${response.code}")
                }
            }
        } catch (error: HttpStatusException) {
            throw error
        } catch (_: IOException) {
            // 部分源站不支持 HEAD，改用一个字节的 GET 探测。
        }

        val rangeProbeRequest = buildOkHttpRequest(request) {
            get()
            header("Range", "bytes=0-0")
        }
        client.newCall(rangeProbeRequest).execute().use { response ->
            if (!response.isSuccessful && response.code != 206) {
                throw HttpStatusException(response.code, "探测下载失败: HTTP ${response.code}")
            }
            parseDownloadContentRange(response.header("Content-Range"))?.let {
                return it.copy(strongETag = response.strongETag())
            }
            return DownloadRangeProbe(
                totalBytes = response.header("Content-Length")?.toLongOrNull()?.coerceAtLeast(0L) ?: 0L,
                supportsRanges = false,
                strongETag = response.strongETag(),
            )
        }
    }

    private fun downloadSingle(
        request: HttpDownloadAssetRequest,
        probe: DownloadRangeProbe,
        ensureActive: () -> Unit,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit
    ): HttpDownloadAssetResult {
        val partFile = partFileFor(request.outputFile)
        val existingBytes = partFile.takeIf(File::exists)?.length() ?: 0L
        val plan = resolveResumableDownloadPlan(
            existingBytes = existingBytes,
            totalBytes = probe.totalBytes,
            acceptsRanges = probe.supportsRanges
        )
        if (plan.alreadyComplete) {
            ensureActive()
            promotePartFile(partFile, request.outputFile)
            onProgress(plan.totalBytes, plan.totalBytes)
            return HttpDownloadAssetResult(plan.totalBytes, plan.totalBytes, 1, reusedCompletedFile = true)
        }

        if (!plan.append && partFile.exists()) {
            deleteResumeFile(partFile)
        }

        val httpRequest = buildOkHttpRequest(request) {
            get()
            if (plan.rangeStartBytes > 0L) {
                header("Range", "bytes=${plan.rangeStartBytes}-")
            }
        }
        client.newCall(httpRequest).execute().use { response ->
            if (!response.isSuccessful && response.code != 206) {
                throw HttpStatusException(response.code, "下载失败: HTTP ${response.code}")
            }
            response.requireMatchingETag(probe.strongETag)
            ensureActive()
            if (plan.rangeStartBytes > 0L && response.code != 206) {
                throw DownloadRangeMismatchException("服务端未返回 206 续传响应: HTTP ${response.code}")
            }
            if (response.code == 206 && probe.totalBytes > 0L &&
                !isValidPartialContentResponse(
                    response.code,
                    response.header("Content-Range"),
                    plan.rangeStartBytes,
                    probe.totalBytes - 1L,
                    probe.totalBytes,
                )
            ) {
                throw DownloadRangeMismatchException("续传响应与请求范围不一致")
            }
            val body = response.body ?: throw EOFException("下载响应为空")
            val contentLength = body.contentLength().takeIf { it > 0L }
            val totalBytes = probe.totalBytes.takeIf { it > 0L }
                ?: contentLength?.plus(plan.initialDownloadedBytes)
                ?: 0L
            var downloadedBytes = plan.initialDownloadedBytes
            onProgress(downloadedBytes, totalBytes)
            body.byteStream().use { input ->
                FileOutputStream(partFile, plan.append).use { output ->
                    val buffer = ByteArray(DEFAULT_DOWNLOAD_BUFFER_BYTES)
                    while (true) {
                        ensureActive()
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        DownloadBandwidthLimiter.throttle(read, ensureActive)
                        downloadedBytes += read
                        onProgress(downloadedBytes, totalBytes)
                    }
                }
            }
            if (totalBytes > 0L && downloadedBytes != totalBytes) {
                throw if (downloadedBytes < totalBytes) EOFException("下载未完成：$downloadedBytes/$totalBytes")
                else IOException("下载长度超过预期：$downloadedBytes/$totalBytes")
            }
            if (downloadedBytes == 0L) throw EOFException("下载响应为空")
            ensureActive()
            promotePartFile(partFile, request.outputFile)
            return HttpDownloadAssetResult(totalBytes, downloadedBytes, 1)
        }
    }

    private suspend fun downloadChunked(
        request: HttpDownloadAssetRequest,
        probe: DownloadRangeProbe,
        ensureActive: () -> Unit,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit
    ): HttpDownloadAssetResult = coroutineScope {
        val partFile = partFileFor(request.outputFile)
        val ranges = resolveDownloadChunkRanges(
            totalBytes = probe.totalBytes,
            maxChunks = request.maxParallelChunks
        )
        val progressBytes = AtomicLong(
            ranges.sumOf { range ->
                completedChunkBytes(chunkFileFor(partFile, range.index), range.sizeBytes)
            }
        )
        val semaphore = Semaphore(request.maxParallelChunks)
        ranges.map { range ->
            async(Dispatchers.IO) {
                semaphore.withPermit {
                    val chunkContext = coroutineContext
                    downloadChunk(request, partFile, range, probe, progressBytes, {
                        chunkContext.ensureActive()
                        ensureActive()
                    }, onProgress)
                }
            }
        }.awaitAll()

        ensureActive()
        ranges.forEach { range ->
            validateChunkFile(chunkFileFor(partFile, range.index), range.sizeBytes)
        }
        FileOutputStream(partFile, false).use { output ->
            ranges.forEach { range ->
                chunkFileFor(partFile, range.index).inputStream().use { input ->
                    val buffer = ByteArray(DEFAULT_DOWNLOAD_BUFFER_BYTES)
                    while (true) {
                        ensureActive()
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                    }
                }
            }
        }
        ensureActive()
        promotePartFile(partFile, request.outputFile)
        onProgress(probe.totalBytes, probe.totalBytes)
        HttpDownloadAssetResult(
            totalBytes = probe.totalBytes,
            downloadedBytes = probe.totalBytes,
            segmentCount = ranges.size
        )
    }

    private fun downloadChunk(
        request: HttpDownloadAssetRequest,
        partFile: File,
        range: DownloadChunkRange,
        probe: DownloadRangeProbe,
        progressBytes: AtomicLong,
        ensureActive: () -> Unit,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit
    ) {
        val totalBytes = probe.totalBytes
        val chunkFile = chunkFileFor(partFile, range.index)
        val rawExistingBytes = chunkFile.takeIf(File::exists)?.length() ?: 0L
        val existingBytes = if (rawExistingBytes > range.sizeBytes) {
            chunkFile.delete()
            0L
        } else {
            rawExistingBytes
        }
        if (existingBytes >= range.sizeBytes) {
            onProgress(progressBytes.get(), totalBytes)
            return
        }

        val start = range.startBytes + existingBytes
        val httpRequest = buildOkHttpRequest(request) {
            get()
            header("Range", "bytes=$start-${range.endBytesInclusive}")
        }
        client.newCall(httpRequest).execute().use { response ->
            if (!response.isSuccessful && response.code != 206) {
                throw HttpStatusException(response.code, "分片下载失败: HTTP ${response.code}")
            }
            response.requireMatchingETag(probe.strongETag)
            ensureActive()
            if (!isValidPartialContentResponse(
                    responseCode = response.code,
                    contentRange = response.header("Content-Range"),
                    requestedStart = start,
                    requestedEnd = range.endBytesInclusive,
                    expectedTotal = totalBytes,
                )
            ) {
                throw DownloadRangeMismatchException("分片响应不匹配: HTTP ${response.code}")
            }
            val body = response.body ?: throw EOFException("分片响应为空")
            val expectedChunkRemaining = range.endBytesInclusive - start + 1L
            body.byteStream().use { input ->
                FileOutputStream(chunkFile, existingBytes > 0L).use { output ->
                    copyExactOrToEof(
                        input = input,
                        output = output,
                        maxBytes = expectedChunkRemaining,
                        ensureActive = ensureActive,
                        onRead = { read ->
                            DownloadBandwidthLimiter.throttle(read, ensureActive)
                            onProgress(progressBytes.addAndGet(read.toLong()), totalBytes)
                        },
                    )
                }
            }
            validateChunkFile(chunkFile, range.sizeBytes)
        }
    }

    private fun copyExactOrToEof(
        input: InputStream,
        output: FileOutputStream,
        maxBytes: Long,
        ensureActive: () -> Unit,
        onRead: (Int) -> Unit,
    ) {
        val buffer = ByteArray(DEFAULT_DOWNLOAD_BUFFER_BYTES)
        var remaining = maxBytes
        while (remaining > 0L) {
            ensureActive()
            val toRead = minOf(buffer.size.toLong(), remaining).toInt()
            val read = input.read(buffer, 0, toRead)
            if (read < 0) break
            output.write(buffer, 0, read)
            remaining -= read
            onRead(read)
        }
    }

    private inline fun buildOkHttpRequest(
        request: HttpDownloadAssetRequest,
        configure: Request.Builder.() -> Unit,
    ): Request = Request.Builder()
        .url(request.url)
        .apply {
            request.headers.forEach { (name, value) ->
                header(name, value)
            }
            configure()
        }
        .build()

    private fun Response.strongETag(): String? = header("ETag")?.trim()?.takeIf {
        it.startsWith('"') && it.endsWith('"')
    }

    private fun Response.requireMatchingETag(expected: String?) {
        val actual = strongETag()
        if (expected != null && actual != null && expected != actual) {
            throw DownloadRangeMismatchException("下载流已变更")
        }
    }

    private fun partFileFor(outputFile: File): File = File(outputFile.parentFile, "${outputFile.name}.part")

    private fun chunkFileFor(partFile: File, index: Int): File = File(partFile.parentFile, "${partFile.name}.chunk$index")

    private fun completedChunkBytes(chunkFile: File, expectedBytes: Long): Long {
        val length = chunkFile.takeIf(File::exists)?.length() ?: return 0L
        return resolveCompletedChunkBytes(length, expectedBytes)
    }

    private fun validateChunkFile(chunkFile: File, expectedBytes: Long) {
        val actualBytes = chunkFile.takeIf(File::exists)?.length() ?: 0L
        if (!isDownloadChunkComplete(actualBytes, expectedBytes)) {
            throw EOFException("分片下载未完成: ${chunkFile.name} $actualBytes/$expectedBytes")
        }
    }

    private fun promotePartFile(partFile: File, outputFile: File) {
        deleteResumeFile(outputFile)
        if (!partFile.renameTo(outputFile)) throw IOException("无法提交下载文件：${outputFile.name}")
    }

    private companion object {
        private const val DEFAULT_DOWNLOAD_BUFFER_BYTES = 64 * 1024
    }
}

private val PARTIAL_CONTENT_RANGE_REGEX = Regex("""bytes (\d+)-(\d+)/(\d+|\*)""")

fun isValidPartialContentResponse(
    responseCode: Int,
    contentRange: String?,
    requestedStart: Long,
    requestedEnd: Long,
    expectedTotal: Long? = null,
): Boolean {
    if (responseCode != 206) return false
    val match = PARTIAL_CONTENT_RANGE_REGEX.matchEntire(contentRange?.trim().orEmpty()) ?: return false
    val actualStart = match.groupValues[1].toLongOrNull() ?: return false
    val actualEnd = match.groupValues[2].toLongOrNull() ?: return false
    return actualStart == requestedStart && actualEnd == requestedEnd &&
        (expectedTotal == null || match.groupValues[3].toLongOrNull() == expectedTotal)
}

fun downloadSourceFile(outputFile: File): File =
    File(outputFile.parentFile, "${outputFile.name}.source")
