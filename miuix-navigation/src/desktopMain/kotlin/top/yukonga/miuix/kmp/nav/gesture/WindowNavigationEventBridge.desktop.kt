// Copyright 2026, compose-miuix-ui contributors
// SPDX-License-Identifier: Apache-2.0

package top.yukonga.miuix.kmp.nav.gesture

import androidx.compose.runtime.Composable

/** No-op on Skiko desktop because dialogs share the host window's event dispatcher. */
@Composable
actual fun WindowNavigationEventBridge() = Unit
