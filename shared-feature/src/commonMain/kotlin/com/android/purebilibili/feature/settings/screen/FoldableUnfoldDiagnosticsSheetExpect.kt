package com.android.purebilibili.feature.settings.screen

import androidx.compose.runtime.Composable

@Composable
internal expect fun rememberFoldableDiagnosticsEntrySubtitle(): String

@Composable
internal expect fun FoldableUnfoldDiagnosticsSheet(
    onDismiss: () -> Unit,
)
