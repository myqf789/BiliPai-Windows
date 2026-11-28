// Copyright 2026, compose-miuix-ui contributors
// SPDX-License-Identifier: Apache-2.0

package top.yukonga.miuix.kmp.nav.core

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Desktop windows have flat corners, so system corner clipping defaults to `0.dp`. */
@Composable
actual fun rememberNavSystemCornerRadius(): Dp = 0.dp
