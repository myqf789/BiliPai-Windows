package com.android.purebilibili.feature.video.viewmodel

import com.android.purebilibili.data.model.response.SponsorCategory

data class SponsorSkipUiState(
    val visible: Boolean = false,
    val segmentId: String? = null,
    val skipToMs: Long = 0L,
    val label: String? = null,
)

enum class SponsorContributionPhase {
    HIDDEN,
    READY,
    MARKING,
    REVIEW,
    SUBMITTING,
    SUCCESS,
}

data class SponsorContributionUiState(
    val phase: SponsorContributionPhase = SponsorContributionPhase.HIDDEN,
    val startMs: Long? = null,
    val endMs: Long? = null,
    val category: String = SponsorCategory.SPONSOR,
    val actionType: String = "skip",
    val serverBaseUrl: String = "",
    val message: String? = null,
) {
    val showsMarkAction: Boolean
        get() = phase == SponsorContributionPhase.READY || phase == SponsorContributionPhase.MARKING

    val showsReview: Boolean
        get() = phase == SponsorContributionPhase.REVIEW ||
            phase == SponsorContributionPhase.SUBMITTING ||
            phase == SponsorContributionPhase.SUCCESS
}
