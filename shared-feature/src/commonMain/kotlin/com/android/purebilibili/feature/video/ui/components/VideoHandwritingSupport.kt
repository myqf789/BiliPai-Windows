package com.android.purebilibili.feature.video.ui.components

import androidx.compose.ui.Modifier

internal expect fun Modifier.videoHandwritingHandler(): Modifier

internal expect fun Modifier.videoHandwritingDetector(onClick: () -> Unit): Modifier
