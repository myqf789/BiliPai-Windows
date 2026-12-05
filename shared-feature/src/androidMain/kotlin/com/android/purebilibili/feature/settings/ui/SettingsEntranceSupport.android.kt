package com.android.purebilibili.feature.settings.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.android.purebilibili.core.ui.animation.entrance

@Composable
internal actual fun Modifier.settingsEntrance(): Modifier = this.entrance()
