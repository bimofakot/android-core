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
) {
    public val latestReleaseUrl: String
        get() = "https://api.github.com/repos/${owner.trim()}/${repo.trim()}/releases/latest"

    public val userAgent: String
        get() = "${userAgentAppName.trim()}-Android/${currentVersionName.trim()}"

    public companion object {
        public const val DEFAULT_SHA256_SUMS_FILE: String = "SHA256SUMS.txt"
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
 * Klien GitHub Releases universal berbasis HttpURLConnection dengan dukungan ETag (If-None-Match)
 * dan parsing JSON via org.json.JSONObject (tanpa dependency kotlinx.serialization).
 */
public object GitHubUpdateClient {

    private const val CONNECT_TIMEOUT_MS = 10_000
    private const val READ_TIMEOUT_MS = 15_000
    private const val DOWNLOAD_READ_TIMEOUT_MS = 30_000

    public suspend fun checkLatestRelease(
        config: GitHubUpdateConfig,
        cachedEtag: String?,
        cachedReleaseJson: String?,
    ): GitHubReleaseCheckResult = withContext(Dispatchers.IO) {
        val firstAttempt = executeLatestReleaseRequest(
            config = config,
            etagToSend = cachedEtag,
            cachedReleaseJson = cachedReleaseJson,
        )

        if (firstAttempt is RetryWithoutEtag) {
            return@withContext when (
                val fresh = executeLatestReleaseRequest(
                    config = config,
                    etagToSend = null,
                    cachedReleaseJson = null,
                )
            ) {
                is DirectResult -> fresh.result
                is RetryWithoutEtag -> GitHubReleaseCheckResult.NetworkError("Data rilis cache tidak lengkap.")
            }
        }

        when (firstAttempt) {
            is DirectResult -> firstAttempt.result
            is RetryWithoutEtag -> GitHubReleaseCheckResult.NetworkError("Data rilis cache tidak lengkap.")
        }
    }

    private sealed interface InternalRequestOutcome
    private data class DirectResult(val result: GitHubReleaseCheckResult) : InternalRequestOutcome
    private data object RetryWithoutEtag : InternalRequestOutcome

    private fun executeLatestReleaseRequest(
        config: GitHubUpdateConfig,
        etagToSend: String?,
        cachedReleaseJson: String?,
    ): InternalRequestOutcome {
        var connection: HttpURLConnection? = null
        return try {
            val url = URL(config.latestReleaseUrl)
            connection = (url.openConnection() as HttpURLConnection).apply {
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
                    val responseBody = connection.inputStream.bufferedReader(StandardCharsets.UTF_8).use {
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

                if (!downloadUrl.startsWith("https://")) continue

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

    public suspend fun downloadText(
        config: GitHubUpdateConfig,
        urlString: String,
    ): Result<String> = withContext(Dispatchers.IO) {
        if (!urlString.startsWith("https://")) {
            return@withContext Result.failure(IllegalArgumentException("URL harus memakai HTTPS."))
        }
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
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
            val text = connection.inputStream.bufferedReader(StandardCharsets.UTF_8).use { it.readText() }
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
        onProgressPercent: suspend (Int) -> Unit,
    ): Result<File> = withContext(Dispatchers.IO) {
        if (!urlString.startsWith("https://")) {
            return@withContext Result.failure(IllegalArgumentException("URL unduhan APK harus HTTPS."))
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
            connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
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
                        output.write(buffer, 0, read)
                        downloadedBytes += read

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
