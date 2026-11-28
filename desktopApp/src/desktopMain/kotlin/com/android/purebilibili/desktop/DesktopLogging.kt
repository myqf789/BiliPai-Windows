package com.android.purebilibili.desktop

import java.nio.file.Files
import java.nio.file.Path
import java.util.logging.ConsoleHandler
import java.util.logging.FileHandler
import java.util.logging.Level
import java.util.logging.Logger
import java.util.logging.SimpleFormatter

object DesktopLogging {
    private const val ROOT_LOGGER_NAME = "com.android.purebilibili"
    private const val MAX_LOG_BYTES = 2 * 1024 * 1024
    private const val MAX_LOG_FILES = 3

    @Volatile
    private var initialized = false

    fun initialize(logsDir: Path): Logger {
        val logger = Logger.getLogger(ROOT_LOGGER_NAME)
        if (initialized) return logger
        synchronized(this) {
            if (initialized) return logger
            Files.createDirectories(logsDir)
            logger.useParentHandlers = false
            logger.level = Level.INFO

            val formatter = SimpleFormatter()
            val consoleHandler = ConsoleHandler().apply {
                level = Level.INFO
                this.formatter = formatter
            }
            logger.addHandler(consoleHandler)

            val logPattern = logsDir.resolve("bilipai-%g.log").toString()
            val fileHandler = FileHandler(logPattern, MAX_LOG_BYTES, MAX_LOG_FILES, true).apply {
                encoding = Charsets.UTF_8.name()
                level = Level.INFO
                this.formatter = formatter
            }
            logger.addHandler(fileHandler)
            initialized = true
        }
        return logger
    }
}
