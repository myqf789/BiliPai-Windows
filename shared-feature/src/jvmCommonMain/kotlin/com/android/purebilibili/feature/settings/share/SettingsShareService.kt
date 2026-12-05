package com.android.purebilibili.feature.settings.share

import com.android.purebilibili.core.platform.AppPaths
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.appScopeContext
import com.android.purebilibili.core.platform.currentEpochMillis
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.store.settingsDataStore
import com.android.purebilibili.feature.settings.capturePlatformSettingsDebugInfo
import com.android.purebilibili.feature.settings.currentAppVersionName
import com.android.purebilibili.feature.settings.hasBundledDefaultSettingsMarker
import com.android.purebilibili.feature.settings.markBundledDefaultSettingsApplied
import com.android.purebilibili.feature.settings.readAppAssetText
import com.android.purebilibili.feature.settings.readPlatformTargetBytes
import com.android.purebilibili.feature.settings.writeAtomicFileBytes
import com.android.purebilibili.feature.settings.writePlatformTargetBytes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File
import java.time.Instant

internal const val DEFAULT_SETTINGS_SHARE_PROFILE_NAME = "BiliPai 设置分享"
internal const val LIQUID_GLASS_SETTINGS_SHARE_PROFILE_NAME = "BiliPai 液态玻璃设置"
private const val DEFAULT_PROFILE_ASSET = "default_settings_profile.json"
private val PRIVATE_DEFAULT_PROFILE_KEYS = setOf("home_wallpaper_uri")

interface SettingsShareServiceContract {
    suspend fun exportToTarget(
        target: String,
        profileName: String = DEFAULT_SETTINGS_SHARE_PROFILE_NAME,
        includeDeviceDebug: Boolean = true,
    ): Result<SettingsShareExportArtifact>

    suspend fun createShareFilePath(
        profileName: String = DEFAULT_SETTINGS_SHARE_PROFILE_NAME,
        includeDeviceDebug: Boolean = true,
    ): Result<String>

    suspend fun readImportSession(target: String): Result<SettingsShareImportSession>

    suspend fun readImportSessionFromBytes(rawJson: String): Result<SettingsShareImportSession> =
        Result.failure(UnsupportedOperationException("导入读取不可用"))

    suspend fun applyImport(session: SettingsShareImportSession): Result<SettingsShareApplyResult>

    suspend fun listSavedProfiles(): Result<List<SavedSettingsProfile>> = Result.success(emptyList())

    suspend fun saveCurrentProfile(name: String): Result<SavedSettingsProfile> =
        Result.failure(UnsupportedOperationException("保存配置不可用"))

    suspend fun restoreSavedProfile(profile: SavedSettingsProfile): Result<SettingsShareApplyResult> =
        Result.failure(UnsupportedOperationException("恢复配置不可用"))
}

class SettingsShareService(platformContext: PlatformContext) : SettingsShareServiceContract {

    private val context = platformContext.appScopeContext()

    private val json = Json {
        prettyPrint = true
        encodeDefaults = true
        ignoreUnknownKeys = true
    }

    private val savedProfilesDirectory: File
        get() = File(AppPaths.filesDir(context, "settings-profiles"))

    companion object {
        /**
         * 同步标记检查，供 Application 启动路径判断是否需要为首次运行同步应用内置默认值。
         * 标记已存在时启动路径可以直接跳过，不再进入 runBlocking/IO 派发。
         */
        fun hasBundledDefaultMarker(context: PlatformContext): Boolean =
            hasBundledDefaultSettingsMarker(context.appScopeContext())
    }

    /** Applies the bundled profile once, only for a genuinely new settings store. */
    suspend fun applyBundledDefaultIfNeeded(): Result<Boolean> = withContext(Dispatchers.IO) {
        runCatching {
            if (hasBundledDefaultSettingsMarker(context)) return@runCatching false
            if (context.settingsDataStore.data.first().asMap().isNotEmpty()) {
                markBundledDefaultSettingsApplied(context)
                return@runCatching false
            }
            val rawAsset = readAppAssetText(context, DEFAULT_PROFILE_ASSET)
                ?: error("未找到内置默认配置")
            val profile = decodeProfile(rawAsset)
            SettingsManager.applyShareableSettingsSnapshot(
                context = context,
                settings = flattenSettingsShareSections(profile.sections)
                    .filterKeys { it !in PRIVATE_DEFAULT_PROFILE_KEYS },
            )
            // 内置配置只应用于空设置库；同步播放器的影子缓存，避免设置页与首播行为不一致。
            SettingsManager.setClickToPlay(context, SettingsManager.getClickToPlay(context).first())
            SettingsManager.setAutoPlay(context, SettingsManager.getAutoPlay(context).first())
            SettingsManager.setResumePlaybackPromptEnabled(
                context, SettingsManager.getResumePlaybackPromptEnabled(context).first()
            )
            SettingsManager.setStopPlaybackOnExit(
                context, SettingsManager.getStopPlaybackOnExit(context).first()
            )
            SettingsManager.setBackgroundPlaybackEnabled(
                context, SettingsManager.getBackgroundPlaybackEnabled(context).first()
            )
            SettingsManager.setPlaybackCompletionBehavior(
                context, SettingsManager.getPlaybackCompletionBehavior(context).first()
            )
            SettingsManager.markHomeVisualDefaultsCurrent(context)
            markBundledDefaultSettingsApplied(context)
            true
        }
    }

    suspend fun createExportArtifact(
        profileName: String = DEFAULT_SETTINGS_SHARE_PROFILE_NAME,
        includeDeviceDebug: Boolean = true,
    ): SettingsShareExportArtifact = withContext(Dispatchers.IO) {
        val now = currentEpochMillis()
        val versionName = currentAppVersionName()
        val rawSettings = SettingsManager.exportShareableSettingsSnapshot(context)
        val definitions = SettingsManager.getShareableSettingsEntryDefinitions()
        val deviceDebug = if (includeDeviceDebug) {
            capturePlatformSettingsDebugInfo(context, rawSettings)
        } else {
            null
        }
        val profile = buildSettingsShareProfile(
            profileName = profileName,
            appVersion = versionName,
            exportedAtIso = Instant.ofEpochMilli(now).toString(),
            rawSettings = rawSettings,
            definitions = definitions,
            deviceDebug = deviceDebug,
        )
        SettingsShareExportArtifact(
            fileName = buildSettingsShareFileName(
                appVersion = versionName,
                epochMs = now,
            ),
            json = json.encodeToString(SettingsShareProfile.serializer(), profile),
            profile = profile,
        )
    }

    internal suspend fun createLiquidGlassExportArtifact(
        profileName: String = LIQUID_GLASS_SETTINGS_SHARE_PROFILE_NAME,
    ): SettingsShareExportArtifact =
        withContext(Dispatchers.IO) {
            val now = currentEpochMillis()
            val versionName = currentAppVersionName()
            val profile = buildSettingsShareProfile(
                profileName = profileName,
                appVersion = versionName,
                exportedAtIso = Instant.ofEpochMilli(now).toString(),
                rawSettings = SettingsManager.exportLiquidGlassShareableSettingsSnapshot(context),
                definitions = SettingsManager
                    .getLiquidGlassShareableSettingsEntryDefinitions(),
                deviceDebug = null,
            )
            SettingsShareExportArtifact(
                fileName = buildLiquidGlassSettingsShareFileName(
                    appVersion = versionName,
                    epochMs = now,
                ),
                json = json.encodeToString(SettingsShareProfile.serializer(), profile),
                profile = profile,
            )
        }

    override suspend fun exportToTarget(
        target: String,
        profileName: String,
        includeDeviceDebug: Boolean,
    ): Result<SettingsShareExportArtifact> = withContext(Dispatchers.IO) {
        runCatching {
            val artifact = createExportArtifact(
                profileName = profileName,
                includeDeviceDebug = includeDeviceDebug,
            )
            writePlatformTargetBytes(
                context = context,
                target = target,
                bytes = artifact.json.toByteArray(Charsets.UTF_8),
            )
            artifact
        }
    }

    override suspend fun createShareFilePath(
        profileName: String,
        includeDeviceDebug: Boolean,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val artifact = createExportArtifact(
                profileName = profileName,
                includeDeviceDebug = includeDeviceDebug,
            )
            writeShareArtifactToCache(artifact).absolutePath
        }
    }

    suspend fun createLiquidGlassShareFile(): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val artifact = createLiquidGlassExportArtifact()
            writeShareArtifactToCache(artifact)
        }
    }

    private val liquidGlassProfilesDirectory: File
        get() = File(AppPaths.filesDir(context, "liquid-glass-profiles"))

    suspend fun listLiquidGlassProfiles(): List<SavedSettingsProfile> = withContext(Dispatchers.IO) {
        liquidGlassProfilesDirectory.listFiles().orEmpty()
            .filter { it.isFile && it.extension == "json" }
            .mapNotNull { file ->
                val rawJson = file.readText(Charsets.UTF_8)
                // A damaged preset must not prevent other saved presets from being used.
                val profile = try {
                    decodeProfile(rawJson)
                } catch (_: kotlinx.serialization.SerializationException) {
                    return@mapNotNull null
                }
                SavedSettingsProfile(profile.profileName, file.name, profile.exportedAtIso)
            }
            .sortedByDescending { it.exportedAtIso }
    }

    suspend fun saveLiquidGlassProfile(name: String): SavedSettingsProfile = withContext(Dispatchers.IO) {
        val normalizedName = name.trim().take(80).ifBlank { error("预设名称不能为空") }
        val artifact = createLiquidGlassExportArtifact(normalizedName)
        val fileName = "${java.util.UUID.randomUUID()}.json"
        check(liquidGlassProfilesDirectory.isDirectory || liquidGlassProfilesDirectory.mkdirs()) {
            "无法创建预设目录"
        }
        val file = File(liquidGlassProfilesDirectory, fileName)
        writeAtomicFileBytes(file, artifact.json.toByteArray(Charsets.UTF_8))
        SavedSettingsProfile(normalizedName, fileName, artifact.profile.exportedAtIso)
    }

    private fun liquidGlassProfileFile(profile: SavedSettingsProfile): File {
        val file = File(liquidGlassProfilesDirectory, profile.fileName)
        require(file.parentFile?.canonicalFile == liquidGlassProfilesDirectory.canonicalFile) {
            "无效的预设文件"
        }
        return file
    }

    suspend fun restoreLiquidGlassProfile(profile: SavedSettingsProfile): SettingsShareApplyResult =
        withContext(Dispatchers.IO) {
            val saved = decodeProfile(liquidGlassProfileFile(profile).readText(Charsets.UTF_8))
            val allowedKeys = SettingsManager.getLiquidGlassShareableSettingsEntryDefinitions()
                .mapTo(linkedSetOf()) { it.storageKey }
            val settings = flattenSettingsShareSections(saved.sections).filterKeys(allowedKeys::contains)
            require(settings.isNotEmpty()) { "预设没有可恢复的液态玻璃参数" }
            SettingsManager.applyShareableSettingsSnapshot(context, settings)
        }

    suspend fun shareLiquidGlassProfileFile(profile: SavedSettingsProfile): File = withContext(Dispatchers.IO) {
        val rawJson = liquidGlassProfileFile(profile).readText(Charsets.UTF_8)
        val saved = decodeProfile(rawJson)
        writeShareArtifactToCache(SettingsShareExportArtifact(profile.fileName, rawJson, saved))
    }

    suspend fun deleteLiquidGlassProfile(profile: SavedSettingsProfile) = withContext(Dispatchers.IO) {
        val file = liquidGlassProfileFile(profile)
        check(!file.exists() || file.delete()) { "无法删除预设" }
    }

    private fun writeShareArtifactToCache(artifact: SettingsShareExportArtifact): File {
        val shareDir = File(AppPaths.cacheDir(context, "logs/settings-share")).apply { mkdirs() }
        val shareFile = File(shareDir, artifact.fileName)
        shareFile.writeText(artifact.json, Charsets.UTF_8)
        return shareFile
    }

    override suspend fun readImportSession(target: String): Result<SettingsShareImportSession> =
        withContext(Dispatchers.IO) {
            runCatching {
                val rawJson = readPlatformTargetBytes(context, target)?.toString(Charsets.UTF_8)
                    ?: error("无法读取导入文件")
                buildImportSessionFromJson(rawJson)
            }
        }

    override suspend fun readImportSessionFromBytes(rawJson: String): Result<SettingsShareImportSession> =
        withContext(Dispatchers.IO) {
            runCatching { buildImportSessionFromJson(rawJson) }
        }

    private fun buildImportSessionFromJson(rawJson: String): SettingsShareImportSession {
        val profile = decodeProfile(rawJson)
        // 旧格式文件在导入边界归一化为新键 theme_selection_v1，
        // 预览与回写都基于归一化后的 profile（旧键仅用于旧文件导入兼容）。
        val normalizedProfile = normalizeThemeSelectionForImport(profile.sections)
            .let { sections ->
                if (sections == profile.sections) profile else profile.copy(sections = sections)
            }
        val preview = resolveSettingsShareImportPreview(
            profile = normalizedProfile,
            definitions = SettingsManager.getShareableSettingsEntryDefinitions()
        )
        return SettingsShareImportSession(
            profile = normalizedProfile,
            preview = preview,
            rawJson = rawJson,
        )
    }

    suspend fun readLiquidGlassImportSession(target: String): Result<SettingsShareImportSession> =
        withContext(Dispatchers.IO) {
            runCatching {
                val rawJson = readPlatformTargetBytes(context, target)?.toString(Charsets.UTF_8)
                    ?: error("无法读取导入文件")
                buildLiquidGlassImportSessionFromJson(rawJson)
            }
        }

    suspend fun readLiquidGlassImportSessionFromJson(rawJson: String): Result<SettingsShareImportSession> =
        withContext(Dispatchers.IO) {
            runCatching { buildLiquidGlassImportSessionFromJson(rawJson) }
        }

    private fun buildLiquidGlassImportSessionFromJson(rawJson: String): SettingsShareImportSession {
        val profile = decodeProfile(rawJson)
        val definitions = SettingsManager.getLiquidGlassShareableSettingsEntryDefinitions()
        val allowedKeys = definitions.mapTo(linkedSetOf()) { it.storageKey }
        val filteredSections = filterSettingsShareSections(profile.sections, allowedKeys)
        if (flattenSettingsShareSections(filteredSections).isEmpty()) {
            error("所选文件中没有可导入的液态玻璃设置")
        }
        val filteredProfile = profile.copy(sections = filteredSections)
        return SettingsShareImportSession(
            profile = filteredProfile,
            preview = resolveSettingsShareImportPreview(
                profile = filteredProfile,
                definitions = definitions,
            ),
            rawJson = rawJson,
        )
    }

    suspend fun applyLiquidGlassImport(
        session: SettingsShareImportSession,
    ): Result<SettingsShareApplyResult> = withContext(Dispatchers.IO) {
        runCatching {
            val allowedKeys = SettingsManager.getLiquidGlassShareableSettingsEntryDefinitions()
                .mapTo(linkedSetOf()) { it.storageKey }
            val settings = flattenSettingsShareSections(session.profile.sections)
                .filterKeys(allowedKeys::contains)
            if (settings.isEmpty()) {
                error("导入文件中没有可应用的液态玻璃设置")
            }
            SettingsManager.applyShareableSettingsSnapshot(
                context = context,
                settings = settings,
            )
        }
    }

    /** In-memory twin of [readImportSession] used by device transfer (no file target involved). */
    suspend fun buildTransferImportSession(rawJson: String): Result<SettingsShareImportSession> =
        withContext(Dispatchers.IO) {
            runCatching { buildImportSessionFromJson(rawJson) }
        }

    override suspend fun applyImport(session: SettingsShareImportSession): Result<SettingsShareApplyResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                val settings = flattenSettingsShareSections(session.profile.sections)
                SettingsManager.applyShareableSettingsSnapshot(
                    context = context,
                    settings = settings
                )
            }
        }

    override suspend fun listSavedProfiles(): Result<List<SavedSettingsProfile>> =
        withContext(Dispatchers.IO) {
            runCatching {
                savedProfilesDirectory.listFiles()
                    .orEmpty()
                    .filter { it.isFile && it.extension == "json" }
                    .mapNotNull { file ->
                        runCatching {
                            val profile = decodeProfile(file.readText(Charsets.UTF_8))
                            SavedSettingsProfile(
                                name = profile.profileName,
                                fileName = file.name,
                                exportedAtIso = profile.exportedAtIso,
                            )
                        }.getOrNull()
                    }
                    .sortedByDescending { it.exportedAtIso }
            }
        }

    override suspend fun saveCurrentProfile(name: String): Result<SavedSettingsProfile> =
        withContext(Dispatchers.IO) {
            runCatching {
                val normalizedName = name.trim().take(80).ifBlank { error("配置名不能为空") }
                val artifact = createExportArtifact(
                    profileName = normalizedName,
                    includeDeviceDebug = false,
                )
                val fileName = "${sanitizeProfileFileName(normalizedName)}-${currentEpochMillis()}.json"
                savedProfilesDirectory.mkdirs()
                File(savedProfilesDirectory, fileName).writeText(artifact.json, Charsets.UTF_8)
                SavedSettingsProfile(
                    name = normalizedName,
                    fileName = fileName,
                    exportedAtIso = artifact.profile.exportedAtIso,
                )
            }
        }

    override suspend fun restoreSavedProfile(
        profile: SavedSettingsProfile,
    ): Result<SettingsShareApplyResult> = withContext(Dispatchers.IO) {
        runCatching {
            val file = File(savedProfilesDirectory, profile.fileName)
            require(file.parentFile?.canonicalFile == savedProfilesDirectory.canonicalFile) {
                "无效的配置文件"
            }
            val saved = decodeProfile(file.readText(Charsets.UTF_8))
            SettingsManager.applyShareableSettingsSnapshot(
                context = context,
                settings = flattenSettingsShareSections(saved.sections),
            )
        }
    }

    private fun decodeProfile(rawJson: String): SettingsShareProfile {
        return json.decodeFromString(SettingsShareProfile.serializer(), rawJson)
    }

    private fun sanitizeProfileFileName(name: String): String = name
        .replace(Regex("[^\\p{L}\\p{N}_-]+"), "_")
        .trim('_')
        .ifBlank { "profile" }
}
