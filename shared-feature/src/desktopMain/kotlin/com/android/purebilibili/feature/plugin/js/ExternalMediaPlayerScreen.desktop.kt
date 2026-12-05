package com.android.purebilibili.feature.plugin.js

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.SwingPanel
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.platform.LocalPlatformContext
import com.android.purebilibili.core.player.DefaultPlaybackHeaders
import com.android.purebilibili.core.player.PlaybackMediaSource
import com.android.purebilibili.core.player.PlayerEngineStatus
import com.android.purebilibili.core.player.mpv.MpvPlayerEngine
import com.android.purebilibili.core.plugin.js.BiliPaiJsPluginInstallStore
import com.android.purebilibili.core.plugin.js.BiliPaiJsRuntime
import com.android.purebilibili.core.plugin.js.ExternalMediaLaunchStore
import com.android.purebilibili.core.plugin.js.InstalledBiliPaiJsPlugin
import com.android.purebilibili.danmaku.engine.DanmakuItem
import com.android.purebilibili.danmaku.engine.DesktopLibAssDanmakuEngine
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppScaffold
import com.android.purebilibili.core.ui.AppTopBar
import com.android.purebilibili.core.ui.components.AppFilterChip
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.appHorizontalScroll
import com.android.purebilibili.core.ui.rememberAppBackIcon
import com.sun.jna.Native
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.awt.Canvas
import java.awt.Color as AwtColor

@OptIn(ExperimentalMaterial3Api::class)
@Composable
actual fun ExternalMediaPlayerScreen(
    launchId: String,
    onBack: () -> Unit,
) {
    val context = LocalPlatformContext.current
    val request = remember(launchId) { ExternalMediaLaunchStore.get(launchId) }
    var selectedIndex by remember(request) { mutableIntStateOf(request?.selectedStreamIndex ?: 0) }
    val stream = request?.streams?.getOrNull(selectedIndex)

    var engine by remember { mutableStateOf<MpvPlayerEngine?>(null) }
    var danmakuEnabled by remember(request?.launchId) { mutableStateOf(true) }
    var danmakuItems by remember(request?.launchId) { mutableStateOf<List<DanmakuItem>>(emptyList()) }
    var danmakuAssPath by remember(request?.launchId) { mutableStateOf<String?>(null) }
    val danmakuCount = danmakuItems.size
    val focusRequester = remember { FocusRequester() }

    val jsStore = remember(context) { BiliPaiJsPluginInstallStore.createDefault(context) }
    val jsRuntime = remember(context) { BiliPaiJsRuntime(context) }
    var danmakuPlugin by remember(request?.danmakuPluginId) {
        mutableStateOf<InstalledBiliPaiJsPlugin?>(null)
    }

    LaunchedEffect(request?.danmakuPluginId) {
        val pluginId = request?.danmakuPluginId
        danmakuPlugin = if (pluginId.isNullOrBlank()) {
            null
        } else {
            withContext(Dispatchers.IO) {
                jsStore.readInstalled(pluginId)?.takeIf { it.enabled && it.manifest.supportsDanmaku }
            }
        }
    }

    LaunchedEffect(danmakuPlugin, request?.title, engine) {
        val plugin = danmakuPlugin ?: return@LaunchedEffect
        val title = request?.title.orEmpty()
        if (title.isBlank()) return@LaunchedEffect
        jsRuntime.loadDanmuComments(installed = plugin, title = title).onSuccess { comments ->
            danmakuItems = mapJsDanmuCommentsToItems(comments)
        }.onFailure {
            danmakuItems = emptyList()
        }
    }

    val danmakuEngine = remember(request?.launchId) {
        val safeLaunchId = (request?.launchId ?: "default").replace(Regex("[^A-Za-z0-9_-]"), "_")
        DesktopLibAssDanmakuEngine(
            assFileName = "external_media_$safeLaunchId.ass",
            onAssTrackUpdated = { path, _ ->
                danmakuAssPath = path.toString()
            },
        )
    }

    LaunchedEffect(danmakuEngine, danmakuItems) {
        withContext(Dispatchers.IO) {
            if (danmakuItems.isEmpty()) {
                danmakuEngine.clear()
            } else {
                danmakuEngine.clear()
                danmakuEngine.append(danmakuItems)
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            danmakuEngine.close()
            engine?.close()
            engine = null
        }
    }

    val stateFlow = engine?.state
    val playerState = stateFlow?.collectAsStateWithLifecycle()?.value

    LaunchedEffect(engine, stream?.url) {
        val mpv = engine ?: return@LaunchedEffect
        val current = stream ?: return@LaunchedEffect
        val headers = DefaultPlaybackHeaders.bilibili() + current.headers
        mpv.load(
            PlaybackMediaSource.Single(
                url = current.url,
                headers = headers,
                mimeType = current.contentType,
            ),
            playWhenReady = true,
        )
    }

    LaunchedEffect(engine, danmakuAssPath, playerState?.status) {
        val mpv = engine ?: return@LaunchedEffect
        val path = danmakuAssPath?.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
        val status = playerState?.status ?: return@LaunchedEffect
        if (status == PlayerEngineStatus.READY ||
            status == PlayerEngineStatus.BUFFERING ||
            playerState.playing
        ) {
            mpv.setDanmakuAssTrack(path)
            mpv.setExternalSubtitleVisible(danmakuEnabled)
        }
    }

    LaunchedEffect(engine, danmakuEnabled, danmakuAssPath) {
        val mpv = engine ?: return@LaunchedEffect
        if (!danmakuAssPath.isNullOrBlank()) {
            mpv.setExternalSubtitleVisible(danmakuEnabled)
        }
    }

    AppScaffold(
        topBar = {
            AppTopBar(
                title = request?.title ?: "外部媒体",
                navigationIcon = {
                    AppIconButton(onClick = onBack) {
                        AppIcon(rememberAppBackIcon(), contentDescription = "返回")
                    }
                },
            )
        },
    ) { padding ->
        if (request == null || request.streams.isEmpty()) {
            Box(
                modifier = Modifier.padding(padding).fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                AppText(
                    text = "播放请求已失效，请从插件内容重新打开",
                    color = AppContentColors.secondaryText(),
                )
            }
            return@AppScaffold
        }

        LaunchedEffect(Unit) {
            runCatching { focusRequester.requestFocus() }
        }

        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .background(Color.Black)
                .focusRequester(focusRequester)
                .focusable()
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    val mpv = engine ?: return@onPreviewKeyEvent false
                    val st = mpv.state.value
                    when (event.key) {
                        Key.Spacebar -> {
                            if (st.playing) mpv.pause() else mpv.play()
                            true
                        }
                        Key.DirectionLeft -> {
                            mpv.seekTo((st.positionMs - 5_000L).coerceAtLeast(0L))
                            true
                        }
                        Key.DirectionRight -> {
                            val target = (st.positionMs + 5_000L).let {
                                if (st.durationMs > 0L) it.coerceAtMost(st.durationMs) else it
                            }
                            mpv.seekTo(target)
                            true
                        }
                        else -> false
                    }
                },
        ) {
            Box(
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) {
                SwingPanel(
                    modifier = Modifier.fillMaxSize(),
                    background = Color.Black,
                    factory = {
                        object : Canvas() {
                            override fun addNotify() {
                                super.addNotify()
                                if (engine == null) {
                                    val hwnd = runCatching { Native.getComponentID(this) }.getOrDefault(0L)
                                    if (hwnd != 0L) {
                                        engine = runCatching { MpvPlayerEngine(initialWindowHandle = hwnd) }.getOrNull()
                                    }
                                }
                            }
                        }.apply {
                            background = AwtColor.BLACK
                        }
                    },
                )
            }

            if (playerState != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF14161A))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AppIconButton(
                        onClick = {
                            if (playerState.playing) engine?.pause() else engine?.play()
                        },
                    ) {
                        AppIcon(
                            imageVector = if (playerState.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (playerState.playing) "暂停" else "播放",
                            tint = Color.White,
                        )
                    }
                    val duration = playerState.durationMs.coerceAtLeast(1L).toFloat()
                    Slider(
                        value = playerState.positionMs.coerceIn(0L, duration.toLong()).toFloat(),
                        onValueChange = { pos -> engine?.seekTo(pos.toLong()) },
                        valueRange = 0f..duration,
                        modifier = Modifier.weight(1f),
                    )
                    AppText(
                        text = "${formatDurationMs(playerState.positionMs)} / ${formatDurationMs(playerState.durationMs)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.85f),
                    )
                    if (playerState.status == PlayerEngineStatus.FAILED) {
                        AppText(
                            text = "播放失败",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .appHorizontalScroll(rememberScrollState())
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (danmakuPlugin != null) {
                    AppFilterChip(
                        selected = danmakuEnabled,
                        onClick = { danmakuEnabled = !danmakuEnabled },
                        leadingIcon = { AppIcon(Icons.Outlined.Subtitles, null) },
                        label = { AppText("弹幕 ($danmakuCount)") },
                    )
                }
                request.streams.forEachIndexed { index, mediaStream ->
                    AppFilterChip(
                        selected = index == selectedIndex,
                        onClick = { selectedIndex = index },
                        label = { AppText(mediaStream.title.ifBlank { "线路 ${index + 1}" }) },
                    )
                }
                Spacer(Modifier.weight(1f))
            }
        }
    }
}

private fun formatDurationMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return "%02d:%02d".format(min, sec)
}
