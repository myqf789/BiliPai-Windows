package com.android.purebilibili.feature.settings

import androidx.annotation.DrawableRes
import com.android.purebilibili.R

@DrawableRes
internal fun donationQrResource(channel: DonationPaymentChannel = DonationPaymentChannel.WECHAT): Int =
    when (channel) {
        DonationPaymentChannel.WECHAT -> R.drawable.author_qr_wechat
        DonationPaymentChannel.ALIPAY -> R.drawable.author_qr_alipay
    }
