package com.android.purebilibili.desktop

import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.util.Properties

data class PortableStorageConfig(
    val rootDir: Path,
    val configDir: Path,
    val dbDir: Path,
    val cacheDir: Path,
    val imageCacheDir: Path,
    val downloadsDir: Path,
    val logsDir: Path,
    val configFile: Path,
    val portableMode: Boolean = true,
)

object PortableDataPaths {
    private const val DATA_DIR_NAME = "data"
    private const val PORTABLE_MARKER_NAME = ".portable"
    private const val CONFIG_FILE_NAME = "portable-paths.properties"
    private const val APP_FOLDER_NAME = "BiliPai"

    fun resolveAppBaseDir(
        jpackageAppPath: String? = System.getProperty("jpackage.app-path"),
        codeSourcePath: Path? = runCatching {
            PortableDataPaths::class.java.protectionDomain?.codeSource?.location?.toURI()?.let(Paths::get)
        }.getOrNull(),
        workingDir: Path = Paths.get(System.getProperty("user.dir", ".")),
    ): Path {
        if (!jpackageAppPath.isNullOrBlank()) {
            val appBinary = Paths.get(jpackageAppPath).toAbsolutePath().normalize()
            appBinary.parent?.let { return it }
        }
        if (codeSourcePath != null) {
            val normalized = codeSourcePath.toAbsolutePath().normalize()
            if (Files.isRegularFile(normalized)) {
                normalized.parent?.let { return it }
            }
        }
        return workingDir.toAbsolutePath().normalize()
    }

    fun isPortableMode(baseDir: Path = resolveAppBaseDir()): Boolean {
        val normalized = baseDir.toAbsolutePath().normalize()
        return Files.isRegularFile(normalized.resolve(DATA_DIR_NAME).resolve(PORTABLE_MARKER_NAME)) ||
            Files.isRegularFile(normalized.resolve(PORTABLE_MARKER_NAME))
    }

    fun resolve(
        overrideDataDir: String? = System.getProperty("bilipai.data.dir")
            ?: System.getenv("BILIPAI_DATA_DIR"),
        baseDir: Path = resolveAppBaseDir(),
        userHome: String? = System.getProperty("user.home"),
        isWritableCheck: (Path) -> Boolean = ::isDirectoryWritable,
    ): PortableStorageConfig {
        val normalizedBase = baseDir.toAbsolutePath().normalize()
        val hasPortableMarker = isPortableMode(normalizedBase)
        val (rootDir, portableMode) = when {
            !overrideDataDir.isNullOrBlank() -> {
                Paths.get(overrideDataDir.trim()).toAbsolutePath().normalize() to true
            }
            hasPortableMarker -> {
                // Explicit .portable marker mode always stays strictly beside the executable.
                normalizedBase.resolve(DATA_DIR_NAME).toAbsolutePath().normalize() to true
            }
            isSafeWritableInstallBase(normalizedBase, userHome, isWritableCheck) -> {
                normalizedBase.resolve(DATA_DIR_NAME).toAbsolutePath().normalize() to true
            }
            else -> {
                // Non-portable MSI install in Program Files / AppData / read-only dir uses a writable user folder outside AppData.
                resolveNonPortableFallbackDataDir(
                    userHome = userHome,
                    isWritableCheck = isWritableCheck,
                ) to false
            }
        }
        rejectUserAppDataPath(rootDir, userHome = userHome)
        val configDir = rootDir.resolve("config")
        return PortableStorageConfig(
            rootDir = rootDir,
            configDir = configDir,
            dbDir = rootDir.resolve("db"),
            cacheDir = rootDir.resolve("cache"),
            imageCacheDir = rootDir.resolve("cache").resolve("image"),
            downloadsDir = rootDir.resolve("downloads"),
            logsDir = rootDir.resolve("logs"),
            configFile = configDir.resolve(CONFIG_FILE_NAME),
            portableMode = portableMode,
        )
    }

    fun loadOrInitialize(config: PortableStorageConfig = resolve()): PortableStorageConfig {
        rejectUserAppDataPath(config.rootDir)
        listOf(
            config.rootDir,
            config.configDir,
            config.dbDir,
            config.cacheDir,
            config.imageCacheDir,
            config.downloadsDir,
            config.logsDir,
        ).forEach { Files.createDirectories(it) }

        val properties = Properties()
        if (Files.isRegularFile(config.configFile)) {
            Files.newInputStream(config.configFile).use { properties.load(it) }
        }
        properties.setProperty("portable.mode", config.portableMode.toString())
        properties.setProperty("data.root", config.rootDir.toString())
        properties.setProperty("data.config", config.configDir.toString())
        properties.setProperty("data.db", config.dbDir.toString())
        properties.setProperty("data.cache", config.cacheDir.toString())
        properties.setProperty("data.cache.image", config.imageCacheDir.toString())
        properties.setProperty("data.downloads", config.downloadsDir.toString())
        properties.setProperty("data.logs", config.logsDir.toString())

        Files.newOutputStream(config.configFile).use { out ->
            properties.store(out, "BiliPai Windows 10 Storage Configuration")
        }
        return config
    }

    private fun isSafeWritableInstallBase(
        baseDir: Path,
        userHome: String?,
        isWritableCheck: (Path) -> Boolean,
    ): Boolean {
        if (isInsideProgramFiles(baseDir) || isInsideUserAppData(baseDir, userHome)) {
            return false
        }
        val dataDir = baseDir.resolve(DATA_DIR_NAME)
        val probeTarget = if (Files.exists(dataDir)) dataDir else baseDir
        return isWritableCheck(probeTarget)
    }

    private fun resolveNonPortableFallbackDataDir(
        userHome: String?,
        isWritableCheck: (Path) -> Boolean,
    ): Path {
        val homeCandidate = userHome
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?.let { Paths.get(it, APP_FOLDER_NAME, DATA_DIR_NAME).toAbsolutePath().normalize() }
        if (homeCandidate != null &&
            !isInsideUserAppData(homeCandidate, userHome) &&
            !isInsideProgramFiles(homeCandidate) &&
            isWritableCheck(homeCandidate)
        ) {
            return homeCandidate
        }

        val tmpCandidate = System.getProperty("java.io.tmpdir")
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?.let { Paths.get(it, APP_FOLDER_NAME, DATA_DIR_NAME).toAbsolutePath().normalize() }
        if (tmpCandidate != null &&
            !isInsideUserAppData(tmpCandidate, userHome) &&
            !isInsideProgramFiles(tmpCandidate)
        ) {
            return tmpCandidate
        }

        return homeCandidate ?: Paths.get(APP_FOLDER_NAME, DATA_DIR_NAME).toAbsolutePath().normalize()
    }

    private fun isDirectoryWritable(path: Path): Boolean {
        var current: Path? = path.toAbsolutePath().normalize()
        while (current != null && !Files.exists(current)) {
            current = current.parent
        }
        val existingDir = current ?: return false
        if (!Files.isDirectory(existingDir) || !Files.isWritable(existingDir)) {
            return false
        }
        return runCatching {
            val probe = Files.createTempFile(existingDir, ".bilipai-write-", ".tmp")
            Files.deleteIfExists(probe)
            true
        }.getOrDefault(false)
    }

    private fun isInsideProgramFiles(path: Path): Boolean {
        val normalized = path.toAbsolutePath().normalize().toString().lowercase()
        val envRoots = listOfNotNull(
            System.getenv("ProgramFiles")?.takeIf { it.isNotBlank() },
            System.getenv("ProgramFiles(x86)")?.takeIf { it.isNotBlank() },
            System.getenv("ProgramW6432")?.takeIf { it.isNotBlank() },
        ).map { Paths.get(it).toAbsolutePath().normalize().toString().lowercase() }

        if (envRoots.any { startsWithDirectory(normalized, it) }) {
            return true
        }
        // Fallback check for Windows standard Program Files paths even when tested with synthetic drive paths.
        val winNormalized = normalized.replace('/', '\\')
        return winNormalized.contains(":\\program files\\") ||
            winNormalized.endsWith(":\\program files") ||
            winNormalized.contains(":\\program files (x86)\\") ||
            winNormalized.endsWith(":\\program files (x86)")
    }

    private fun isInsideUserAppData(path: Path, userHome: String? = System.getProperty("user.home")): Boolean {
        val normalized = path.toAbsolutePath().normalize().toString().lowercase()
        val forbiddenRoots = buildList {
            System.getenv("APPDATA")?.takeIf { it.isNotBlank() }?.let(::add)
            System.getenv("LOCALAPPDATA")?.takeIf { it.isNotBlank() }?.let(::add)
            userHome?.takeIf { it.isNotBlank() }?.let { home ->
                add(Paths.get(home, "AppData").toString())
            }
        }.map { Paths.get(it).toAbsolutePath().normalize().toString().lowercase() }

        return forbiddenRoots.any { startsWithDirectory(normalized, it) }
    }

    private fun startsWithDirectory(normalizedPath: String, rootPath: String): Boolean {
        val cleanRoot = rootPath.trimEnd('\\', '/')
        return normalizedPath == cleanRoot ||
            normalizedPath.startsWith("$cleanRoot\\") ||
            normalizedPath.startsWith("$cleanRoot/")
    }

    private fun rejectUserAppDataPath(path: Path, userHome: String? = System.getProperty("user.home")) {
        require(!isInsideUserAppData(path, userHome)) {
            "Data directory must not reside inside user AppData: $path"
        }
    }
}
