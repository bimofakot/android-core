package com.massbim.core.network.update

import java.util.Locale

/**
 * Parser berkas SHA256SUMS.txt standar format `sha256sum`:
 * `<64-hex>  AppName-v1.0.0.apk` atau `<64-hex> *AppName-v1.0.0.apk`
 */
public object Sha256SumsParser {
    private val SHA256_LINE_REGEX = Regex("""^([0-9a-fA-F]{64})\s+\*?(.+)$""")

    public fun parseExpectedHash(
        sumsContent: String,
        targetFileName: String,
    ): String? {
        val normalizedTarget = targetFileName.trim().lowercase(Locale.ROOT)
        if (normalizedTarget.isEmpty() || sumsContent.isBlank()) {
            return null
        }

        return sumsContent
            .lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") }
            .mapNotNull { line -> SHA256_LINE_REGEX.matchEntire(line) }
            .firstNotNullOfOrNull { match ->
                val hexDigest = match.groupValues[1].lowercase(Locale.ROOT)
                val fileToken =
                    match.groupValues[2]
                        .trim()
                        .removePrefix("./")
                        .substringAfterLast('/')
                        .substringAfterLast('\\')
                        .lowercase(Locale.ROOT)
                hexDigest.takeIf { fileToken == normalizedTarget }
            }
    }
}
