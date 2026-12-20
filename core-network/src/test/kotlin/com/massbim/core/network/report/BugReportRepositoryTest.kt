package com.massbim.core.network.report

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.IOException
import java.nio.file.Files

class BugReportRepositoryTest {
    private val testConfig =
        BugReportConfig(
            appName = "MassTest",
            endpointUrl = "https://report.massbim.my.id",
            supportEmail = "bimo@massbim.my.id",
            clientHeaderValue = "massbim-android",
        )

    private val validMessage = "Aplikasi tertutup sendiri ketika saya membuka halaman pengaturan utama hari ini"

    @Test
    fun `countWords menghitung kata dengan benar dan mengabaikan spasi berlebih`() {
        assertEquals(0, BugReportRepository.countWords(""))
        assertEquals(0, BugReportRepository.countWords("   \n\t  "))
        assertEquals(3, BugReportRepository.countWords("  satu   dua\ntiga  "))
    }

    @Test
    fun `calculateRemainingCooldownSec mengembalikan sisa detik yang tepat`() {
        val now = 100_000L
        assertEquals(0, BugReportRepository.calculateRemainingCooldownSec(0L, now))
        assertEquals(60, BugReportRepository.calculateRemainingCooldownSec(now, now))
        assertEquals(15, BugReportRepository.calculateRemainingCooldownSec(now - 45_000L, now))
        assertEquals(0, BugReportRepository.calculateRemainingCooldownSec(now - 60_000L, now))
        assertEquals(0, BugReportRepository.calculateRemainingCooldownSec(now - 90_000L, now))
    }

    @Test
    fun `validateReportInput menolak pesan kurang dari 10 kata dengan error MESSAGE_TOO_SHORT`() {
        val result =
            BugReportRepository.validateReportInput(
                message = "Aplikasi error saat dibuka",
                replyEmail = "",
                attachmentCount = 0,
            )
        assertTrue(result is BugReportValidationResult.Invalid)
        assertEquals(
            BugReportValidationError.MESSAGE_TOO_SHORT,
            (result as BugReportValidationResult.Invalid).error,
        )
    }

    @Test
    fun `validateReportInput menolak format email tidak valid dengan error INVALID_REPLY_EMAIL`() {
        val result =
            BugReportRepository.validateReportInput(
                message = validMessage,
                replyEmail = "bukan-email",
                attachmentCount = 0,
            )
        assertTrue(result is BugReportValidationResult.Invalid)
        assertEquals(
            BugReportValidationError.INVALID_REPLY_EMAIL,
            (result as BugReportValidationResult.Invalid).error,
        )
    }

    @Test
    fun `validateReportInput menolak lebih dari 3 lampiran dengan error TOO_MANY_ATTACHMENTS`() {
        val result =
            BugReportRepository.validateReportInput(
                message = validMessage,
                replyEmail = "user@example.com",
                attachmentCount = 4,
            )
        assertTrue(result is BugReportValidationResult.Invalid)
        assertEquals(
            BugReportValidationError.TOO_MANY_ATTACHMENTS,
            (result as BugReportValidationResult.Invalid).error,
        )
    }

    @Test
    fun `validateReportInput menerima input yang lengkap dan valid`() {
        val result =
            BugReportRepository.validateReportInput(
                message = validMessage,
                replyEmail = "user@example.com",
                attachmentCount = 2,
            )
        assertEquals(BugReportValidationResult.Valid, result)
    }

    @Test
    fun `buildRequestHeaders menghasilkan header universal X-Massbim`() {
        val headers =
            BugReportPayloadBuilder.buildRequestHeaders(
                config = testConfig,
                versionName = "1.2.3",
                versionCode = 123,
            )
        assertEquals("massbim-android", headers["X-Massbim-Client"])
        assertEquals("MassTest", headers["X-Massbim-App"])
        assertEquals("1.2.3", headers["X-Massbim-Version"])
        assertEquals("123", headers["X-Massbim-Version-Code"])
    }

    @Test
    fun `transport menolak endpoint non-HTTPS`() {
        var threw = false
        try {
            CloudflareWorkerBugReportTransport.submitJson(
                endpointUrl = "http://report.massbim.my.id",
                headers = emptyMap(),
                jsonBody = "{}",
            )
        } catch (_: IllegalArgumentException) {
            threw = true
        }
        assertTrue(threw)
    }

    @Test
    fun `transport menolak payload melebihi 2 MiB`() {
        val oversized = "a".repeat(BugReportPayloadBuilder.MAX_PAYLOAD_BYTES + 1)
        var threw = false
        try {
            CloudflareWorkerBugReportTransport.submitJson(
                endpointUrl = "https://report.massbim.my.id",
                headers = emptyMap(),
                jsonBody = oversized,
            )
        } catch (_: IllegalArgumentException) {
            threw = true
        }
        assertTrue(threw)
    }

    @Test
    fun `attachmentProcessor menghitung inSampleSize dan membersihkan file sementara`() {
        assertEquals(1, BugReportAttachmentProcessor.calculateSampleSize(1080, 1920))
        assertEquals(2, BugReportAttachmentProcessor.calculateSampleSize(4000, 3000))
        assertEquals(4, BugReportAttachmentProcessor.calculateSampleSize(8000, 6000))

        val tempDir: File = Files.createTempDirectory("bug-att-test").toFile()
        try {
            val processor = BugReportAttachmentProcessor(tempDir)
            val tempFile = File(tempDir, "sample.jpg").apply { writeText("data") }
            val attachment =
                CompressedBugAttachment(
                    id = "sample.jpg",
                    file = tempFile,
                    displayName = "sample.jpg",
                    sizeBytes = tempFile.length(),
                    widthPx = 100,
                    heightPx = 100,
                )
            assertTrue(tempFile.exists())
            processor.cleanupAttachments(listOf(attachment))
            assertFalse(tempFile.exists())
            processor.clearAllUploadTemp()
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun `submitReport gagal tanpa memanggil transport jika validasi tidak lolos`() =
        runBlocking {
            var transportCalled = false
            val tempDir: File = Files.createTempDirectory("bug-report-test").toFile()
            try {
                val repo =
                    BugReportRepository(
                        cacheDir = tempDir,
                        config = testConfig,
                        transport = { _, _, _ ->
                            transportCalled = true
                            200 to "{}"
                        },
                    )
                val outcome =
                    repo.submitReport(
                        BugReportSubmissionRequest(
                            categoryLabel = "Umum",
                            message = "Terlalu pendek",
                            versionName = "1.0.0",
                            versionCode = 1,
                        ),
                    )
                assertFalse(transportCalled)
                assertTrue(outcome is BugReportSubmitOutcome.Failed)
                val failed = outcome as BugReportSubmitOutcome.Failed
                assertFalse(failed.recommendEmailFallback)
                assertEquals(BugReportSubmitError.INVALID_CONFIGURATION, failed.error)
            } finally {
                tempDir.deleteRecursively()
            }
        }

    @Test
    fun `mapSubmitResponse memetakan HTTP 429 ke RATE_LIMITED dan recommendEmailFallback`() {
        val tempDir: File = Files.createTempDirectory("bug-report-429").toFile()
        try {
            val repo = BugReportRepository(cacheDir = tempDir, config = testConfig)
            val outcome = repo.mapSubmitResponse(429, "too many requests")
            assertTrue(outcome is BugReportSubmitOutcome.Failed)
            val failed = outcome as BugReportSubmitOutcome.Failed
            assertTrue(failed.recommendEmailFallback)
            assertEquals(BugReportSubmitError.RATE_LIMITED, failed.error)

            val tooLarge = repo.mapSubmitResponse(413, "payload too large") as BugReportSubmitOutcome.Failed
            assertEquals(BugReportSubmitError.PAYLOAD_TOO_LARGE, tooLarge.error)

            val serverErr = repo.mapSubmitResponse(500, "boom") as BugReportSubmitOutcome.Failed
            assertEquals(BugReportSubmitError.SERVER_ERROR, serverErr.error)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun `executeTransport memetakan IOException ke NETWORK_IO`() {
        val tempDir: File = Files.createTempDirectory("bug-report-io").toFile()
        try {
            val repo =
                BugReportRepository(
                    cacheDir = tempDir,
                    config = testConfig,
                    transport = { _, _, _ -> throw IOException("offline") },
                )
            val outcome = repo.executeTransport(headers = emptyMap(), jsonBody = "{}")
            assertTrue(outcome is BugReportSubmitOutcome.Failed)
            assertEquals(BugReportSubmitError.NETWORK_IO, (outcome as BugReportSubmitOutcome.Failed).error)
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
