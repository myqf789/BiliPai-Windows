package com.android.purebilibili.feature.settings

data class InstalledAppBuildProvenance(
    val versionName: String,
    val commitSha: String,
    val gitRef: String,
    val workflowRunId: String,
    val workflowRunUrl: String,
    val releaseTag: String,
)

expect fun readInstalledAppBuildProvenance(): InstalledAppBuildProvenance
