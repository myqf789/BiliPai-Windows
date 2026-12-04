package com.android.purebilibili.core.ui.components

import android.content.Context
import android.widget.Toast

fun AppBulletinController?.showOrToast(
    context: Context,
    message: String,
    tone: AppBulletinTone = AppBulletinTone.Neutral,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    durationMs: Long = 3_000L,
) {
    if (this != null) {
        show(
            message = message,
            tone = tone,
            actionLabel = actionLabel,
            onAction = onAction,
            durationMs = durationMs,
        )
    } else {
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }
}
