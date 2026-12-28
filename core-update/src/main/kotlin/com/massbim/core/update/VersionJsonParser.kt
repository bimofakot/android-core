package com.massbim.core.update

import com.massbim.core.network.update.GitHubUpdateClient
import com.massbim.core.network.update.GitHubUpdateConfig
import com.massbim.core.network.update.ReleaseUpdateInfo
import java.net.MalformedURLException
import java.net.URL
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/**
 * Parser untuk berkas `version.json` sebagai sumber fallback informasi pembaruan rilis.
 *
 * Mendukung skema kanonik 8 field maupun seluruh alias fallback yang selaras dengan
 * `GitHubUpdateClient.parseVersionJsonFallback`.
 */
public object VersionJsonParser {
    /**
     * Mem-parse [rawJson] menjadi [ReleaseUpdateInfo] dengan validasi URL HTTPS allowlist.
     *
     * Mengembalikan `null` jika JSON tidak valid atau ada field wajib yang kosong/tidak aman.
     */
    public fun parse(rawJson: String, config: GitHubUpdateConfig): ReleaseUpdateInfo? {
        if (rawJson.isBlank()) return null
        val json =
            try {
                JSONObject(rawJson)
            } catch (_: JSONException) {
                return null
            }

        val versionTag = firstNonBlank(json, "versionTag", "latestVersion", "tag", "version", "tag_name")
        if (versionTag.isEmpty()) return null

        val baseDownloadUrl =
            "https://github.com/${config.owner.trim()}/${config.repo.trim()}/releases/latest/download"
        val rawApkName = firstNonBlank(json, "apkName", "apk_name")
        val apkDownloadUrl =
            firstNonBlank(json, "apkDownloadUrl", "url", "apkUrl", "download_url")
                .ifEmpty { if (rawApkName.isNotEmpty()) "$baseDownloadUrl/$rawApkName" else "" }
        val sha256SumsUrl =
            firstNonBlank(json, "sha256SumsUrl")
                .ifEmpty { "$baseDownloadUrl/${config.sha256SumsFileName.trim()}" }
        if (!GitHubUpdateClient.isAllowedHttpsUrl(apkDownloadUrl) ||
            !GitHubUpdateClient.isAllowedHttpsUrl(sha256SumsUrl)
        ) {
            return null
        }

        val apkName = rawApkName.ifEmpty { extractApkNameFromUrl(apkDownloadUrl) }
        if (apkName.isEmpty()) return null

        val releaseTitle =
            firstNonBlank(json, "releaseTitle", "title")
                .ifEmpty { "${config.userAgentAppName.trim()} $versionTag".trim() }
        val changelog = extractChangelog(json)
        val publishedAt = firstNonBlank(json, "publishedAt", "published_at")
        val apkSizeBytes = json.optLong("apkSizeBytes", json.optLong("size", 0L)).coerceAtLeast(0L)

        return ReleaseUpdateInfo(
            versionTag = versionTag,
            releaseTitle = releaseTitle,
            changelog = changelog,
            publishedAt = publishedAt,
            apkName = apkName,
            apkDownloadUrl = apkDownloadUrl,
            apkSizeBytes = apkSizeBytes,
            sha256SumsUrl = sha256SumsUrl
        )
    }

    private fun firstNonBlank(root: JSONObject, vararg keys: String): String {
        for (key in keys) {
            val value = root.optString(key, "").trim()
            if (value.isNotEmpty()) return value
        }
        return ""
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
        val canonical = json.optString("changelog", "").trim()
        if (canonical.isNotEmpty()) return canonical
        val legacyBody = json.optString("body", "").trim()
        if (legacyBody.isNotEmpty()) return legacyBody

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
