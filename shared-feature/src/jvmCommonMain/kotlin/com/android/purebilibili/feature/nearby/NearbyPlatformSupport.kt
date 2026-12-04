package com.android.purebilibili.feature.nearby

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.android.purebilibili.core.platform.PlatformContext
import java.io.Closeable
import javax.net.ssl.SSLContext

internal expect fun localNearbyDeviceModel(): String

internal expect fun resolveLocalNearbyFormFactor(context: PlatformContext): NearbyDeviceFormFactor

internal expect fun needsNearbyLocalNetworkPermission(context: PlatformContext): Boolean

@Composable
internal expect fun rememberNearbyLocalNetworkPermissionRequester(
    onResult: (Boolean) -> Unit,
): () -> Unit

internal expect fun Modifier.nearbyBlurEffect(
    maxBlurDp: androidx.compose.ui.unit.Dp,
    enabled: Boolean,
    steps: Int,
    blurFractionProvider: () -> Float,
): Modifier

@Composable
internal expect fun rememberNearbyAmbientBlurEffect(): Any?

/** 发现仅提供候选地址；连接时仍须验证已配对的 TLS 身份。 */
internal expect class NearbyDiscovery(
    context: PlatformContext,
    ownPin: String,
    name: String,
    deviceType: String,
    port: Int,
    onPeers: (List<NearbyPeer>) -> Unit,
) : Closeable {
    fun start()
    override fun close()
}

/** 私钥不可导出；每个安装独立生成身份，不包含共享密钥或登录凭据。 */
internal expect class NearbyIdentity() {
    val pin: String
    fun tls(acceptPin: (String) -> Boolean): SSLContext
}
