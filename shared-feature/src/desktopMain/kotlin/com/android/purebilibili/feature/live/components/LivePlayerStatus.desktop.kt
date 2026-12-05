package com.android.purebilibili.feature.live.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.platform.PlatformTime
import com.android.purebilibili.core.platform.formatEpochMillis
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

@Composable
actual fun LivePlayerStatus(modifier: Modifier) {
    var time by remember { mutableStateOf(formatEpochMillis(PlatformTime.currentTimeMillis(), "HH:mm")) }
    LaunchedEffect(Unit) {
        while (isActive) {
            val now = PlatformTime.currentTimeMillis()
            time = formatEpochMillis(now, "HH:mm")
            val delayMs = (60_000L - (now % 60_000L)).coerceAtLeast(1_000L)
            delay(delayMs)
        }
    }
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(time, color = Color.White, style = MaterialTheme.typography.labelMedium, modifier = Modifier.widthIn(min = 35.dp))
    }
}
