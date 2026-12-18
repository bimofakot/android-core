package com.massbim.core.common.crash

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class CrashRecoveryManagerTest {

    @get:Rule
    val tempFolder: TemporaryFolder = TemporaryFolder()

    @Test
    fun formatCrashPayload_includesAppMetadataAndSanitizesAppPath() {
        val error = IllegalStateException(
            "Failed reading /data/user/0/com.massbim.sample/files/secret.pdf",
            IllegalArgumentException("Bad input"),
        )

        val payload = CrashRecoveryManager.formatCrashPayload(
            appName = "MassbimSample",
            threadName = "main",
            throwable = error,
            versionName = "1.0.0",
            versionCode = 100,
            timestampMillis = 1_700_000_000_000L,
        )

        assertTrue(payload.startsWith("MassbimSample Crash Report"))
        assertTrue(payload.contains("App: 1.0.0 (100)"))
        assertTrue(payload.contains("Thread: main"))
        assertTrue(payload.contains("java.lang.IllegalStateException"))
        assertTrue(payload.contains("<app-path>"))
        assertFalse(payload.contains("/data/user/0/com.massbim.sample"))
        assertTrue(payload.contains("Caused by: java.lang.IllegalArgumentException: Bad input"))
    }

    @Test
    fun writeReadAndClearPendingCrashReport_lifecycleWorks() {
        val cacheDir = tempFolder.newFolder("cache")

        assertFalse(CrashRecoveryManager.hasPendingCrashReport(cacheDir))
        assertNull(CrashRecoveryManager.readPendingCrashReport(cacheDir))

        CrashRecoveryManager.writeCrashFile(
            cacheDir = cacheDir,
            appName = "MassbimSample",
            threadName = "worker-1",
            throwable = RuntimeException("Boom"),
            versionName = "0.2.0",
            versionCode = 200,
        )

        val file = CrashRecoveryManager.getCrashFile(cacheDir)
        assertEquals(CrashRecoveryManager.CRASH_FILE_NAME, file.name)
        assertTrue(CrashRecoveryManager.hasPendingCrashReport(cacheDir))

        val report = CrashRecoveryManager.readPendingCrashReport(cacheDir)
        assertNotNull(report)
        assertTrue(report!!.summaryText.contains("MassbimSample Crash Report"))
        assertTrue(report.summaryText.contains("Boom"))
        assertTrue(report.capturedAtMillis > 0L)

        CrashRecoveryManager.clearPendingCrashReport(cacheDir)
        assertFalse(CrashRecoveryManager.hasPendingCrashReport(cacheDir))
        assertNull(CrashRecoveryManager.readPendingCrashReport(cacheDir))
    }

    @Test
    fun writeCrashFile_truncatesPayloadLargerThan16Kb() {
        val cacheDir = tempFolder.newFolder("cache-large")
        val longMessage = "A".repeat(30_000)

        CrashRecoveryManager.writeCrashFile(
            cacheDir = cacheDir,
            appName = "MassbimSample",
            threadName = "main",
            throwable = RuntimeException(longMessage),
            versionName = "0.2.0",
            versionCode = 200,
        )

        val file = CrashRecoveryManager.getCrashFile(cacheDir)
        assertTrue(file.length() <= 16 * 1024L)
    }
}
