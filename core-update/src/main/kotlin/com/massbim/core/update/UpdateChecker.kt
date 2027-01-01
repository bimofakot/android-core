package com.massbim.core.update

import com.massbim.core.network.update.GitHubReleaseCheckResult
import com.massbim.core.network.update.GitHubUpdateClient
import com.massbim.core.network.update.GitHubUpdateConfig
import com.massbim.core.network.update.ReleaseUpdateInfo
import com.massbim.core.network.update.SemVerComparator
import com.massbim.core.network.update.UpdateCheckErrorReason
import kotlinx.coroutines.CancellationException

/**
 * Hasil pemeriksaan pembaruan aplikasi dari GitHub Releases atau fallback `version.json`.
 */
public sealed interface UpdateCheckResult {
    /**
     * Pengecekan pembaruan dinonaktifkan (misalnya pada build F-Droid atau Google Play).
     */
    public data object Disabled : UpdateCheckResult

    /**
     * Tersedia versi pembaruan yang lebih baru daripada versi terpasang.
     */
    public data class UpdateAvailable(
        public val release: ReleaseUpdateInfo,
        public val etag: String?,
        public val rawReleaseJson: String?,
        public val fromFallback: Boolean = false
    ) : UpdateCheckResult

    /**
     * Aplikasi sudah menggunakan versi terbaru.
     */
    public data class UpToDate(
        public val currentVersionName: String,
        public val etag: String?,
        public val rawReleaseJson: String?,
        public val fromFallback: Boolean = false
    ) : UpdateCheckResult

    /**
     * Respons GitHub API tidak berubah (HTTP 304 Not Modified).
     */
    public data object NotModified : UpdateCheckResult

    /**
     * Rilis ditemukan tetapi aset APK atau berkas checksum belum lengkap.
     */
    public data class IncompleteRelease(public val versionTag: String, public val reason: String) : UpdateCheckResult

    /**
     * Pemeriksaan pembaruan gagal karena jaringan, HTTP, atau respons tidak valid.
     */
    public data class Failed(public val reason: UpdateCheckErrorReason, public val message: String) : UpdateCheckResult
}

/**
 * Pemeriksa pembaruan aplikasi dengan dukungan ETag, fallback `version.json`,
 * dan flag multi-kanal [enableUpdateCheck].
 */
public object UpdateChecker {
    /**
     * Memeriksa pembaruan terbaru menggunakan [GitHubUpdateClient.checkLatestRelease]
     * dan melakukan fallback ke `version.json` jika diaktifkan saat rilis tidak lengkap atau gagal jaringan.
     *
     * Set [enableUpdateCheck] ke `false` pada build F-Droid/Play Store untuk mematikan panggilan jaringan.
     * Set [forceRefresh] ke `true` untuk mengabaikan [cachedEtag] dan meminta respons segar dari GitHub API.
     */
    public suspend fun check(
        config: GitHubUpdateConfig,
        cachedEtag: String? = null,
        cachedReleaseJson: String? = null,
        enableVersionJsonFallback: Boolean = true,
        forceRefresh: Boolean = false,
        enableUpdateCheck: Boolean = true
    ): UpdateCheckResult {
        if (!enableUpdateCheck) return UpdateCheckResult.Disabled
        return checkInternal(
            config = config,
            cachedEtag = cachedEtag,
            cachedReleaseJson = cachedReleaseJson,
            enableVersionJsonFallback = enableVersionJsonFallback,
            forceRefresh = forceRefresh,
            enableUpdateCheck = true,
            fetchLatestRelease = { cfg, etag, rawJson ->
                GitHubUpdateClient.checkLatestRelease(cfg, etag, rawJson)
            },
            fetchVersionJson = { cfg, url ->
                GitHubUpdateClient.downloadText(cfg, url).getOrThrow()
            }
        )
    }

    internal suspend fun checkInternal(
        config: GitHubUpdateConfig,
        cachedEtag: String?,
        cachedReleaseJson: String?,
        enableVersionJsonFallback: Boolean,
        forceRefresh: Boolean = false,
        enableUpdateCheck: Boolean = true,
        fetchLatestRelease: suspend (
            GitHubUpdateConfig,
            String?,
            String?
        ) -> GitHubReleaseCheckResult,
        fetchVersionJson: suspend (GitHubUpdateConfig, String) -> String
    ): UpdateCheckResult {
        if (!enableUpdateCheck) return UpdateCheckResult.Disabled
        val etagToSend = if (forceRefresh) null else cachedEtag
        val rawJsonForCache = if (forceRefresh) null else cachedReleaseJson
        val primaryResult = fetchLatestRelease(config, etagToSend, rawJsonForCache)
        return when (primaryResult) {
            is GitHubReleaseCheckResult.Fetched ->
                evaluateRelease(
                    release = primaryResult.release,
                    currentVersionName = config.currentVersionName,
                    etag = primaryResult.etag,
                    rawReleaseJson = primaryResult.rawJson,
                    fromFallback = false
                )

            is GitHubReleaseCheckResult.NotModified ->
                evaluateRelease(
                    release = primaryResult.release,
                    currentVersionName = config.currentVersionName,
                    etag = primaryResult.etag ?: cachedEtag,
                    rawReleaseJson = cachedReleaseJson,
                    fromFallback = false
                )

            is GitHubReleaseCheckResult.IncompleteRelease -> {
                if (enableVersionJsonFallback) {
                    tryFallback(config, fetchVersionJson)
                        ?: UpdateCheckResult.IncompleteRelease(
                            versionTag = "",
                            reason = primaryResult.message
                        )
                } else {
                    UpdateCheckResult.IncompleteRelease(
                        versionTag = "",
                        reason = primaryResult.message
                    )
                }
            }

            is GitHubReleaseCheckResult.NetworkError -> {
                if (enableVersionJsonFallback) {
                    tryFallback(config, fetchVersionJson)
                        ?: UpdateCheckResult.Failed(
                            reason = primaryResult.reason,
                            message = primaryResult.message
                        )
                } else {
                    UpdateCheckResult.Failed(
                        reason = primaryResult.reason,
                        message = primaryResult.message
                    )
                }
            }
        }
    }

    private suspend fun tryFallback(
        config: GitHubUpdateConfig,
        fetchVersionJson: suspend (GitHubUpdateConfig, String) -> String
    ): UpdateCheckResult? {
        val rawFallbackJson =
            try {
                fetchVersionJson(config, config.latestVersionJsonUrl)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                return null
            }

        val parsed = VersionJsonParser.parse(rawFallbackJson, config) ?: return null
        return evaluateRelease(
            release = parsed,
            currentVersionName = config.currentVersionName,
            etag = null,
            rawReleaseJson = rawFallbackJson,
            fromFallback = true
        )
    }

    private fun evaluateRelease(
        release: ReleaseUpdateInfo,
        currentVersionName: String,
        etag: String?,
        rawReleaseJson: String?,
        fromFallback: Boolean
    ): UpdateCheckResult = if (SemVerComparator.isNewerVersion(release.versionTag, currentVersionName)) {
        UpdateCheckResult.UpdateAvailable(
            release = release,
            etag = etag,
            rawReleaseJson = rawReleaseJson,
            fromFallback = fromFallback
        )
    } else {
        UpdateCheckResult.UpToDate(
            currentVersionName = currentVersionName,
            etag = etag,
            rawReleaseJson = rawReleaseJson,
            fromFallback = fromFallback
        )
    }
}
