package com.android.purebilibili.feature.settings

import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.feature.settings.share.SettingsShareDeviceDebugInfo
import java.io.File

internal expect fun readPlatformTargetBytes(context: PlatformContext, target: String): ByteArray?

internal expect fun writePlatformTargetBytes(context: PlatformContext, target: String, bytes: ByteArray)

internal expect fun writeAtomicFileBytes(file: File, bytes: ByteArray)

internal expect fun readAppAssetText(context: PlatformContext, assetName: String): String?

internal expect suspend fun calculateInstalledBinarySha256(context: PlatformContext): String?

internal expect fun isExistingAppInstallation(context: PlatformContext): Boolean

internal expect fun capturePlatformSettingsDebugInfo(
    context: PlatformContext,
    rawSettings: Map<String, kotlinx.serialization.json.JsonElement>,
): SettingsShareDeviceDebugInfo

internal expect suspend fun saveDonationQrToGallery(
    context: PlatformContext,
    channel: DonationPaymentChannel,
): Boolean
