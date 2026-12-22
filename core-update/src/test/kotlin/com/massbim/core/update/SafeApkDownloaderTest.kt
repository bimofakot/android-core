package com.massbim.core.update

import android.content.Context
import com.massbim.core.network.update.GitHubUpdateConfig
import com.massbim.core.network.update.ReleaseUpdateInfo
import com.massbim.core.network.update.UpdateDownloadErrorReason
import java.io.File
import java.io.IOException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30])
public class SafeApkDownloaderTest {
    @get:Rule
    public val tempFolder: TemporaryFolder = TemporaryFolder()

    private val context: Context
        get() = RuntimeEnvironment.getApplication()

    private val config =
        GitHubUpdateConfig(
            owner = "bimofakot",
            repo = "android-core",
            apkNamePrefix = "Sample",
            userAgentAppName = "SampleApp",
            currentVersionName = "0.4.0"
        )

    private fun sampleRelease(apkName: String = "Sample-v0.5.0.apk"): ReleaseUpdateInfo = ReleaseUpdateInfo(
        versionTag = "v0.5.0",
        releaseTitle = "Release v0.5.0",
        changelog = "Changelog",
        publishedAt = "2026-12-21T00:00:00Z",
        apkName = apkName,
        apkDownloadUrl = "https://github.com/bimofakot/android-core/releases/download/v0.5.0/$apkName",
        apkSizeBytes = 128L,
        sha256SumsUrl = "https://github.com/bimofakot/android-core/releases/download/v0.5.0/SHA256SUMS.txt"
    )

    private fun computeSha256(bytes: ByteArray): String {
        val temp = tempFolder.newFile("hash-helper-${System.nanoTime()}.bin")
        temp.writeBytes(bytes)
        return Sha256Verifier.computeSha256(temp)
    }

    @Test
    public fun `downloadAndVerify sukses menghapus part dan memindahkan ke finalFile`(): Unit = runBlocking {
        val destDir = tempFolder.newFolder("updates-ok")
        val apkBytes = "dummy-apk-content".toByteArray()
        val expectedHash = computeSha256(apkBytes)
        val release = sampleRelease()
        val validResult =
            ApkVerificationResult.Valid(
                packageName = "com.massbim.sample",
                versionCode = 5L,
                signingCertSha256 = setOf("aa")
            )

        val result =
            SafeApkDownloader.downloadAndVerifyInternal(
                context = context,
                config = config,
                release = release,
                destinationDir = destDir,
                allowSameVersion = false,
                onProgressPercent = null,
                downloadChecksumText = { _, _ -> "$expectedHash  ${release.apkName}" },
                downloadApkFile = { _, _, target, _, _ -> target.writeBytes(apkBytes) },
                verifyApkFile = { _, _, _ -> validResult }
            )

        assertTrue(result is SafeDownloadResult.Success)
        val success = result as SafeDownloadResult.Success
        assertTrue(success.apkFile.exists())
        assertEquals(release.apkName, success.apkFile.name)
        assertEquals(validResult, success.verification)
        assertFalse(File(destDir, "${release.apkName}.part").exists())
    }

    @Test
    public fun `downloadAndVerify mengembalikan ChecksumUnavailable jika checksum gagal diunduh`(): Unit = runBlocking {
        val destDir = tempFolder.newFolder("updates-no-sum")
        val release = sampleRelease()

        val result =
            SafeApkDownloader.downloadAndVerifyInternal(
                context = context,
                config = config,
                release = release,
                destinationDir = destDir,
                allowSameVersion = false,
                onProgressPercent = null,
                downloadChecksumText = { _, _ -> throw IOException("404") },
                downloadApkFile = { _, _, _, _, _ -> error("Tidak boleh mengunduh APK") },
                verifyApkFile = { _, _, _ -> error("Tidak boleh memverifikasi") }
            )

        assertTrue(result is SafeDownloadResult.ChecksumUnavailable)
    }

    @Test
    public fun `downloadAndVerify mengembalikan ChecksumMismatch dan menghapus part`(): Unit = runBlocking {
        val destDir = tempFolder.newFolder("updates-mismatch")
        val apkBytes = "actual-bytes".toByteArray()
        val wrongHash = "0".repeat(64)
        val release = sampleRelease()

        val result =
            SafeApkDownloader.downloadAndVerifyInternal(
                context = context,
                config = config,
                release = release,
                destinationDir = destDir,
                allowSameVersion = false,
                onProgressPercent = null,
                downloadChecksumText = { _, _ -> "$wrongHash  ${release.apkName}" },
                downloadApkFile = { _, _, target, _, _ -> target.writeBytes(apkBytes) },
                verifyApkFile = { _, _, _ -> error("Tidak boleh memverifikasi APK") }
            )

        assertTrue(result is SafeDownloadResult.ChecksumMismatch)
        assertFalse(File(destDir, "${release.apkName}.part").exists())
    }

    @Test
    public fun `downloadAndVerify mengembalikan ApkVerificationFailed dan menghapus part`(): Unit = runBlocking {
        val destDir = tempFolder.newFolder("updates-verify-fail")
        val apkBytes = "valid-hash-bad-apk".toByteArray()
        val expectedHash = computeSha256(apkBytes)
        val release = sampleRelease()

        val result =
            SafeApkDownloader.downloadAndVerifyInternal(
                context = context,
                config = config,
                release = release,
                destinationDir = destDir,
                allowSameVersion = false,
                onProgressPercent = null,
                downloadChecksumText = { _, _ -> "$expectedHash  ${release.apkName}" },
                downloadApkFile = { _, _, target, _, _ -> target.writeBytes(apkBytes) },
                verifyApkFile = { _, _, _ -> ApkVerificationResult.UnreadableApk }
            )

        assertTrue(result is SafeDownloadResult.ApkVerificationFailed)
        assertFalse(File(destDir, "${release.apkName}.part").exists())
    }

    @Test
    public fun `downloadAndVerify menolak path traversal pada apkName`(): Unit = runBlocking {
        val destDir = tempFolder.newFolder("updates-traversal")
        val release = sampleRelease(apkName = "../evil.apk")

        val result =
            SafeApkDownloader.downloadAndVerifyInternal(
                context = context,
                config = config,
                release = release,
                destinationDir = destDir,
                allowSameVersion = false,
                onProgressPercent = null,
                downloadChecksumText = { _, _ -> error("Tidak boleh dipanggil") },
                downloadApkFile = { _, _, _, _, _ -> error("Tidak boleh dipanggil") },
                verifyApkFile = { _, _, _ -> error("Tidak boleh dipanggil") }
            )

        assertTrue(result is SafeDownloadResult.DownloadFailed)
        assertEquals(
            UpdateDownloadErrorReason.INVALID_RESPONSE,
            (result as SafeDownloadResult.DownloadFailed).reason
        )
    }

    @Test
    public fun `downloadAndVerify menolak nama file titik blank atau null byte`(): Unit = runBlocking {
        val destDir = tempFolder.newFolder("updates-bad-names")
        val invalidNames = listOf(".", "   ", "app\u0000.apk", "sub/app.apk", "sub\\app.apk")

        for (badName in invalidNames) {
            val result =
                SafeApkDownloader.downloadAndVerifyInternal(
                    context = context,
                    config = config,
                    release = sampleRelease(apkName = badName),
                    destinationDir = destDir,
                    allowSameVersion = false,
                    onProgressPercent = null,
                    downloadChecksumText = { _, _ -> error("Tidak boleh dipanggil untuk '$badName'") },
                    downloadApkFile = { _, _, _, _, _ -> error("Tidak boleh dipanggil untuk '$badName'") },
                    verifyApkFile = { _, _, _ -> error("Tidak boleh dipanggil untuk '$badName'") }
                )

            assertTrue(result is SafeDownloadResult.DownloadFailed)
            assertEquals(
                UpdateDownloadErrorReason.INVALID_RESPONSE,
                (result as SafeDownloadResult.DownloadFailed).reason
            )
        }
    }

    @Test
    public fun `cleanupDirectory menghapus semua berkas kecuali keepFileName`() {
        val dir = tempFolder.newFolder("cleanup-dir")
        val keepFile = File(dir, "keep.apk").apply { writeText("keep") }
        val oldFile = File(dir, "old.apk.part").apply { writeText("old") }

        SafeApkDownloader.cleanupDirectory(dir, keepFileName = "keep.apk")

        assertTrue(keepFile.exists())
        assertFalse(oldFile.exists())
    }
}
