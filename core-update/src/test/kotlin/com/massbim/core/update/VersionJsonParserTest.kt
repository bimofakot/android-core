package com.massbim.core.update

import com.massbim.core.network.update.GitHubUpdateConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30])
public class VersionJsonParserTest {
    private val config =
        GitHubUpdateConfig(
            owner = "bimofakot",
            repo = "android-core",
            apkNamePrefix = "Sample",
            userAgentAppName = "SampleApp",
            currentVersionName = "0.4.0"
        )

    @Test
    public fun `parse skema kanonik mengembalikan ReleaseUpdateInfo lengkap`() {
        val rawJson =
            """
            {
              "versionTag": "v0.5.0",
              "releaseTitle": "Rilis 0.5.0",
              "changelog": "Perbaikan bug",
              "publishedAt": "2026-12-21T00:00:00Z",
              "apkName": "Sample-v0.5.0.apk",
              "apkDownloadUrl": "https://github.com/bimofakot/android-core/releases/download/v0.5.0/Sample-v0.5.0.apk",
              "apkSizeBytes": 1234567,
              "sha256SumsUrl": "https://github.com/bimofakot/android-core/releases/download/v0.5.0/SHA256SUMS.txt"
            }
            """.trimIndent()

        val result = VersionJsonParser.parse(rawJson, config)
        assertNotNull(result)
        assertEquals("v0.5.0", result?.versionTag)
        assertEquals("Rilis 0.5.0", result?.releaseTitle)
        assertEquals("Perbaikan bug", result?.changelog)
        assertEquals("2026-12-21T00:00:00Z", result?.publishedAt)
        assertEquals("Sample-v0.5.0.apk", result?.apkName)
        assertEquals(1234567L, result?.apkSizeBytes)
    }

    @Test
    public fun `parse alias fallback latestVersion url dan releaseNotes string serta array`() {
        val rawWithStringNotes =
            """
            {
              "latestVersion": "0.5.0",
              "url": "https://github.com/bimofakot/android-core/releases/download/v0.5.0/Sample-0.5.0.apk",
              "sha256SumsUrl": "https://github.com/bimofakot/android-core/releases/download/v0.5.0/SHA256SUMS.txt",
              "releaseNotes": "Catatan singkat"
            }
            """.trimIndent()

        val resString = VersionJsonParser.parse(rawWithStringNotes, config)
        assertNotNull(resString)
        assertEquals("0.5.0", resString?.versionTag)
        assertEquals("Sample-0.5.0.apk", resString?.apkName)
        assertEquals("Catatan singkat", resString?.changelog)

        val rawWithArrayNotes =
            """
            {
              "latestVersion": "0.5.1",
              "url": "https://github.com/bimofakot/android-core/releases/download/v0.5.1/Sample-0.5.1.apk",
              "sha256SumsUrl": "https://github.com/bimofakot/android-core/releases/download/v0.5.1/SHA256SUMS.txt",
              "releaseNotes": ["Fitur A", "Perbaikan B"]
            }
            """.trimIndent()

        val resArray = VersionJsonParser.parse(rawWithArrayNotes, config)
        assertNotNull(resArray)
        assertEquals("Fitur A\nPerbaikan B", resArray?.changelog)
    }

    @Test
    public fun `parse menolak url non-allowlist atau http`() {
        val httpJson =
            """
            {
              "versionTag": "v0.5.0",
              "apkName": "Sample.apk",
              "apkDownloadUrl": "http://github.com/bimofakot/android-core/releases/download/v0.5.0/Sample.apk",
              "sha256SumsUrl": "https://github.com/bimofakot/android-core/releases/download/v0.5.0/SHA256SUMS.txt"
            }
            """.trimIndent()
        assertNull(VersionJsonParser.parse(httpJson, config))

        val untrustedHostJson =
            """
            {
              "versionTag": "v0.5.0",
              "apkName": "Sample.apk",
              "apkDownloadUrl": "https://evil.example.com/Sample.apk",
              "sha256SumsUrl": "https://github.com/bimofakot/android-core/releases/download/v0.5.0/SHA256SUMS.txt"
            }
            """.trimIndent()
        assertNull(VersionJsonParser.parse(untrustedHostJson, config))
    }

    @Test
    public fun `parse mengembalikan null jika field wajib kosong atau json rusak`() {
        val missingVersion =
            """
            {
              "apkName": "Sample.apk",
              "apkDownloadUrl": "https://github.com/bimofakot/android-core/releases/download/v0.5.0/Sample.apk",
              "sha256SumsUrl": "https://github.com/bimofakot/android-core/releases/download/v0.5.0/SHA256SUMS.txt"
            }
            """.trimIndent()
        assertNull(VersionJsonParser.parse(missingVersion, config))
        assertNull(VersionJsonParser.parse("{invalid", config))
        assertNull(VersionJsonParser.parse("   ", config))
    }

    @Test
    public fun `parse mendukung alias tambahan dan fallback url otomatis`() {
        val rawJson =
            """
            {
              "tag_name": "v0.5.2",
              "title": "Rilis Patch",
              "body": "Fix HTTP 304",
              "published_at": "2026-12-28T12:00:00Z",
              "apk_name": "Sample-v0.5.2.apk",
              "size": 2048
            }
            """.trimIndent()

        val result = VersionJsonParser.parse(rawJson, config)
        assertNotNull(result)
        assertEquals("v0.5.2", result?.versionTag)
        assertEquals("Rilis Patch", result?.releaseTitle)
        assertEquals("Fix HTTP 304", result?.changelog)
        assertEquals("2026-12-28T12:00:00Z", result?.publishedAt)
        assertEquals("Sample-v0.5.2.apk", result?.apkName)
        assertEquals(2048L, result?.apkSizeBytes)
        assertEquals(
            "https://github.com/bimofakot/android-core/releases/latest/download/Sample-v0.5.2.apk",
            result?.apkDownloadUrl
        )
        assertEquals(
            "https://github.com/bimofakot/android-core/releases/latest/download/SHA256SUMS.txt",
            result?.sha256SumsUrl
        )
    }
}
