package com.massbim.core.network.report

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class BugReportRepositoryTest {
    private val testConfig =
        BugReportConfig(
            appName = "MassTest",
            endpointUrl = "https://report.massbim.my.id",
            supportEmail = "bimo@massbim.my.id",
            clientHeaderValue = "massbim-android",
        )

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
    fun `validateReportInput menolak pesan kurang dari 10 kata`() {
        val result =
            BugReportRepository.validateReportInput(
                message = "Aplikasi error saat dibuka",
                replyEmail = "",
                attachmentCount = 0,
            )
        assertTrue(result is BugReportValidationResult.Invalid)
    }

    @Test
    fun `validateReportInput menolak format email tidak valid`() {
        val result =
            BugReportRepository.validateReportInput(
                message = "Aplikasi tertutup sendiri ketika saya membuka halaman pengaturan utama hari ini",
                replyEmail = "bukan-email",
                attachmentCount = 0,
            )
        assertTrue(result is BugReportValidationResult.Invalid)
    }

    @Test
    fun `validateReportInput menolak lebih dari 3 lampiran`() {
        val result =
            BugReportRepository.validateReportInput(
                message = "Aplikasi tertutup sendiri ketika saya membuka halaman pengaturan utama hari ini",
                replyEmail = "user@example.com",
                attachmentCount = 4,
            )
        assertTrue(result is BugReportValidationResult.Invalid)
    }

    @Test
    fun `validateReportInput menerima input yang lengkap dan valid`() {
        val result =
            BugReportRepository.validateReportInput(
                message = "Aplikasi tertutup sendiri ketika saya membuka halaman pengaturan utama hari ini",
                replyEmail = "user@example.com",
                attachmentCount = 2,
            )
        assertEquals(BugReportValidationResult.Valid, result)
    }

    @Test
    fun `buildRequestHeaders menghasilkan header universal X-Massbim`() {
        val headers =
            BugReportRepository.buildRequestHeaders(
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
                assertFalse((outcome as BugReportSubmitOutcome.Failed).recommendEmailFallback)
            } finally {
                tempDir.deleteRecursively()
            }
        }
}
