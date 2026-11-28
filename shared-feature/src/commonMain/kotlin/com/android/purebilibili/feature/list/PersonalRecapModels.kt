package com.android.purebilibili.feature.list

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

/** 回顾时间窗：今日 / 近七天 / 近一个月。 */
@Serializable
enum class PersonalRecapWindow(val label: String) {
    TODAY("今日"),
    LAST_SEVEN_DAYS("近七天"),
    LAST_MONTH("近一个月"),
}

@Immutable
data class PersonalRssRecapStats(
    val readCount: Int = 0,
    val topSourceKey: String? = null,
    val readTimestampsMs: List<Long> = emptyList(),
)

@Immutable
@Serializable
data class PersonalUpRecap(
    val mid: Long,
    val name: String,
    val face: String,
    val watchCount: Int,
    val totalDurationSec: Long,
)

@Immutable
@Serializable
data class PersonalVideoRecapStats(
    val videoCount: Int = 0,
    val totalDurationSec: Long = 0L,
    val finishedCount: Int = 0,
    val topUps: List<PersonalUpRecap> = emptyList(),
    val watchTimestampsMs: List<Long> = emptyList(),
    val historyMayBeIncomplete: Boolean = false,
)
