package com.android.purebilibili.feature.plugin

import kotlinx.coroutines.flow.StateFlow

const val CDN_MAX_CONNECTIONS = 4
const val CDN_ENHANCED_MAX_CONNECTIONS = 32

enum class CdnParallelMirrorMode(
    val storageValue: String,
    val label: String,
    val description: String,
) {
    SAFE_SIGNED(
        storageValue = "safe_signed",
        label = "仅签名",
        description = "仅使用 B 站当前返回的签名线路，不合成额外镜像",
    ),
    MAINLAND_UPOS(
        storageValue = "mainland_upos",
        label = "大陆节点",
        description = "海外观看冷门/4K 视频推荐：从多个大陆官方 UPOS 节点并发拉取，失败自动回退原线路",
    ),
    OVERSEAS_UPOS(
        storageValue = "overseas_upos",
        label = "海外节点",
        description = "优先使用海外与香港官方镜像节点并发拉取",
    ),
    CUSTOM_HOSTS(
        storageValue = "custom_hosts",
        label = "自定义",
        description = "仅在手动指定的 B 站官方 CDN 域名间并发拉取",
    );

    companion object {
        fun fromStorageValue(value: String?): CdnParallelMirrorMode =
            entries.firstOrNull { it.storageValue == value } ?: SAFE_SIGNED
    }
}

enum class CdnConcurrencyPreset(
    val storageValue: Int,
    val label: String,
    val maxConnections: Int,
    val isAuto: Boolean,
) {
    CONSERVATIVE(
        storageValue = 4,
        label = "保守",
        maxConnections = CDN_MAX_CONNECTIONS,
        isAuto = false,
    ),
    AUTO(
        storageValue = 0,
        label = "自动",
        maxConnections = CDN_ENHANCED_MAX_CONNECTIONS,
        isAuto = true,
    ),
    THREADS_8(
        storageValue = 8,
        label = "8",
        maxConnections = 8,
        isAuto = false,
    ),
    THREADS_16(
        storageValue = 16,
        label = "16",
        maxConnections = 16,
        isAuto = false,
    ),
    THREADS_32(
        storageValue = 32,
        label = "32",
        maxConnections = 32,
        isAuto = false,
    );

    companion object {
        fun fromStorageValue(value: Int?): CdnConcurrencyPreset =
            entries.firstOrNull { it.storageValue == value } ?: CONSERVATIVE
    }
}

data class CdnParallelConfig(
    val active: Boolean = false,
    val parallel: Boolean = false,
    val mirrorMode: CdnParallelMirrorMode = CdnParallelMirrorMode.SAFE_SIGNED,
    val concurrencyPreset: CdnConcurrencyPreset = CdnConcurrencyPreset.CONSERVATIVE,
    val allowCellular: Boolean = false,
    val customHosts: List<String> = emptyList(),
) {
    val isEnhanced: Boolean
        get() = mirrorMode != CdnParallelMirrorMode.SAFE_SIGNED ||
            concurrencyPreset != CdnConcurrencyPreset.CONSERVATIVE

    val maxConnections: Int
        get() = if (isEnhanced) concurrencyPreset.maxConnections else CDN_MAX_CONNECTIONS

    val allowOpenEndedParallel: Boolean
        get() = active && parallel && isEnhanced
}

internal enum class CdnResultSort(val label: String) {
    FASTEST("从快到慢"),
    MOST_USED("最常用"),
}

internal fun <T> cdnResultComparator(
    sort: CdnResultSort,
    completedRequests: (T) -> Int,
    bytesPerSecond: (T) -> Long?,
): Comparator<T> {
    val bySpeed = compareByDescending(bytesPerSecond)
    return when (sort) {
        CdnResultSort.FASTEST -> bySpeed
        CdnResultSort.MOST_USED -> compareByDescending(completedRequests).then(bySpeed)
    }
}

data class CdnNodeTransfer(
    val host: String,
    val active: Int = 0,
    val bytes: Long = 0,
    val speedBps: Long = 0,
    val firstByteMs: Long? = null,
    val completed: Int = 0,
    val failures: Int = 0,
    val cooldownUntilMs: Long = 0,
    val updatedAtMs: Long = 0,
    val lastStatus: Int? = null,
    val measuredAtMs: Long = 0,
    val banned: Boolean = false,
)

data class CdnTransferSnapshot(
    val nodes: List<CdnNodeTransfer> = emptyList(),
    val preferredHost: String? = null,
    val networkBytes: Long = 0,
    val deliveredBytes: Long = 0,
    val fallbackCount: Int = 0,
    val resumedCount: Int = 0,
    val rescueCount: Int = 0,
    val bufferMs: Long = 0,
    val bitrateBps: Long = 0,
    val connections: Int = 1,
    val speedHistory: List<Long> = emptyList(),
    val parallelEnabled: Boolean = false,
    val updatedAtMs: Long = 0,
    val mirrorMode: CdnParallelMirrorMode = CdnParallelMirrorMode.SAFE_SIGNED,
    val concurrencyPreset: CdnConcurrencyPreset = CdnConcurrencyPreset.CONSERVATIVE,
    val allowCellular: Boolean = false,
    val autoConcurrencyReason: String = "",
    val bannedHostCount: Int = 0,
    val latestTransferEvent: String? = null,
)

expect object CdnTransferRuntime {
    val state: StateFlow<CdnTransferSnapshot>
    fun avoid(host: String)
    fun restoreRoutes()
}
