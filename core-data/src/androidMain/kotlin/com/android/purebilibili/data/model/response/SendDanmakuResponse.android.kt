package com.android.purebilibili.data.model.response

import org.json.JSONObject

/** Android compatibility overload for callers holding an org.json.JSONObject. */
fun parseGradeDanmakuSummary(payload: JSONObject): GradeDanmakuSummary {
    val average = payload.opt("avg_score")
    val score = gradeIntegerValue(payload.opt("mid_score"))
    return GradeDanmakuSummary(
        participantCount = gradeIntegerValue(payload.opt("count")),
        averageScore = when (average) {
            is Number -> average.toDouble()
            is String -> average.toDoubleOrNull()
            else -> null
        },
        userScore = score?.takeIf { it in Int.MIN_VALUE..Int.MAX_VALUE }?.toInt(),
    ).normalized()
}

private fun gradeIntegerValue(value: Any?): Long? = when (value) {
    is Int -> value.toLong()
    is Long -> value
    is String -> value.toLongOrNull()
    else -> null
}
