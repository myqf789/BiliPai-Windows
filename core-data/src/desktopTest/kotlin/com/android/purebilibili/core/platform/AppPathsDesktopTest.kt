package com.android.purebilibili.core.platform

import java.nio.file.Files
import java.nio.file.Paths
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.deleteRecursively
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AppPathsDesktopTest {

    @OptIn(ExperimentalPathApi::class)
    @Test
    fun `portable data root resolves beside base dir and initializes portable subdirs`() {
        val buildTmp = Paths.get("build", "tmp").toAbsolutePath().normalize()
        Files.createDirectories(buildTmp)
        val tempDir = Files.createTempDirectory(buildTmp, "core-data-paths-test")
        try {
            val resolved = AppPaths.resolve(overrideDataDir = null, baseDir = tempDir)
            assertEquals(tempDir.resolve("data").toString(), resolved.rootDir)
            assertEquals(tempDir.resolve("data").resolve("config").toString(), resolved.configDir)
            assertEquals(tempDir.resolve("data").resolve("db").toString(), resolved.dbDir)
            assertEquals(tempDir.resolve("data").resolve("cache").toString(), resolved.cacheDir)
            assertEquals(tempDir.resolve("data").resolve("downloads").toString(), resolved.downloadsDir)
            assertEquals(tempDir.resolve("data").resolve("logs").toString(), resolved.logsDir)
            assertFalse(resolved.rootDir.contains("AppData", ignoreCase = true))

            AppPaths.loadOrInitialize(resolved)
            assertTrue(Files.isDirectory(Paths.get(resolved.configDir)))
            assertTrue(Files.isDirectory(Paths.get(resolved.dbDir)))
            assertTrue(Files.isDirectory(Paths.get(resolved.cacheDir)))
            assertTrue(Files.isDirectory(Paths.get(resolved.downloadsDir)))
            assertTrue(Files.isDirectory(Paths.get(resolved.logsDir)))
            assertTrue(Files.isRegularFile(Paths.get(resolved.configFile)))
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun `portable data root rejects user AppData path`() {
        val userHome = System.getProperty("user.home")
        val forbidden = Paths.get(userHome, "AppData", "Roaming", "BiliPai").toString()
        assertFailsWith<IllegalArgumentException> {
            AppPaths.resolve(overrideDataDir = forbidden)
        }
    }
}
