package com.android.purebilibili.feature.nearby

import android.Manifest
import android.content.Context
import android.content.res.Configuration
import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.Shader
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.ui.transition.BlurRenderEffectCache
import com.android.purebilibili.feature.cast.hasRawLocalNetworkAccess
import java.io.Closeable
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.PrivateKey
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import java.security.spec.ECGenParameterSpec
import java.util.ArrayDeque
import java.util.Calendar
import java.util.Date
import javax.net.ssl.SSLContext
import javax.net.ssl.X509TrustManager
import javax.security.auth.x500.X500Principal
import kotlin.math.roundToInt

internal actual fun localNearbyDeviceModel(): String = Build.MODEL.take(40)

internal actual fun resolveLocalNearbyFormFactor(context: PlatformContext): NearbyDeviceFormFactor {
    val config = context.resources.configuration
    val uiMode = config.uiMode and Configuration.UI_MODE_TYPE_MASK
    return when {
        uiMode == Configuration.UI_MODE_TYPE_TELEVISION -> NearbyDeviceFormFactor.TV
        config.smallestScreenWidthDp >= 600 -> NearbyDeviceFormFactor.TABLET
        else -> NearbyDeviceFormFactor.PHONE
    }
}

internal actual fun needsNearbyLocalNetworkPermission(context: PlatformContext): Boolean =
    Build.VERSION.SDK_INT >= 37 && context.applicationInfo.targetSdkVersion >= 37 &&
        !hasRawLocalNetworkAccess(context)

@Composable
internal actual fun rememberNearbyLocalNetworkPermissionRequester(
    onResult: (Boolean) -> Unit,
): () -> Unit {
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        onResult(granted)
    }
    return {
        launcher.launch(Manifest.permission.ACCESS_LOCAL_NETWORK)
    }
}

@Composable
internal fun rememberNearbyFlightBlurModifier(
    blurFractionProvider: () -> Float,
    maxBlurDp: Dp = 20.dp,
    enabled: Boolean,
    steps: Int = 12,
): Modifier {
    val density = LocalDensity.current
    val effects = remember(density, enabled, maxBlurDp, steps) {
        if (!enabled || Build.VERSION.SDK_INT < Build.VERSION_CODES.S || steps <= 0) {
            emptyList()
        } else {
            val cache = BlurRenderEffectCache()
            val maxPx = with(density) { maxBlurDp.toPx() }
            List<RenderEffect?>(steps + 1) { index ->
                if (index == 0) null else cache.resolve(maxPx * (index.toFloat() / steps.toFloat()))
            }
        }
    }
    return if (effects.isEmpty()) Modifier else Modifier.graphicsLayer {
        val index = (blurFractionProvider().coerceIn(0f, 1f) * steps).roundToInt().coerceIn(0, steps)
        renderEffect = effects[index]
    }
}

internal actual fun Modifier.nearbyBlurEffect(
    maxBlurDp: Dp,
    enabled: Boolean,
    steps: Int,
    blurFractionProvider: () -> Float,
): Modifier {
    if (!enabled || Build.VERSION.SDK_INT < Build.VERSION_CODES.S || steps <= 0) return this
    return this.graphicsLayer {
        val maxPx = maxBlurDp.toPx()
        val index = (blurFractionProvider().coerceIn(0f, 1f) * steps).roundToInt().coerceIn(0, steps)
        if (index > 0) {
            val radius = maxPx * (index.toFloat() / steps.toFloat())
            renderEffect = AndroidRenderEffect.createBlurEffect(radius, radius, Shader.TileMode.CLAMP).asComposeRenderEffect()
        }
    }
}

@Composable
internal actual fun rememberNearbyAmbientBlurEffect(): Any? {
    val density = LocalDensity.current
    return remember(density) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            null
        } else {
            val radiusPx = with(density) { 44.dp.toPx() }
            AndroidRenderEffect.createBlurEffect(
                radiusPx,
                radiusPx,
                Shader.TileMode.DECAL,
            ).asComposeRenderEffect()
        }
    }
}

@Suppress("DEPRECATION")
internal actual class NearbyDiscovery actual constructor(
    context: PlatformContext,
    private val ownPin: String,
    private val name: String,
    private val deviceType: String,
    private val port: Int,
    private val onPeers: (List<NearbyPeer>) -> Unit,
) : Closeable {
    private val manager = context.getSystemService(Context.NSD_SERVICE) as NsdManager
    private val peers = linkedMapOf<String, NearbyPeer>()
    private data class Candidate(val info: NsdServiceInfo, val generation: Long)
    private val queue = ArrayDeque<Candidate>()
    private val generations = mutableMapOf<String, Long>()
    private var nextGeneration = 0L
    private var resolving = false
    @Volatile private var closed = false
    private var registered = false
    private var discovering = false
    private val registration = object : NsdManager.RegistrationListener {
        override fun onServiceRegistered(info: NsdServiceInfo) = Unit
        override fun onRegistrationFailed(info: NsdServiceInfo, error: Int) = Unit
        override fun onServiceUnregistered(info: NsdServiceInfo) = Unit
        override fun onUnregistrationFailed(info: NsdServiceInfo, error: Int) = Unit
    }
    private val discovery = object : NsdManager.DiscoveryListener {
        override fun onDiscoveryStarted(type: String) = Unit
        override fun onDiscoveryStopped(type: String) = Unit
        override fun onStartDiscoveryFailed(type: String, error: Int) = Unit
        override fun onStopDiscoveryFailed(type: String, error: Int) = Unit
        override fun onServiceFound(info: NsdServiceInfo) {
            synchronized(this@NearbyDiscovery) {
                if (closed || !info.serviceType.startsWith(NEARBY_SERVICE.removeSuffix("."))) return
                if (queue.size < 32 && (generations.size < 32 || generations.containsKey(info.serviceName))) {
                    val generation = ++nextGeneration
                    generations[info.serviceName] = generation
                    queue.add(Candidate(info, generation))
                }
                resolveNext()
            }
        }
        override fun onServiceLost(info: NsdServiceInfo) {
            synchronized(this@NearbyDiscovery) {
                peers.remove(info.serviceName)
                generations.remove(info.serviceName)
                queue.removeAll { it.info.serviceName == info.serviceName }
                if (!closed) onPeers(peers.values.toList())
            }
        }
    }

    actual fun start() {
        val info = NsdServiceInfo().apply {
            serviceName = "BiliPai-${ownPin.take(8)}"
            serviceType = NEARBY_SERVICE
            port = this@NearbyDiscovery.port
            setAttribute("pin", ownPin)
            setAttribute("name", name)
            setAttribute("type", deviceType)
        }
        runCatching { manager.registerService(info, NsdManager.PROTOCOL_DNS_SD, registration); registered = true }
        runCatching { manager.discoverServices(NEARBY_SERVICE, NsdManager.PROTOCOL_DNS_SD, discovery); discovering = true }
    }

    @Synchronized private fun resolveNext() {
        if (closed || resolving || queue.isEmpty()) return
        resolving = true
        val candidate = queue.removeFirst()
        val info = candidate.info
        val listener = object : NsdManager.ResolveListener {
            override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) = finish(null)
            override fun onServiceResolved(serviceInfo: NsdServiceInfo) = finish(serviceInfo)
            private fun finish(resolved: NsdServiceInfo?) {
                synchronized(this@NearbyDiscovery) {
                    if (!closed && resolved != null && generations[info.serviceName] == candidate.generation) {
                        val pin = resolved.attributes["pin"]?.toString(Charsets.UTF_8).orEmpty()
                        val host = resolved.host?.hostAddress?.substringBefore('%').orEmpty()
                        if (pin != ownPin && Regex("[a-f0-9]{64}").matches(pin) &&
                            runCatching { requireLocalAddress(host) }.isSuccess && resolved.port in 1024..65535) {
                            val remoteType = NearbyDeviceFormFactor.fromWire(
                                resolved.attributes["type"]?.toString(Charsets.UTF_8),
                            ).wireValue
                            if (peers.size < 32 || peers.containsKey(resolved.serviceName)) {
                                peers[resolved.serviceName] = NearbyPeer(
                                    id = pin.take(32),
                                    name = resolved.attributes["name"]?.toString(Charsets.UTF_8)?.take(40)
                                        ?.takeIf { it.isNotBlank() } ?: "BiliPai 设备",
                                    pin = pin,
                                    host = host,
                                    port = resolved.port,
                                    deviceType = remoteType,
                                )
                            }
                            onPeers(peers.values.toList())
                        }
                    }
                    resolving = false
                    resolveNext()
                }
            }
        }
        try { manager.resolveService(info, listener) }
        catch (_: RuntimeException) { resolving = false; resolveNext() }
    }

    @Synchronized actual override fun close() {
        if (closed) return
        closed = true
        if (discovering) runCatching { manager.stopServiceDiscovery(discovery) }
        if (registered) runCatching { manager.unregisterService(registration) }
        queue.clear()
        generations.clear()
        peers.clear()
    }
}

internal actual class NearbyIdentity actual constructor() {
    private val alias = "bilipai_nearby_identity_v2"
    private val legacyAlias = "bilipai_nearby_identity_v1"
    private val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }

    init {
        if (store.containsAlias(legacyAlias)) {
            runCatching { store.deleteEntry(legacyAlias) }
        }
        if (!store.containsAlias(alias)) {
            val end = Calendar.getInstance().apply { add(Calendar.YEAR, 20) }.time
            KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_EC, "AndroidKeyStore").apply {
                initialize(
                    KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY)
                        .setAlgorithmParameterSpec(ECGenParameterSpec("secp256r1"))
                        .setDigests(
                            KeyProperties.DIGEST_NONE,
                            KeyProperties.DIGEST_SHA256,
                            KeyProperties.DIGEST_SHA384,
                            KeyProperties.DIGEST_SHA512,
                        )
                        .setCertificateSubject(X500Principal("CN=BiliPai Nearby"))
                        .setCertificateNotBefore(Date(0)).setCertificateNotAfter(end).build(),
                )
                generateKeyPair()
            }
        }
    }

    actual val pin: String get() = nearbyPin(store.getCertificate(alias).publicKey.encoded)
    private val keys = NearbyTlsKeyManager(
        identityAlias = alias,
        identityKey = store.getKey(alias, null) as PrivateKey,
        identityChain = arrayOf(store.getCertificate(alias) as X509Certificate),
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
                        val certificate = chain.singleOrNull() ?: throw CertificateException("设备证书不正确")
                        certificate.checkValidity()
                        certificate.verify(certificate.publicKey)
                        if (!acceptPin(nearbyPin(certificate.publicKey.encoded))) {
                            throw CertificateException("设备身份不匹配，请重新配对")
                        }
                    }
                },
            ),
            null,
        )
    }
}
