package com.android.purebilibili.desktop

import java.nio.file.Files
import java.nio.file.Paths
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.deleteRecursively
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PortableDataPathsTest {

    @OptIn(ExperimentalPathApi::class)
    @Test
    fun `portable data root sits beside base directory and initializes subdirs`() {
        val buildTmp = Paths.get("build", "tmp").toAbsolutePath().normalize()
        Files.createDirectories(buildTmp)
        val tempDir = Files.createTempDirectory(buildTmp, "bilipai-portable-test")
        try {
            val resolved = PortableDataPaths.resolve(overrideDataDir = null, baseDir = tempDir)
            assertEquals(tempDir.resolve("data"), resolved.rootDir)
            assertFalse(resolved.rootDir.toString().contains("AppData", ignoreCase = true))

            PortableDataPaths.loadOrInitialize(resolved)
            assertTrue(Files.isDirectory(resolved.configDir))
            assertTrue(Files.isDirectory(resolved.dbDir))
            assertTrue(Files.isDirectory(resolved.imageCacheDir))
            assertTrue(Files.isDirectory(resolved.downloadsDir))
            assertTrue(Files.isDirectory(resolved.logsDir))
            assertTrue(Files.isRegularFile(resolved.configFile))
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun `portable data root rejects user AppData directory`() {
        val userHome = System.getProperty("user.home")
        val appDataCandidate = Paths.get(userHome, "AppData", "Roaming", "BiliPai").toString()
        assertFailsWith<IllegalArgumentException> {
            PortableDataPaths.resolve(overrideDataDir = appDataCandidate)
        }
    }

    @Test
    fun `win10 compatibility disables win11 mica backdrop`() {
        val policy = Win10Compatibility.resolveRuntimePolicy(
            osName = "Windows 10",
            osVersion = "10.0",
            osArch = "amd64",
        )
        assertTrue(policy.isWindows)
        assertFalse(policy.enableWin11MicaBackdrop)
    }
}
