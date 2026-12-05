package com.android.purebilibili.feature.video.postcard

import android.net.Uri
import com.android.purebilibili.core.platform.PlatformTime

data class VideoPostcardDraft(
    val imageUri: Uri,
    val videoTitle: String,
    val upName: String,
    val positionMs: Long,
    val initialQuote: String,
    val danmakuCandidates: List<String>,
    val capturedAtMillis: Long = PlatformTime.currentTimeMillis(),
)
