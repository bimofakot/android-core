package com.massbim.core.update

import com.massbim.core.network.update.GitHubReleaseCheckResult
import com.massbim.core.network.update.GitHubUpdateConfig
import com.massbim.core.network.update.ReleaseUpdateInfo
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

public class UpdateCheckerForceRefreshTest {
    private val config =
        GitHubUpdateConfig(
            owner = "bimofakot",
            repo = "android-core",
            apkNamePrefix = "Sample",
            userAgentAppName = "SampleApp",
            currentVersionName = "0.5.1"
        )

    private fun release(versionTag: String): ReleaseUpdateInfo = ReleaseUpdateInfo(
        versionTag = versionTag,
        releaseTitle = "Sample $versionTag",
        changelog = "Catatan",
        publishedAt = "2026-12-28T00:00:00Z",
        apkName = "Sample-$versionTag.apk",
        apkDownloadUrl =
        "https://github.com/bimofakot/android-core/releases/download/" +
            "$versionTag/Sample-$versionTag.apk",
        apkSizeBytes = 1024L,
        sha256SumsUrl = "https://github.com/bimofakot/android-core/releases/download/$versionTag/SHA256SUMS.txt"
    )

    @Test
    public fun `forceRefresh true mengirim etag dan cache null`(): Unit = runBlocking {
        var sentEtag: String? = "tidak-null"
        var sentRawJson: String? = "tidak-null"

        val result =
            UpdateChecker.checkInternal(
                config = config,
                cachedEtag = "etag-lama",
                cachedReleaseJson = """{"tag_name":"v0.5.1"}""",
                enableVersionJsonFallback = true,
                forceRefresh = true,
                fetchLatestRelease = { _, etag, rawJson ->
                    sentEtag = etag
                    sentRawJson = rawJson
                    GitHubReleaseCheckResult.Fetched(
                        release = release("v0.5.2"),
                        rawJson = """{"tag_name":"v0.5.2"}""",
                        etag = "etag-baru"
                    )
                },
                fetchVersionJson = { _, _ -> "" }
            )

        assertNull(sentEtag)
        assertNull(sentRawJson)
        assertTrue(result is UpdateCheckResult.UpdateAvailable)
        val available = result as UpdateCheckResult.UpdateAvailable
        assertEquals("v0.5.2", available.release.versionTag)
        assertEquals("etag-baru", available.etag)
    }

    @Test
    public fun `NotModified dievaluasi ulang menjadi UpdateAvailable jika rilis lebih baru`(): Unit = runBlocking {
        val result =
            UpdateChecker.checkInternal(
                config = config,
                cachedEtag = "etag-1",
                cachedReleaseJson = """{"tag_name":"v0.5.2"}""",
                enableVersionJsonFallback = true,
                forceRefresh = false,
                fetchLatestRelease = { _, _, _ ->
                    GitHubReleaseCheckResult.NotModified(
                        release = release("v0.5.2"),
                        etag = "etag-1"
                    )
                },
                fetchVersionJson = { _, _ -> "" }
            )

        assertTrue(result is UpdateCheckResult.UpdateAvailable)
        val available = result as UpdateCheckResult.UpdateAvailable
        assertEquals("v0.5.2", available.release.versionTag)
        assertEquals("etag-1", available.etag)
    }

    @Test
    public fun `NotModified dievaluasi ulang menjadi UpToDate jika versi sama`(): Unit = runBlocking {
        val result =
            UpdateChecker.checkInternal(
                config = config,
                cachedEtag = "etag-1",
                cachedReleaseJson = """{"tag_name":"v0.5.1"}""",
                enableVersionJsonFallback = true,
                forceRefresh = false,
                fetchLatestRelease = { _, _, _ ->
                    GitHubReleaseCheckResult.NotModified(
                        release = release("v0.5.1"),
                        etag = "etag-1"
                    )
                },
                fetchVersionJson = { _, _ -> "" }
            )

        assertTrue(result is UpdateCheckResult.UpToDate)
    }
}
