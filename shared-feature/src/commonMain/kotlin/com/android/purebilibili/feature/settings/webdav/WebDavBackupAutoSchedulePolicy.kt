package com.android.purebilibili.feature.settings.webdav

const val WEBDAV_AUTO_BACKUP_INTERVAL_HOURS = 24L
const val WEBDAV_AUTO_BACKUP_FLEX_HOURS = 2L

fun shouldScheduleWebDavAutoBackup(config: WebDavBackupConfig): Boolean {
    return config.enabled &&
        normalizeWebDavBaseUrl(config.baseUrl).isNotBlank() &&
        config.username.trim().isNotBlank() &&
        config.password.isNotBlank()
}
