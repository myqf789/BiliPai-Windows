package com.android.purebilibili.core.util

import com.android.purebilibili.core.bridge.DiagnosticExportHooks
import com.android.purebilibili.core.platform.AppPaths
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.PlatformShareBridge
import com.android.purebilibili.core.platform.PlatformToastBridge
import java.io.File
import java.util.Locale

actual object PlatformLoggerBridge {
    actual fun log(level: String, tag: String, message: String, throwable: Throwable?) {
        val line = "[$level/$tag] $message"
        if (level == "E" || level == "W") {
            System.err.println(line)
        } else {
            println(line)
        }
        throwable?.printStackTrace()
    }

    actual fun appendRuntimeDiagnostics(context: PlatformContext, out: StringBuilder) {
        DiagnosticExportHooks.collectDiagnosticLines(context).forEach { out.appendLine(it) }
    }

    actual fun osVersionLabel(): String =
        "${System.getProperty("os.name").orEmpty()} ${System.getProperty("os.version").orEmpty()} (${System.getProperty("os.arch").orEmpty()})"

    actual fun deviceModelLabel(): String =
        "Desktop/${System.getProperty("os.arch").orEmpty()}"

    actual fun systemFingerprint(): String =
        "jvm-${System.getProperty("java.version").orEmpty()}-${System.getProperty("os.name").orEmpty()}"

    actual fun runtimeDiagnosticLine(context: PlatformContext): String {
        val rt = Runtime.getRuntime()
        val maxMb = rt.maxMemory() / (1024L * 1024L)
        return "device=${deviceModelLabel()}, os=${osVersionLabel()}, locale=${Locale.getDefault()}, jvmMaxMb=$maxMb"
    }

    actual fun appTargetApiLabel(context: PlatformContext): String =
        "JVM ${System.getProperty("java.version").orEmpty()}"

    actual fun buildDeviceSummaryLines(context: PlatformContext): List<String> {
        val rt = Runtime.getRuntime()
        val maxMb = rt.maxMemory() / (1024L * 1024L)
        val usedMb = (rt.totalMemory() - rt.freeMemory()) / (1024L * 1024L)
        return listOf(
            "OS: ${osVersionLabel()}",
            "JVM: ${System.getProperty("java.version")} (${System.getProperty("java.vendor")})",
            "JVM 内存: used=${usedMb}MB / max=${maxMb}MB",
        )
    }

    actual fun exportLogFileToDownloads(context: PlatformContext, logFile: File): String? = runCatching {
        val downloads = File(AppPaths.downloadsDir(context), "BiliPai")
        downloads.mkdirs()
        val target = File(downloads, logFile.name)
        logFile.copyTo(target, overwrite = true)
        target.absolutePath
    }.getOrNull()

    actual fun shareLogFiles(context: PlatformContext, files: List<File>): Boolean {
        val first = files.firstOrNull { it.isFile } ?: return false
        return PlatformShareBridge.shareFile(context, first.absolutePath, "text/plain", "分享日志")
    }

    actual fun showToast(context: PlatformContext, message: String, isLong: Boolean) {
        PlatformToastBridge.show(context, message, isLong = isLong)
    }
}
