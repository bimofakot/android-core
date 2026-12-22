package com.massbim.core.network.update

import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.MalformedURLException
import java.net.URL
import java.nio.charset.StandardCharsets
import java.util.Locale
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

public data class GitHubUpdateConfig(
    val owner: String,
    val repo: String,
    val apkNamePrefix: String,
    val userAgentAppName: String,
    val currentVersionName: String,
    val sha256SumsFileName: String = DEFAULT_SHA256_SUMS_FILE,
    val versionJsonFileName: String = DEFAULT_VERSION_JSON_FILE
) {
    public val latestReleaseUrl: String
        get() = "https://api.github.com/repos/${owner.trim()}/${repo.trim()}/releases/latest"

    public val latestVersionJsonUrl: String
        get() =
            "https://github.com/${owner.trim()}/${repo.trim()}/" +
                "releases/latest/download/${versionJsonFileName.trim()}"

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
    val sha256SumsUrl: String
)

public enum class UpdateCheckErrorReason {
    NETWORK_IO,
    HTTP_ERROR,
    INVALID_RESPONSE,
    INCOMPLETE_RELEASE,
    INVALID_URL,
    SECURITY_ERROR
}

public enum class UpdateDownloadErrorReason {
    NETWORK_IO,
    HTTP_ERROR,
    INVALID_URL,
    SECURITY_ERROR,
    INVALID_RESPONSE,
    FILE_IO
}

public class UpdateDownloadException(
    public val reason: UpdateDownloadErrorReason,
    message: String,
    cause: Throwable? = null
) : IOException(message, cause)

public sealed interface GitHubReleaseCheckResult {
    public data class Fetched(val release: ReleaseUpdateInfo, val rawJson: String, val etag: String?) :
        GitHubReleaseCheckResult

    public data class NotModified(val release: ReleaseUpdateInfo, val etag: String?) : GitHubReleaseCheckResult

    public data class IncompleteRelease(
        val message: String,
        val reason: UpdateCheckErrorReason = UpdateCheckErrorReason.INCOMPLETE_RELEASE
    ) : GitHubReleaseCheckResult

    public data class NetworkError(
        val message: String,
        val reason: UpdateCheckErrorReason = UpdateCheckErrorReason.NETWORK_IO
    ) : GitHubReleaseCheckResult
}

/**
 * Klien GitHub Releases universal berbasis HttpURLConnection dengan dukungan ETag (If-None-Match),
 * fallback `version.json` saat API terkena batas (403/429), allowlist host HTTPS per-hop redirect,
 * dan batas ukuran unduhan.
 */
public object GitHubUpdateClient {
    private const val CONNECT_TIMEOUT_MS = 10_000
    private const val READ_TIMEOUT_MS = 15_000
    private const val HTTP_TOO_MANY_REQUESTS = 429
    private const val MAX_CHECKSUM_BYTES = 256L * 1024L
    private const val MAX_APK_BYTES = 250L * 1024L * 1024L

    private val ALLOWED_HOSTS =
        setOf(
            "github.com",
            "api.github.com",
            "objects.githubusercontent.com",
            "raw.githubusercontent.com",
            "release-assets.githubusercontent.com"
        )

    public suspend fun checkLatestRelease(
        config: GitHubUpdateConfig,
        cachedEtag: String?,
        cachedReleaseJson: String?
    ): GitHubReleaseCheckResult = withContext(Dispatchers.IO) {
        val firstAttempt =
            executeLatestReleaseRequest(
                config = config,
                etagToSend = cachedEtag,
                cachedReleaseJson = cachedReleaseJson
            )

        if (firstAttempt is RetryWithoutEtag) {
            when (
                val fresh =
                    executeLatestReleaseRequest(
                        config = config,
                        etagToSend = null,
                        cachedReleaseJson = null
                    )
            ) {
                is DirectResult -> fresh.result
                is RetryWithoutEtag ->
                    GitHubReleaseCheckResult.NetworkError(
                        message = "Data rilis cache tidak lengkap.",
                        reason = UpdateCheckErrorReason.INVALID_RESPONSE
                    )
            }
        } else {
            (firstAttempt as DirectResult).result
        }
    }

    private sealed interface InternalRequestOutcome

    private data class DirectResult(val result: GitHubReleaseCheckResult) : InternalRequestOutcome

    private data object RetryWithoutEtag : InternalRequestOutcome

    private data class ParsedReleaseAssets(
        val apkName: String,
        val apkDownloadUrl: String,
        val apkSizeBytes: Long,
        val sha256SumsUrl: String
    )

    private fun executeLatestReleaseRequest(
        config: GitHubUpdateConfig,
        etagToSend: String?,
        cachedReleaseJson: String?
    ): InternalRequestOutcome {
        var connection: HttpURLConnection? = null
        return try {
            connection = openLatestReleaseConnection(config, etagToSend, CONNECT_TIMEOUT_MS, READ_TIMEOUT_MS)
            handleLatestReleaseResponse(connection, config, etagToSend, cachedReleaseJson)
        } catch (io: IOException) {
            DirectResult(
                GitHubReleaseCheckResult.NetworkError(
                    message = io.localizedMessage ?: "Tidak dapat terhubung ke GitHub.",
                    reason = UpdateCheckErrorReason.NETWORK_IO
                )
            )
        } catch (sec: SecurityException) {
            DirectResult(
                GitHubReleaseCheckResult.NetworkError(
                    message = sec.localizedMessage ?: "Akses jaringan ditolak.",
                    reason = UpdateCheckErrorReason.SECURITY_ERROR
                )
            )
        } finally {
            connection?.disconnect()
        }
    }

    private fun handleLatestReleaseResponse(
        connection: HttpURLConnection,
        config: GitHubUpdateConfig,
        etagToSend: String?,
        cachedReleaseJson: String?
    ): InternalRequestOutcome = when (val statusCode = connection.responseCode) {
        HttpURLConnection.HTTP_NOT_MODIFIED -> {
            val parsed = parseReleaseJson(cachedReleaseJson.orEmpty(), config)
            if (parsed == null) {
                RetryWithoutEtag
            } else {
                DirectResult(GitHubReleaseCheckResult.NotModified(release = parsed, etag = etagToSend))
            }
        }
        HttpURLConnection.HTTP_OK -> {
            val responseBody = connection.inputStream.bufferedReader(StandardCharsets.UTF_8).use { it.readText() }
            val parsed = parseReleaseJson(responseBody, config)
            val outcome =
                if (parsed == null) {
                    GitHubReleaseCheckResult.IncompleteRelease(
                        message =
                        "Rilis GitHub belum menyertakan aset APK (${config.apkNamePrefix}*.apk) " +
                            "atau ${config.sha256SumsFileName}.",
                        reason = UpdateCheckErrorReason.INCOMPLETE_RELEASE
                    )
                } else {
                    GitHubReleaseCheckResult.Fetched(
                        release = parsed,
                        rawJson = responseBody,
                        etag = connection.getHeaderField("ETag")?.ifBlank { null }
                    )
                }
            DirectResult(outcome)
        }
        HttpURLConnection.HTTP_FORBIDDEN, HTTP_TOO_MANY_REQUESTS -> {
            DirectResult(fetchVersionJsonFallback(config))
        }
        else -> {
            DirectResult(
                GitHubReleaseCheckResult.NetworkError(
                    message = "GitHub API merespons kode HTTP $statusCode.",
                    reason = UpdateCheckErrorReason.HTTP_ERROR
                )
            )
        }
    }

    private fun fetchVersionJsonFallback(config: GitHubUpdateConfig): GitHubReleaseCheckResult {
        var connection: HttpURLConnection? = null
        return try {
            connection =
                openValidatedConnection(
                    initialUrl = config.latestVersionJsonUrl,
                    acceptHeader = "application/json",
                    userAgent = config.userAgent,
                    connectTimeoutMs = CONNECT_TIMEOUT_MS,
                    readTimeoutMs = READ_TIMEOUT_MS
                )
            readVersionJsonFallbackResponse(connection, config)
        } catch (dl: UpdateDownloadException) {
            val checkReason =
                when (dl.reason) {
                    UpdateDownloadErrorReason.INVALID_URL -> UpdateCheckErrorReason.INVALID_URL
                    UpdateDownloadErrorReason.SECURITY_ERROR -> UpdateCheckErrorReason.SECURITY_ERROR
                    UpdateDownloadErrorReason.HTTP_ERROR -> UpdateCheckErrorReason.HTTP_ERROR
                    else -> UpdateCheckErrorReason.NETWORK_IO
                }
            GitHubReleaseCheckResult.NetworkError(
                message = dl.localizedMessage ?: "Gagal memuat cadangan version.json.",
                reason = checkReason
            )
        } catch (io: IOException) {
            GitHubReleaseCheckResult.NetworkError(
                message = io.localizedMessage ?: "Gagal memuat cadangan version.json.",
                reason = UpdateCheckErrorReason.NETWORK_IO
            )
        } catch (sec: SecurityException) {
            GitHubReleaseCheckResult.NetworkError(
                message = sec.localizedMessage ?: "Akses jaringan ditolak.",
                reason = UpdateCheckErrorReason.SECURITY_ERROR
            )
        } catch (arg: IllegalArgumentException) {
            GitHubReleaseCheckResult.NetworkError(
                message = arg.localizedMessage ?: "URL version.json tidak valid.",
                reason = UpdateCheckErrorReason.INVALID_URL
            )
        } finally {
            connection?.disconnect()
        }
    }

    internal fun parseVersionJsonFallback(rawJson: String, config: GitHubUpdateConfig): ReleaseUpdateInfo? {
        if (rawJson.isBlank()) return null
        val root = try {
            JSONObject(rawJson)
        } catch (_: JSONException) {
            return null
        }

        val versionTag = firstNonBlank(root, "versionTag", "latestVersion", "tag", "version", "tag_name")
        if (versionTag.isEmpty()) return null

        val baseDownloadUrl =
            "https://github.com/${config.owner.trim()}/${config.repo.trim()}/releases/latest/download"
        val rawApkName = firstNonBlank(root, "apkName", "apk_name")
        val apkDownloadUrl =
            firstNonBlank(root, "apkDownloadUrl", "url", "apkUrl", "download_url")
                .ifEmpty { if (rawApkName.isNotEmpty()) "$baseDownloadUrl/$rawApkName" else "" }
        val sha256SumsUrl =
            firstNonBlank(root, "sha256SumsUrl")
                .ifEmpty { "$baseDownloadUrl/${config.sha256SumsFileName.trim()}" }
        if (!isAllowedHttpsUrl(apkDownloadUrl) || !isAllowedHttpsUrl(sha256SumsUrl)) return null

        val apkName = rawApkName.ifEmpty { extractApkNameFromUrl(apkDownloadUrl) }
        if (apkName.isEmpty()) return null

        return ReleaseUpdateInfo(
            versionTag = versionTag,
            releaseTitle =
            firstNonBlank(root, "releaseTitle", "title")
                .ifEmpty { "${config.userAgentAppName.trim()} $versionTag".trim() },
            changelog = extractFallbackChangelog(root),
            publishedAt = firstNonBlank(root, "publishedAt", "published_at"),
            apkName = apkName,
            apkDownloadUrl = apkDownloadUrl,
            apkSizeBytes = root.optLong("apkSizeBytes", root.optLong("size", 0L)).coerceAtLeast(0L),
            sha256SumsUrl = sha256SumsUrl
        )
    }

    public fun parseReleaseJson(rawJson: String, config: GitHubUpdateConfig): ReleaseUpdateInfo? {
        val root =
            try {
                JSONObject(rawJson)
            } catch (_: JSONException) {
                return null
            }
        val isDraft = root.optBoolean("draft", false)
        val tagName = root.optString("tag_name", "").trim()
        if (isDraft || tagName.isBlank()) return null

        val assetsArray = root.optJSONArray("assets") ?: return null
        val assets = extractReleaseAssets(assetsArray, config) ?: return null

        return ReleaseUpdateInfo(
            versionTag = tagName,
            releaseTitle = root.optString("name", "").ifBlank { tagName }.trim(),
            changelog = root.optString("body", "").trim(),
            publishedAt = root.optString("published_at", "").trim(),
            apkName = assets.apkName,
            apkDownloadUrl = assets.apkDownloadUrl,
            apkSizeBytes = assets.apkSizeBytes,
            sha256SumsUrl = assets.sha256SumsUrl
        )
    }

    private fun extractReleaseAssets(assetsArray: JSONArray, config: GitHubUpdateConfig): ParsedReleaseAssets? {
        val prefixLower = config.apkNamePrefix.trim().lowercase(Locale.ROOT)
        val sumsNameLower = config.sha256SumsFileName.trim().lowercase(Locale.ROOT)
        var apkName: String? = null
        var apkDownloadUrl: String? = null
        var apkSizeBytes = 0L
        var sha256SumsUrl: String? = null

        for (i in 0 until assetsArray.length()) {
            val asset = assetsArray.optJSONObject(i)
            if (asset != null) {
                val name = asset.optString("name", "").trim()
                val downloadUrl = asset.optString("browser_download_url", "").trim()
                if (isAllowedHttpsUrl(downloadUrl)) {
                    val nameLower = name.lowercase(Locale.ROOT)
                    if (apkDownloadUrl == null && nameLower.startsWith(prefixLower) && nameLower.endsWith(".apk")) {
                        apkName = name
                        apkDownloadUrl = downloadUrl
                        apkSizeBytes = asset.optLong("size", 0L).coerceAtLeast(0L)
                    } else if (sha256SumsUrl == null && nameLower == sumsNameLower) {
                        sha256SumsUrl = downloadUrl
                    }
                }
            }
        }

        return if (apkName != null && apkDownloadUrl != null && sha256SumsUrl != null) {
            ParsedReleaseAssets(
                apkName = apkName,
                apkDownloadUrl = apkDownloadUrl,
                apkSizeBytes = apkSizeBytes,
                sha256SumsUrl = sha256SumsUrl
            )
        } else {
            null
        }
    }

    public fun isAllowedHttpsUrl(urlString: String): Boolean {
        return try {
            val parsed = URL(urlString)
            if (!parsed.protocol.equals("https", ignoreCase = true)) return false
            val host = parsed.host.lowercase(Locale.ROOT)
            host in ALLOWED_HOSTS || host.endsWith(".githubusercontent.com")
        } catch (_: MalformedURLException) {
            false
        } catch (_: IllegalArgumentException) {
            false
        }
    }

    public suspend fun downloadText(config: GitHubUpdateConfig, urlString: String): Result<String> =
        withContext(Dispatchers.IO) {
            if (!isAllowedHttpsUrl(urlString)) {
                return@withContext Result.failure(
                    UpdateDownloadException(
                        reason = UpdateDownloadErrorReason.INVALID_URL,
                        message = "URL harus memakai HTTPS dari host GitHub yang diizinkan."
                    )
                )
            }
            var connection: HttpURLConnection? = null
            try {
                connection =
                    openValidatedConnection(
                        initialUrl = urlString,
                        acceptHeader = null,
                        userAgent = config.userAgent,
                        connectTimeoutMs = CONNECT_TIMEOUT_MS,
                        readTimeoutMs = READ_TIMEOUT_MS
                    )
                val code = connection.responseCode
                when {
                    code != HttpURLConnection.HTTP_OK ->
                        Result.failure(
                            UpdateDownloadException(
                                reason = UpdateDownloadErrorReason.HTTP_ERROR,
                                message = "Gagal mengunduh checksum (HTTP $code)."
                            )
                        )
                    connection.contentLengthLong > MAX_CHECKSUM_BYTES ->
                        Result.failure(
                            UpdateDownloadException(
                                reason = UpdateDownloadErrorReason.INVALID_RESPONSE,
                                message = "Ukuran berkas checksum melebihi batas aman."
                            )
                        )
                    else -> Result.success(
                        connection.inputStream.use {
                            readChecksumText(it, MAX_CHECKSUM_BYTES.toInt())
                        }
                    )
                }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (dl: UpdateDownloadException) {
                Result.failure(dl)
            } catch (io: IOException) {
                Result.failure(toDownloadException(io, isApk = false))
            } catch (sec: SecurityException) {
                Result.failure(toDownloadException(sec, isApk = false))
            } catch (arg: IllegalArgumentException) {
                Result.failure(toDownloadException(arg, isApk = false))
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
        onProgressPercent: suspend (Int) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        if (!isAllowedHttpsUrl(urlString)) {
            return@withContext Result.failure(
                UpdateDownloadException(
                    reason = UpdateDownloadErrorReason.INVALID_URL,
                    message = "URL unduhan APK harus HTTPS dari host GitHub yang diizinkan."
                )
            )
        }
        destinationFile.parentFile?.mkdirs()
        destinationFile.delete()
        executeApkDownload(
            config = config,
            urlString = urlString,
            destinationFile = destinationFile,
            expectedTotalBytes = expectedTotalBytes,
            maxBytes = maxBytes,
            onProgressPercent = onProgressPercent
        )
    }
}

private fun readVersionJsonFallbackResponse(
    connection: HttpURLConnection,
    config: GitHubUpdateConfig
): GitHubReleaseCheckResult {
    val code = connection.responseCode
    if (code != HttpURLConnection.HTTP_OK) {
        return GitHubReleaseCheckResult.NetworkError(
            message = "GitHub API terkena batas dan cadangan version.json gagal (HTTP $code).",
            reason = UpdateCheckErrorReason.HTTP_ERROR
        )
    }
    val body = connection.inputStream.bufferedReader(StandardCharsets.UTF_8).use { it.readText() }
    val parsed = GitHubUpdateClient.parseVersionJsonFallback(body, config)
    return if (parsed == null) {
        GitHubReleaseCheckResult.IncompleteRelease(
            message = "Format cadangan version.json tidak lengkap.",
            reason = UpdateCheckErrorReason.INCOMPLETE_RELEASE
        )
    } else {
        GitHubReleaseCheckResult.Fetched(release = parsed, rawJson = body, etag = null)
    }
}

private fun firstNonBlank(root: JSONObject, vararg keys: String): String {
    for (key in keys) {
        val value = root.optString(key, "").trim()
        if (value.isNotEmpty()) return value
    }
    return ""
}

internal fun resolveValidatedRedirectUrl(currentUrl: String, locationHeader: String?): String? {
    val rawLocation = locationHeader?.trim().orEmpty()
    if (rawLocation.isEmpty()) return null
    val resolved =
        try {
            URL(URL(currentUrl), rawLocation).toString()
        } catch (_: MalformedURLException) {
            return null
        } catch (_: IllegalArgumentException) {
            return null
        }
    return resolved.takeIf { GitHubUpdateClient.isAllowedHttpsUrl(it) }
}

private fun openValidatedConnection(
    initialUrl: String,
    acceptHeader: String?,
    userAgent: String,
    connectTimeoutMs: Int,
    readTimeoutMs: Int,
    connectionFactory: (String) -> HttpURLConnection = { url -> URL(url).openConnection() as HttpURLConnection }
): HttpURLConnection {
    var currentUrl: String? = initialUrl
    var hop = 0
    while (currentUrl != null && hop <= GitHubUpdateClientDefaults.MAX_REDIRECT_HOPS) {
        if (!GitHubUpdateClient.isAllowedHttpsUrl(currentUrl)) {
            throw UpdateDownloadException(
                reason = UpdateDownloadErrorReason.INVALID_URL,
                message = "URL atau redirect harus memakai HTTPS dari host GitHub yang diizinkan."
            )
        }
        val connection =
            connectionFactory(currentUrl).apply {
                requestMethod = "GET"
                connectTimeout = connectTimeoutMs
                readTimeout = readTimeoutMs
                instanceFollowRedirects = false
                if (!acceptHeader.isNullOrBlank()) {
                    setRequestProperty("Accept", acceptHeader)
                }
                setRequestProperty("User-Agent", userAgent)
            }
        val code = connection.responseCode
        val isRedirect =
            code == HttpURLConnection.HTTP_MOVED_PERM ||
                code == HttpURLConnection.HTTP_MOVED_TEMP ||
                code == HttpURLConnection.HTTP_SEE_OTHER ||
                code == GitHubUpdateClientDefaults.HTTP_TEMP_REDIRECT ||
                code == GitHubUpdateClientDefaults.HTTP_PERM_REDIRECT
        if (!isRedirect) return connection

        val nextUrl = resolveValidatedRedirectUrl(currentUrl, connection.getHeaderField("Location"))
        connection.disconnect()
        currentUrl = nextUrl
        hop++
    }
    throw UpdateDownloadException(
        reason = if (currentUrl ==
            null
        ) {
            UpdateDownloadErrorReason.INVALID_URL
        } else {
            UpdateDownloadErrorReason.HTTP_ERROR
        },
        message =
        if (currentUrl == null) {
            "Redirect mengarah ke URL tidak valid atau host yang tidak diizinkan."
        } else {
            "Terlalu banyak redirect saat menghubungi GitHub."
        }
    )
}

private fun extractApkNameFromUrl(urlString: String): String {
    val path =
        try {
            URL(urlString).path
        } catch (_: MalformedURLException) {
            return ""
        }
    val lastSegment = path.substringAfterLast('/').trim()
    return if (lastSegment.endsWith(".apk", ignoreCase = true)) lastSegment else ""
}

private fun extractFallbackChangelog(root: JSONObject): String {
    val canonical = root.optString("changelog", "").trim()
    if (canonical.isNotEmpty()) return canonical
    val legacyBody = root.optString("body", "").trim()
    if (legacyBody.isNotEmpty()) return legacyBody

    val rawNotes = root.opt("releaseNotes") ?: return ""
    return when (rawNotes) {
        is String -> rawNotes.trim()
        is JSONArray ->
            buildList {
                for (index in 0 until rawNotes.length()) {
                    val line = rawNotes.optString(index).trim()
                    if (line.isNotEmpty()) add(line)
                }
            }.joinToString(separator = "\n")
        else -> ""
    }
}

private fun openLatestReleaseConnection(
    config: GitHubUpdateConfig,
    etagToSend: String?,
    connectTimeoutMs: Int,
    readTimeoutMs: Int
): HttpURLConnection = (URL(config.latestReleaseUrl).openConnection() as HttpURLConnection).apply {
    requestMethod = "GET"
    connectTimeout = connectTimeoutMs
    readTimeout = readTimeoutMs
    instanceFollowRedirects = true
    setRequestProperty("Accept", "application/vnd.github+json")
    setRequestProperty("User-Agent", config.userAgent)
    if (!etagToSend.isNullOrBlank()) {
        setRequestProperty("If-None-Match", etagToSend)
    }
}

private suspend fun executeApkDownload(
    config: GitHubUpdateConfig,
    urlString: String,
    destinationFile: File,
    expectedTotalBytes: Long,
    maxBytes: Long,
    onProgressPercent: suspend (Int) -> Unit
): Result<File> {
    var connection: HttpURLConnection? = null
    return try {
        connection =
            openValidatedConnection(
                initialUrl = urlString,
                acceptHeader = null,
                userAgent = config.userAgent,
                connectTimeoutMs = GitHubUpdateClientDefaults.CONNECT_TIMEOUT_MS,
                readTimeoutMs = GitHubUpdateClientDefaults.DOWNLOAD_READ_TIMEOUT_MS
            )
        val code = connection.responseCode
        val rawLength = connection.contentLengthLong
        val contentLength = if (rawLength > 0L) rawLength else expectedTotalBytes
        when {
            code != HttpURLConnection.HTTP_OK ->
                Result.failure(
                    UpdateDownloadException(
                        reason = UpdateDownloadErrorReason.HTTP_ERROR,
                        message = "Gagal mengunduh APK (HTTP $code)."
                    )
                )
            contentLength > maxBytes ->
                Result.failure(
                    UpdateDownloadException(
                        reason = UpdateDownloadErrorReason.INVALID_RESPONSE,
                        message = "Ukuran APK melebihi batas maksimal yang diizinkan."
                    )
                )
            else -> {
                onProgressPercent(0)
                connection.inputStream.use { input ->
                    streamApkToFile(input, destinationFile, contentLength, maxBytes, onProgressPercent)
                }
                onProgressPercent(GitHubUpdateClientDefaults.FULL_PROGRESS_PERCENT)
                Result.success(destinationFile)
            }
        }
    } catch (cancel: CancellationException) {
        destinationFile.delete()
        throw cancel
    } catch (dl: UpdateDownloadException) {
        destinationFile.delete()
        Result.failure(dl)
    } catch (io: IOException) {
        destinationFile.delete()
        Result.failure(toDownloadException(io, isApk = true))
    } catch (sec: SecurityException) {
        destinationFile.delete()
        Result.failure(toDownloadException(sec, isApk = true))
    } catch (arg: IllegalArgumentException) {
        destinationFile.delete()
        Result.failure(toDownloadException(arg, isApk = true))
    } finally {
        connection?.disconnect()
    }
}

private object GitHubUpdateClientDefaults {
    const val CONNECT_TIMEOUT_MS = 10_000
    const val DOWNLOAD_READ_TIMEOUT_MS = 30_000
    const val FULL_PROGRESS_PERCENT = 100
    const val APK_BUFFER_BYTES = 16_384
    const val MAX_REDIRECT_HOPS = 5
    const val HTTP_TEMP_REDIRECT = 307
    const val HTTP_PERM_REDIRECT = 308
}

private suspend fun streamApkToFile(
    input: InputStream,
    destinationFile: File,
    contentLength: Long,
    maxBytes: Long,
    onProgressPercent: suspend (Int) -> Unit
) {
    var downloadedBytes = 0L
    var lastReportedPercent = -1
    destinationFile.outputStream().use { output ->
        val buffer = ByteArray(GitHubUpdateClientDefaults.APK_BUFFER_BYTES)
        while (true) {
            coroutineContext.ensureActive()
            val read = input.read(buffer)
            if (read <= 0) break
            downloadedBytes += read
            if (downloadedBytes > maxBytes) {
                throw UpdateDownloadException(
                    reason = UpdateDownloadErrorReason.INVALID_RESPONSE,
                    message = "Ukuran unduhan APK melebihi batas maksimal yang diizinkan."
                )
            }
            output.write(buffer, 0, read)
            if (contentLength > 0L) {
                val percent =
                    ((downloadedBytes * GitHubUpdateClientDefaults.FULL_PROGRESS_PERCENT.toLong()) / contentLength)
                        .toInt()
                        .coerceIn(0, GitHubUpdateClientDefaults.FULL_PROGRESS_PERCENT)
                if (percent != lastReportedPercent) {
                    lastReportedPercent = percent
                    onProgressPercent(percent)
                }
            }
        }
        output.flush()
    }
}

private fun toDownloadException(error: Exception, isApk: Boolean): UpdateDownloadException = when (error) {
    is UpdateDownloadException -> error
    is IOException ->
        UpdateDownloadException(
            reason = if (isApk) UpdateDownloadErrorReason.FILE_IO else UpdateDownloadErrorReason.NETWORK_IO,
            message =
            error.localizedMessage
                ?: if (isApk) "Gagal mengunduh atau menyimpan berkas APK." else "Gagal mengunduh teks dari GitHub.",
            cause = error
        )
    is SecurityException ->
        UpdateDownloadException(
            reason = UpdateDownloadErrorReason.SECURITY_ERROR,
            message =
            error.localizedMessage
                ?: if (isApk) "Akses jaringan atau berkas ditolak." else "Akses jaringan ditolak.",
            cause = error
        )
    is IllegalArgumentException ->
        UpdateDownloadException(
            reason = UpdateDownloadErrorReason.INVALID_URL,
            message = error.localizedMessage ?: "URL unduhan tidak valid.",
            cause = error
        )
    else -> throw error
}

private fun readChecksumText(input: InputStream, maxBytes: Int): String {
    val buffer = ByteArray(maxBytes + 1)
    var total = 0
    while (total < buffer.size) {
        val read = input.read(buffer, total, buffer.size - total)
        if (read <= 0) break
        total += read
    }
    if (total > maxBytes) {
        throw UpdateDownloadException(
            reason = UpdateDownloadErrorReason.INVALID_RESPONSE,
            message = "Ukuran berkas checksum melebihi batas aman."
        )
    }
    return String(buffer, 0, total, StandardCharsets.UTF_8)
}
