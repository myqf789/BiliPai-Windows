package com.android.purebilibili.feature.live

fun formatLiveViewerCount(count: Int): String {
    // 0 表示人数未知/未开播，与真实零值区分，保留 "-" 占位。
    if (count <= 0) return "-"
    val total = count.toLong()
    return when {
        total >= 100_000_000L -> {
            val tenths = (total * 10L + 50_000_000L) / 100_000_000L
            "${tenths / 10}.${tenths % 10}亿"
        }
        total >= 10_000L -> {
            val tenths = (total * 10L + 5_000L) / 10_000L
            "${tenths / 10}.${tenths % 10}万"
        }
        else -> total.toString()
    }
}
