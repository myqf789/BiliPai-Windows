package com.android.purebilibili.feature.live

import com.android.purebilibili.core.network.socket.DanmakuProtocol
import com.android.purebilibili.core.network.socket.LiveDanmakuClient
import com.android.purebilibili.core.platform.AppPaths
import com.android.purebilibili.core.platform.AppRuntimeContext
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.player.BiliPlayerEngine
import com.android.purebilibili.danmaku.engine.DanmakuItem
import com.android.purebilibili.danmaku.engine.DanmakuStyleConfig
import com.android.purebilibili.danmaku.engine.LiveAssDanmakuBuffer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import java.nio.file.Path
import java.nio.file.Paths
import java.util.concurrent.atomic.AtomicLong

/**
 * Bridges [LiveDanmakuClient] Brotli real-time packets into [LiveAssDanmakuBuffer] and flushes
 * incremental ASS tracks into [BiliPlayerEngine] (`libmpv` / `libass`) on Desktop.
 */
class LiveAssDanmakuStreamBridge(
    context: PlatformContext = AppRuntimeContext.require(),
    private val playerEngine: BiliPlayerEngine? = null,
    cacheDir: Path = Paths.get(AppPaths.cacheDir(context, "danmaku")),
    private val assFileName: String = "live_stream_danmaku.ass",
    initialStyle: DanmakuStyleConfig = DanmakuStyleConfig(),
    private val flushToFile: Boolean = true,
) {
    val buffer = LiveAssDanmakuBuffer(
        cacheDir = cacheDir,
        initialConfig = initialStyle,
    )
    private val sequence = AtomicLong(1L)

    fun observePackets(
        scope: CoroutineScope,
        packets: Flow<DanmakuProtocol.Packet>,
        positionMsProvider: () -> Long = { playerEngine?.state?.value?.positionMs ?: 0L },
    ): Job = scope.launch {
        packets.collect { packet ->
            ingestPacket(packet, currentPositionMs = positionMsProvider())
        }
    }

    fun observeClient(
        scope: CoroutineScope,
        client: LiveDanmakuClient,
        positionMsProvider: () -> Long = { playerEngine?.state?.value?.positionMs ?: 0L },
    ): Job = observePackets(scope, client.messageFlow, positionMsProvider)

    fun ingestPacket(
        packet: DanmakuProtocol.Packet,
        currentPositionMs: Long = playerEngine?.state?.value?.positionMs ?: 0L,
    ): DanmakuItem? {
        val item = LiveDanmakuAssPacketMapper.toDanmakuItem(
            packet = packet,
            showAtTimeMs = currentPositionMs.coerceAtLeast(0L),
            sequenceId = sequence.getAndIncrement(),
        ) ?: return null
        buffer.appendImmediate(item, currentPositionMs = currentPositionMs, overrideShowAtTime = true)
        if (flushToFile) {
            val path = buffer.flushToFile(assFileName).toAbsolutePath().normalize().toString()
            if (playerEngine != null) {
                if (playerEngine.state.value.danmakuAssTrackPath == path) {
                    playerEngine.reloadDanmakuAssTrack()
                } else {
                    playerEngine.setDanmakuAssTrack(path)
                }
            }
        }
        return item
    }
}
