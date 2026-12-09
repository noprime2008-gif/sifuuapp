package com.example.runtime

import android.content.Context
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class HiddenLogManager(context: Context) {

    private val logDir = File(context.applicationContext.filesDir, "logs")
    private val logFile = File(logDir, "runtime.log")
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US)

    @Synchronized
    fun log(tag: String, message: String) {
        runCatching {
            if (!logDir.exists()) logDir.mkdirs()
            if (logFile.exists() && logFile.length() > MAX_LOG_BYTES) {
                val backup = File(logDir, "runtime.prev.log")
                if (backup.exists()) backup.delete()
                logFile.renameTo(backup)
            }
            val timestamp = dateFormat.format(Date())
            logFile.appendText("[$timestamp] [$tag] $message\n")
        }
    }

    @Synchronized
    fun clear() {
        runCatching {
            if (logFile.exists()) logFile.writeText("")
        }
    }

    companion object {
        private const val MAX_LOG_BYTES = 512L * 1024L
    }
}
