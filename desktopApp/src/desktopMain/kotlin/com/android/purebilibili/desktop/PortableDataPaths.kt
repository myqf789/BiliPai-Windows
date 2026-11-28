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
)

object PortableDataPaths {
    private const val DATA_DIR_NAME = "data"
    private const val CONFIG_FILE_NAME = "portable-paths.properties"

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

    fun resolve(
        overrideDataDir: String? = System.getProperty("bilipai.data.dir")
            ?: System.getenv("BILIPAI_DATA_DIR"),
        baseDir: Path = resolveAppBaseDir(),
    ): PortableStorageConfig {
        val rootDir = if (!overrideDataDir.isNullOrBlank()) {
            Paths.get(overrideDataDir.trim()).toAbsolutePath().normalize()
        } else {
            baseDir.resolve(DATA_DIR_NAME).toAbsolutePath().normalize()
        }
        rejectUserAppDataPath(rootDir)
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
        properties.setProperty("portable.mode", "true")
        properties.setProperty("data.root", config.rootDir.toString())
        properties.setProperty("data.config", config.configDir.toString())
        properties.setProperty("data.db", config.dbDir.toString())
        properties.setProperty("data.cache", config.cacheDir.toString())
        properties.setProperty("data.cache.image", config.imageCacheDir.toString())
        properties.setProperty("data.downloads", config.downloadsDir.toString())
        properties.setProperty("data.logs", config.logsDir.toString())

        Files.newOutputStream(config.configFile).use { out ->
            properties.store(out, "BiliPai Windows 10 Portable Storage Configuration")
        }
        return config
    }

    private fun rejectUserAppDataPath(path: Path) {
        val normalized = path.toAbsolutePath().normalize().toString().lowercase()
        val forbiddenRoots = buildList {
            System.getenv("APPDATA")?.takeIf { it.isNotBlank() }?.let(::add)
            System.getenv("LOCALAPPDATA")?.takeIf { it.isNotBlank() }?.let(::add)
            System.getProperty("user.home")?.takeIf { it.isNotBlank() }?.let { home ->
                add(Paths.get(home, "AppData").toString())
            }
        }.map { Paths.get(it).toAbsolutePath().normalize().toString().lowercase() }

        for (forbidden in forbiddenRoots) {
            require(!normalized.startsWith(forbidden)) {
                "Portable data directory must not reside inside user AppData ($forbidden): $path"
            }
        }
    }
}
