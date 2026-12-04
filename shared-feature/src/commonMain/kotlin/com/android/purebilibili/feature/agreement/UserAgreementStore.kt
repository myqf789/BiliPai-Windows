package com.android.purebilibili.feature.agreement

import com.android.purebilibili.core.platform.KeyValueStoreFactory
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.edit

/** Gate persistence: an install may proceed only after agreeing to the current version. */
object UserAgreementStore {
    private const val PREFS_NAME = "user_agreement"
    private const val KEY_ACCEPTED_VERSION = "accepted_version"

    fun isAccepted(context: PlatformContext): Boolean = acceptedVersion(context) >= USER_AGREEMENT_VERSION

    fun acceptedVersion(context: PlatformContext): Int =
        KeyValueStoreFactory.open(context, PREFS_NAME).getInt(KEY_ACCEPTED_VERSION, 0)

    fun accept(context: PlatformContext) {
        KeyValueStoreFactory.open(context, PREFS_NAME).edit {
            putInt(KEY_ACCEPTED_VERSION, USER_AGREEMENT_VERSION)
        }
    }

    fun revokeForTesting(context: PlatformContext) {
        KeyValueStoreFactory.open(context, PREFS_NAME).edit {
            remove(KEY_ACCEPTED_VERSION)
        }
    }
}
