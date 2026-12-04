package com.android.purebilibili.navigation

enum class AppSystemBackAction {
    NAVIGATE_UP,
    RETURN_TO_ROOT_TAB,
    FINISH_ACTIVITY;

    companion object {
        val RETURN_TO_HOME_TAB: AppSystemBackAction
            get() = RETURN_TO_ROOT_TAB
    }
}

fun shouldInterceptSystemBackForAppAction(action: AppSystemBackAction): Boolean =
    action == AppSystemBackAction.RETURN_TO_ROOT_TAB
