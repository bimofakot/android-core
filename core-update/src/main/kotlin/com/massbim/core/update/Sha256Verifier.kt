package com.massbim.core.update

import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.Locale

/**
 * Utilitas untuk menghitung dan memverifikasi checksum SHA-256 berkas secara streaming.
 */
public object Sha256Verifier {
    private const val BUFFER_SIZE_BYTES = 8 * 1024
    private const val SHA256_HEX_LENGTH = 64
    private val sha256HexRegex = Regex("^[0-9a-f]{$SHA256_HEX_LENGTH}$")

    /**
     * Menghitung hash SHA-256 dari [file] secara streaming dan mengembalikan string hex lowercase 64 karakter.
     *
     * @throws IOException jika [file] tidak ada atau bukan berkas reguler.
     */
    @Throws(IOException::class)
    public fun computeSha256(file: File): String {
        if (!file.exists() || !file.isFile) {
            throw IOException("Berkas tidak ditemukan atau bukan berkas reguler: ${file.path}")
        }
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(BUFFER_SIZE_BYTES)
        file.inputStream().use { input ->
            var bytesRead = input.read(buffer)
            while (bytesRead != -1) {
                digest.update(buffer, 0, bytesRead)
                bytesRead = input.read(buffer)
            }
        }
        return digest.digest().joinToString(separator = "") { byte ->
            "%02x".format(Locale.ROOT, byte)
        }
    }

    /**
     * Memverifikasi apakah hash SHA-256 dari [file] cocok dengan [expectedSha256Hex]
     * menggunakan perbandingan constant-time.
     *
     * @throws IOException jika [file] tidak ada atau gagal dibaca.
     */
    @Throws(IOException::class)
    public fun verify(
        file: File,
        expectedSha256Hex: String,
    ): Boolean {
        val normalizedExpected = expectedSha256Hex.trim().lowercase(Locale.ROOT)
        if (!sha256HexRegex.matches(normalizedExpected)) {
            return false
        }
        val actualHex = computeSha256(file)
        return MessageDigest.isEqual(
            actualHex.toByteArray(Charsets.US_ASCII),
            normalizedExpected.toByteArray(Charsets.US_ASCII),
        )
    }
}
