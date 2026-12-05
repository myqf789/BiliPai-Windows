package com.android.purebilibili.feature.download

import com.android.purebilibili.core.player.PlaybackMediaSource
import java.io.File
import java.io.OutputStream
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Resolves a platform-neutral [PlaybackMediaSource] for an offline [DownloadTask], supporting
 * both single-file exports/audio-only downloads and split-track (`video` + [DownloadTask.localAudioTrackPath])
 * offline playback via `BiliPlayerEngine` (`libmpv` / `ExoPlayer`).
 */
fun resolveOfflineDownloadPlaybackMediaSource(
    task: DownloadTask,
    startPositionMs: Long = 0L,
): PlaybackMediaSource? {
    val primaryPath = task.filePath?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val primaryFile = File(primaryPath)
    if (!primaryFile.isFile) return null
    val splitAudioPath = task.localAudioTrackPath?.trim()?.takeIf { it.isNotEmpty() }
    if (splitAudioPath != null && !task.isAudioOnly) {
        val splitAudioFile = File(splitAudioPath)
        if (!splitAudioFile.isFile) return null
        return PlaybackMediaSource.Dash(
            videoUrl = primaryFile.toURI().toString(),
            audioUrl = splitAudioFile.toURI().toString(),
            headers = emptyMap(),
            startPositionMs = startPositionMs.coerceAtLeast(0L),
            videoQualityId = task.quality,
        )
    }
    return PlaybackMediaSource.Single(
        url = primaryFile.toURI().toString(),
        headers = emptyMap(),
        startPositionMs = startPositionMs.coerceAtLeast(0L),
    )
}

fun writeSplitDownloadArchive(
    video: File,
    audio: File,
    output: OutputStream,
    checkActive: () -> Unit,
) {
    ZipOutputStream(output).use { archive ->
        archive.setLevel(Deflater.NO_COMPRESSION)
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        listOf("video.mp4" to video, "audio.m4a" to audio).forEach { (name, source) ->
            archive.putNextEntry(ZipEntry(name))
            source.inputStream().use { input ->
                while (true) {
                    checkActive()
                    val read = input.read(buffer)
                    if (read < 0) break
                    archive.write(buffer, 0, read)
                }
            }
            archive.closeEntry()
        }
        checkActive()
    }
}
