package com.android.purebilibili.core.store

import com.android.purebilibili.core.network.policy.GithubMirrorSettings
import com.android.purebilibili.core.network.policy.GithubMirrorSource
import com.android.purebilibili.core.network.policy.normalizeGithubMirrorPrefix
import com.android.purebilibili.core.platform.KeyValueStoreFactory
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.appScopeContext
import com.android.purebilibili.core.platform.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.concurrent.Volatile

/**
 * Sync-readable GitHub mirror prefs for OkHttp interceptors.
 * KeyValueStore only — mirrors Settings DataStore without blocking network threads.
 */
object GithubMirrorStore {
    private const val PREFS = "github_mirror_prefs"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_SOURCE = "source"
    private const val KEY_CUSTOM_PREFIX = "custom_prefix"

    @Volatile
    private var cached: GithubMirrorSettings = GithubMirrorSettings()

    @Volatile
    private var initialized: Boolean = false

    private val mutableSettings = MutableStateFlow(GithubMirrorSettings())

    val settings: StateFlow<GithubMirrorSettings> = mutableSettings.asStateFlow()

    fun init(context: PlatformContext) {
        if (initialized) return
        val loaded = load(context.appScopeContext())
        cached = loaded
        mutableSettings.value = loaded
        initialized = true
    }

    fun getSync(): GithubMirrorSettings = cached

    fun getSync(context: PlatformContext): GithubMirrorSettings {
        if (!initialized) {
            init(context)
        }
        return cached
    }

    fun save(context: PlatformContext, settings: GithubMirrorSettings) {
        val appContext = context.appScopeContext()
        val normalized = settings.copy(
            customPrefix = normalizeGithubMirrorPrefix(settings.customPrefix).orEmpty(),
        )
        KeyValueStoreFactory.open(appContext, PREFS).edit {
            putBoolean(KEY_ENABLED, normalized.enabled)
            putString(KEY_SOURCE, normalized.source.name)
            putString(KEY_CUSTOM_PREFIX, normalized.customPrefix)
        }
        cached = normalized
        mutableSettings.value = normalized
    }

    private fun load(context: PlatformContext): GithubMirrorSettings {
        val prefs = KeyValueStoreFactory.open(context, PREFS)
        return GithubMirrorSettings(
            enabled = prefs.getBoolean(KEY_ENABLED, false),
            source = GithubMirrorSource.fromValue(prefs.getString(KEY_SOURCE, null)),
            customPrefix = normalizeGithubMirrorPrefix(prefs.getString(KEY_CUSTOM_PREFIX, "").orEmpty()).orEmpty(),
        )
    }
}
