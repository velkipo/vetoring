package dev.velkipo.vetoring.core.logging

import android.content.Context
import android.net.Uri
import android.os.Build
import dev.velkipo.vetoring.BuildConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DebugLogger @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val prefs by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    private val logDir: File
        get() = File(context.filesDir, LOG_SUBDIR).apply { mkdirs() }

    private val logFile: File
        get() = File(logDir, LOG_FILE_NAME)

    private val formatter = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US)

    fun isEnabled(): Boolean = prefs.getBoolean(KEY_ENABLED, false)

    @Synchronized
    fun setEnabled(enabled: Boolean, headerDetails: String = "") {
        prefs.edit().putBoolean(KEY_ENABLED, enabled).apply()
        if (enabled) {
            appendRawLine(
                buildString {
                    appendLine("=== VetoRing Debug Session Started ===")
                    appendLine("Timestamp: ${formatter.format(Date())}")
                    appendLine("App: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
                    appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} (SDK ${Build.VERSION.SDK_INT}, Android ${Build.VERSION.RELEASE})")
                    if (headerDetails.isNotBlank()) {
                        appendLine(headerDetails.trim())
                    }
                    append("======================================")
                }
            )
        } else {
            clear()
        }
    }

    @Synchronized
    fun log(tag: String, message: String, error: Throwable? = null) {
        if (!isEnabled()) return
        val timestamp = formatter.format(Date())
        val line = buildString {
            append(timestamp)
            append(" [")
            append(tag)
            append("] ")
            append(message)
            if (error != null) {
                append('\n')
                append(error.stackTraceToString())
            }
        }
        appendRawLine(line)
    }

    @Synchronized
    fun getLogSizeBytes(): Long = if (logFile.exists()) logFile.length() else 0L

    @Synchronized
    fun getLogFileForShare(): File? = if (logFile.exists() && logFile.length() > 0L) logFile else null

    @Synchronized
    fun writeToUri(uri: Uri): Boolean {
        val src = logFile
        if (!src.exists()) return false
        return runCatching {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                src.inputStream().use { input -> input.copyTo(out) }
            }
            true
        }.getOrDefault(false)
    }

    @Synchronized
    fun clear() {
        runCatching {
            if (logFile.exists()) {
                logFile.delete()
            }
        }
    }

    private fun appendRawLine(line: String) {
        runCatching {
            val file = logFile
            if (file.exists() && file.length() > MAX_LOG_BYTES) {
                val tail = file.readText(Charsets.UTF_8).takeLast(MAX_LOG_BYTES / 2)
                file.writeText("... [truncated older logs] ...\n$tail", Charsets.UTF_8)
            }
            file.appendText(line + "\n", Charsets.UTF_8)
        }
    }

    companion object {
        private const val PREFS_NAME = "vetoring_debug_prefs"
        private const val KEY_ENABLED = "debug_logging_enabled"
        private const val LOG_SUBDIR = "debug_logs"
        private const val LOG_FILE_NAME = "vetoring_debug.txt"
        private const val MAX_LOG_BYTES = 512 * 1024
    }
}
