package com.android.purebilibili.feature.settings

import com.android.purebilibili.core.bridge.CoreFeatureRuntime

actual fun readInstalledAppBuildProvenance(): InstalledAppBuildProvenance {
    return InstalledAppBuildProvenance(
        versionName = buildConfigField("VERSION_NAME", CoreFeatureRuntime.versionName),
        commitSha = buildConfigField("BUILD_COMMIT_SHA", CoreFeatureRuntime.buildCommitSha),
        gitRef = buildConfigField("BUILD_GIT_REF"),
        workflowRunId = buildConfigField("BUILD_WORKFLOW_RUN_ID"),
        workflowRunUrl = buildConfigField("BUILD_WORKFLOW_RUN_URL"),
        releaseTag = buildConfigField("BUILD_RELEASE_TAG"),
    )
}

private fun buildConfigField(name: String, fallback: String = ""): String = runCatching {
    Class.forName("com.android.purebilibili.BuildConfig").getField(name).get(null) as? String
}.getOrNull() ?: fallback
