package com.android.purebilibili.feature.settings

import com.android.purebilibili.core.bridge.CoreFeatureRuntime

actual fun readInstalledAppBuildProvenance(): InstalledAppBuildProvenance {
    return InstalledAppBuildProvenance(
        versionName = CoreFeatureRuntime.versionName,
        commitSha = CoreFeatureRuntime.buildCommitSha,
        gitRef = "",
        workflowRunId = "",
        workflowRunUrl = "",
        releaseTag = "",
    )
}
