package com.massbim.core.update

import com.massbim.core.network.update.GitHubReleaseCheckResult
import com.massbim.core.network.update.GitHubUpdateConfig
import com.massbim.core.network.update.ReleaseUpdateInfo
import com.massbim.core.network.update.UpdateCheckErrorReason
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30])
public class UpdateCheckerTest {
    private val config =
        GitHubUpdateConfig(
            owner = "bimofakot",
            repo = "android-core",
            apkNamePrefix = "Sample",
            userAgentAppName = "SampleApp",
            currentVersionName = "0.4.0",
        )

    private fun sampleRelease(versionTag: String): ReleaseUpdateInfo =
        ReleaseUpdateInfo(
            versionTag = versionTag,
            releaseTitle = "Release $versionTag",
            changelog = "Changelog",
            publishedAt = "2026-12-21T00:00:00Z",
            apkName = "Sample-$versionTag.apk",
            apkDownloadUrl = "https://github.com/bimofakot/android-core/releases/download/$versionTag/Sample-$versionTag.apk",
            apkSizeBytes = 1000L,
            sha256SumsUrl = "https://github.com/bimofakot/android-core/releases/download/$versionTag/SHA256SUMS.txt",
        )

    @Test
    public fun `check mengembalikan UpdateAvailable ketika versi lebih baru`(): Unit =
        runBlocking {
            val release = sampleRelease("v0.5.0")
            val result =
                UpdateChecker.checkInternal(
                    config = config,
                    cachedEtag = null,
                    cachedReleaseJson = null,
                    enableVersionJsonFallback = true,
                    fetchLatestRelease = { _, _, _ ->
                        GitHubReleaseCheckResult.Fetched(
                            release = release,
                            rawJson = "{}",
                            etag = "\"etag-1\"",
                        )
                    },
                    fetchVersionJson = { _, _ -> error("Tidak boleh dipanggil") },
                )

            assertTrue(result is UpdateCheckResult.UpdateAvailable)
            val available = result as UpdateCheckResult.UpdateAvailable
            assertEquals("v0.5.0", available.release.versionTag)
            assertEquals("\"etag-1\"", available.etag)
            assertFalse(available.fromFallback)
        }

    @Test
    public fun `check mengembalikan UpToDate ketika versi sama`(): Unit =
        runBlocking {
            val release = sampleRelease("v0.4.0")
            val result =
                UpdateChecker.checkInternal(
                    config = config,
                    cachedEtag = null,
                    cachedReleaseJson = null,
                    enableVersionJsonFallback = true,
                    fetchLatestRelease = { _, _, _ ->
                        GitHubReleaseCheckResult.Fetched(
                            release = release,
                            rawJson = "{}",
                            etag = null,
                        )
                    },
                    fetchVersionJson = { _, _ -> error("Tidak boleh dipanggil") },
                )

            assertTrue(result is UpdateCheckResult.UpToDate)
            val upToDate = result as UpdateCheckResult.UpToDate
            assertEquals("0.4.0", upToDate.currentVersionName)
            assertFalse(upToDate.fromFallback)
        }

    @Test
    public fun `check mengembalikan NotModified ketika GitHub API 304`(): Unit =
        runBlocking {
            val release = sampleRelease("v0.5.0")
            val result =
                UpdateChecker.checkInternal(
                    config = config,
                    cachedEtag = "\"etag-1\"",
                    cachedReleaseJson = "{}",
                    enableVersionJsonFallback = true,
                    fetchLatestRelease = { _, _, _ ->
                        GitHubReleaseCheckResult.NotModified(
                            release = release,
                            etag = "\"etag-1\"",
                        )
                    },
                    fetchVersionJson = { _, _ -> error("Tidak boleh dipanggil") },
                )

            assertEquals(UpdateCheckResult.NotModified, result)
        }

    @Test
    public fun `check fallback ke version json sukses saat NetworkError`(): Unit =
        runBlocking {
            val fallbackJson =
                """
                {
                  "versionTag": "v0.6.0",
                  "apkName": "Sample-v0.6.0.apk",
                  "apkDownloadUrl": "https://github.com/bimofakot/android-core/releases/download/v0.6.0/Sample-v0.6.0.apk",
                  "sha256SumsUrl": "https://github.com/bimofakot/android-core/releases/download/v0.6.0/SHA256SUMS.txt"
                }
                """.trimIndent()

            val result =
                UpdateChecker.checkInternal(
                    config = config,
                    cachedEtag = null,
                    cachedReleaseJson = null,
                    enableVersionJsonFallback = true,
                    fetchLatestRelease = { _, _, _ ->
                        GitHubReleaseCheckResult.NetworkError(
                            message = "Rate limit",
                            reason = UpdateCheckErrorReason.HTTP_ERROR,
                        )
                    },
                    fetchVersionJson = { _, _ -> fallbackJson },
                )

            assertTrue(result is UpdateCheckResult.UpdateAvailable)
            val available = result as UpdateCheckResult.UpdateAvailable
            assertEquals("v0.6.0", available.release.versionTag)
            assertTrue(available.fromFallback)
        }

    @Test
    public fun `check fallback gagal mengembalikan error asli IncompleteRelease atau Failed`(): Unit =
        runBlocking {
            val incompleteResult =
                UpdateChecker.checkInternal(
                    config = config,
                    cachedEtag = null,
                    cachedReleaseJson = null,
                    enableVersionJsonFallback = true,
                    fetchLatestRelease = { _, _, _ ->
                        GitHubReleaseCheckResult.IncompleteRelease(message = "Aset belum siap")
                    },
                    fetchVersionJson = { _, _ -> throw IOException("Gagal") },
                )

            assertTrue(incompleteResult is UpdateCheckResult.IncompleteRelease)
            assertEquals("Aset belum siap", (incompleteResult as UpdateCheckResult.IncompleteRelease).reason)

            val networkResult =
                UpdateChecker.checkInternal(
                    config = config,
                    cachedEtag = null,
                    cachedReleaseJson = null,
                    enableVersionJsonFallback = true,
                    fetchLatestRelease = { _, _, _ ->
                        GitHubReleaseCheckResult.NetworkError(
                            message = "Timeout",
                            reason = UpdateCheckErrorReason.NETWORK_IO,
                        )
                    },
                    fetchVersionJson = { _, _ -> "{invalid-json" },
                )

            assertTrue(networkResult is UpdateCheckResult.Failed)
            val failed = networkResult as UpdateCheckResult.Failed
            assertEquals(UpdateCheckErrorReason.NETWORK_IO, failed.reason)
            assertEquals("Timeout", failed.message)
        }
}
