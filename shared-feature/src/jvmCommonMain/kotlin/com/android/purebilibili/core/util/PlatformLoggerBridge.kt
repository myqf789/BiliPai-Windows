package com.android.purebilibili.core.util

import com.android.purebilibili.core.platform.PlatformContext
import java.io.File

/** Platform bridge for [Logger] logcat emission, sharing, Downloads export, and device diagnostics. */
expect object PlatformLoggerBridge {
    fun log(level: String, tag: String, message: String, throwable: Throwable? = null)
    fun appendRuntimeDiagnostics(context: PlatformContext, out: StringBuilder)
    fun osVersionLabel(): String
    fun deviceModelLabel(): String
    fun systemFingerprint(): String
    fun runtimeDiagnosticLine(context: PlatformContext): String
    fun appTargetApiLabel(context: PlatformContext): String
    fun buildDeviceSummaryLines(context: PlatformContext): List<String>
    fun exportLogFileToDownloads(context: PlatformContext, logFile: File): String?
    fun shareLogFiles(context: PlatformContext, files: List<File>): Boolean
    fun showToast(context: PlatformContext, message: String, isLong: Boolean = false)
}
