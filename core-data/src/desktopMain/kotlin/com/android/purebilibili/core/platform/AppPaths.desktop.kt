package com.android.purebilibili.core.platform

import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.util.Properties

actual object AppPaths {
    private const val DATA_DIR_NAME = "data"
    private const val CONFIG_FILE_NAME = "portable-paths.properties"

    fun resolveAppBaseDir(
        jpackageAppPath: String? = System.getProperty("jpackage.app-path"),
        codeSourcePath: Path? = runCatching {
            AppPaths::class.java.protectionDomain?.codeSource?.location?.toURI()?.let(Paths::get)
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
        val cacheDir = rootDir.resolve("cache")
        return PortableStorageConfig(
            rootDir = rootDir.toString(),
            configDir = configDir.toString(),
            dbDir = rootDir.resolve("db").toString(),
            cacheDir = cacheDir.toString(),
            imageCacheDir = cacheDir.resolve("image").toString(),
            downloadsDir = rootDir.resolve("downloads").toString(),
            logsDir = rootDir.resolve("logs").toString(),
            configFile = configDir.resolve(CONFIG_FILE_NAME).toString(),
        )
    }

    fun loadOrInitialize(config: PortableStorageConfig = resolve()): PortableStorageConfig {
        rejectUserAppDataPath(Paths.get(config.rootDir))
        listOf(
            config.rootDir,
            config.configDir,
            config.dbDir,
            config.cacheDir,
            config.imageCacheDir,
            config.downloadsDir,
            config.logsDir,
        ).forEach { Files.createDirectories(Paths.get(it)) }

        val configPath = Paths.get(config.configFile)
        val properties = Properties()
        if (Files.isRegularFile(configPath)) {
            Files.newInputStream(configPath).use { properties.load(it) }
        }
        properties.setProperty("portable.mode", "true")
        properties.setProperty("data.root", config.rootDir)
        properties.setProperty("data.config", config.configDir)
        properties.setProperty("data.db", config.dbDir)
        properties.setProperty("data.cache", config.cacheDir)
        properties.setProperty("data.cache.image", config.imageCacheDir)
        properties.setProperty("data.downloads", config.downloadsDir)
        properties.setProperty("data.logs", config.logsDir)

        Files.newOutputStream(configPath).use { out ->
            properties.store(out, "BiliPai Windows 10 Portable Storage Configuration")
        }
        return config
    }

    fun rejectUserAppDataPath(path: Path) {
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

    actual fun configFile(context: PlatformContext, fileName: String): String {
        val dir = Paths.get(context.storageConfig.configDir)
        Files.createDirectories(dir)
        return dir.resolve(fileName).toAbsolutePath().normalize().toString()
    }

    actual fun dbFile(context: PlatformContext, fileName: String): String {
        val dir = Paths.get(context.storageConfig.dbDir)
        Files.createDirectories(dir)
        return dir.resolve(fileName).toAbsolutePath().normalize().toString()
    }

    actual fun cacheDir(context: PlatformContext, name: String): String {
        val dir = Paths.get(context.storageConfig.cacheDir).resolve(name)
        Files.createDirectories(dir)
        return dir.toAbsolutePath().normalize().toString()
    }

    actual fun filesDir(context: PlatformContext, subDir: String): String {
        val base = Paths.get(context.storageConfig.rootDir).resolve("files")
        val dir = if (subDir.isBlank()) base else base.resolve(subDir)
        Files.createDirectories(dir)
        return dir.toAbsolutePath().normalize().toString()
    }

    actual fun downloadsDir(context: PlatformContext): String {
        val dir = Paths.get(context.storageConfig.downloadsDir)
        Files.createDirectories(dir)
        return dir.toAbsolutePath().normalize().toString()
    }

    actual fun logsDir(context: PlatformContext): String {
        val dir = Paths.get(context.storageConfig.logsDir)
        Files.createDirectories(dir)
        return dir.toAbsolutePath().normalize().toString()
    }
}
