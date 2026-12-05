package com.android.purebilibili.feature.nearby

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import com.android.purebilibili.core.platform.AppPaths
import com.android.purebilibili.core.platform.AppRuntimeContext
import com.android.purebilibili.core.platform.PlatformContext
import kotlinx.serialization.Serializable
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.Closeable
import java.io.File
import java.math.BigInteger
import java.net.DatagramPacket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.MulticastSocket
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.PrivateKey
import java.security.SecureRandom
import java.security.Signature
import java.security.cert.CertificateException
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.security.spec.ECGenParameterSpec
import java.security.spec.PKCS8EncodedKeySpec
import java.util.Base64
import javax.net.ssl.SSLContext
import javax.net.ssl.X509TrustManager
import kotlin.concurrent.thread

internal actual fun localNearbyDeviceModel(): String =
    runCatching { InetAddress.getLocalHost().hostName }.getOrNull()?.takeIf { it.isNotBlank() }?.take(40) ?: "Windows PC"

internal actual fun resolveLocalNearbyFormFactor(context: PlatformContext): NearbyDeviceFormFactor =
    NearbyDeviceFormFactor.TABLET

internal actual fun needsNearbyLocalNetworkPermission(context: PlatformContext): Boolean = false

@Composable
internal actual fun rememberNearbyLocalNetworkPermissionRequester(
    onResult: (Boolean) -> Unit,
): () -> Unit = { onResult(true) }

internal actual fun Modifier.nearbyBlurEffect(
    maxBlurDp: Dp,
    enabled: Boolean,
    steps: Int,
    blurFractionProvider: () -> Float,
): Modifier = this

@Composable
internal actual fun rememberNearbyAmbientBlurEffect(): Any? = null

@Serializable
private data class NearbyUdpBeacon(
    val pin: String,
    val name: String,
    val type: String,
    val port: Int,
)

/** 桌面端基于局域网 UDP 组播信标发现邻近设备；连接阶段仍强制校验证书 PIN。 */
internal actual class NearbyDiscovery actual constructor(
    context: PlatformContext,
    private val ownPin: String,
    private val name: String,
    private val deviceType: String,
    private val port: Int,
    private val onPeers: (List<NearbyPeer>) -> Unit,
) : Closeable {
    private val groupHost = "239.255.77.77"
    private val groupPort = 39471
    @Volatile private var closed = false
    private val peers = linkedMapOf<String, NearbyPeer>()
    private val lastSeenMs = mutableMapOf<String, Long>()
    private var socket: MulticastSocket? = null

    actual fun start() {
        runCatching {
            val s = MulticastSocket(groupPort).apply {
                reuseAddress = true
                soTimeout = 1500
                joinGroup(InetAddress.getByName(groupHost))
            }
            socket = s
            val beaconBytes = nearbyJson.encodeToString(
                NearbyUdpBeacon.serializer(),
                NearbyUdpBeacon(pin = ownPin, name = name, type = deviceType, port = port),
            ).encodeToByteArray()

            thread(isDaemon = true, name = "NearbyDiscovery-Broadcast") {
                val groupAddr = InetAddress.getByName(groupHost)
                while (!closed) {
                    runCatching {
                        s.send(DatagramPacket(beaconBytes, beaconBytes.size, groupAddr, groupPort))
                    }
                    runCatching { Thread.sleep(2500L) }
                }
            }
            thread(isDaemon = true, name = "NearbyDiscovery-Listen") {
                val buf = ByteArray(2048)
                while (!closed) {
                    val packet = DatagramPacket(buf, buf.size)
                    val ok = runCatching { s.receive(packet); true }.getOrDefault(false)
                    if (!ok || closed) continue
                    val raw = packet.data.copyOfRange(0, packet.length).decodeToString()
                    val beacon = runCatching { nearbyJson.decodeFromString(NearbyUdpBeacon.serializer(), raw) }.getOrNull()
                        ?: continue
                    val host = packet.address?.hostAddress?.substringBefore('%').orEmpty()
                    if (beacon.pin != ownPin && Regex("[a-f0-9]{64}").matches(beacon.pin) &&
                        runCatching { requireLocalAddress(host) }.isSuccess && beacon.port in 1024..65535
                    ) {
                        synchronized(this) {
                            if (closed) return@synchronized
                            lastSeenMs[beacon.pin] = System.currentTimeMillis()
                            peers[beacon.pin] = NearbyPeer(
                                id = beacon.pin.take(32),
                                name = beacon.name.take(40).ifBlank { "BiliPai 设备" },
                                pin = beacon.pin,
                                host = host,
                                port = beacon.port,
                                deviceType = NearbyDeviceFormFactor.fromWire(beacon.type).wireValue,
                            )
                            val cutoff = System.currentTimeMillis() - 12_000L
                            val expired = lastSeenMs.filterValues { it < cutoff }.keys.toList()
                            expired.forEach {
                                lastSeenMs.remove(it)
                                peers.remove(it)
                            }
                            onPeers(peers.values.toList())
                        }
                    }
                }
            }
        }
    }

    actual override fun close() {
        if (closed) return
        closed = true
        runCatching { socket?.close() }
        socket = null
        synchronized(this) {
            peers.clear()
            lastSeenMs.clear()
        }
    }
}

/** 桌面端使用自签名 EC (secp256r1) X.509 身份并持久化到应用配置目录，兼容 TLS 双向 PIN 校验。 */
internal actual class NearbyIdentity actual constructor() {
    private val keyFile = File(AppPaths.configFile(AppRuntimeContext.require(), "nearby_ec_identity.dat"))
    private val keyPair: KeyPair
    private val certificate: X509Certificate

    init {
        val loaded = loadPersisted()
        if (loaded != null) {
            keyPair = loaded.first
            certificate = loaded.second
        } else {
            val gen = KeyPairGenerator.getInstance("EC").apply {
                initialize(ECGenParameterSpec("secp256r1"), SecureRandom())
            }.generateKeyPair()
            val cert = generateSelfSignedX509(gen)
            keyPair = gen
            certificate = cert
            persist(gen.private, cert)
        }
    }

    actual val pin: String get() = nearbyPin(certificate.publicKey.encoded)

    private val keys = NearbyTlsKeyManager(
        identityAlias = "bilipai_nearby_desktop",
        identityKey = keyPair.private,
        identityChain = arrayOf(certificate),
    )

    actual fun tls(acceptPin: (String) -> Boolean): SSLContext = SSLContext.getInstance("TLS").apply {
        init(
            arrayOf(keys),
            arrayOf(
                object : X509TrustManager {
                    override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
                    override fun checkClientTrusted(chain: Array<out X509Certificate>, authType: String) = verify(chain)
                    override fun checkServerTrusted(chain: Array<out X509Certificate>, authType: String) = verify(chain)
                    private fun verify(chain: Array<out X509Certificate>) {
                        val cert = chain.singleOrNull() ?: throw CertificateException("设备证书不正确")
                        cert.checkValidity()
                        cert.verify(cert.publicKey)
                        if (!acceptPin(nearbyPin(cert.publicKey.encoded))) {
                            throw CertificateException("设备身份不匹配，请重新配对")
                        }
                    }
                },
            ),
            null,
        )
    }

    private fun loadPersisted(): Pair<KeyPair, X509Certificate>? = runCatching {
        if (!keyFile.isFile) return@runCatching null
        val lines = keyFile.readLines()
        if (lines.size < 2) return@runCatching null
        val privBytes = Base64.getDecoder().decode(lines[0].trim())
        val certBytes = Base64.getDecoder().decode(lines[1].trim())
        val priv = KeyFactory.getInstance("EC").generatePrivate(PKCS8EncodedKeySpec(privBytes))
        val cert = CertificateFactory.getInstance("X.509")
            .generateCertificate(ByteArrayInputStream(certBytes)) as X509Certificate
        cert.checkValidity()
        KeyPair(cert.publicKey, priv) to cert
    }.getOrNull()

    private fun persist(privateKey: PrivateKey, cert: X509Certificate) {
        runCatching {
            keyFile.parentFile?.mkdirs()
            val p = Base64.getEncoder().encodeToString(privateKey.encoded)
            val c = Base64.getEncoder().encodeToString(cert.encoded)
            keyFile.writeText("$p\n$c\n")
        }
    }
}

private fun generateSelfSignedX509(keyPair: KeyPair): X509Certificate {
    // 最小化 ASN.1 DER X.509 v3 证书（secp256r1 + SHA256withECDSA）
    val oidSha256WithEcdsa = derOid(byteArrayOf(0x2A, 0x86.toByte(), 0x48, 0xCE.toByte(), 0x3D, 0x04, 0x03, 0x02))
    val algId = derSeq(oidSha256WithEcdsa)
    val cnOid = derOid(byteArrayOf(0x55, 0x04, 0x03))
    val name = derSeq(derSet(derSeq(cnOid, derUtf8("BiliPai Nearby"))))
    val validity = derSeq(
        derGeneralizedTime("19700101000000Z"),
        derGeneralizedTime("20991231235959Z"),
    )
    val version = derTagged(0, derInt(BigInteger.valueOf(2)))
    val serial = derInt(BigInteger(63, SecureRandom()).abs().add(BigInteger.ONE))
    val spki = keyPair.public.encoded
    val tbs = derSeq(version, serial, algId, name, validity, name, spki)

    val sig = Signature.getInstance("SHA256withECDSA").run {
        initSign(keyPair.private)
        update(tbs)
        sign()
    }
    val certBytes = derSeq(tbs, algId, derBitString(sig))
    return CertificateFactory.getInstance("X.509")
        .generateCertificate(ByteArrayInputStream(certBytes)) as X509Certificate
}

private fun derTag(tag: Int, content: ByteArray): ByteArray {
    val out = ByteArrayOutputStream()
    out.write(tag)
    val len = content.size
    when {
        len < 128 -> out.write(len)
        len < 256 -> {
            out.write(0x81)
            out.write(len)
        }
        else -> {
            out.write(0x82)
            out.write(len ushr 8)
            out.write(len and 0xFF)
        }
    }
    out.write(content)
    return out.toByteArray()
}

private fun derSeq(vararg items: ByteArray): ByteArray {
    val out = ByteArrayOutputStream()
    items.forEach { out.write(it) }
    return derTag(0x30, out.toByteArray())
}

private fun derSet(vararg items: ByteArray): ByteArray {
    val out = ByteArrayOutputStream()
    items.forEach { out.write(it) }
    return derTag(0x31, out.toByteArray())
}

private fun derTagged(num: Int, inner: ByteArray): ByteArray = derTag(0xA0 or num, inner)
private fun derOid(bytes: ByteArray): ByteArray = derTag(0x06, bytes)
private fun derInt(v: BigInteger): ByteArray = derTag(0x02, v.toByteArray())
private fun derUtf8(s: String): ByteArray = derTag(0x0C, s.encodeToByteArray())
private fun derGeneralizedTime(s: String): ByteArray = derTag(0x18, s.encodeToByteArray())
private fun derBitString(bytes: ByteArray): ByteArray = derTag(0x03, byteArrayOf(0) + bytes)
