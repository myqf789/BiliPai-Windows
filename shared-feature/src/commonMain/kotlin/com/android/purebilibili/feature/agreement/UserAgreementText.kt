package com.android.purebilibili.feature.agreement

/** Key-backed agreement copy so the mandatory first-launch gate follows the selected app language. */
data class UserAgreementSection(
    val titleKey: String,
    val bodyLineKeys: List<String>,
)

const val USER_AGREEMENT_VERSION = 1

object UserAgreementText {
    const val TITLE_KEY: String = "user_agreement_title"

    val SECTIONS: List<UserAgreementSection> = listOf(
        UserAgreementSection(
            titleKey = "user_agreement_section_open_source",
            bodyLineKeys = listOf("user_agreement_open_source_1", "user_agreement_open_source_2"),
        ),
        UserAgreementSection(
            titleKey = "user_agreement_section_privacy",
            bodyLineKeys = listOf(
                "user_agreement_privacy_1",
                "user_agreement_privacy_2",
                "user_agreement_privacy_3",
                "user_agreement_privacy_4",
                "user_agreement_privacy_5",
                "user_agreement_privacy_6",
            ),
        ),
        UserAgreementSection(
            titleKey = "user_agreement_section_account_risk",
            bodyLineKeys = listOf(
                "user_agreement_account_risk_1",
                "user_agreement_account_risk_2",
                "user_agreement_account_risk_3",
            ),
        ),
        UserAgreementSection(
            titleKey = "user_agreement_section_user_responsibility",
            bodyLineKeys = listOf(
                "user_agreement_user_responsibility_1",
                "user_agreement_user_responsibility_2",
                "user_agreement_user_responsibility_3",
            ),
        ),
        UserAgreementSection(
            titleKey = "user_agreement_section_changes",
            bodyLineKeys = listOf("user_agreement_changes_1"),
        ),
    )
}
