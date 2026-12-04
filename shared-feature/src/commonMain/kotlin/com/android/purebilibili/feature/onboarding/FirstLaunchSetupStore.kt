package com.android.purebilibili.feature.onboarding

import com.android.purebilibili.core.platform.KeyValueStoreFactory
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.edit

internal const val FIRST_LAUNCH_SETUP_VERSION = 1

/** Persistence for the post-agreement first-launch theme & material setup flow. */
object FirstLaunchSetupStore {
    private const val PREFS_NAME = "first_launch_setup"
    private const val KEY_COMPLETED_VERSION = "completed_version"
    private const val KEY_FULLSCREEN_GESTURE_HINT_SHOWN = "fullscreen_gesture_hint_shown"

    fun isCompleted(context: PlatformContext): Boolean = completedVersion(context) >= FIRST_LAUNCH_SETUP_VERSION

    fun completedVersion(context: PlatformContext): Int =
        KeyValueStoreFactory.open(context, PREFS_NAME)
            .getInt(KEY_COMPLETED_VERSION, 0)

    fun markCompleted(context: PlatformContext) {
        KeyValueStoreFactory.open(context, PREFS_NAME)
            .edit { putInt(KEY_COMPLETED_VERSION, FIRST_LAUNCH_SETUP_VERSION) }
    }

    fun isFullscreenGestureHintShown(context: PlatformContext): Boolean =
        KeyValueStoreFactory.open(context, PREFS_NAME)
            .getBoolean(KEY_FULLSCREEN_GESTURE_HINT_SHOWN, false)

    fun markFullscreenGestureHintShown(context: PlatformContext) {
        KeyValueStoreFactory.open(context, PREFS_NAME)
            .edit { putBoolean(KEY_FULLSCREEN_GESTURE_HINT_SHOWN, true) }
    }

    fun resetForReplay(context: PlatformContext) {
        KeyValueStoreFactory.open(context, PREFS_NAME)
            .edit { remove(KEY_COMPLETED_VERSION) }
    }
}
