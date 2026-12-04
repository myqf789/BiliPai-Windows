package com.android.purebilibili.feature.nearby

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.InetAddress
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom

internal const val NEARBY_SERVICE = "_bilipai._tcp."
internal const val NEARBY_PORT = 39327
internal const val NEARBY_PROTOCOL_VERSION = 3
internal const val NEARBY_MAX_FRAME_BYTES = 32_768

internal val nearbyJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }

internal fun NearbyQueueItem.validate() {
    require(title.length <= 120 && owner.length <= 48 && cover.length <= 1024 && duration >= 0L)
    require(cover.isBlank() || URI(cover).let {
        it.scheme == "https" && it.userInfo == null &&
            it.port == -1 && (it.host == "hdslb.com" || it.host?.endsWith(".hdslb.com") == true)
    })
    if (isBangumi) {
        require(seasonId > 0L && epId > 0L)
        require(bvid.isBlank() || Regex("BV[0-9A-Za-z]{10}", RegexOption.IGNORE_CASE).matches(bvid))
        require(cid >= 0L)
    } else {
        require(Regex("BV[0-9A-Za-z]{10}", RegexOption.IGNORE_CASE).matches(bvid))
        require(cid >= 0L)
    }
}

internal fun NearbyQueueContext.validate() {
    require(items.size in 1..NEARBY_MAX_QUEUE_ITEMS)
    require(currentIndex in items.indices)
    require(playMode.length <= 24 && externalSource.length <= 24)
    items.forEach { it.validate() }
}

internal fun NearbyVideo.validate() {
    require(title.length <= 200 && cover.length <= 1024 && uname.length <= 64)
    require(qualityId in 0..100_000 && qualityLabel.length <= 24)
    require(audioQualityId in 0..100_000 && audioQualityLabel.length <= 24)
    require(audioLang.length <= 16 && audioLangLabel.length <= 24)
    require(cover.isBlank() || URI(cover).let {
        it.scheme == "https" && it.userInfo == null &&
            it.port == -1 && (it.host == "hdslb.com" || it.host?.endsWith(".hdslb.com") == true)
    })
    when (mediaType) {
        NEARBY_MEDIA_VIDEO -> {
            require(Regex("BV[0-9A-Za-z]{10}", RegexOption.IGNORE_CASE).matches(bvid))
            require(cid > 0 && positionMs in 0..604_800_000L)
            require(speed.isFinite() && speed in 0.25f..4f)
        }
        NEARBY_MEDIA_BANGUMI -> {
            require(seasonId > 0L && epId > 0L && positionMs in 0..604_800_000L)
            require(speed.isFinite() && speed in 0.25f..4f)
            require(bvid.isBlank() || Regex("BV[0-9A-Za-z]{10}", RegexOption.IGNORE_CASE).matches(bvid))
            require(cid >= 0L)
        }
        NEARBY_MEDIA_LIVE -> {
            require(roomId > 0L)
            require(positionMs in 0..604_800_000L)
            require(speed.isFinite() && speed in 0.25f..4f)
        }
        else -> throw IllegalArgumentException("不支持的接力内容类型")
    }
    queue?.validate()
}

@Serializable
internal data class NearbyMessage(
    val version: Int = NEARBY_PROTOCOL_VERSION,
    val requestId: String = "",
    val replyTo: String = "",
    val transferId: String = "",
    val kind: String,
    val id: String,
    val name: String = "",
    val deviceType: String = NEARBY_DEVICE_PHONE,
    val token: String = "",
    val video: NearbyVideo? = null,
    val peer: NearbyPeer? = null,
    val accepted: Boolean = false,
)

internal data class NearbyPairCode(val peer: NearbyPeer, val token: String) {
    fun encode(): String {
        val params = listOf(
            "host" to peer.host,
            "port" to peer.port.toString(),
            "id" to peer.id,
            "name" to peer.name,
            "type" to peer.formFactor.wireValue,
            "pin" to peer.pin,
            "token" to token,
        ).joinToString("&") { (k, v) ->
            "${URLEncoder.encode(k, "UTF-8")}=${URLEncoder.encode(v, "UTF-8")}"
        }
        return "bilipai-pair://v1?$params"
    }

    companion object {
        fun decode(text: String): NearbyPairCode {
            require(text.length in 1..2048) { "配对码格式不正确" }
            val uri = URI(text.trim())
            require(uri.scheme == "bilipai-pair" && uri.host == "v1") { "不是 BiliPai 配对码" }
            val query = parseQueryParams(uri.rawQuery.orEmpty())
            val host = query["host"].orEmpty()
            requireLocalAddress(host)
            val port = query["port"]?.toIntOrNull() ?: 0
            require(port in 1024..65535) { "连接端口不正确" }
            val pin = query["pin"].orEmpty()
            val token = query["token"].orEmpty()
            val id = query["id"].orEmpty()
            val type = NearbyDeviceFormFactor.fromWire(query["type"]).wireValue
            require(Regex("[a-f0-9]{64}").matches(pin) && Regex("[a-f0-9]{32}").matches(token))
            require(id == pin.take(32))
            return NearbyPairCode(
                NearbyPeer(
                    id = id,
                    name = query["name"].orEmpty().take(40),
                    pin = pin,
                    host = host,
                    port = port,
                    deviceType = type,
                ),
                token,
            )
        }

        private fun parseQueryParams(rawQuery: String): Map<String, String> {
            if (rawQuery.isBlank()) return emptyMap()
            return rawQuery.split('&')
                .mapNotNull { entry ->
                    val eq = entry.indexOf('=')
                    if (eq <= 0) return@mapNotNull null
                    val key = URLDecoder.decode(entry.substring(0, eq), "UTF-8")
                    val value = URLDecoder.decode(entry.substring(eq + 1), "UTF-8")
                    key to value
                }
                .toMap()
        }
    }
}

/** 仅接受 IP 字面量，禁止由收到的配对码触发任意域名解析或公网连接。 */
internal fun requireLocalAddress(host: String) {
    require(host.length in 3..64 && host.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' || it in ".:" })
    require(host.contains(':') || (host.split('.').size == 4 &&
        host.split('.').all { part -> part.toIntOrNull()?.let { it in 0..255 } == true }))
    val address = InetAddress.getByName(host)
    require(!address.isAnyLocalAddress && !address.isMulticastAddress &&
        (address.isSiteLocalAddress || address.isLoopbackAddress || address.isLinkLocalAddress ||
            (address.address.size == 16 && (address.address[0].toInt() and 0xfe) == 0xfc)))
}

internal fun ByteArray.nearbyHex(): String = joinToString("") { "%02x".format(it.toInt() and 255) }
internal fun nearbyToken(): String = ByteArray(16).also { SecureRandom().nextBytes(it) }.nearbyHex()
internal fun nearbyPin(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes).nearbyHex()

internal fun normalizeNearbyCover(cover: String): String = runCatching {
    val normalized = when {
        cover.startsWith("//") -> "https:$cover"
        cover.startsWith("http://") -> "https://" + cover.removePrefix("http://")
        else -> cover
    }
    val uri = URI(normalized)
    normalized.takeIf { it.length <= 1024 && uri.scheme == "https" && uri.userInfo == null &&
        uri.port == -1 && (uri.host == "hdslb.com" || uri.host?.endsWith(".hdslb.com") == true) }.orEmpty()
}.getOrDefault("")

internal fun DataInputStream.readNearby(): NearbyMessage {
    val size = readInt()
    require(size in 1..NEARBY_MAX_FRAME_BYTES) { "接力消息过大" }
    val bytes = ByteArray(size).also(::readFully)
    return nearbyJson.decodeFromString<NearbyMessage>(bytes.toString(Charsets.UTF_8)).also {
        if (it.version != NEARBY_PROTOCOL_VERSION) {
            throw NearbyConnectionFailure("两端设备接力协议不兼容，请使用相同版本")
        }
        require(it.requestId.length <= 32 && it.replyTo.length <= 32 &&
            it.transferId.length <= 32 && it.id.length in 1..64 && it.name.length <= 40 &&
            it.deviceType.length <= 16 && it.token.length <= 64)
    }
}

internal fun DataOutputStream.writeNearby(message: NearbyMessage) {
    val bytes = nearbyJson.encodeToString(NearbyMessage.serializer(), message).toByteArray(Charsets.UTF_8)
    require(bytes.size <= NEARBY_MAX_FRAME_BYTES)
    writeInt(bytes.size)
    write(bytes)
    flush()
}
