package com.android.purebilibili.feature.settings

internal enum class DonationPaymentChannel {
    WECHAT,
    ALIPAY,
}

internal fun donationQrResourceName(channel: DonationPaymentChannel = DonationPaymentChannel.WECHAT): String =
    when (channel) {
        DonationPaymentChannel.WECHAT -> "author_qr_wechat"
        DonationPaymentChannel.ALIPAY -> "author_qr_alipay"
    }
