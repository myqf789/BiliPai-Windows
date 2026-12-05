package com.android.purebilibili.feature.video.player

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.core.content.ContextCompat
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import androidx.media3.session.SessionToken
import com.android.purebilibili.feature.audio.player.AUDIO_CLOSE
import com.android.purebilibili.feature.audio.player.AUDIO_COMMIT
import com.android.purebilibili.feature.audio.player.AUDIO_PREPARE
import com.android.purebilibili.feature.audio.player.AUDIO_RETURN
import com.android.purebilibili.feature.audio.player.AUDIO_SNAPSHOT
import com.android.purebilibili.feature.audio.player.BackgroundAudioSnapshot
import com.android.purebilibili.feature.audio.player.audioSnapshot
import com.android.purebilibili.feature.audio.player.toAudioBundle
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeout
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

private suspend fun <T> ListenableFuture<T>.awaitVideoRemoteAudio(): T = suspendCancellableCoroutine { continuation ->
    addListener({
        try {
            val value = get()
            if (continuation.isActive) continuation.resume(value)
        } catch (error: Exception) {
            if (continuation.isActive) continuation.resumeWithException(error)
        }
    }, { runnable -> runnable.run() })
    continuation.invokeOnCancellation { cancel(false) }
}

internal class VideoRemoteAudioTimeoutException(message: String, cause: Throwable) : IllegalStateException(message, cause)

private suspend fun <T> withVideoRemoteAudioTimeout(
    timeoutMs: Long,
    operation: String,
    block: suspend CoroutineScope.() -> T,
): T = try {
    withTimeout(timeoutMs, block)
} catch (timeout: TimeoutCancellationException) {
    throw VideoRemoteAudioTimeoutException("Background audio $operation timed out after ${timeoutMs}ms", timeout)
}

/**
 * Decouples `:shared-feature` (`MiniPlayerManager`) from `:app`'s `BackgroundAudioService` /
 * `BackgroundAudioConnection` while communicating over the exact same `MediaSession` protocol.
 */
internal class VideoRemoteAudioConnection(
    private val context: Context,
    private val onState: (Player) -> Unit,
) : AutoCloseable {
    var controller: MediaController? = null
        private set
    var active: Boolean = false
        private set

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            if (active) onState(player)
        }
    }

    private fun resolveServiceClass(): Class<*> =
        Class.forName("com.android.purebilibili.feature.audio.player.BackgroundAudioService")

    private suspend fun connect(): MediaController {
        controller?.let { return it }
        val future = MediaController.Builder(
            context,
            SessionToken(context, ComponentName(context, resolveServiceClass())),
        )
            .setListener(object : MediaController.Listener {
                override fun onDisconnected(remote: MediaController) {
                    active = false
                    onState(remote)
                    remote.removeListener(listener)
                    remote.release()
                    if (controller === remote) controller = null
                }
            })
            .buildAsync()
        return try {
            future.awaitVideoRemoteAudio().also {
                controller = it
                it.addListener(listener)
            }
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            MediaController.releaseFuture(future)
            throw cancelled
        }
    }

    suspend fun transfer(snapshot: BackgroundAudioSnapshot, commitLocal: () -> Long?): Boolean =
        withVideoRemoteAudioTimeout(10_000L, "transfer") {
            val promoteIntent = Intent(context, resolveServiceClass())
                .setAction("com.android.purebilibili.audio.PROMOTE")
            ContextCompat.startForegroundService(context, promoteIntent)
            val remote = connect()
            val prepared = remote.sendCustomCommand(SessionCommand(AUDIO_PREPARE, Bundle.EMPTY), snapshot.toAudioBundle())
                .awaitVideoRemoteAudio()
            if (prepared.resultCode != SessionResult.RESULT_SUCCESS) return@withVideoRemoteAudioTimeout false
            active = true
            val positionMs = commitLocal()
            if (positionMs == null) {
                active = false
                return@withVideoRemoteAudioTimeout false
            }
            val committed = remote.sendCustomCommand(
                SessionCommand(AUDIO_COMMIT, Bundle.EMPTY),
                Bundle().apply { putLong("position_ms", positionMs) },
            ).awaitVideoRemoteAudio()
            if (committed.resultCode != SessionResult.RESULT_SUCCESS) {
                active = false
                return@withVideoRemoteAudioTimeout false
            }
            onState(remote)
            true
        }

    suspend fun recover(): BackgroundAudioSnapshot? = withVideoRemoteAudioTimeout(5000L, "recover") {
        val remote = connect()
        val result = remote.sendCustomCommand(SessionCommand(AUDIO_SNAPSHOT, Bundle.EMPTY), Bundle.EMPTY)
            .awaitVideoRemoteAudio()
        result.extras.audioSnapshot()?.also {
            active = true
            onState(remote)
        }
    }

    suspend fun reclaim(): BackgroundAudioSnapshot? = withVideoRemoteAudioTimeout(5000L, "return") {
        val remote = controller ?: return@withVideoRemoteAudioTimeout null
        val result = remote.sendCustomCommand(SessionCommand(AUDIO_RETURN, Bundle.EMPTY), Bundle.EMPTY)
            .awaitVideoRemoteAudio()
        check(result.resultCode == SessionResult.RESULT_SUCCESS) { "Remote audio has not acknowledged return" }
        active = false
        result.extras.audioSnapshot().also { detach() }
    }

    private fun detach() {
        active = false
        controller?.removeListener(listener)
        controller?.release()
        controller = null
    }

    fun disconnect() = detach()

    override fun close() {
        controller?.sendCustomCommand(SessionCommand(AUDIO_CLOSE, Bundle.EMPTY), Bundle.EMPTY)
        detach()
        runCatching { context.stopService(Intent(context, resolveServiceClass())) }
    }
}
