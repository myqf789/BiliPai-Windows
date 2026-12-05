package com.android.purebilibili.core.player.mpv

import com.android.purebilibili.core.platform.AppPaths
import com.sun.jna.Library
import com.sun.jna.Native
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

object LibMpvLoader {
    const val PROP_NATIVE_DIR = "bilipai.native.dir"
    const val ENV_NATIVE_DIR = "BILIPAI_NATIVE_DIR"
    private const val LIBMPV_DLL = "libmpv-2.dll"
    private const val VULKAN_DLL = "vulkan-1.dll"

    private val lock = Any()

    @Volatile
    private var cachedInstance: LibMpvNative? = null

    @Volatile
    private var loadedNativeDir: Path? = null

    fun resolveNativeDir(overrideDir: String? = null): Path {
        val candidates = buildCandidateDirs(overrideDir)
        for (dir in candidates) {
            val libmpvPath = dir.resolve(LIBMPV_DLL)
            if (Files.isRegularFile(libmpvPath)) {
                return dir.toAbsolutePath().normalize()
            }
        }
        error(
            "Unable to locate $LIBMPV_DLL. Searched: ${candidates.joinToString { it.toString() }}. " +
                "Provide -D$PROP_NATIVE_DIR=<dir> or place DLLs under native/win-x64/."
        )
    }

    internal fun buildCandidateDirs(overrideDir: String? = null): List<Path> {
        val list = mutableListOf<Path>()
        fun addIfNonBlank(raw: String?) {
            if (!raw.isNullOrBlank()) {
                list.add(Paths.get(raw.trim()).toAbsolutePath().normalize())
            }
        }
        addIfNonBlank(overrideDir)
        addIfNonBlank(System.getProperty(PROP_NATIVE_DIR))
        addIfNonBlank(System.getenv(ENV_NATIVE_DIR))
        System.getProperty("compose.application.resources.dir")?.takeIf { it.isNotBlank() }?.let { resDir ->
            list.add(Paths.get(resDir.trim()).toAbsolutePath().normalize().resolve("native").resolve("win-x64"))
        }

        val baseDir = AppPaths.resolveAppBaseDir()
        list.add(baseDir.resolve("native").resolve("win-x64"))
        list.add(baseDir.resolve("app").resolve("resources").resolve("native").resolve("win-x64"))
        list.add(baseDir.resolve("resources").resolve("native").resolve("win-x64"))
        list.add(baseDir.resolve("app").resolve("native").resolve("win-x64"))
        list.add(baseDir.resolve("app"))
        list.add(baseDir)

        val cwd = Paths.get(System.getProperty("user.dir", ".")).toAbsolutePath().normalize()
        list.add(cwd.resolve("native").resolve("win-x64"))
        list.add(cwd.resolve("desktopApp").resolve("native").resolve("win-x64"))
        cwd.parent?.let { parent ->
            list.add(parent.resolve("desktopApp").resolve("native").resolve("win-x64"))
        }
        return list.distinct()
    }

    fun load(overrideDir: String? = null): LibMpvNative {
        cachedInstance?.let { return it }
        synchronized(lock) {
            cachedInstance?.let { return it }
            val osName = System.getProperty("os.name").orEmpty()
            check(osName.contains("windows", ignoreCase = true)) {
                "libmpv-2.dll loader is only supported on Windows, current OS: $osName"
            }

            val nativeDir = resolveNativeDir(overrideDir)
            val vulkanDll = nativeDir.resolve(VULKAN_DLL).toAbsolutePath().normalize()
            val libmpvDll = nativeDir.resolve(LIBMPV_DLL).toAbsolutePath().normalize()
            check(Files.isRegularFile(libmpvDll)) { "Missing $LIBMPV_DLL at $libmpvDll" }

            // CRITICAL: Load sidecar vulkan-1.dll BEFORE libmpv-2.dll so Windows does not resolve
            // Vulkan 1.1+ imports against an older C:\Windows\System32\vulkan-1.dll on Win10.
            if (Files.isRegularFile(vulkanDll)) {
                loadDllOnce(vulkanDll)
            }
            loadDllOnce(libmpvDll)

            val instance = Native.load(
                libmpvDll.toString(),
                LibMpvNative::class.java,
                mapOf(Library.OPTION_STRING_ENCODING to "UTF-8"),
            )
            loadedNativeDir = nativeDir
            cachedInstance = instance
            return instance
        }
    }

    fun loadedDirectory(): Path? = loadedNativeDir

    @Suppress("UnsafeDynamicallyLoadedCode")
    private fun loadDllOnce(dllPath: Path) {
        try {
            System.load(dllPath.toString())
        } catch (error: UnsatisfiedLinkError) {
            val msg = error.message.orEmpty()
            if (!msg.contains("already loaded", ignoreCase = true)) {
                throw error
            }
        }
    }
}
