package com.android.purebilibili.feature.video.ui.components

import androidx.compose.foundation.text.handwriting.handwritingDetector
import androidx.compose.foundation.text.handwriting.handwritingHandler
import androidx.compose.ui.Modifier

internal actual fun Modifier.videoHandwritingHandler(): Modifier = handwritingHandler()

internal actual fun Modifier.videoHandwritingDetector(onClick: () -> Unit): Modifier =
    handwritingDetector { onClick() }
