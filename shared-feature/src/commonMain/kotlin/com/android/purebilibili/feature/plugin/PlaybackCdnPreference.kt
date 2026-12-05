package com.android.purebilibili.feature.plugin

enum class PlaybackCdnPreference(
    val storageValue: String,
    val displayName: String,
    val host: String? = null,
) {
    AUTO("auto", "自动优选"),
    BASE_URL("base_url", "基础URL"),
    BACKUP_URL("backup_url", "备用URL"),
    ALI("ali", "ali（阿里云）", "upos-sz-mirrorali.bilivideo.com"),
    ALIB("alib", "alib（阿里云）", "upos-sz-mirroralib.bilivideo.com"),
    ALIO1("alio1", "alio1（阿里云）", "upos-sz-mirroralio1.bilivideo.com"),
    COS("cos", "cos（腾讯云）", "upos-sz-mirrorcos.bilivideo.com"),
    COSB("cosb", "cosb（腾讯云，VOD加速类型）", "upos-sz-mirrorcosb.bilivideo.com"),
    COSO1("coso1", "coso1（腾讯云）", "upos-sz-mirrorcoso1.bilivideo.com"),
    HW("hw", "hw（华为云，融合CDN）", "upos-sz-mirrorhw.bilivideo.com"),
    HWB("hwb", "hwb（华为云，融合CDN）", "upos-sz-mirrorhwb.bilivideo.com"),
    HWO1("hwo1", "hwo1（华为云，融合CDN）", "upos-sz-mirrorhwo1.bilivideo.com"),
    HW_08C("08c", "08c（华为云，融合CDN）", "upos-sz-mirror08c.bilivideo.com"),
    HW_08H("08h", "08h（华为云，融合CDN）", "upos-sz-mirror08h.bilivideo.com"),
    HW_08CT("08ct", "08ct（华为云，融合CDN）", "upos-sz-mirror08ct.bilivideo.com"),
    TF_HW("tf_hw", "tf_hw（华为云）", "upos-tf-all-hw.bilivideo.com"),
    TF_TX("tf_tx", "tf_tx（腾讯云）", "upos-tf-all-tx.bilivideo.com"),
    AKAMAI("akamai", "Akamai 海外（原始地址）", "upos-hz-mirrorakam.akamaized.net"),
    ALIOV("aliov", "aliov（阿里云海外）", "upos-sz-mirroraliov.bilivideo.com"),
    COSOV("cosov", "cosov（腾讯云海外）", "upos-sz-mirrorcosov.bilivideo.com"),
    HWOV("hwov", "hwov（华为云海外）", "upos-sz-mirrorhwov.bilivideo.com"),
    HK_BCACHE("hk_bcache", "hk_bcache（Bilibili海外）", "cn-hk-eq-bcache-01.bilivideo.com");

    companion object {
        val DEFAULT = AUTO

        fun fromStorageValue(value: String?): PlaybackCdnPreference =
            entries.firstOrNull { it.storageValue == value } ?: DEFAULT
    }
}
