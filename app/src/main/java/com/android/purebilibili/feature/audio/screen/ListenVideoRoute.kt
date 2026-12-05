package com.android.purebilibili.feature.audio.screen

import android.os.SystemClock
import android.widget.Toast
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.android.purebilibili.feature.audio.library.ListenVideoTrack
import com.android.purebilibili.feature.audio.player.PlaybackSleepTimer
import com.android.purebilibili.feature.audio.viewmodel.ListenVideoViewModel
import com.android.purebilibili.feature.video.player.MiniPlayerManager
import com.android.purebilibili.feature.video.player.PlaylistManager
import com.android.purebilibili.feature.video.screen.AudioModeSleepTimerDialog

@Composable
internal fun ListenVideoRoute(
    onPlayTracks: (List<ListenVideoTrack>, String) -> Unit,
    onNowPlayingClick: (bvid: String, coverUrl: String) -> Unit,
    onLogin: () -> Unit,
    onPlayCollection: (mediaId: Long, seasonId: Long, title: String) -> Unit,
    onPlayFromHistory: (bvid: String, cid: Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ListenVideoViewModel = viewModel(),
) {
    val context = LocalContext.current
    val miniPlayerManager = remember(context) { MiniPlayerManager.getInstance(context) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showPlayHistory by rememberSaveable { mutableStateOf(false) }
    var showSleepTimerDialog by rememberSaveable { mutableStateOf(false) }
    val localSleepTimer by miniPlayerManager.sleepTimer.collectAsStateWithLifecycle()
    val sleepTimerFinishedEvent by miniPlayerManager.sleepTimerFinishedEvent.collectAsStateWithLifecycle()
    val activeSleepTimer = localSleepTimer?.takeIf { it.player === miniPlayerManager.player }?.timer
    val sleepTimerMinutes = (activeSleepTimer as? PlaybackSleepTimer.Countdown)?.minutes
    val sleepAfterCurrent = activeSleepTimer is PlaybackSleepTimer.AfterCurrent
    val playlistState by PlaylistManager.uiState.collectAsStateWithLifecycle(
        initialValue = com.android.purebilibili.feature.video.player.PlaylistUiState(),
    )
    val nowPlaying = remember(playlistState.playlist, playlistState.currentIndex) {
        playlistState.playlist.getOrNull(playlistState.currentIndex)?.let { item ->
            ListenVideoNowPlaying(
                bvid = item.bvid,
                title = item.title,
                artist = item.owner,
                coverUrl = item.cover,
            )
        }
    }

    androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
        viewModel.resumeBackgroundLoading()
    }
    androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_PAUSE) {
        viewModel.pauseBackgroundLoading()
    }

    Box(modifier = modifier.fillMaxSize()) {
        ListenVideoScreen(
            state = state,
            nowPlaying = nowPlaying,
            sleepTimerActive = activeSleepTimer != null,
            onNowPlayingClick = onNowPlayingClick,
            onRefresh = viewModel::refresh,
            onOpenHistory = { showPlayHistory = true },
            onOpenSleepTimer = { showSleepTimerDialog = true },
            onSectionSelected = viewModel::selectSection,
            onPlaylistSelected = viewModel::openPlaylist,
            onPlaylistQuickPlay = { playlist ->
                viewModel.pauseBackgroundLoading()
                onPlayCollection(playlist.mediaId, 0L, playlist.title)
            },
            onAlbumSelected = viewModel::openAlbum,
            onAlbumQuickPlay = { album ->
                viewModel.pauseBackgroundLoading()
                onPlayCollection(0L, album.seasonId, album.title)
            },
            onArtistSelected = viewModel::openArtist,
            onArtistQuickPlay = { artist ->
                artist.tracks.firstOrNull()?.let { first ->
                    viewModel.pauseBackgroundLoading()
                    onPlayTracks(artist.tracks, first.bvid)
                }
            },
            onCloseDetail = viewModel::closeDetail,
            onRetryDetail = viewModel::retryDetail,
            onRetryIndex = viewModel::retryFailedIndex,
            onTrackSelected = { tracks, bvid ->
                viewModel.closeDetail()
                viewModel.pauseBackgroundLoading()
                onPlayTracks(tracks, bvid)
            },
            onLogin = onLogin,
            modifier = Modifier.fillMaxSize(),
        )
        com.android.purebilibili.feature.video.ui.components.SleepTimerGoodnightOverlay(
            event = sleepTimerFinishedEvent,
            onExtend15Minutes = { miniPlayerManager.extendAfterSleepTimer() },
            onDismiss = {
                sleepTimerFinishedEvent?.let { miniPlayerManager.consumeSleepTimerFinishedEvent(it.id) }
            },
            extendLabel = "再听 15 分钟",
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 16.dp),
        )
    }

    if (showPlayHistory) {
        PlayHistorySheet(
            onPlay = { entry ->
                showPlayHistory = false
                viewModel.pauseBackgroundLoading()
                onPlayFromHistory(entry.bvid, entry.cid)
            },
            onDismiss = { showPlayHistory = false },
        )
    }

    if (showSleepTimerDialog) {
        val currentPlayingItem = playlistState.playlist.getOrNull(playlistState.currentIndex)
        AudioModeSleepTimerDialog(
            currentMinutes = sleepTimerMinutes,
            sleepAfterCurrent = sleepAfterCurrent,
            onSleepAfterCurrent = if (currentPlayingItem != null || sleepAfterCurrent) {
                {
                    val activePlayer = miniPlayerManager.player
                    if (activePlayer == null) {
                        Toast.makeText(context, "请先开始播放后再设置定时关闭", Toast.LENGTH_SHORT).show()
                    } else if (sleepAfterCurrent) {
                        miniPlayerManager.setSleepTimer(activePlayer, null)
                        Toast.makeText(context, "定时关闭已取消", Toast.LENGTH_SHORT).show()
                    } else if (currentPlayingItem != null) {
                        miniPlayerManager.setSleepTimer(
                            activePlayer,
                            PlaybackSleepTimer.AfterCurrent(currentPlayingItem.bvid, currentPlayingItem.cid),
                        )
                        Toast.makeText(context, "播完当前内容后暂停", Toast.LENGTH_SHORT).show()
                    }
                    showSleepTimerDialog = false
                }
            } else {
                null
            },
            onDismiss = { showSleepTimerDialog = false },
            onSelectPreset = { minutes ->
                val activePlayer = miniPlayerManager.player
                if (activePlayer == null) {
                    Toast.makeText(context, "请先开始播放后再设置定时关闭", Toast.LENGTH_SHORT).show()
                } else {
                    val timer = minutes?.let {
                        PlaybackSleepTimer.Countdown(it, SystemClock.elapsedRealtime() + it * 60_000L)
                    }
                    miniPlayerManager.setSleepTimer(activePlayer, timer)
                    Toast.makeText(
                        context,
                        if (minutes == null) "定时关闭已取消" else "将在 ${minutes} 分钟后停止播放",
                        Toast.LENGTH_SHORT,
                    ).show()
                }
                showSleepTimerDialog = false
            },
            onConfirmCustom = { minutes ->
                val activePlayer = miniPlayerManager.player
                if (activePlayer == null) {
                    Toast.makeText(context, "请先开始播放后再设置定时关闭", Toast.LENGTH_SHORT).show()
                } else {
                    val timer = PlaybackSleepTimer.Countdown(
                        minutes,
                        SystemClock.elapsedRealtime() + minutes * 60_000L,
                    )
                    miniPlayerManager.setSleepTimer(activePlayer, timer)
                    Toast.makeText(context, "将在 ${minutes} 分钟后停止播放", Toast.LENGTH_SHORT).show()
                }
                showSleepTimerDialog = false
            },
        )
    }
}
