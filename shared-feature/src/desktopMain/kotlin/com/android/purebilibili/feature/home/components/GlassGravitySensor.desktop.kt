package com.android.purebilibili.feature.home.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember

@Composable
actual fun rememberSharedGlassHighlightSector(active: Boolean): State<Int> =
    remember { mutableIntStateOf(UpwardHighlightSector) }
