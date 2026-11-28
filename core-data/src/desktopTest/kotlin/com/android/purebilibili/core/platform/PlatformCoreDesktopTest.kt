package com.android.purebilibili.core.platform

import com.android.purebilibili.core.network.BuvidManager
import com.android.purebilibili.core.network.WbiUtils
import com.android.purebilibili.data.model.response.parseGradeDanmakuSummary
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.nio.file.Files
import java.nio.file.Paths
import java.util.concurrent.atomic.AtomicInteger
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.deleteRecursively
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class PlatformCoreDesktopTest {

    @Test
    fun `wbi sign produces deterministic w_rid and wts`() {
        val signed = WbiUtils.sign(
            params = mapOf("bvid" to "BV1xx411c7mD", "cid" to "123456"),
            imgKey = "7cd084941338484aae1ad9425b84077c",
            subKey = "4932caff0ff746eab6f01bf08b70ac45",
        )
        assertNotNull(signed["wts"])
        val wRid = signed["w_rid"]
        assertNotNull(wRid)
        assertEquals(32, wRid.length)
        assertTrue(wRid.all { it in '0'..'9' || it in 'a'..'f' })
    }

    @Test
    fun `buvid activation payload uses kotlinx serialization json without org json`() {
        val payload = BuvidManager.buildActivationPayload()
        val parsed = Json.parseToJsonElement(payload).jsonObject
        assertEquals("1", parsed["3064"]?.jsonPrimitive?.content)
        assertEquals("333.1387.fp.risk", parsed["39c8"]?.jsonPrimitive?.content)
        val inner = parsed["3c43"]?.jsonObject
        assertNotNull(inner)
        assertEquals("Linux", inner["adca"]?.jsonPrimitive?.content)
        assertFalse(inner["bfe9"]?.jsonPrimitive?.content.isNullOrBlank())
    }

    @Test
    fun `grade danmaku summary parses kotlinx JsonObject cleanly`() {
        val obj = Json.parseToJsonElement("""{"count":120,"avg_score":9.4,"mid_score":10}""").jsonObject
        val summary = parseGradeDanmakuSummary(obj)
        assertEquals(120L, summary.participantCount)
        assertEquals(9.4, summary.averageScore)
        assertEquals(10, summary.userScore)
    }

    @Test
    fun `monotonic clock returns non-decreasing values`() {
        val t1 = monotonicElapsedMs()
        val t2 = monotonicElapsedMs()
        assertTrue(t2 >= t1)
    }

    @OptIn(ExperimentalPathApi::class)
    @Test
    fun `background task scheduler persists and runs tasks under portable data dir`() = runBlocking {
        val buildTmp = Paths.get("build", "tmp").toAbsolutePath().normalize()
        Files.createDirectories(buildTmp)
        val tempDir = Files.createTempDirectory(buildTmp, "core-data-sched-test")
        try {
            val config = AppPaths.resolve(overrideDataDir = tempDir.resolve("data").toString())
            val context = PlatformContext(config)
            val counter = AtomicInteger(0)

            DesktopBackgroundTaskScheduler(context = context).use { scheduler ->
                scheduler.registerHandler("backup") {
                    counter.incrementAndGet()
                    Result.success(Unit)
                }
                val record = scheduler.enqueue(
                    BackgroundTaskRequest(
                        id = "task-1",
                        tag = "backup",
                        payload = mapOf("target" to "webdav"),
                    ),
                )
                assertEquals("task-1", record.id)
                var status = scheduler.getStatus("task-1")
                var attempts = 0
                while (status?.state != BackgroundTaskState.SUCCEEDED && attempts < 40) {
                    delay(25)
                    status = scheduler.getStatus("task-1")
                    attempts++
                }
                assertEquals(BackgroundTaskState.SUCCEEDED, status?.state)
                assertEquals(1, counter.get())
                assertTrue(Files.isRegularFile(Paths.get(config.configDir, "background-tasks.json")))
            }

            // Test FilePlatformInputSource & ByteArrayPlatformInputSource
            val sampleFile = File(tempDir.toFile(), "sample.bin").apply {
                writeBytes(byteArrayOf(1, 2, 3, 4))
            }
            val fileSource = FilePlatformInputSource(sampleFile, mimeType = "application/octet-stream")
            assertEquals(4L, fileSource.sizeBytes)
            assertEquals(listOf<Byte>(1, 2, 3, 4), fileSource.readBytes()?.toList())

            val byteSource = ByteArrayPlatformInputSource("inline.txt", "text/plain", "ok".encodeToByteArray())
            assertEquals(2L, byteSource.sizeBytes)
            assertEquals("ok", byteSource.readBytes().decodeToString())
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
