package com.android.purebilibili.feature.settings

import androidx.compose.runtime.Composable

@Composable
internal expect fun PerformanceCaptureSection(
    onOpenMemory: () -> Unit,
    onOpenHistory: () -> Unit,
)
