package com.android.purebilibili.core.platform

import java.nio.file.Files
import java.nio.file.Paths
import java.util.logging.ConsoleHandler
import java.util.logging.FileHandler
import java.util.logging.Level
import java.util.logging.Logger
import java.util.logging.SimpleFormatter

actual object PlatformLog {
    private const val LOGGER_NAME = "com.android.purebilibili.core"
    private const val MAX_LOG_BYTES = 2 * 1024 * 1024
    private const val MAX_LOG_FILES = 3

    private val lock = Any()
    private var configuredLogsDir: String? = null
    private var fileHandler: FileHandler? = null
    private var consoleAdded = false

    private fun logger(): Logger {
        val logger = Logger.getLogger(LOGGER_NAME)
        val targetLogsDir = AppPaths.logsDir(AppRuntimeContext.require())
        if (configuredLogsDir == targetLogsDir && fileHandler != null) return logger
        synchronized(lock) {
            if (configuredLogsDir == targetLogsDir && fileHandler != null) return logger
            logger.useParentHandlers = false
            logger.level = Level.FINE
            val formatter = SimpleFormatter()
            if (!consoleAdded) {
                logger.addHandler(
                    ConsoleHandler().apply {
                        level = Level.INFO
                        this.formatter = formatter
                    },
                )
                consoleAdded = true
            }
            fileHandler?.let { previous ->
                logger.removeHandler(previous)
                runCatching { previous.close() }
            }
            val dirPath = Paths.get(targetLogsDir)
            Files.createDirectories(dirPath)
            val pattern = dirPath.resolve("bilipai-core-%g.log").toString()
            val handler = FileHandler(pattern, MAX_LOG_BYTES, MAX_LOG_FILES, true).apply {
                encoding = Charsets.UTF_8.name()
                level = Level.FINE
                this.formatter = formatter
            }
            logger.addHandler(handler)
            fileHandler = handler
            configuredLogsDir = targetLogsDir
        }
        return logger
    }

    actual fun d(tag: String, message: String) {
        logger().fine("[$tag] $message")
    }

    actual fun w(tag: String, message: String, error: Throwable?) {
        if (error != null) {
            logger().log(Level.WARNING, "[$tag] $message", error)
        } else {
            logger().warning("[$tag] $message")
        }
    }

    actual fun e(tag: String, message: String, error: Throwable?) {
        if (error != null) {
            logger().log(Level.SEVERE, "[$tag] $message", error)
        } else {
            logger().severe("[$tag] $message")
        }
    }
}
