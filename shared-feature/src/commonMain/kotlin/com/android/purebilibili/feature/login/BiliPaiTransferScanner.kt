package com.android.purebilibili.feature.login

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** Cross-platform QR scanner / importer shared by login authorization, session transfer, nearby pairing, and push setup. */
@Composable
expect fun BiliPaiTransferScanner(
    onCode: (String) -> Unit,
    modifier: Modifier = Modifier,
    singleShot: Boolean = false,
    acceptAnyQr: Boolean = false,
    onError: (String) -> Unit = {},
    previewModifier: Modifier? = null,
)
