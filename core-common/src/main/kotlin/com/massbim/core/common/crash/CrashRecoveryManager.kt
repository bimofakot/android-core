package com.massbim.core.common.crash

import android.content.Context
import android.os.Build
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Snapshot of a previously captured crash log stored in the app directory.
 */
public data class CrashRecoveryReport(
    public val summaryText: String,
    public val capturedAtMillis: Long,
)

/**
 * Captures uncaught exceptions into `last_crash.txt` synchronously before handing off
 * to Android's default handler, enabling one-tap bug reporting on next launch.
 */
public object CrashRecoveryManager {
    public const val CRASH_FILE_NAME: String = "last_crash.txt"
    private const val MAX_CRASH_BYTES: Int = 16 * 1024
    private const val MAX_STACK_FRAMES: Int = 18
    private const val MAX_CAUSE_STACK_FRAMES: Int = 8

    private val APP_PATH_REGEX = Regex("/data/user/\\d+/[^\\s]+")
    private val STORAGE_PATH_REGEX = Regex("/storage/[^\\s]+")
    private val CONTENT_URI_REGEX = Regex("content://[^\\s]+")

    @Volatile
    private var installed: Boolean = false

    /**
     * Installs the global uncaught exception handler. Calling this multiple times is safe (no-op).
     * Stores the crash log in [Context.getNoBackupFilesDir] so the system does not purge it
     * like `cacheDir`.
     */
    public fun install(
        context: Context,
        appName: String,
        versionName: String,
        versionCode: Int,
    ) {
        if (installed) return
        synchronized(this) {
            if (installed) return
            installed = true
            val appContext = context.applicationContext
            val storageDir = appContext.noBackupFilesDir
            val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
            Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
                runCatching {
                    writeCrashFile(
                        cacheDir = storageDir,
                        appName = appName,
                        threadName = thread.name,
                        throwable = throwable,
                        versionName = versionName,
                        versionCode = versionCode,
                    )
                }
                previousHandler?.uncaughtException(thread, throwable)
            }
        }
    }

    public fun getCrashFile(cacheDir: File): File = File(cacheDir, CRASH_FILE_NAME)

    public fun hasPendingCrashReport(cacheDir: File): Boolean {
        val file = getCrashFile(cacheDir)
        return file.exists() && file.length() > 0L
    }

    public fun readPendingCrashReport(cacheDir: File): CrashRecoveryReport? {
        val file = getCrashFile(cacheDir)
        if (!file.exists() || file.length() <= 0L) return null
        val text =
            runCatching {
                file.inputStream().use { input ->
                    val buf = ByteArray(MAX_CRASH_BYTES)
                    val read = input.read(buf)
                    if (read <= 0) "" else String(buf, 0, read, Charsets.UTF_8)
                }
            }.getOrNull()?.trim() ?: return null
        if (text.isEmpty()) return null
        return CrashRecoveryReport(
            summaryText = text,
            capturedAtMillis = file.lastModified(),
        )
    }

    public fun clearPendingCrashReport(cacheDir: File) {
        runCatching {
            val file = getCrashFile(cacheDir)
            if (file.exists()) file.delete()
        }
    }

    public fun writeCrashFile(
        cacheDir: File,
        appName: String,
        threadName: String,
        throwable: Throwable,
        versionName: String,
        versionCode: Int,
        timestampMillis: Long = System.currentTimeMillis(),
    ) {
        if (!cacheDir.exists()) cacheDir.mkdirs()
        val formatted =
            formatCrashPayload(
                appName = appName,
                threadName = threadName,
                throwable = throwable,
                versionName = versionName,
                versionCode = versionCode,
                timestampMillis = timestampMillis,
            )
        val bytes =
            formatted.toByteArray(Charsets.UTF_8).let { raw ->
                if (raw.size > MAX_CRASH_BYTES) raw.copyOf(MAX_CRASH_BYTES) else raw
            }
        val target = getCrashFile(cacheDir)
        FileOutputStream(target, false).use { fos ->
            fos.write(bytes)
            fos.flush()
            runCatching { fos.fd.sync() }
        }
    }

    public fun formatCrashPayload(
        appName: String,
        threadName: String,
        throwable: Throwable,
        versionName: String,
        versionCode: Int,
        timestampMillis: Long = System.currentTimeMillis(),
    ): String {
        val formatter = SimpleDateFormat("yyyy-MM-dd HH:mm:ss z", Locale.US)
        val safeMessage = sanitizeMessage(throwable.message, maxLength = 300)

        return buildString {
            appendLine("$appName Crash Report")
            appendLine("Timestamp: ${formatter.format(Date(timestampMillis))}")
            appendLine("App: $versionName ($versionCode)")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE} / API ${Build.VERSION.SDK_INT})")
            appendLine("Thread: $threadName")
            appendLine("Exception: ${throwable.javaClass.name}: $safeMessage")
            appendLine("Stacktrace:")
            throwable.stackTrace.take(MAX_STACK_FRAMES).forEach { frame ->
                appendLine("  at ${frame.className}.${frame.methodName}(${frame.fileName}:${frame.lineNumber})")
            }
            val cause = throwable.cause
            if (cause != null) {
                val causeMsg = sanitizeMessage(cause.message, maxLength = 200)
                appendLine("Caused by: ${cause.javaClass.name}: $causeMsg")
                cause.stackTrace.take(MAX_CAUSE_STACK_FRAMES).forEach { frame ->
                    appendLine("  at ${frame.className}.${frame.methodName}(${frame.fileName}:${frame.lineNumber})")
                }
            }
        }.trimEnd()
    }

    private fun sanitizeMessage(
        raw: String?,
        maxLength: Int,
    ): String =
        (raw ?: "-")
            .replace(APP_PATH_REGEX, "<app-path>")
            .replace(STORAGE_PATH_REGEX, "<storage-path>")
            .replace(CONTENT_URI_REGEX, "<content-uri>")
            .take(maxLength)
}
