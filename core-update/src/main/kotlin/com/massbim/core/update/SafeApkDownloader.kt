package com.massbim.core.update

import android.content.Context
import com.massbim.core.common.util.FileSafeguards
import com.massbim.core.network.update.GitHubUpdateClient
import com.massbim.core.network.update.GitHubUpdateConfig
import com.massbim.core.network.update.ReleaseUpdateInfo
import com.massbim.core.network.update.Sha256SumsParser
import com.massbim.core.network.update.UpdateDownloadErrorReason
import com.massbim.core.network.update.UpdateDownloadException
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CancellationException

/**
 * Hasil proses pengunduhan dan verifikasi berlapis berkas APK pembaruan.
 */
public sealed interface SafeDownloadResult {
    /**
     * APK berhasil diunduh, lolos verifikasi SHA-256, dan lolos verifikasi paket/sertifikat.
     */
    public data class Success(public val apkFile: File, public val verification: ApkVerificationResult.Valid) :
        SafeDownloadResult

    /**
     * Pengunduhan berkas APK gagal karena jaringan, HTTP, URL, atau I/O berkas.
     */
    public data class DownloadFailed(public val reason: UpdateDownloadErrorReason, public val message: String) :
        SafeDownloadResult

    /**
     * Berkas `SHA256SUMS` tidak dapat diunduh atau tidak memuat hash untuk APK target.
     */
    public data class ChecksumUnavailable(public val message: String) : SafeDownloadResult

    /**
     * Hash SHA-256 berkas APK yang diunduh tidak cocok dengan nilai yang diharapkan.
     */
    public data class ChecksumMismatch(public val expectedSha256: String, public val actualSha256: String) :
        SafeDownloadResult

    /**
     * Berkas APK gagal melewati verifikasi [ApkVerifier].
     */
    public data class ApkVerificationFailed(public val result: ApkVerificationResult) : SafeDownloadResult
}

/**
 * Pengunduh APK yang menerapkan verifikasi SHA-256 dan verifikasi sertifikat sebelum rename final.
 */
public object SafeApkDownloader {
    private const val PART_SUFFIX = ".part"

    /**
     * Mengunduh checksum, mengunduh APK ke berkas `.part`, memverifikasi SHA-256 dan [ApkVerifier],
     * lalu memindahkan berkas ke lokasi final di [destinationDir].
     */
    public suspend fun downloadAndVerify(
        context: Context,
        config: GitHubUpdateConfig,
        release: ReleaseUpdateInfo,
        destinationDir: File,
        allowSameVersion: Boolean = false,
        onProgressPercent: ((Int) -> Unit)? = null
    ): SafeDownloadResult = downloadAndVerifyInternal(
        context = context,
        config = config,
        release = release,
        destinationDir = destinationDir,
        allowSameVersion = allowSameVersion,
        onProgressPercent = onProgressPercent,
        downloadChecksumText = { cfg, url ->
            GitHubUpdateClient.downloadText(cfg, url).getOrThrow()
        },
        downloadApkFile = { cfg, url, target, expectedBytes, progress ->
            val downloadResult =
                GitHubUpdateClient.downloadApkWithProgress(
                    config = cfg,
                    urlString = url,
                    destinationFile = target,
                    expectedTotalBytes = expectedBytes,
                    onProgressPercent = { percent -> progress?.invoke(percent) }
                )
            downloadResult.getOrThrow()
        },
        verifyApkFile = { ctx, file, allowSame ->
            ApkVerifier.verify(ctx, file, allowSame)
        }
    )

    /**
     * Menghapus seluruh berkas di [directory] kecuali berkas bernama [keepFileName] jika diberikan.
     */
    public fun cleanupDirectory(directory: File, keepFileName: String? = null) {
        if (!directory.exists() || !directory.isDirectory) return
        val children = directory.listFiles() ?: return
        for (child in children) {
            if (keepFileName != null && child.name == keepFileName) continue
            child.deleteRecursively()
        }
    }

    internal suspend fun downloadAndVerifyInternal(
        context: Context,
        config: GitHubUpdateConfig,
        release: ReleaseUpdateInfo,
        destinationDir: File,
        allowSameVersion: Boolean,
        onProgressPercent: ((Int) -> Unit)?,
        downloadChecksumText: suspend (GitHubUpdateConfig, String) -> String,
        downloadApkFile: suspend (
            GitHubUpdateConfig,
            String,
            File,
            Long,
            ((Int) -> Unit)?
        ) -> Unit,
        verifyApkFile: (Context, File, Boolean) -> ApkVerificationResult
    ): SafeDownloadResult {
        val apkName = release.apkName.trim()
        val expectedSha256 =
            if (isSafeFileName(apkName)) {
                fetchExpectedSha256(config, release.sha256SumsUrl, apkName, downloadChecksumText)
            } else {
                null
            }

        return when {
            !isSafeFileName(apkName) ->
                SafeDownloadResult.DownloadFailed(
                    reason = UpdateDownloadErrorReason.INVALID_RESPONSE,
                    message = "Nama berkas APK tidak valid."
                )

            expectedSha256 == null ->
                SafeDownloadResult.ChecksumUnavailable(
                    message = "Checksum SHA-256 untuk $apkName tidak tersedia."
                )

            !destinationDir.exists() && !destinationDir.mkdirs() ->
                SafeDownloadResult.DownloadFailed(
                    reason = UpdateDownloadErrorReason.FILE_IO,
                    message = "Gagal membuat direktori tujuan unduhan."
                )

            else ->
                downloadAndVerifyPart(
                    context = context,
                    config = config,
                    release = release,
                    destinationDir = destinationDir,
                    apkName = apkName,
                    expectedSha256 = expectedSha256,
                    allowSameVersion = allowSameVersion,
                    onProgressPercent = onProgressPercent,
                    downloadApkFile = downloadApkFile,
                    verifyApkFile = verifyApkFile
                )
        }
    }

    private suspend fun downloadAndVerifyPart(
        context: Context,
        config: GitHubUpdateConfig,
        release: ReleaseUpdateInfo,
        destinationDir: File,
        apkName: String,
        expectedSha256: String,
        allowSameVersion: Boolean,
        onProgressPercent: ((Int) -> Unit)?,
        downloadApkFile: suspend (
            GitHubUpdateConfig,
            String,
            File,
            Long,
            ((Int) -> Unit)?
        ) -> Unit,
        verifyApkFile: (Context, File, Boolean) -> ApkVerificationResult
    ): SafeDownloadResult {
        val partFile =
            FileSafeguards.resolveInside(destinationDir, "$apkName$PART_SUFFIX")
                ?: return SafeDownloadResult.DownloadFailed(
                    reason = UpdateDownloadErrorReason.INVALID_RESPONSE,
                    message = "Nama berkas sementara APK tidak valid."
                )
        val finalFile =
            FileSafeguards.resolveInside(destinationDir, apkName)
                ?: return SafeDownloadResult.DownloadFailed(
                    reason = UpdateDownloadErrorReason.INVALID_RESPONSE,
                    message = "Nama berkas APK tidak valid."
                )
        deleteQuietly(partFile)

        val downloadError =
            executeApkDownload(
                config = config,
                apkDownloadUrl = release.apkDownloadUrl,
                partFile = partFile,
                expectedTotalBytes = release.apkSizeBytes,
                onProgressPercent = onProgressPercent,
                downloadApkFile = downloadApkFile
            )
        val checksumResult =
            if (downloadError == null) {
                verifyPartChecksum(partFile, expectedSha256)
            } else {
                null
            }
        val verificationResult =
            if (downloadError == null && checksumResult == null) {
                verifyApkFile(context, partFile, allowSameVersion)
            } else {
                null
            }

        val failureResult: SafeDownloadResult? =
            downloadError
                ?: checksumResult
                ?: (verificationResult as? ApkVerificationResult)?.let {
                    if (it is ApkVerificationResult.Valid) null else SafeDownloadResult.ApkVerificationFailed(it)
                }

        return if (failureResult != null) {
            deleteQuietly(partFile)
            failureResult
        } else if (movePartToFinal(partFile, finalFile)) {
            SafeDownloadResult.Success(
                apkFile = finalFile,
                verification = verificationResult as ApkVerificationResult.Valid
            )
        } else {
            deleteQuietly(partFile)
            SafeDownloadResult.DownloadFailed(
                reason = UpdateDownloadErrorReason.FILE_IO,
                message = "Gagal memindahkan berkas APK ke lokasi final."
            )
        }
    }

    private fun isSafeFileName(fileName: String): Boolean = fileName.isNotBlank() &&
        fileName != "." &&
        !fileName.contains("..") &&
        !fileName.contains('/') &&
        !fileName.contains('\\') &&
        !fileName.contains('\u0000')

    private fun deleteQuietly(file: File): Boolean = !file.exists() || file.delete()

    private suspend fun fetchExpectedSha256(
        config: GitHubUpdateConfig,
        sha256SumsUrl: String,
        apkName: String,
        downloadChecksumText: suspend (GitHubUpdateConfig, String) -> String
    ): String? {
        val content =
            try {
                downloadChecksumText(config, sha256SumsUrl)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: UpdateDownloadException) {
                return null
            } catch (_: IOException) {
                return null
            } catch (_: SecurityException) {
                return null
            } catch (_: IllegalArgumentException) {
                return null
            }
        return Sha256SumsParser.parseExpectedHash(content, apkName)
    }

    private suspend fun executeApkDownload(
        config: GitHubUpdateConfig,
        apkDownloadUrl: String,
        partFile: File,
        expectedTotalBytes: Long,
        onProgressPercent: ((Int) -> Unit)?,
        downloadApkFile: suspend (
            GitHubUpdateConfig,
            String,
            File,
            Long,
            ((Int) -> Unit)?
        ) -> Unit
    ): SafeDownloadResult.DownloadFailed? = try {
        downloadApkFile(config, apkDownloadUrl, partFile, expectedTotalBytes, onProgressPercent)
        null
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (ex: UpdateDownloadException) {
        SafeDownloadResult.DownloadFailed(
            reason = ex.reason,
            message = ex.message ?: "Gagal mengunduh berkas APK."
        )
    } catch (ex: IOException) {
        SafeDownloadResult.DownloadFailed(
            reason = UpdateDownloadErrorReason.FILE_IO,
            message = ex.message ?: "Gagal menulis berkas APK."
        )
    }

    private fun verifyPartChecksum(partFile: File, expectedSha256: String): SafeDownloadResult? {
        val actualSha256 =
            try {
                Sha256Verifier.computeSha256(partFile)
            } catch (ex: IOException) {
                return SafeDownloadResult.DownloadFailed(
                    reason = UpdateDownloadErrorReason.FILE_IO,
                    message = ex.message ?: "Gagal membaca berkas unduhan untuk verifikasi SHA-256."
                )
            }
        return if (actualSha256.equals(expectedSha256, ignoreCase = true)) {
            null
        } else {
            SafeDownloadResult.ChecksumMismatch(
                expectedSha256 = expectedSha256,
                actualSha256 = actualSha256
            )
        }
    }

    private fun movePartToFinal(partFile: File, finalFile: File): Boolean {
        if (finalFile.exists() && !finalFile.delete()) {
            return false
        }
        if (partFile.renameTo(finalFile)) {
            return true
        }
        return try {
            partFile.copyTo(finalFile, overwrite = true)
            deleteQuietly(partFile)
        } catch (_: IOException) {
            false
        }
    }
}
