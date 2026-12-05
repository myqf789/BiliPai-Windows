package com.android.purebilibili.feature.settings.highlights

import androidx.compose.runtime.Composable

@Composable
expect fun UpdateHighlightsHost(
    allowAutomatic: Boolean = false,
    manualOpen: Boolean = false,
    onManualDismiss: () -> Unit = {},
    onNavigateToHighlight: ((UpdateHighlightAction) -> Unit)? = null,
)
