package com.android.purebilibili.feature.plugin

import com.android.purebilibili.data.model.response.SponsorCategory
import com.android.purebilibili.data.model.response.SponsorSegment
import com.android.purebilibili.data.repository.SponsorBlockRepository

internal actual suspend fun fetchSponsorFeedBadgeSegments(
    bvid: String,
    baseUrl: String,
): List<SponsorSegment> = SponsorBlockRepository.getSegments(
    bvid = bvid,
    categories = listOf(SponsorCategory.SPONSOR),
    baseUrl = baseUrl,
)
