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
        public val signingCertSha256: Set<String>
    ) : ApkVerificationResult

    /**
     * Berkas APK tidak ada, bukan berkas reguler, atau gagal di-parse oleh [PackageManager].
     */
    public data object UnreadableApk : ApkVerificationResult

    /**
     * Nama paket APK kandidat tidak sama dengan nama paket aplikasi yang terpasang.
     */
    public data class PackageNameMismatch(public val expected: String, public val actual: String) :
        ApkVerificationResult

    /**
     * Versi APK kandidat lebih rendah (atau sama jika `allowSameVersion = false`) dari aplikasi terpasang.
     */
    public data class DowngradeNotAllowed(
        public val installedVersionCode: Long,
        public val candidateVersionCode: Long
    ) : ApkVerificationResult

    /**
     * Sertifikat penandatangan tidak ditemukan pada aplikasi terpasang atau APK kandidat.
     */
    public data object MissingSigningCertificates : ApkVerificationResult

    /**
     * Tidak ada irisan sertifikat penandatangan antara aplikasi terpasang dan APK kandidat.
     */
    public data class SigningCertificateMismatch(public val expected: Set<String>, public val actual: Set<String>) :
        ApkVerificationResult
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
    public fun verify(context: Context, apkFile: File, allowSameVersion: Boolean = false): ApkVerificationResult {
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
                actual = candidatePackageName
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
                candidateVersionCode = candidateVersionCode
            )
        }

        val installedCertInfo = extractSigningCertInfo(installedInfo)
        val candidateCertInfo = extractSigningCertInfo(candidateInfo)
        if (installedCertInfo.certs.isEmpty() || candidateCertInfo.certs.isEmpty()) {
            return ApkVerificationResult.MissingSigningCertificates
        }

        if (!isSigningCertTrusted(installed = installedCertInfo, candidate = candidateCertInfo)) {
            return ApkVerificationResult.SigningCertificateMismatch(
                expected = installedCertInfo.certs,
                actual = candidateCertInfo.certs
            )
        }

        return ApkVerificationResult.Valid(
            packageName = candidatePackageName,
            versionCode = candidateVersionCode,
            signingCertSha256 = candidateCertInfo.certs
        )
    }

    @Suppress("DEPRECATION")
    private fun getArchivePackageInfo(packageManager: PackageManager, archiveFilePath: String): PackageInfo? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.getPackageArchiveInfo(
                archiveFilePath,
                PackageManager.PackageInfoFlags.of(signingFlags().toLong())
            )
        } else {
            packageManager.getPackageArchiveInfo(archiveFilePath, signingFlags())
        }

    @Suppress("DEPRECATION")
    private fun getInstalledPackageInfo(packageManager: PackageManager, packageName: String): PackageInfo? = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.getPackageInfo(
                packageName,
                PackageManager.PackageInfoFlags.of(signingFlags().toLong())
            )
        } else {
            packageManager.getPackageInfo(packageName, signingFlags())
        }
    } catch (_: PackageManager.NameNotFoundException) {
        null
    }

    @Suppress("DEPRECATION")
    private fun signingFlags(): Int = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        PackageManager.GET_SIGNING_CERTIFICATES or PackageManager.GET_SIGNATURES
    } else {
        PackageManager.GET_SIGNATURES
    }

    internal data class SigningCertInfo(val certs: Set<String>, val hasMultipleSigners: Boolean)

    internal fun isSigningCertTrusted(installed: SigningCertInfo, candidate: SigningCertInfo): Boolean = when {
        installed.hasMultipleSigners && !candidate.hasMultipleSigners -> false
        installed.hasMultipleSigners || candidate.hasMultipleSigners ->
            installed.certs == candidate.certs
        else -> installed.certs.intersect(candidate.certs).isNotEmpty()
    }

    @Suppress("DEPRECATION")
    private fun extractSigningCertInfo(packageInfo: PackageInfo): SigningCertInfo {
        val modernResult =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val signingInfo = packageInfo.signingInfo
                if (signingInfo != null) {
                    val hasMultiple = signingInfo.hasMultipleSigners()
                    val rawSigners =
                        if (hasMultiple) {
                            signingInfo.apkContentsSigners
                        } else {
                            signingInfo.signingCertificateHistory?.takeIf { it.isNotEmpty() }
                                ?: signingInfo.apkContentsSigners
                        }
                    rawSigners?.takeIf { it.isNotEmpty() }?.let { signers ->
                        SigningCertInfo(
                            certs = signers.mapTo(linkedSetOf()) { sha256Hex(it) },
                            hasMultipleSigners = hasMultiple
                        )
                    }
                } else {
                    null
                }
            } else {
                null
            }
        if (modernResult != null) return modernResult

        val legacySignatures = packageInfo.signatures
        return if (legacySignatures.isNullOrEmpty()) {
            SigningCertInfo(certs = emptySet(), hasMultipleSigners = false)
        } else {
            SigningCertInfo(
                certs = legacySignatures.mapTo(linkedSetOf()) { sha256Hex(it) },
                hasMultipleSigners = legacySignatures.size > 1
            )
        }
    }

    private fun sha256Hex(signature: Signature): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(signature.toByteArray())
        return digest.joinToString(separator = "") { byte ->
            "%02x".format(Locale.ROOT, byte)
        }
    }
}
