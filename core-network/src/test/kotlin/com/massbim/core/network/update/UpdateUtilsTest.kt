package com.massbim.core.network.update

import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateUtilsTest {
    private val testConfig =
        GitHubUpdateConfig(
            owner = "bimofakot",
            repo = "mass-void",
            apkNamePrefix = "MassVoid-v",
            userAgentAppName = "MassVoid",
            currentVersionName = "0.5.0"
        )

    @Test
    fun `SemVerComparator membandingkan angka versi secara numerik`() {
        assertTrue(SemVerComparator.isNewerVersion("v0.10.0", "v0.9.0"))
        assertTrue(SemVerComparator.isNewerVersion("1.0.0", "0.9.9"))
        assertFalse(SemVerComparator.isNewerVersion("0.2.0", "v0.2.0"))
        assertFalse(SemVerComparator.isNewerVersion("0.1.9", "0.2.0"))
        assertEquals(0, SemVerComparator.compare("V1.2.0", "1.2"))
    }

    @Test
    fun `SemVerComparator mengembalikan null untuk format tidak valid`() {
        assertNull(SemVerComparator.parse(""))
        assertNull(SemVerComparator.parse("latest"))
        assertFalse(SemVerComparator.isNewerVersion("abc", "1.0.0"))
    }

    @Test
    fun `Sha256SumsParser menemukan hash yang cocok dan mengabaikan komentar`() {
        val validHash = "a".repeat(64)
        val otherHash = "b".repeat(64)
        val sums =
            """
            # Checksum resmi
            $otherHash  MassPrint-v1.0.0.apk
            $validHash *./release/MassVoid-v0.5.0.apk
            """.trimIndent()

        assertEquals(validHash, Sha256SumsParser.parseExpectedHash(sums, "massvoid-v0.5.0.apk"))
        assertEquals(otherHash, Sha256SumsParser.parseExpectedHash(sums, "MassPrint-v1.0.0.apk"))
        assertNull(Sha256SumsParser.parseExpectedHash(sums, "MassPDF-v1.0.0.apk"))
    }

    @Test
    fun `GitHubUpdateConfig membentuk URL dan User-Agent dengan benar`() {
        assertEquals(
            "https://api.github.com/repos/bimofakot/mass-void/releases/latest",
            testConfig.latestReleaseUrl
        )
        assertEquals("MassVoid-Android/0.5.0", testConfig.userAgent)
    }

    @Test
    fun `downloadText membungkus URL tidak diizinkan dalam UpdateDownloadException INVALID_URL`() = runBlocking {
        val result = GitHubUpdateClient.downloadText(testConfig, "http://evil.example.com/SHA256SUMS.txt")
        assertTrue(result.isFailure)
        val ex = result.exceptionOrNull()
        assertTrue(ex is UpdateDownloadException)
        assertEquals(UpdateDownloadErrorReason.INVALID_URL, (ex as UpdateDownloadException).reason)
    }

    @Test
    fun `downloadApkWithProgress membungkus URL non-HTTPS dalam UpdateDownloadException INVALID_URL`() = runBlocking {
        val tempDir: File = Files.createTempDirectory("apk-dl-test").toFile()
        try {
            val dest = File(tempDir, "test.apk")
            val result =
                GitHubUpdateClient.downloadApkWithProgress(
                    config = testConfig,
                    urlString = "http://github.com/bimofakot/mass-void/releases/download/v1.0.0/app.apk",
                    destinationFile = dest,
                    expectedTotalBytes = 100L,
                    onProgressPercent = {}
                )
            assertTrue(result.isFailure)
            val ex = result.exceptionOrNull()
            assertTrue(ex is UpdateDownloadException)
            assertEquals(UpdateDownloadErrorReason.INVALID_URL, (ex as UpdateDownloadException).reason)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun `resolveValidatedRedirectUrl menerima host GitHub HTTPS dan menolak host asing atau HTTP`() {
        val base = "https://github.com/bimofakot/mass-void/releases/latest/download/version.json"
        val allowed = "https://objects.githubusercontent.com/github-production-release-asset/12345"

        assertEquals(allowed, resolveValidatedRedirectUrl(base, allowed))
        assertNull(resolveValidatedRedirectUrl(base, "http://github.com/bimofakot/mass-void/app.apk"))
        assertNull(resolveValidatedRedirectUrl(base, "https://evil.example.com/app.apk"))
        assertNull(resolveValidatedRedirectUrl(base, ""))
    }
}
