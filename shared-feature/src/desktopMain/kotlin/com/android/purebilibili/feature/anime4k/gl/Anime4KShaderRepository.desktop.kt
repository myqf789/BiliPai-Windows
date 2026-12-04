package com.android.purebilibili.feature.anime4k.gl

import com.android.purebilibili.core.platform.AppPaths
import com.android.purebilibili.core.platform.PlatformContext
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

internal actual fun readAnime4KShaderAssetText(context: PlatformContext, fileName: String): String {
    val candidates = buildList<Path> {
        System.getProperty("bilipai.anime4k.dir")?.takeIf { it.isNotBlank() }?.let { add(Paths.get(it)) }
        val userDir = Paths.get(System.getProperty("user.dir", "."))
        add(userDir.resolve("app/src/main/assets/anime4k"))
        add(userDir.resolve("../app/src/main/assets/anime4k"))
        add(userDir.resolve("assets/anime4k"))
        add(userDir.resolve("anime4k"))
        add(Paths.get(AppPaths.cacheDir(context, "anime4k")))
    }
    for (dir in candidates) {
        val path = dir.resolve(fileName).toAbsolutePath().normalize()
        if (Files.isRegularFile(path)) {
            return Files.readString(path, StandardCharsets.UTF_8)
        }
    }
    val stream = Anime4KShaderRepository::class.java.classLoader
        .getResourceAsStream("anime4k/$fileName")
        ?: Anime4KShaderRepository::class.java.classLoader
            .getResourceAsStream("assets/anime4k/$fileName")
        ?: error("Anime4K shader not found: $fileName")
    return stream.bufferedReader(StandardCharsets.UTF_8).use { it.readText() }
}
