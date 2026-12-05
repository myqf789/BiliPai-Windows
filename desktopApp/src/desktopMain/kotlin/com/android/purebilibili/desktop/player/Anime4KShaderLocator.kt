package com.android.purebilibili.desktop.player

import com.android.purebilibili.core.platform.AppPaths
import com.android.purebilibili.core.player.Anime4KPresetMode
import com.android.purebilibili.core.player.Anime4KShaderCatalog
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

object Anime4KShaderLocator {
    const val PROP_ANIME4K_DIR = "bilipai.anime4k.dir"
    const val ENV_ANIME4K_DIR = "BILIPAI_ANIME4K_DIR"

    fun resolveShaderDir(
        overrideDir: String? = null,
        cacheDir: Path = Paths.get(AppPaths.resolve().cacheDir),
    ): Path {
        val requiredFiles = Anime4KShaderCatalog.efficiencyShaderFileNames
            .plus(Anime4KShaderCatalog.qualityShaderFileNames)
            .distinct()

        for (candidate in buildCandidateDirs(overrideDir)) {
            if (requiredFiles.all { Files.isRegularFile(candidate.resolve(it)) }) {
                return candidate.toAbsolutePath().normalize()
            }
        }

        val extractedDir = cacheDir.resolve("anime4k").toAbsolutePath().normalize()
        if (extractBundledShadersIfPresent(extractedDir, requiredFiles)) {
            return extractedDir
        }

        error(
            "Unable to locate Anime4K GLSL shaders (${requiredFiles.size} files). " +
                "Checked: ${buildCandidateDirs(overrideDir).joinToString()}"
        )
    }

    fun resolveShaderPaths(
        preset: Anime4KPresetMode,
        overrideDir: String? = null,
        cacheDir: Path = Paths.get(AppPaths.resolve().cacheDir),
    ): List<String> {
        val fileNames = Anime4KShaderCatalog.resolveShaderFiles(preset)
        if (fileNames.isEmpty()) return emptyList()
        val dir = resolveShaderDir(overrideDir = overrideDir, cacheDir = cacheDir)
        return fileNames.map { fileName ->
            val path = dir.resolve(fileName).toAbsolutePath().normalize()
            check(Files.isRegularFile(path)) { "Missing Anime4K shader file: $path" }
            path.toString()
        }
    }

    internal fun buildCandidateDirs(overrideDir: String? = null): List<Path> {
        val candidates = mutableListOf<Path>()
        fun addIfNonBlank(raw: String?) {
            if (!raw.isNullOrBlank()) {
                candidates.add(Paths.get(raw.trim()).toAbsolutePath().normalize())
            }
        }
        addIfNonBlank(overrideDir)
        addIfNonBlank(System.getProperty(PROP_ANIME4K_DIR))
        addIfNonBlank(System.getenv(ENV_ANIME4K_DIR))
        System.getProperty("compose.application.resources.dir")?.takeIf { it.isNotBlank() }?.let { resDir ->
            candidates.add(Paths.get(resDir.trim()).toAbsolutePath().normalize().resolve("anime4k"))
        }

        val baseDir = AppPaths.resolveAppBaseDir()
        candidates.add(baseDir.resolve("anime4k"))
        candidates.add(baseDir.resolve("app").resolve("resources").resolve("anime4k"))
        candidates.add(baseDir.resolve("resources").resolve("anime4k"))
        candidates.add(baseDir.resolve("assets").resolve("anime4k"))
        candidates.add(baseDir.resolve("app").resolve("anime4k"))

        val cwd = Paths.get(System.getProperty("user.dir", ".")).toAbsolutePath().normalize()
        candidates.add(cwd.resolve("anime4k"))
        candidates.add(cwd.resolve("app").resolve("src").resolve("main").resolve("assets").resolve("anime4k"))
        cwd.parent?.let { parent ->
            candidates.add(parent.resolve("app").resolve("src").resolve("main").resolve("assets").resolve("anime4k"))
        }
        return candidates.distinct()
    }

    private fun extractBundledShadersIfPresent(targetDir: Path, requiredFiles: List<String>): Boolean {
        val classLoader = Anime4KShaderLocator::class.java.classLoader ?: return false
        val streams = requiredFiles.map { fileName ->
            val stream = classLoader.getResourceAsStream("anime4k/$fileName") ?: return false
            fileName to stream
        }
        Files.createDirectories(targetDir)
        streams.forEach { (fileName, stream) ->
            stream.use { input ->
                val out = targetDir.resolve(fileName)
                Files.write(out, input.readBytes())
            }
        }
        return requiredFiles.all { Files.isRegularFile(targetDir.resolve(it)) }
    }
}
