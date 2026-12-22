package com.massbim.core.update

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.Signature
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30])
class ApkVerifierTest {
    @get:Rule
    val tempFolder: TemporaryFolder = TemporaryFolder()

    private val context: Context
        get() = RuntimeEnvironment.getApplication()

    @Test
    fun `verify returns UnreadableApk when file is missing or cannot be parsed`() {
        val missing = File(tempFolder.root, "missing.apk")
        assertEquals(ApkVerificationResult.UnreadableApk, ApkVerifier.verify(context, missing))

        val unreadable = tempFolder.newFile("corrupt.apk")
        unreadable.writeText("not-an-apk")
        assertEquals(ApkVerificationResult.UnreadableApk, ApkVerifier.verify(context, unreadable))
    }

    @Test
    fun `verify returns PackageNameMismatch when archive package differs`() {
        val apkFile = tempFolder.newFile("other.apk")
        val shadowPm = Shadows.shadowOf(context.packageManager)
        val archiveInfo = createPackageInfo(packageName = "com.example.other", versionCode = 2L)
        shadowPm.setPackageArchiveInfo(apkFile.absolutePath, archiveInfo)

        val result = ApkVerifier.verify(context, apkFile)

        assertEquals(
            ApkVerificationResult.PackageNameMismatch(
                expected = context.packageName,
                actual = "com.example.other"
            ),
            result
        )
    }

    @Test
    fun `verify returns DowngradeNotAllowed for lower or equal version unless allowSameVersion is true`() {
        val apkFile = tempFolder.newFile("update.apk")
        val shadowPm = Shadows.shadowOf(context.packageManager)
        val cert = Signature(byteArrayOf(1, 2, 3, 4))

        shadowPm.installPackage(
            createPackageInfo(
                packageName = context.packageName,
                versionCode = 10L,
                signatures = arrayOf(cert)
            )
        )

        shadowPm.setPackageArchiveInfo(
            apkFile.absolutePath,
            createPackageInfo(
                packageName = context.packageName,
                versionCode = 9L,
                signatures = arrayOf(cert)
            )
        )
        assertEquals(
            ApkVerificationResult.DowngradeNotAllowed(
                installedVersionCode = 10L,
                candidateVersionCode = 9L
            ),
            ApkVerifier.verify(context, apkFile)
        )

        shadowPm.setPackageArchiveInfo(
            apkFile.absolutePath,
            createPackageInfo(
                packageName = context.packageName,
                versionCode = 10L,
                signatures = arrayOf(cert)
            )
        )
        assertEquals(
            ApkVerificationResult.DowngradeNotAllowed(
                installedVersionCode = 10L,
                candidateVersionCode = 10L
            ),
            ApkVerifier.verify(context, apkFile, allowSameVersion = false)
        )
        val sameVersionAllowed = ApkVerifier.verify(context, apkFile, allowSameVersion = true)
        assertTrue(sameVersionAllowed is ApkVerificationResult.Valid)
    }

    @Test
    fun `verify returns MissingSigningCertificates when signatures are absent`() {
        val apkFile = tempFolder.newFile("unsigned.apk")
        val shadowPm = Shadows.shadowOf(context.packageManager)
        val cert = Signature(byteArrayOf(1, 2, 3, 4))

        shadowPm.installPackage(
            createPackageInfo(
                packageName = context.packageName,
                versionCode = 10L,
                signatures = arrayOf(cert)
            )
        )
        shadowPm.setPackageArchiveInfo(
            apkFile.absolutePath,
            createPackageInfo(
                packageName = context.packageName,
                versionCode = 11L,
                signatures = null
            )
        )

        assertEquals(
            ApkVerificationResult.MissingSigningCertificates,
            ApkVerifier.verify(context, apkFile)
        )
    }

    @Test
    fun `verify returns SigningCertificateMismatch when certificates do not intersect`() {
        val apkFile = tempFolder.newFile("wrong-cert.apk")
        val shadowPm = Shadows.shadowOf(context.packageManager)
        val installedCert = Signature(byteArrayOf(1, 2, 3, 4))
        val candidateCert = Signature(byteArrayOf(5, 6, 7, 8))

        shadowPm.installPackage(
            createPackageInfo(
                packageName = context.packageName,
                versionCode = 10L,
                signatures = arrayOf(installedCert)
            )
        )
        shadowPm.setPackageArchiveInfo(
            apkFile.absolutePath,
            createPackageInfo(
                packageName = context.packageName,
                versionCode = 11L,
                signatures = arrayOf(candidateCert)
            )
        )

        val result = ApkVerifier.verify(context, apkFile)
        assertTrue(result is ApkVerificationResult.SigningCertificateMismatch)
    }

    @Test
    fun `verify returns Valid when packageName, versionCode, and certificate match`() {
        val apkFile = tempFolder.newFile("valid.apk")
        val shadowPm = Shadows.shadowOf(context.packageManager)
        val cert = Signature(byteArrayOf(1, 2, 3, 4))

        shadowPm.installPackage(
            createPackageInfo(
                packageName = context.packageName,
                versionCode = 10L,
                signatures = arrayOf(cert)
            )
        )
        shadowPm.setPackageArchiveInfo(
            apkFile.absolutePath,
            createPackageInfo(
                packageName = context.packageName,
                versionCode = 11L,
                signatures = arrayOf(cert)
            )
        )

        val result = ApkVerifier.verify(context, apkFile)
        assertTrue(result is ApkVerificationResult.Valid)
        val valid = result as ApkVerificationResult.Valid
        assertEquals(context.packageName, valid.packageName)
        assertEquals(11L, valid.versionCode)
        assertEquals(1, valid.signingCertSha256.size)
    }

    @Test
    fun `isSigningCertTrusted supports v3 key rotation when single signer`() {
        val installed =
            ApkVerifier.SigningCertInfo(
                certs = setOf("oldCertHash"),
                hasMultipleSigners = false
            )
        val candidate =
            ApkVerifier.SigningCertInfo(
                certs = setOf("oldCertHash", "newCertHash"),
                hasMultipleSigners = false
            )

        assertTrue(ApkVerifier.isSigningCertTrusted(installed, candidate))
    }

    @Test
    fun `isSigningCertTrusted accepts multi-signer only when all signers match exactly`() {
        val installed =
            ApkVerifier.SigningCertInfo(
                certs = setOf("certA", "certB"),
                hasMultipleSigners = true
            )
        val candidateSameSet =
            ApkVerifier.SigningCertInfo(
                certs = setOf("certB", "certA"),
                hasMultipleSigners = true
            )

        assertTrue(ApkVerifier.isSigningCertTrusted(installed, candidateSameSet))
    }

    @Test
    fun `isSigningCertTrusted rejects multi-signer with partial overlap`() {
        val installed =
            ApkVerifier.SigningCertInfo(
                certs = setOf("certA", "certB"),
                hasMultipleSigners = true
            )
        val candidatePartial =
            ApkVerifier.SigningCertInfo(
                certs = setOf("certA", "certC"),
                hasMultipleSigners = true
            )

        assertTrue(!ApkVerifier.isSigningCertTrusted(installed, candidatePartial))
    }

    @Test
    fun `isSigningCertTrusted rejects downgrade from multi-signer to single-signer`() {
        val installed =
            ApkVerifier.SigningCertInfo(
                certs = setOf("certA", "certB"),
                hasMultipleSigners = true
            )
        val candidateSingle =
            ApkVerifier.SigningCertInfo(
                certs = setOf("certA"),
                hasMultipleSigners = false
            )

        assertTrue(!ApkVerifier.isSigningCertTrusted(installed, candidateSingle))
    }

    @Suppress("DEPRECATION")
    private fun createPackageInfo(
        packageName: String,
        versionCode: Long,
        signatures: Array<Signature>? = null
    ): PackageInfo = PackageInfo().apply {
        this.packageName = packageName
        this.longVersionCode = versionCode
        this.signatures = signatures
    }
}
