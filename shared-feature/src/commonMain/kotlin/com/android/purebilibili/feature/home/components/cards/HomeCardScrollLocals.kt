package com.android.purebilibili.feature.home.components.cards

import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf

// Keep the state objects stable; only blur consumers subscribe to motion boundaries.
val LocalHomeCardScrolling = compositionLocalOf<State<Boolean>?> { null }
val LocalHomeCardTransitionRunning = compositionLocalOf<State<Boolean>?> { null }

/** Only home defers optional network/color work; other card callers keep normal behavior. */
val LocalHomeCardAuxiliaryWorkAllowed = compositionLocalOf { true }
