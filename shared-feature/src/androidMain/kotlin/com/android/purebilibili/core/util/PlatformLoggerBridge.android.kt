package com.android.purebilibili.core.util

import android.app.Activity
import android.app.ActivityManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.Log
import android.widget.Toast
import androidx.core.content.FileProvider
import com.android.purebilibili.core.bridge.DiagnosticExportHooks
import com.android.purebilibili.core.platform.PlatformContext
import java.io.File

actual object PlatformLoggerBridge {
    actual fun log(level: String, tag: String, message: String, throwable: Throwable?) {
        when (level) {
            "D" -> if (throwable != null) Log.d(tag, message, throwable) else Log.d(tag, message)
            "I" -> if (throwable != null) Log.i(tag, message, throwable) else Log.i(tag, message)
            "W" -> if (throwable != null) Log.w(tag, message, throwable) else Log.w(tag, message)
            else -> if (throwable != null) Log.e(tag, message, throwable) else Log.e(tag, message)
        }
    }

    actual fun appendRuntimeDiagnostics(context: PlatformContext, out: StringBuilder) {
        DiagnosticExportHooks.collectDiagnosticLines(context).forEach { out.appendLine(it) }
    }

    actual fun osVersionLabel(): String = "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"

    actual fun deviceModelLabel(): String = "${Build.MANUFACTURER}/${Build.MODEL}"

    actual fun systemFingerprint(): String = Build.FINGERPRINT

    actual fun runtimeDiagnosticLine(context: PlatformContext): String {
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val configuration = context.resources.configuration
        return "device=${Build.MANUFACTURER}/${Build.MODEL}, " +
            "android=${Build.VERSION.RELEASE}(API ${Build.VERSION.SDK_INT}), " +
            "abis=${Build.SUPPORTED_ABIS.joinToString()}, locale=${configuration.locales[0]}, " +
            "densityDpi=${configuration.densityDpi}, memoryClassMb=${activityManager?.memoryClass}, " +
            "lowRam=${activityManager?.isLowRamDevice}"
    }

    actual fun appTargetApiLabel(context: PlatformContext): String =
        context.applicationInfo.targetSdkVersion.toString()

    actual fun buildDeviceSummaryLines(context: PlatformContext): List<String> {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo().also { am?.getMemoryInfo(it) }
        val availMb = memInfo.availMem / (1024L * 1024L)
        val totalMb = memInfo.totalMem / (1024L * 1024L)
        return listOf(
            "设备信息: ${Build.MANUFACTURER} ${Build.MODEL}",
            "Android版本: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
            "系统构建指纹: ${Build.FINGERPRINT}",
            "ABIs: ${Build.SUPPORTED_ABIS.joinToString()}",
            "内存: avail=${availMb}MB / total=${totalMb}MB, lowMemory=${memInfo.lowMemory}",
        )
    }

    actual fun exportLogFileToDownloads(context: PlatformContext, logFile: File): String? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val contentValues = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, logFile.name)
                put(MediaStore.Downloads.MIME_TYPE, "text/plain")
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/BiliPai")
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, contentValues) ?: return null
            resolver.openOutputStream(uri)?.use { out ->
                logFile.inputStream().use { it.copyTo(out) }
            }
            "${Environment.DIRECTORY_DOWNLOADS}/BiliPai/${logFile.name}"
        } else {
            val downloadsDir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                "BiliPai",
            )
            downloadsDir.mkdirs()
            val outFile = File(downloadsDir, logFile.name)
            logFile.copyTo(outFile, overwrite = true)
            outFile.absolutePath
        }
    }.getOrNull()

    actual fun shareLogFiles(context: PlatformContext, files: List<File>): Boolean = runCatching {
        val validFiles = files.filter(File::isFile)
        val uris = ArrayList(validFiles.map { file ->
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file,
            )
        })
        if (uris.isEmpty()) return false
        val shareIntent = Intent(
            if (uris.size == 1) Intent.ACTION_SEND else Intent.ACTION_SEND_MULTIPLE
        ).apply {
            type = if (uris.size == 1 && validFiles.single().extension == "txt") {
                "text/plain"
            } else {
                "application/octet-stream"
            }
            if (uris.size == 1) {
                putExtra(Intent.EXTRA_STREAM, uris.single())
            } else {
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
            }
            putExtra(Intent.EXTRA_SUBJECT, "BiliPai 日志反馈")
            putExtra(
                Intent.EXTRA_TEXT,
                if (uris.size == 1) "请查看附件中的日志文件"
                else "请查看附件中的日志与用户主动导出的性能诊断文件"
            )
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = Intent.createChooser(shareIntent, "分享日志").apply {
            if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
        true
    }.getOrElse {
        Log.e("LogCollector", "分享失败", it)
        false
    }

    actual fun showToast(context: PlatformContext, message: String, isLong: Boolean) {
        Handler(Looper.getMainLooper()).post {
            if (context is Activity && (context.isFinishing || context.isDestroyed)) return@post
            Toast.makeText(
                context.applicationContext,
                message,
                if (isLong) Toast.LENGTH_LONG else Toast.LENGTH_SHORT,
            ).show()
        }
    }
}
