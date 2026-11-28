// Copyright 2026, compose-miuix-ui contributors
// SPDX-License-Identifier: Apache-2.0

package top.yukonga.miuix.kmp.nav.core

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp

/**
 * Reads the platform screen corner radius for navigation transition clipping, returning `0.dp` on
 * flat-corner or desktop platforms.
 */
@Composable
expect fun rememberNavSystemCornerRadius(): Dp
