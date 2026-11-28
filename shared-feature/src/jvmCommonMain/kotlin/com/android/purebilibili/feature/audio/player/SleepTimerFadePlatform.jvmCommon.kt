package com.android.purebilibili.feature.audio.player

import java.time.LocalTime

actual fun currentLocalHourAndMinute(): Pair<Int, Int> {
    val now = LocalTime.now()
    return now.hour to now.minute
}
