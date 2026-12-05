package com.android.purebilibili.feature.download

import com.android.purebilibili.data.model.response.Dash
import com.android.purebilibili.data.model.response.DashAudio
import com.android.purebilibili.data.model.response.DashVideo
import com.android.purebilibili.feature.plugin.rewriteBilivideoHost
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

const val MAX_DOWNLOAD_CDN_CANDIDATES = 3

fun downloadCdnCandidates(preferred: String, primary: String, backups: List<String>): List<String> =
    (listOf(preferred, primary) + backups).filter { it.toHttpUrlOrNull() != null }.distinct()

fun DashVideo.downloadBackupUrls(primary: String = getValidUrl()): List<String> =
    downloadCdnCandidates(baseUrl, "", backupUrl.orEmpty()).filterNot { it == primary }

fun DashAudio.downloadBackupUrls(primary: String = getValidUrl()): List<String> =
    downloadCdnCandidates(baseUrl, "", backupUrl.orEmpty()).filterNot { it == primary }

fun List<DashVideo>.downloadVideoBackupUrls(primary: String): List<String> =
    firstOrNull { matchesDownloadUrl(primary, it.getValidUrl(), it.baseUrl, it.backupUrl.orEmpty()) }
        ?.downloadBackupUrls(primary).orEmpty()

fun List<DashAudio>.downloadAudioBackupUrls(primary: String): List<String> =
    firstOrNull { matchesDownloadUrl(primary, it.getValidUrl(), it.baseUrl, it.backupUrl.orEmpty()) }
        ?.downloadBackupUrls(primary).orEmpty()

fun Dash.allDownloadAudioTracks(): List<DashAudio> =
    audio.orEmpty() + dolby?.audio.orEmpty() + listOfNotNull(flac?.audio)

private fun matchesDownloadUrl(primary: String, selected: String, base: String, backups: List<String>): Boolean {
    val host = primary.toHttpUrlOrNull()?.host ?: return false
    return (listOf(selected, base) + backups).any { url ->
        url == primary || rewriteBilivideoHost(url, host) == primary
    }
}

fun shouldSwitchDownloadCdn(error: Exception): Boolean {
    val statusCode = extractDownloadHttpStatusCode(error)
    return when {
        statusCode != null -> statusCode in setOf(401, 403, 404, 410, 416) ||
            isRetryableDownloadFailure(error)
        error is DownloadRangeMismatchException || error is DownloadTrackIntegrityException -> true
        else -> isRetryableDownloadFailure(error)
    }
}
