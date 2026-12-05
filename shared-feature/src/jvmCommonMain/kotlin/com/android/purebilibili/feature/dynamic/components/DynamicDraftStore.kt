package com.android.purebilibili.feature.dynamic.components

import com.android.purebilibili.core.platform.AppPaths
import com.android.purebilibili.core.platform.KeyValueStoreFactory
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.PlatformUriInputResolver
import com.android.purebilibili.core.platform.platformRandomUuid
import com.android.purebilibili.data.model.response.DynamicPublishDraft
import java.io.File
import java.net.URI
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** Draft images belong to the current account and are kept until the draft is replaced or cleared. */
object DynamicDraftStore {
    private val json = Json { ignoreUnknownKeys = true }
    private const val MAX_IMAGE_BYTES = 15L * 1024 * 1024

    fun load(context: PlatformContext, uid: Long, key: String = "main"): DynamicPublishDraft? {
        if (uid <= 0) return null
        val stored = KeyValueStoreFactory.open(context, "dynamic_publish_drafts")
            .getString("$uid:$key", null) ?: return null
        return runCatching { json.decodeFromString<DynamicPublishDraft>(stored) }.getOrNull()
    }

    suspend fun save(context: PlatformContext, uid: Long, draft: DynamicPublishDraft, key: String = "main"): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            require(uid > 0) { "请先登录" }
            val folder = File(AppPaths.filesDir(context, "dynamic_drafts/$uid/$key"))
            check(folder.isDirectory || folder.mkdirs()) { "无法保存草稿图片" }
            val created = mutableListOf<File>()
            try {
                val images = draft.imageUris.map { value ->
                    if (value.startsWith("https://") || value.startsWith("http://")) return@map value
                    if (value.startsWith("file:")) {
                        val original = runCatching { File(URI(value)) }.getOrNull()
                        if (original?.parentFile?.canonicalFile == folder.canonicalFile && original?.isFile == true) {
                            return@map value
                        }
                    }
                    val source = PlatformUriInputResolver.resolve(context, value) ?: error("无法读取草稿图片")
                    source.sizeBytes?.let { check(it <= MAX_IMAGE_BYTES) { "图片超过 15 MB" } }
                    val mime = source.mimeType
                        .ifBlank {
                            value.substringBefore('?').substringBefore('#').substringAfterLast('.', "").lowercase()
                                .let { ext ->
                                    when (ext) {
                                        "png" -> "image/png"
                                        "webp" -> "image/webp"
                                        "gif" -> "image/gif"
                                        "heic" -> "image/heic"
                                        "heif" -> "image/heif"
                                        else -> "image/jpeg"
                                    }
                                }
                        }
                    val extension = when (mime) {
                        "image/png" -> "png"
                        "image/webp" -> "webp"
                        "image/gif" -> "gif"
                        "image/heic" -> "heic"
                        "image/heif" -> "heif"
                        else -> "jpg"
                    }
                    val destination = File(folder, "${platformRandomUuid()}.$extension")
                    created += destination
                    val bytes = source.readBytes() ?: error("无法读取草稿图片")
                    check(bytes.isNotEmpty()) { "图片内容为空" }
                    check(bytes.size.toLong() <= MAX_IMAGE_BYTES) { "图片超过 15 MB" }
                    destination.writeBytes(bytes)
                    destination.toURI().toString()
                }
                val saved = draft.copy(imageUris = images)
                val preferences = KeyValueStoreFactory.open(context, "dynamic_publish_drafts")
                check(preferences.edit().putString("$uid:$key", json.encodeToString(saved)).commit()) { "草稿保存失败" }
                val keep = images.mapNotNull { value ->
                    if (value.startsWith("file:")) runCatching { File(URI(value)).absolutePath }.getOrNull() else null
                }.toSet()
                // The new draft is already committed; cleanup must not roll back its images.
                runCatching { folder.listFiles()?.forEach { if (it.absolutePath !in keep) it.delete() } }
                Unit
            } catch (e: Exception) {
                created.forEach(File::delete)
                throw e
            }
        }
    }

    suspend fun clear(context: PlatformContext, uid: Long, key: String = "main"): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            if (uid > 0) {
                val preferences = KeyValueStoreFactory.open(context, "dynamic_publish_drafts")
                check(preferences.edit().remove("$uid:$key").commit()) { "无法清除草稿" }
                File(AppPaths.filesDir(context, "dynamic_drafts/$uid/$key")).deleteRecursively()
            }
            Unit
        }
    }
}
