package com.android.purebilibili.feature.live

import com.android.purebilibili.core.network.socket.DanmakuProtocol
import com.android.purebilibili.danmaku.engine.DANMAKU_LAYER_SCROLL
import com.android.purebilibili.danmaku.engine.DanmakuItem
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

/**
 * Pure Kotlin parser converting decoded Bilibili live socket [DanmakuProtocol.Packet] payloads
 * (including Brotli-decompressed `DANMU_MSG` frames) into [DanmakuItem]s for `:danmaku-engine`.
 */
object LiveDanmakuAssPacketMapper {
    private val json = Json { ignoreUnknownKeys = true }

    fun toDanmakuItem(
        packet: DanmakuProtocol.Packet,
        showAtTimeMs: Long = 0L,
        sequenceId: Long = 0L,
    ): DanmakuItem? {
        if (packet.operation != DanmakuProtocol.OP_MESSAGE) return null
        val textBody = packet.body.decodeToString()
        if (textBody.isBlank()) return null
        val root = runCatching { json.parseToJsonElement(textBody).jsonObject }.getOrNull() ?: return null
        val cmd = root["cmd"]?.jsonPrimitive?.content.orEmpty()
        if (!cmd.startsWith("DANMU_MSG")) return null

        val info = root["info"]?.jsonArray ?: return null
        val text = info.getOrNull(1)?.jsonPrimitive?.content?.trim().orEmpty()
        if (text.isEmpty()) return null

        val meta = runCatching { info.getOrNull(0)?.jsonArray }.getOrNull()
        val rawColor = meta?.getOrNull(3)?.jsonPrimitive?.intOrNull ?: 0xFFFFFF
        val userArray = runCatching { info.getOrNull(2)?.jsonArray }.getOrNull()
        val uid = userArray?.getOrNull(0)?.jsonPrimitive?.longOrNull ?: 0L
        val dmid = meta?.getOrNull(4)?.jsonPrimitive?.longOrNull ?: sequenceId

        return DanmakuItem().apply {
            this.danmakuId = dmid
            this.showAtTime = showAtTimeMs.coerceAtLeast(0L)
            this.text = text
            this.textColor = rawColor and 0xFFFFFF
            this.layerType = DANMAKU_LAYER_SCROLL
            this.userHash = if (uid > 0L) uid.toString() else ""
        }
    }
}
