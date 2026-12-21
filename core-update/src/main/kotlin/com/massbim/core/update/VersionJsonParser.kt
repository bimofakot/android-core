package com.massbim.core.update

import com.massbim.core.network.update.GitHubUpdateClient
import com.massbim.core.network.update.GitHubUpdateConfig
import com.massbim.core.network.update.ReleaseUpdateInfo
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.net.MalformedURLException
import java.net.URL

/**
 * Parser untuk berkas `version.json` sebagai sumber fallback informasi pembaruan rilis.
 *
 * Mendukung skema kanonik maupun alias umum seperti `latestVersion`, `url`, dan `releaseNotes`.
 */
public object VersionJsonParser {
    /**
     * Mem-parse [rawJson] menjadi [ReleaseUpdateInfo] dengan validasi URL HTTPS allowlist.
     *
     * Mengembalikan `null` jika JSON tidak valid atau ada field wajib yang kosong/tidak aman.
     */
    public fun parse(
        rawJson: String,
        config: GitHubUpdateConfig,
    ): ReleaseUpdateInfo? {
        if (rawJson.isBlank()) return null
        val json =
            try {
                JSONObject(rawJson)
            } catch (_: JSONException) {
                return null
            }

        val versionTag =
            json.optString("versionTag").trim().ifEmpty {
                json.optString("latestVersion").trim()
            }
        if (versionTag.isEmpty()) return null

        val apkDownloadUrl =
            json.optString("apkDownloadUrl").trim().ifEmpty {
                json.optString("url").trim()
            }
        val sha256SumsUrl = json.optString("sha256SumsUrl").trim()
        if (!GitHubUpdateClient.isAllowedHttpsUrl(apkDownloadUrl) ||
            !GitHubUpdateClient.isAllowedHttpsUrl(sha256SumsUrl)
        ) {
            return null
        }

        val apkName =
            json.optString("apkName").trim().ifEmpty {
                extractApkNameFromUrl(apkDownloadUrl)
            }
        if (apkName.isEmpty()) return null

        val releaseTitle =
            json.optString("releaseTitle").trim().ifEmpty {
                "${config.userAgentAppName.trim()} $versionTag".trim()
            }
        val changelog = extractChangelog(json)
        val publishedAt = json.optString("publishedAt").trim()
        val apkSizeBytes = json.optLong("apkSizeBytes", 0L).coerceAtLeast(0L)

        return ReleaseUpdateInfo(
            versionTag = versionTag,
            releaseTitle = releaseTitle,
            changelog = changelog,
            publishedAt = publishedAt,
            apkName = apkName,
            apkDownloadUrl = apkDownloadUrl,
            apkSizeBytes = apkSizeBytes,
            sha256SumsUrl = sha256SumsUrl,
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
        return if (lastSegment.endsWith(".apk", ignoreCase = true)) {
            lastSegment
        } else {
            ""
        }
    }

    private fun extractChangelog(json: JSONObject): String {
        val canonical = json.optString("changelog").trim()
        if (canonical.isNotEmpty()) return canonical

        val rawNotes = json.opt("releaseNotes") ?: return ""
        return when (rawNotes) {
            is String -> rawNotes.trim()
            is JSONArray -> {
                buildList {
                    for (index in 0 until rawNotes.length()) {
                        val line = rawNotes.optString(index).trim()
                        if (line.isNotEmpty()) add(line)
                    }
                }.joinToString(separator = "\n")
            }
            else -> ""
        }
    }
}
