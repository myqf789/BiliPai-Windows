package com.android.purebilibili.feature.following

import com.android.purebilibili.core.platform.formatEpochSeconds
import com.android.purebilibili.core.ui.OfficialVerifyBadgeSpec
import com.android.purebilibili.core.ui.OfficialVerifyBadgeTone
import com.android.purebilibili.core.ui.resolveOfficialVerifyBadge
import com.android.purebilibili.data.model.response.OfficialVerify

typealias FollowingOfficialVerifyBadgeTone = OfficialVerifyBadgeTone
typealias FollowingOfficialVerifyBadge = OfficialVerifyBadgeSpec

internal fun resolveFollowingOfficialVerifyBadge(
    officialVerify: OfficialVerify
): FollowingOfficialVerifyBadge? {
    return resolveOfficialVerifyBadge(
        type = officialVerify.type,
        desc = officialVerify.desc
    )
}

internal fun formatFollowingSinceLabel(
    mtimeSeconds: Long,
): String {
    if (mtimeSeconds <= 0L) return ""
    return "关注于 ${formatEpochSeconds(mtimeSeconds, "yyyy-MM-dd")}"
}
