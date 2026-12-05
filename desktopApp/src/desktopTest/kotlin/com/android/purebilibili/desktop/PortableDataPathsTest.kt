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

    @OptIn(ExperimentalPathApi::class)
    @Test
    fun `explicit portable marker keeps data strictly adjacent to executable even when writable check differs`() {
        val buildTmp = Paths.get("build", "tmp").toAbsolutePath().normalize()
        Files.createDirectories(buildTmp)
        val tempDir = Files.createTempDirectory(buildTmp, "bilipai-marker-test")
        try {
            Files.createDirectories(tempDir.resolve("data"))
            Files.writeString(tempDir.resolve("data").resolve(".portable"), "portable=true\n")
            assertTrue(PortableDataPaths.isPortableMode(tempDir))

            val resolved = PortableDataPaths.resolve(
                overrideDataDir = null,
                baseDir = tempDir,
                userHome = tempDir.resolve("fakeHome").toString(),
            )
            assertTrue(resolved.portableMode)
            assertEquals(tempDir.resolve("data"), resolved.rootDir)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @OptIn(ExperimentalPathApi::class)
    @Test
    fun `non-portable msi install in program files or appdata or read-only dir falls back to writable user folder`() {
        val buildTmp = Paths.get("build", "tmp").toAbsolutePath().normalize()
        Files.createDirectories(buildTmp)
        val tempDir = Files.createTempDirectory(buildTmp, "bilipai-msi-test")
        try {
            val fakeHome = tempDir.resolve("UserHome")
            Files.createDirectories(fakeHome)

            // 1. Program Files install path never forces C:\Program Files writes
            val programFilesDir = Paths.get("C:\\Program Files\\BiliPai")
            val fromProgramFiles = PortableDataPaths.resolve(
                overrideDataDir = null,
                baseDir = programFilesDir,
                userHome = fakeHome.toString(),
                isWritableCheck = { path -> path.startsWith(fakeHome) },
            )
            assertFalse(fromProgramFiles.portableMode)
            assertEquals(fakeHome.resolve("BiliPai").resolve("data"), fromProgramFiles.rootDir)

            // 2. Per-user MSI install inside AppData\Local\BiliPai does not crash and stays outside AppData
            val perUserMsiDir = fakeHome.resolve("AppData").resolve("Local").resolve("BiliPai")
            val fromPerUserMsi = PortableDataPaths.resolve(
                overrideDataDir = null,
                baseDir = perUserMsiDir,
                userHome = fakeHome.toString(),
                isWritableCheck = { path -> !path.toString().contains("Program Files") },
            )
            assertFalse(fromPerUserMsi.portableMode)
            assertEquals(fakeHome.resolve("BiliPai").resolve("data"), fromPerUserMsi.rootDir)
            assertFalse(fromPerUserMsi.rootDir.toString().contains("AppData", ignoreCase = true))

            // 3. Non-writable custom install path falls back cleanly
            val readOnlyInstall = tempDir.resolve("ReadOnlyInstall")
            Files.createDirectories(readOnlyInstall)
            val fromReadOnly = PortableDataPaths.resolve(
                overrideDataDir = null,
                baseDir = readOnlyInstall,
                userHome = fakeHome.toString(),
                isWritableCheck = { path -> path.startsWith(fakeHome) },
            )
            assertFalse(fromReadOnly.portableMode)
            assertEquals(fakeHome.resolve("BiliPai").resolve("data"), fromReadOnly.rootDir)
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
