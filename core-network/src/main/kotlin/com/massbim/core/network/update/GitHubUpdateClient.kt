package com.massbim.core.network.update

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import java.util.Locale
import kotlin.coroutines.coroutineContext

public data class GitHubUpdateConfig(
    val owner: String,
    val repo: String,
    val apkNamePrefix: String,
    val userAgentAppName: String,
    val currentVersionName: String,
    val sha256SumsFileName: String = DEFAULT_SHA256_SUMS_FILE,
    val versionJsonFileName: String = DEFAULT_VERSION_JSON_FILE,
) {
    public val latestReleaseUrl: String
        get() = "https://api.github.com/repos/${owner.trim()}/${repo.trim()}/releases/latest"

    public val latestVersionJsonUrl: String
        get() = "https://github.com/${owner.trim()}/${repo.trim()}/releases/latest/download/${versionJsonFileName.trim()}"

    public val userAgent: String
        get() = "${userAgentAppName.trim()}-Android/${currentVersionName.trim()}"

    public companion object {
        public const val DEFAULT_SHA256_SUMS_FILE: String = "SHA256SUMS.txt"
        public const val DEFAULT_VERSION_JSON_FILE: String = "version.json"
    }
}

public data class ReleaseUpdateInfo(
    val versionTag: String,
    val releaseTitle: String,
    val changelog: String,
    val publishedAt: String,
    val apkName: String,
    val apkDownloadUrl: String,
    val apkSizeBytes: Long,
    val sha256SumsUrl: String,
)

public sealed interface GitHubReleaseCheckResult {
    public data class Fetched(
        val release: ReleaseUpdateInfo,
        val rawJson: String,
        val etag: String?,
    ) : GitHubReleaseCheckResult

    public data class NotModified(
        val release: ReleaseUpdateInfo,
        val etag: String?,
    ) : GitHubReleaseCheckResult

    public data class IncompleteRelease(
        val message: String,
    ) : GitHubReleaseCheckResult

    public data class NetworkError(
        val message: String,
    ) : GitHubReleaseCheckResult
}

/**
 * Klien GitHub Releases universal berbasis HttpURLConnection dengan dukungan ETag (If-None-Match),
 * fallback `version.json` saat API terkena batas (403/429), allowlist host HTTPS, dan batas ukuran unduhan.
 */
public object GitHubUpdateClient {
    private const val CONNECT_TIMEOUT_MS = 10_000
    private const val READ_TIMEOUT_MS = 15_000
    private const val DOWNLOAD_READ_TIMEOUT_MS = 30_000
    private const val MAX_CHECKSUM_BYTES = 256L * 1024L
    private const val MAX_APK_BYTES = 250L * 1024L * 1024L

    private val ALLOWED_HOSTS =
        setOf(
            "github.com",
            "api.github.com",
            "objects.githubusercontent.com",
            "raw.githubusercontent.com",
            "release-assets.githubusercontent.com",
        )

    public suspend fun checkLatestRelease(
        config: GitHubUpdateConfig,
        cachedEtag: String?,
        cachedReleaseJson: String?,
    ): GitHubReleaseCheckResult =
        withContext(Dispatchers.IO) {
            val firstAttempt =
                executeLatestReleaseRequest(
                    config = config,
                    etagToSend = cachedEtag,
                    cachedReleaseJson = cachedReleaseJson,
                )

            val resolved =
                if (firstAttempt is RetryWithoutEtag) {
                    when (
                        val fresh =
                            executeLatestReleaseRequest(
                                config = config,
                                etagToSend = null,
                                cachedReleaseJson = null,
                            )
                    ) {
                        is DirectResult -> fresh.result
                        is RetryWithoutEtag -> GitHubReleaseCheckResult.NetworkError("Data rilis cache tidak lengkap.")
                    }
                } else {
                    (firstAttempt as DirectResult).result
                }

            resolved
        }

    private sealed interface InternalRequestOutcome

    private data class DirectResult(
        val result: GitHubReleaseCheckResult,
    ) : InternalRequestOutcome

    private data object RetryWithoutEtag : InternalRequestOutcome

    private fun executeLatestReleaseRequest(
        config: GitHubUpdateConfig,
        etagToSend: String?,
        cachedReleaseJson: String?,
    ): InternalRequestOutcome {
        var connection: HttpURLConnection? = null
        return try {
            val url = URL(config.latestReleaseUrl)
            connection =
                (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = CONNECT_TIMEOUT_MS
                    readTimeout = READ_TIMEOUT_MS
                    instanceFollowRedirects = true
                    setRequestProperty("Accept", "application/vnd.github+json")
                    setRequestProperty("User-Agent", config.userAgent)
                    if (!etagToSend.isNullOrBlank()) {
                        setRequestProperty("If-None-Match", etagToSend)
                    }
                }

            val statusCode = connection.responseCode
            when (statusCode) {
                HttpURLConnection.HTTP_NOT_MODIFIED -> {
                    if (cachedReleaseJson.isNullOrBlank()) {
                        RetryWithoutEtag
                    } else {
                        val parsed = parseReleaseJson(cachedReleaseJson, config)
                        if (parsed == null) {
                            RetryWithoutEtag
                        } else {
                            DirectResult(
                                GitHubReleaseCheckResult.NotModified(
                                    release = parsed,
                                    etag = etagToSend,
                                ),
                            )
                        }
                    }
                }

                HttpURLConnection.HTTP_OK -> {
                    val responseBody =
                        connection.inputStream.bufferedReader(StandardCharsets.UTF_8).use {
                            it.readText()
                        }
                    val responseEtag = connection.getHeaderField("ETag")?.takeIf { it.isNotBlank() }
                    val parsed = parseReleaseJson(responseBody, config)
                    if (parsed == null) {
                        DirectResult(
                            GitHubReleaseCheckResult.IncompleteRelease(
                                "Rilis GitHub belum menyertakan aset APK (${config.apkNamePrefix}*.apk) atau ${config.sha256SumsFileName}.",
                            ),
                        )
                    } else {
                        DirectResult(
                            GitHubReleaseCheckResult.Fetched(
                                release = parsed,
                                rawJson = responseBody,
                                etag = responseEtag,
                            ),
                        )
                    }
                }

                HttpURLConnection.HTTP_FORBIDDEN, 429 -> {
                    DirectResult(fetchVersionJsonFallback(config))
                }

                else -> {
                    DirectResult(
                        GitHubReleaseCheckResult.NetworkError("GitHub API merespons kode HTTP $statusCode."),
                    )
                }
            }
        } catch (io: IOException) {
            DirectResult(
                GitHubReleaseCheckResult.NetworkError(
                    io.localizedMessage ?: "Tidak dapat terhubung ke GitHub.",
                ),
            )
        } catch (throwable: Throwable) {
            DirectResult(
                GitHubReleaseCheckResult.NetworkError(
                    throwable.localizedMessage ?: "Gagal memeriksa pembaruan.",
                ),
            )
        } finally {
            connection?.disconnect()
        }
    }

    private fun fetchVersionJsonFallback(config: GitHubUpdateConfig): GitHubReleaseCheckResult {
        var connection: HttpURLConnection? = null
        return try {
            val url = URL(config.latestVersionJsonUrl)
            connection =
                (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = CONNECT_TIMEOUT_MS
                    readTimeout = READ_TIMEOUT_MS
                    instanceFollowRedirects = true
                    setRequestProperty("Accept", "application/json")
                    setRequestProperty("User-Agent", config.userAgent)
                }
            val code = connection.responseCode
            if (code != HttpURLConnection.HTTP_OK) {
                return GitHubReleaseCheckResult.NetworkError(
                    "GitHub API terkena batas dan cadangan version.json gagal (HTTP $code).",
                )
            }
            val body = connection.inputStream.bufferedReader(StandardCharsets.UTF_8).use { it.readText() }
            val parsed =
                parseVersionJsonFallback(body, config)
                    ?: return GitHubReleaseCheckResult.IncompleteRelease(
                        "Format cadangan version.json tidak lengkap.",
                    )
            GitHubReleaseCheckResult.Fetched(
                release = parsed,
                rawJson = body,
                etag = null,
            )
        } catch (throwable: Throwable) {
            GitHubReleaseCheckResult.NetworkError(
                throwable.localizedMessage ?: "Gagal memuat cadangan version.json.",
            )
        } finally {
            connection?.disconnect()
        }
    }

    private fun parseVersionJsonFallback(
        rawJson: String,
        config: GitHubUpdateConfig,
    ): ReleaseUpdateInfo? {
        return try {
            val root = JSONObject(rawJson)
            val versionTag =
                root
                    .optString("tag", "")
                    .ifBlank { root.optString("version", "") }
                    .ifBlank { root.optString("tag_name", "") }
                    .trim()
            val apkName =
                root
                    .optString("apkName", "")
                    .ifBlank { root.optString("apk_name", "") }
                    .trim()
            val apkDownloadUrl =
                root
                    .optString("apkUrl", "")
                    .ifBlank { root.optString("download_url", "") }
                    .ifBlank {
                        if (apkName.isNotBlank()) {
                            "https://github.com/${config.owner.trim()}/${config.repo.trim()}/releases/latest/download/$apkName"
                        } else {
                            ""
                        }
                    }.trim()
            val sha256SumsUrl =
                root
                    .optString("sha256SumsUrl", "")
                    .ifBlank {
                        "https://github.com/${config.owner.trim()}/${config.repo.trim()}/releases/latest/download/${config.sha256SumsFileName.trim()}"
                    }.trim()

            if (versionTag.isBlank() || apkName.isBlank() || !isAllowedHttpsUrl(apkDownloadUrl) || !isAllowedHttpsUrl(sha256SumsUrl)) {
                return null
            }

            ReleaseUpdateInfo(
                versionTag = versionTag,
                releaseTitle = root.optString("title", versionTag).ifBlank { versionTag }.trim(),
                changelog = root.optString("changelog", root.optString("body", "")).trim(),
                publishedAt = root.optString("publishedAt", root.optString("published_at", "")).trim(),
                apkName = apkName,
                apkDownloadUrl = apkDownloadUrl,
                apkSizeBytes = root.optLong("apkSizeBytes", root.optLong("size", 0L)).coerceAtLeast(0L),
                sha256SumsUrl = sha256SumsUrl,
            )
        } catch (_: Throwable) {
            null
        }
    }

    public fun parseReleaseJson(
        rawJson: String,
        config: GitHubUpdateConfig,
    ): ReleaseUpdateInfo? {
        return try {
            val root = JSONObject(rawJson)
            val isDraft = root.optBoolean("draft", false)
            val tagName = root.optString("tag_name", "").trim()
            if (isDraft || tagName.isBlank()) return null

            val assetsArray = root.optJSONArray("assets") ?: return null
            val prefixLower = config.apkNamePrefix.trim().lowercase(Locale.ROOT)
            val sumsNameLower = config.sha256SumsFileName.trim().lowercase(Locale.ROOT)

            var apkName: String? = null
            var apkDownloadUrl: String? = null
            var apkSizeBytes = 0L
            var sha256SumsUrl: String? = null

            for (i in 0 until assetsArray.length()) {
                val asset = assetsArray.optJSONObject(i) ?: continue
                val name = asset.optString("name", "").trim()
                val downloadUrl = asset.optString("browser_download_url", "").trim()
                val nameLower = name.lowercase(Locale.ROOT)

                if (!isAllowedHttpsUrl(downloadUrl)) continue

                if (apkDownloadUrl == null && nameLower.startsWith(prefixLower) && nameLower.endsWith(".apk")) {
                    apkName = name
                    apkDownloadUrl = downloadUrl
                    apkSizeBytes = asset.optLong("size", 0L).coerceAtLeast(0L)
                } else if (sha256SumsUrl == null && nameLower == sumsNameLower) {
                    sha256SumsUrl = downloadUrl
                }
            }

            if (apkName == null || apkDownloadUrl == null || sha256SumsUrl == null) {
                return null
            }

            val releaseTitle = root.optString("name", "").ifBlank { tagName }.trim()
            val changelog = root.optString("body", "").trim()
            val publishedAt = root.optString("published_at", "").trim()

            ReleaseUpdateInfo(
                versionTag = tagName,
                releaseTitle = releaseTitle,
                changelog = changelog,
                publishedAt = publishedAt,
                apkName = apkName,
                apkDownloadUrl = apkDownloadUrl,
                apkSizeBytes = apkSizeBytes,
                sha256SumsUrl = sha256SumsUrl,
            )
        } catch (_: Throwable) {
            null
        }
    }

    public fun isAllowedHttpsUrl(urlString: String): Boolean {
        return try {
            val parsed = URL(urlString)
            if (!parsed.protocol.equals("https", ignoreCase = true)) return false
            val host = parsed.host.lowercase(Locale.ROOT)
            host in ALLOWED_HOSTS || host.endsWith(".githubusercontent.com")
        } catch (_: Throwable) {
            false
        }
    }

    public suspend fun downloadText(
        config: GitHubUpdateConfig,
        urlString: String,
    ): Result<String> =
        withContext(Dispatchers.IO) {
            if (!isAllowedHttpsUrl(urlString)) {
                return@withContext Result.failure(IllegalArgumentException("URL harus memakai HTTPS dari host GitHub yang diizinkan."))
            }
            var connection: HttpURLConnection? = null
            try {
                connection =
                    (URL(urlString).openConnection() as HttpURLConnection).apply {
                        requestMethod = "GET"
                        connectTimeout = CONNECT_TIMEOUT_MS
                        readTimeout = READ_TIMEOUT_MS
                        instanceFollowRedirects = true
                        setRequestProperty("User-Agent", config.userAgent)
                    }
                val code = connection.responseCode
                if (code != HttpURLConnection.HTTP_OK) {
                    return@withContext Result.failure(IOException("Gagal mengunduh checksum (HTTP $code)."))
                }
                val contentLength = connection.contentLengthLong
                if (contentLength > MAX_CHECKSUM_BYTES) {
                    return@withContext Result.failure(IOException("Ukuran berkas checksum melebihi batas aman."))
                }
                val text =
                    connection.inputStream.use { input ->
                        val buffer = ByteArray(MAX_CHECKSUM_BYTES.toInt() + 1)
                        var total = 0
                        while (total < buffer.size) {
                            val read = input.read(buffer, total, buffer.size - total)
                            if (read <= 0) break
                            total += read
                        }
                        if (total > MAX_CHECKSUM_BYTES.toInt()) {
                            return@withContext Result.failure(IOException("Ukuran berkas checksum melebihi batas aman."))
                        }
                        String(buffer, 0, total, StandardCharsets.UTF_8)
                    }
                Result.success(text)
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (throwable: Throwable) {
                Result.failure(throwable)
            } finally {
                connection?.disconnect()
            }
        }

    public suspend fun downloadApkWithProgress(
        config: GitHubUpdateConfig,
        urlString: String,
        destinationFile: File,
        expectedTotalBytes: Long,
        maxBytes: Long = MAX_APK_BYTES,
        onProgressPercent: suspend (Int) -> Unit,
    ): Result<File> =
        withContext(Dispatchers.IO) {
            if (!isAllowedHttpsUrl(urlString)) {
                return@withContext Result.failure(IllegalArgumentException("URL unduhan APK harus HTTPS dari host GitHub yang diizinkan."))
            }
            val parentDir = destinationFile.parentFile
            if (parentDir != null && !parentDir.exists() && !parentDir.mkdirs()) {
                return@withContext Result.failure(IOException("Gagal menyiapkan folder cache unduhan."))
            }
            if (destinationFile.exists()) {
                destinationFile.delete()
            }

            var connection: HttpURLConnection? = null
            try {
                connection =
                    (URL(urlString).openConnection() as HttpURLConnection).apply {
                        requestMethod = "GET"
                        connectTimeout = CONNECT_TIMEOUT_MS
                        readTimeout = DOWNLOAD_READ_TIMEOUT_MS
                        instanceFollowRedirects = true
                        setRequestProperty("User-Agent", config.userAgent)
                    }

                val code = connection.responseCode
                if (code != HttpURLConnection.HTTP_OK) {
                    return@withContext Result.failure(IOException("Gagal mengunduh APK (HTTP $code)."))
                }

                val contentLength = connection.contentLengthLong.takeIf { it > 0L } ?: expectedTotalBytes
                if (contentLength > maxBytes) {
                    return@withContext Result.failure(IOException("Ukuran APK melebihi batas maksimal yang diizinkan."))
                }
                var downloadedBytes = 0L
                var lastReportedPercent = -1

                onProgressPercent(0)

                connection.inputStream.use { input ->
                    destinationFile.outputStream().use { output ->
                        val buffer = ByteArray(16_384)
                        while (true) {
                            coroutineContext.ensureActive()
                            val read = input.read(buffer)
                            if (read <= 0) break
                            downloadedBytes += read
                            if (downloadedBytes > maxBytes) {
                                throw IOException("Ukuran unduhan APK melebihi batas maksimal yang diizinkan.")
                            }
                            output.write(buffer, 0, read)

                            if (contentLength > 0L) {
                                val percent = ((downloadedBytes * 100L) / contentLength).toInt().coerceIn(0, 100)
                                if (percent != lastReportedPercent) {
                                    lastReportedPercent = percent
                                    onProgressPercent(percent)
                                }
                            }
                        }
                        output.flush()
                    }
                }

                onProgressPercent(100)
                Result.success(destinationFile)
            } catch (cancel: CancellationException) {
                if (destinationFile.exists()) destinationFile.delete()
                throw cancel
            } catch (throwable: Throwable) {
                if (destinationFile.exists()) destinationFile.delete()
                Result.failure(throwable)
            } finally {
                connection?.disconnect()
            }
        }
}
