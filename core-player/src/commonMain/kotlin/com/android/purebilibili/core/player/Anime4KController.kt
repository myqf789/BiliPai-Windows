package com.android.purebilibili.core.player

enum class Anime4KPresetMode {
    OFF,
    EFFICIENCY,
    QUALITY,
}

object Anime4KShaderCatalog {
    val efficiencyShaderFileNames: List<String> = listOf(
        "Anime4K_Clamp_Highlights.glsl",
        "Anime4K_Restore_CNN_M.glsl",
        "Anime4K_Restore_CNN_S.glsl",
        "Anime4K_Upscale_CNN_x2_M.glsl",
        "Anime4K_AutoDownscalePre_x2.glsl",
        "Anime4K_AutoDownscalePre_x4.glsl",
        "Anime4K_Upscale_CNN_x2_S.glsl",
    )

    val qualityShaderFileNames: List<String> = listOf(
        "Anime4K_Clamp_Highlights.glsl",
        "Anime4K_Restore_CNN_VL.glsl",
        "Anime4K_Upscale_CNN_x2_VL.glsl",
        "Anime4K_AutoDownscalePre_x2.glsl",
        "Anime4K_AutoDownscalePre_x4.glsl",
        "Anime4K_Upscale_CNN_x2_M.glsl",
    )

    fun resolveShaderFiles(mode: Anime4KPresetMode): List<String> = when (mode) {
        Anime4KPresetMode.OFF -> emptyList()
        Anime4KPresetMode.EFFICIENCY -> efficiencyShaderFileNames
        Anime4KPresetMode.QUALITY -> qualityShaderFileNames
    }
}

interface Anime4KController {
    val activeMode: Anime4KPresetMode
    val activeShaderPaths: List<String>

    fun applyShaders(paths: List<String>)

    fun applyPreset(mode: Anime4KPresetMode, shaderDir: String)

    fun clear()
}

class PlayerEngineAnime4KController(
    private val engine: BiliPlayerEngine,
) : Anime4KController {
    override var activeMode: Anime4KPresetMode = Anime4KPresetMode.OFF
        private set

    override var activeShaderPaths: List<String> = emptyList()
        private set

    override fun applyShaders(paths: List<String>) {
        val cleaned = paths.map { it.trim() }.filter { it.isNotEmpty() }
        activeShaderPaths = cleaned
        if (cleaned.isEmpty()) {
            activeMode = Anime4KPresetMode.OFF
        }
        engine.setAnime4KShaders(cleaned)
    }

    override fun applyPreset(mode: Anime4KPresetMode, shaderDir: String) {
        activeMode = mode
        if (mode == Anime4KPresetMode.OFF) {
            clear()
            return
        }
        val base = shaderDir.trimEnd('/', '\\')
        val separator = if (base.contains('\\')) '\\' else '/'
        val resolved = Anime4KShaderCatalog.resolveShaderFiles(mode).map { fileName ->
            if (base.isEmpty()) fileName else "$base$separator$fileName"
        }
        activeShaderPaths = resolved
        engine.setAnime4KShaders(resolved)
    }

    override fun clear() {
        activeMode = Anime4KPresetMode.OFF
        activeShaderPaths = emptyList()
        engine.setAnime4KShaders(emptyList())
    }
}
