package com.android.purebilibili.feature.settings

import com.android.purebilibili.core.platform.PlatformContext

internal fun donationQrResource(
    context: PlatformContext,
    channel: DonationPaymentChannel = DonationPaymentChannel.WECHAT,
): Int = context.resources.getIdentifier(
    donationQrResourceName(channel),
    "drawable",
    context.packageName,
)
