package com.android.purebilibili.core.ui.transition

import androidx.compose.runtime.compositionLocalOf

val LocalVideoCardSharedElementSourceRoute = compositionLocalOf<String?> { null }
val LocalVideoSharedTransitionSpeedSettings = compositionLocalOf {
    VideoSharedTransitionSpeedSettings()
}
val LocalClickToPlayEnabled = compositionLocalOf { false }
val LocalDynamicImagePreviewTextVisible = compositionLocalOf { true }
val LocalDynamicCommentPreviewVisible = compositionLocalOf { false }

