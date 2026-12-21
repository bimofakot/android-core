package com.massbim.core.update

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.os.Build
import androidx.core.content.pm.PackageInfoCompat
import java.io.File
import java.security.MessageDigest
import java.util.Locale

/**
 * Hasil verifikasi berkas APK kandidat pembaruan sebelum proses instalasi.
 */
public sealed interface ApkVerificationResult {
    /**
     * APK valid dan siap dipasang.
     */
    public data class Valid(
        public val packageName: String,
        public val versionCode: Long,
        public val signingCertSha256: Set<String>,
    ) : ApkVerificationResult

    /**
     * Berkas APK tidak ada, bukan berkas reguler, atau gagal di-parse oleh [PackageManager].
     */
    public data object UnreadableApk : ApkVerificationResult

    /**
     * Nama paket APK kandidat tidak sama dengan nama paket aplikasi yang terpasang.
     */
    public data class PackageNameMismatch(
        public val expected: String,
        public val actual: String,
    ) : ApkVerificationResult

    /**
     * Versi APK kandidat lebih rendah (atau sama jika `allowSameVersion = false`) dari aplikasi terpasang.
     */
    public data class DowngradeNotAllowed(
        public val installedVersionCode: Long,
        public val candidateVersionCode: Long,
    ) : ApkVerificationResult

    /**
     * Sertifikat penandatangan tidak ditemukan pada aplikasi terpasang atau APK kandidat.
     */
    public data object MissingSigningCertificates : ApkVerificationResult

    /**
     * Tidak ada irisan sertifikat penandatangan antara aplikasi terpasang dan APK kandidat.
     */
    public data class SigningCertificateMismatch(
        public val expected: Set<String>,
        public val actual: Set<String>,
    ) : ApkVerificationResult
}

/**
 * Memverifikasi integritas metadata dan sertifikat penandatangan berkas APK terhadap aplikasi yang terpasang.
 */
public object ApkVerifier {
    /**
     * Memverifikasi [apkFile] terhadap aplikasi [context] yang sedang terpasang.
     *
     * @param allowSameVersion jika `true`, mengizinkan `versionCode` kandidat sama dengan versi terpasang.
     */
    public fun verify(
        context: Context,
        apkFile: File,
        allowSameVersion: Boolean = false,
    ): ApkVerificationResult {
        if (!apkFile.exists() || !apkFile.isFile) {
            return ApkVerificationResult.UnreadableApk
        }

        val packageManager = context.packageManager
        val candidateInfo =
            getArchivePackageInfo(packageManager, apkFile.absolutePath)
                ?: return ApkVerificationResult.UnreadableApk

        val expectedPackageName = context.packageName
        val candidatePackageName = candidateInfo.packageName.orEmpty()
        if (candidatePackageName != expectedPackageName) {
            return ApkVerificationResult.PackageNameMismatch(
                expected = expectedPackageName,
                actual = candidatePackageName,
            )
        }

        val installedInfo =
            getInstalledPackageInfo(packageManager, expectedPackageName)
                ?: return ApkVerificationResult.MissingSigningCertificates

        val installedVersionCode = PackageInfoCompat.getLongVersionCode(installedInfo)
        val candidateVersionCode = PackageInfoCompat.getLongVersionCode(candidateInfo)
        val isDowngrade =
            if (allowSameVersion) {
                candidateVersionCode < installedVersionCode
            } else {
                candidateVersionCode <= installedVersionCode
            }
        if (isDowngrade) {
            return ApkVerificationResult.DowngradeNotAllowed(
                installedVersionCode = installedVersionCode,
                candidateVersionCode = candidateVersionCode,
            )
        }

        val installedCerts = extractSigningCertSha256(installedInfo)
        val candidateCerts = extractSigningCertSha256(candidateInfo)
        if (installedCerts.isEmpty() || candidateCerts.isEmpty()) {
            return ApkVerificationResult.MissingSigningCertificates
        }

        if (installedCerts.intersect(candidateCerts).isEmpty()) {
            return ApkVerificationResult.SigningCertificateMismatch(
                expected = installedCerts,
                actual = candidateCerts,
            )
        }

        return ApkVerificationResult.Valid(
            packageName = candidatePackageName,
            versionCode = candidateVersionCode,
            signingCertSha256 = candidateCerts,
        )
    }

    @Suppress("DEPRECATION")
    private fun getArchivePackageInfo(
        packageManager: PackageManager,
        archiveFilePath: String,
    ): PackageInfo? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.getPackageArchiveInfo(
                archiveFilePath,
                PackageManager.PackageInfoFlags.of(signingFlags().toLong()),
            )
        } else {
            packageManager.getPackageArchiveInfo(archiveFilePath, signingFlags())
        }

    @Suppress("DEPRECATION")
    private fun getInstalledPackageInfo(
        packageManager: PackageManager,
        packageName: String,
    ): PackageInfo? =
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.getPackageInfo(
                    packageName,
                    PackageManager.PackageInfoFlags.of(signingFlags().toLong()),
                )
            } else {
                packageManager.getPackageInfo(packageName, signingFlags())
            }
        } catch (_: PackageManager.NameNotFoundException) {
            null
        }

    @Suppress("DEPRECATION")
    private fun signingFlags(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES or PackageManager.GET_SIGNATURES
        } else {
            PackageManager.GET_SIGNATURES
        }

    @Suppress("DEPRECATION")
    private fun extractSigningCertSha256(packageInfo: PackageInfo): Set<String> {
        val signatures =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val signingInfo = packageInfo.signingInfo
                val modernSigners =
                    signingInfo?.apkContentsSigners?.takeIf { it.isNotEmpty() }
                        ?: signingInfo?.signingCertificateHistory?.takeIf { it.isNotEmpty() }
                modernSigners ?: packageInfo.signatures
            } else {
                packageInfo.signatures
            }
        if (signatures.isNullOrEmpty()) {
            return emptySet()
        }
        return signatures.mapTo(linkedSetOf()) { signature ->
            sha256Hex(signature)
        }
    }

    private fun sha256Hex(signature: Signature): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(signature.toByteArray())
        return digest.joinToString(separator = "") { byte ->
            "%02x".format(Locale.ROOT, byte)
        }
    }
}
